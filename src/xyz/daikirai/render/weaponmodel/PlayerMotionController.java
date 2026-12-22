/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.block.material.Material
 *  net.minecraft.client.entity.AbstractClientPlayer
 *  net.minecraft.util.MathHelper
 *  net.minecraft.util.Vec3
 *  org.joml.Matrix4f
 *  org.joml.Quaternionf
 *  org.joml.Quaternionfc
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 */
package xyz.daikirai.render.weaponmodel;

import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.material.Material;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import xyz.daikirai.render.weaponmodel.BdpMotionLibrary;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.PlayerMotionPose;

public final class PlayerMotionController {
    private static final float BLEND_DURATION = 0.14f;
    private static final float SEGMENT_LENGTH = 0.375f;
    private static final float TORSO_LENGTH = 0.75f;
    private static final Map<AbstractClientPlayer, TrackState> STATES = new WeakHashMap<AbstractClientPlayer, TrackState>();
    private static final float[] TRS_CURR = new float[270];
    private static final float[] TRS_PREV = new float[270];
    private static final float[] TRS_BLENDED = new float[270];
    private static final float[] TRS_WEAPON = new float[270];
    private static final Vector3f[] FK_POS = new Vector3f[27];
    private static final Quaternionf[] FK_ROT = new Quaternionf[27];

    private PlayerMotionController() {
    }

    public static void clear() {
        STATES.clear();
    }

    public static PlayerMotionPose evaluate(AbstractClientPlayer player, float tickProgress, boolean enableLocomotion, boolean enableWeaponPose, String activeWeaponId, String activeWeaponAction, double activeWeaponActionTime, float animSpeed) {
        float blendAlpha;
        BdpMotionLibrary.Clip curClip;
        boolean loopDesired;
        double vz;
        double vx;
        if (player == null || !enableLocomotion && !enableWeaponPose) {
            return null;
        }
        if (player.isRiding() || player.isPlayerSleeping() || player.isSpectator()) {
            return null;
        }
        BdpMotionLibrary lib = BlockDeltaAssetManager.getInstance().getMotionLibrary();
        if (lib == null) {
            return null;
        }
        double now = (double)System.nanoTime() / 1.0E9;
        TrackState st = STATES.computeIfAbsent(player, entity -> new TrackState());
        double dt = st.lastUpdateTime > 0.0 ? Math.max(0.001, Math.min(0.1, now - st.lastUpdateTime)) : 0.016;
        st.lastUpdateTime = now;
        Vec3 curPos = new Vec3(player.lastTickPosX + (player.posX - player.lastTickPosX) * (double)tickProgress, player.lastTickPosY + (player.posY - player.lastTickPosY) * (double)tickProgress, player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * (double)tickProgress);
        if (st.lastPos != null) {
            vx = (curPos.xCoord - st.lastPos.xCoord) / dt;
            vz = (curPos.zCoord - st.lastPos.zCoord) / dt;
        } else {
            vx = player.motionX * 20.0;
            vz = player.motionZ * 20.0;
        }
        st.lastPos = curPos;
        float bodyYaw = player.prevRenderYawOffset + MathHelper.wrapAngleTo180_float((float)(player.renderYawOffset - player.prevRenderYawOffset)) * tickProgress;
        double rad = Math.toRadians(bodyYaw);
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);
        double rightX = -fwdZ;
        double rightZ = fwdX;
        double rawFwd = vx * fwdX + vz * fwdZ;
        double rawStrafe = vx * rightX + vz * rightZ;
        double alpha = 1.0 - Math.exp(-dt * 16.0);
        st.smoothForward += (rawFwd - st.smoothForward) * alpha;
        st.smoothStrafe += (rawStrafe - st.smoothStrafe) * alpha;
        float yawDelta = MathHelper.wrapAngleTo180_float((float)(bodyYaw - st.lastBodyYaw));
        st.lastBodyYaw = bodyYaw;
        st.smoothTurnRate += (float)(((double)yawDelta / dt - (double)st.smoothTurnRate) * alpha);
        boolean onGround = player.onGround;
        if (!onGround && st.wasOnGround) {
            st.airStartTime = now;
        } else if (onGround && !st.wasOnGround && now - st.airStartTime > 0.22) {
            st.lastLandTime = now;
        }
        st.wasOnGround = onGround;
        boolean sneaking = player.isSneaking();
        String desiredClip = enableLocomotion ? PlayerMotionController.selectLocomotionClip(lib, player, st, now, onGround, sneaking) : "common/idle";
        boolean bl = loopDesired = !desiredClip.endsWith("_enter") && !desiredClip.endsWith("_land");
        if (!desiredClip.equals(st.currentClip)) {
            st.prevClip = st.currentClip;
            st.prevClipTime = (now - st.clipStartTime) * (double)animSpeed;
            st.currentClip = desiredClip;
            st.clipStartTime = now;
            st.blendStartTime = now;
        }
        if ((curClip = lib.getClip(st.currentClip)) == null) {
            curClip = lib.getClip("common/idle");
        }
        double curTime = (now - st.clipStartTime) * (double)animSpeed;
        lib.sampleClip(curClip, curTime, loopDesired, TRS_CURR);
        float f = blendAlpha = st.prevClip != null ? (float)Math.min(1.0, (now - st.blendStartTime) / (double)0.14f) : 1.0f;
        if (blendAlpha < 0.999f && st.prevClip != null) {
            BdpMotionLibrary.Clip prevClip = lib.getClip(st.prevClip);
            lib.sampleClip(prevClip, st.prevClipTime + (now - st.blendStartTime) * (double)animSpeed, true, TRS_PREV);
            BdpMotionLibrary.blendTrs(TRS_PREV, TRS_CURR, blendAlpha, TRS_BLENDED, lib.boneCount);
        } else {
            System.arraycopy(TRS_CURR, 0, TRS_BLENDED, 0, lib.boneCount * 10);
            st.prevClip = null;
        }
        boolean overrideArms = enableLocomotion;
        if (enableWeaponPose && activeWeaponId != null) {
            BdpMotionLibrary.Clip wpClip;
            String wpClipName = PlayerMotionController.resolveThirdPersonWeaponClip(lib, activeWeaponId, activeWeaponAction);
            BdpMotionLibrary.Clip clip = wpClip = wpClipName != null ? lib.getClip(wpClipName) : null;
            if (wpClip != null) {
                boolean loopWp = wpClipName.endsWith("idle_pose");
                lib.sampleClip(wpClip, activeWeaponActionTime * (double)animSpeed, loopWp, TRS_WEAPON);
                BdpMotionLibrary.blendMasked(TRS_BLENDED, TRS_WEAPON, BdpMotionLibrary.UPPER_BODY_MASK, 1.0f, TRS_BLENDED, lib.boneCount);
                overrideArms = true;
            }
        }
        lib.evaluateFk(TRS_BLENDED, FK_POS, FK_ROT);
        return PlayerMotionController.buildMcPose(overrideArms, enableWeaponPose && activeWeaponId != null, activeWeaponId, activeWeaponAction, activeWeaponActionTime, player.getHeldItem() != null && player.getHeldItem().hasEffect());
    }

    private static String selectLocomotionClip(BdpMotionLibrary lib, AbstractClientPlayer player, TrackState st, double now, boolean onGround, boolean sneaking) {
        double airElapsed;
        double speed = Math.hypot(st.smoothForward, st.smoothStrafe);
        String dir8 = PlayerMotionController.directionSuffix8(st.smoothForward, st.smoothStrafe);
        if (player.isInWater()) {
            if (speed > 0.6) {
                String c = player.isSprinting() ? "common/swim_sprint_" + PlayerMotionController.dir3(dir8) : "common/swim_" + dir8;
                return lib.hasClip(c) ? c : "common/swim_f";
            }
            return player.isInsideOfMaterial(Material.water) && lib.hasClip("common/underwater_idle") ? "common/underwater_idle" : "common/swim_idle";
        }
        if (!onGround && (airElapsed = now - st.airStartTime) > 0.08) {
            String c;
            boolean movingFast;
            boolean bl = movingFast = speed > 2.2;
            if (airElapsed < 0.35) {
                String string = c = movingFast ? "common/run_jump_enter" : "common/jump_enter";
                if (lib.hasClip(c)) {
                    return c;
                }
            }
            String string = c = movingFast ? "common/run_jump_loop" : "common/jump_loop";
            if (lib.hasClip(c)) {
                return c;
            }
        }
        if (sneaking) {
            if (speed > 0.35) {
                String c = "common/crouch_walk_" + dir8;
                return lib.hasClip(c) ? c : "common/crouch_walk_f";
            }
            return "common/crouch";
        }
        if (speed < 0.5 && now - st.lastLandTime < 0.28 && lib.hasClip("common/jump_land")) {
            return "common/jump_land";
        }
        if (speed < 0.32) {
            if (st.smoothTurnRate > 75.0f && lib.hasClip("common/turn_right")) {
                return "common/turn_right";
            }
            if (st.smoothTurnRate < -75.0f && lib.hasClip("common/turn_left")) {
                return "common/turn_left";
            }
            return "common/idle";
        }
        if (player.isSprinting() && st.smoothForward > 1.2) {
            String c = "common/sprint_" + PlayerMotionController.dir3(dir8);
            if (lib.hasClip(c)) {
                return c;
            }
            return "common/sprint_f";
        }
        if (speed >= 2.3) {
            String c = "common/run_" + dir8;
            return lib.hasClip(c) ? c : "common/run_f";
        }
        String c = "common/walk_" + dir8;
        return lib.hasClip(c) ? c : "common/walk_f";
    }

    private static String resolveThirdPersonWeaponClip(BdpMotionLibrary lib, String weaponId, String action) {
        String c;
        if (action != null && !action.equals("idle") && !action.equals("inspect") && lib.hasClip(c = weaponId + "/normal/" + action)) {
            return c;
        }
        String idle = weaponId + "/normal/idle_pose";
        return lib.hasClip(idle) ? idle : null;
    }

    private static String directionSuffix8(double forward, double strafe) {
        double angle = Math.toDegrees(Math.atan2(strafe, forward));
        if (angle >= -22.5 && angle < 22.5) {
            return "f";
        }
        if (angle >= 22.5 && angle < 67.5) {
            return "fr";
        }
        if (angle >= 67.5 && angle < 112.5) {
            return "r";
        }
        if (angle >= 112.5 && angle < 157.5) {
            return "br";
        }
        if (angle >= 157.5 || angle < -157.5) {
            return "b";
        }
        if (angle >= -157.5 && angle < -112.5) {
            return "bl";
        }
        if (angle >= -112.5 && angle < -67.5) {
            return "l";
        }
        return "fl";
    }

    private static String dir3(String dir8) {
        if ("fr".equals(dir8) || "r".equals(dir8)) {
            return "fr";
        }
        if ("fl".equals(dir8) || "l".equals(dir8)) {
            return "fl";
        }
        return "f";
    }

    private static PlayerMotionPose buildMcPose(boolean overrideArms, boolean hasCustomWeapon, String weaponId, String weaponClip, double weaponClipTime, boolean weaponHasGlint) {
        float heightScale = 1.0273973f;
        Vector3f hips = PlayerMotionController.toMc(FK_POS[1], heightScale);
        Vector3f spine2 = PlayerMotionController.toMc(FK_POS[4], heightScale);
        Vector3f neck = PlayerMotionController.toMc(FK_POS[11], heightScale);
        Vector3f lFootRaw = PlayerMotionController.toMc(FK_POS[21], heightScale);
        Vector3f rFootRaw = PlayerMotionController.toMc(FK_POS[25], heightScale);
        float lowestFootY = Math.max(lFootRaw.y, rFootRaw.y);
        float groundAdjust = MathHelper.clamp_float((float)(1.44f - lowestFootY), (float)-0.18f, (float)0.22f);
        hips.y += groundAdjust;
        spine2.y += groundAdjust;
        neck.y += groundAdjust;
        Vector3f torsoDir = new Vector3f((Vector3fc)hips).sub((Vector3fc)neck);
        if (torsoDir.lengthSquared() < 1.0E-5f) {
            torsoDir.set(0.0f, 1.0f, 0.0f);
        } else {
            torsoDir.normalize();
        }
        Vector3f rShoulderRaw = PlayerMotionController.toMc(FK_POS[6], heightScale);
        Vector3f lShoulderRaw = PlayerMotionController.toMc(FK_POS[14], heightScale);
        rShoulderRaw.y += groundAdjust;
        lShoulderRaw.y += groundAdjust;
        Vector3f shoulderLeftAxis = new Vector3f((Vector3fc)lShoulderRaw).sub((Vector3fc)rShoulderRaw);
        if (shoulderLeftAxis.lengthSquared() < 1.0E-5f) {
            shoulderLeftAxis.set(1.0f, 0.0f, 0.0f);
        } else {
            shoulderLeftAxis.normalize();
        }
        Quaternionf torsoRot = PlayerMotionController.basisFromDownAndLeft(torsoDir, shoulderLeftAxis);
        Vector3f bodyTop = new Vector3f((Vector3fc)hips).sub((Vector3fc)new Vector3f((Vector3fc)torsoDir).mul(0.75f));
        Quaternionf headBaseRot = new Quaternionf((Quaternionfc)torsoRot);
        PlayerMotionPose.PartTransform headTx = new PlayerMotionPose.PartTransform(new Vector3f(bodyTop.x * 16.0f, bodyTop.y * 16.0f, bodyTop.z * 16.0f), headBaseRot, new Vector3f(1.0f, 1.0f, 1.0f));
        PlayerMotionPose.PartTransform bodyTx = new PlayerMotionPose.PartTransform(new Vector3f(bodyTop.x * 16.0f, bodyTop.y * 16.0f, bodyTop.z * 16.0f), new Quaternionf((Quaternionfc)torsoRot), new Vector3f(1.0f, 1.0f, 1.0f));
        Vector3f mcRightShoulder = new Vector3f(-0.3125f, 0.09375f, 0.0f).rotate((Quaternionfc)torsoRot).add((Vector3fc)bodyTop);
        Vector3f mcLeftShoulder = new Vector3f(0.3125f, 0.09375f, 0.0f).rotate((Quaternionfc)torsoRot).add((Vector3fc)bodyTop);
        Vector3f mcRightHip = new Vector3f(-0.11875f, 0.75f, 0.0f).rotate((Quaternionfc)torsoRot).add((Vector3fc)bodyTop);
        Vector3f mcLeftHip = new Vector3f(0.11875f, 0.75f, 0.0f).rotate((Quaternionfc)torsoRot).add((Vector3fc)bodyTop);
        Vector3f rElbowRaw = PlayerMotionController.toMc(FK_POS[7], heightScale);
        Vector3f rHandRaw = PlayerMotionController.toMc(FK_POS[8], heightScale);
        Vector3f rUpperDir = PlayerMotionController.safeDir(rElbowRaw, rShoulderRaw, new Vector3f(0.0f, 1.0f, 0.0f));
        Vector3f rLowerDir = PlayerMotionController.safeDir(rHandRaw, rElbowRaw, rUpperDir);
        Vector3f rElbow = new Vector3f((Vector3fc)mcRightShoulder).add((Vector3fc)new Vector3f((Vector3fc)rUpperDir).mul(0.375f));
        Quaternionf rUpperRot = PlayerMotionController.basisFromDownAndLeft(rUpperDir, shoulderLeftAxis);
        Quaternionf rLowerRot = PlayerMotionController.basisFromDownAndLeft(rLowerDir, shoulderLeftAxis);
        Matrix4f rightUpperArmMat = PlayerMotionController.matrixAt(mcRightShoulder, rUpperRot);
        Matrix4f rightForearmMat = PlayerMotionController.matrixAt(rElbow, rLowerRot);
        Vector3f lElbowRaw = PlayerMotionController.toMc(FK_POS[15], heightScale);
        Vector3f lHandRaw = PlayerMotionController.toMc(FK_POS[16], heightScale);
        Vector3f lUpperDir = PlayerMotionController.safeDir(lElbowRaw, lShoulderRaw, new Vector3f(0.0f, 1.0f, 0.0f));
        Vector3f lLowerDir = PlayerMotionController.safeDir(lHandRaw, lElbowRaw, lUpperDir);
        Vector3f lElbow = new Vector3f((Vector3fc)mcLeftShoulder).add((Vector3fc)new Vector3f((Vector3fc)lUpperDir).mul(0.375f));
        Quaternionf lUpperRot = PlayerMotionController.basisFromDownAndLeft(lUpperDir, shoulderLeftAxis);
        Quaternionf lLowerRot = PlayerMotionController.basisFromDownAndLeft(lLowerDir, shoulderLeftAxis);
        Matrix4f leftUpperArmMat = PlayerMotionController.matrixAt(mcLeftShoulder, lUpperRot);
        Matrix4f leftForearmMat = PlayerMotionController.matrixAt(lElbow, lLowerRot);
        Vector3f rHipRaw = PlayerMotionController.toMc(FK_POS[23], heightScale);
        Vector3f rKneeRaw = PlayerMotionController.toMc(FK_POS[24], heightScale);
        Vector3f rFootRaw2 = PlayerMotionController.toMc(FK_POS[25], heightScale);
        Vector3f rThighDir = PlayerMotionController.safeDir(rKneeRaw, rHipRaw, new Vector3f(0.0f, 1.0f, 0.0f));
        Vector3f rShinDir = PlayerMotionController.safeDir(rFootRaw2, rKneeRaw, rThighDir);
        Vector3f rKnee = new Vector3f((Vector3fc)mcRightHip).add((Vector3fc)new Vector3f((Vector3fc)rThighDir).mul(0.375f));
        Quaternionf rThighRot = PlayerMotionController.basisFromDownAndLeft(rThighDir, shoulderLeftAxis);
        Quaternionf rShinRot = PlayerMotionController.basisFromDownAndLeft(rShinDir, shoulderLeftAxis);
        Matrix4f rightThighMat = PlayerMotionController.matrixAt(mcRightHip, rThighRot);
        Matrix4f rightShinMat = PlayerMotionController.matrixAt(rKnee, rShinRot);
        Vector3f lHipRaw = PlayerMotionController.toMc(FK_POS[19], heightScale);
        Vector3f lKneeRaw = PlayerMotionController.toMc(FK_POS[20], heightScale);
        Vector3f lFootRaw2 = PlayerMotionController.toMc(FK_POS[21], heightScale);
        Vector3f lThighDir = PlayerMotionController.safeDir(lKneeRaw, lHipRaw, new Vector3f(0.0f, 1.0f, 0.0f));
        Vector3f lShinDir = PlayerMotionController.safeDir(lFootRaw2, lKneeRaw, lThighDir);
        Vector3f lKnee = new Vector3f((Vector3fc)mcLeftHip).add((Vector3fc)new Vector3f((Vector3fc)lThighDir).mul(0.375f));
        Quaternionf lThighRot = PlayerMotionController.basisFromDownAndLeft(lThighDir, shoulderLeftAxis);
        Quaternionf lShinRot = PlayerMotionController.basisFromDownAndLeft(lShinDir, shoulderLeftAxis);
        Matrix4f leftThighMat = PlayerMotionController.matrixAt(mcLeftHip, lThighRot);
        Matrix4f leftShinMat = PlayerMotionController.matrixAt(lKnee, lShinRot);
        Vector3f rWristPos = new Vector3f((Vector3fc)rElbow).add((Vector3fc)new Vector3f((Vector3fc)rLowerDir).mul(0.375f));
        Quaternionf weaponRot = new Quaternionf((Quaternionfc)rLowerRot).rotateX((float)Math.toRadians(-90.0)).rotateY((float)Math.toRadians(180.0));
        Matrix4f weaponAttach = PlayerMotionController.matrixAt(rWristPos, weaponRot);
        PlayerMotionPose.PartTransform rArmFb = new PlayerMotionPose.PartTransform(new Vector3f(mcRightShoulder.x * 16.0f, mcRightShoulder.y * 16.0f, mcRightShoulder.z * 16.0f), rUpperRot, new Vector3f(1.0f, 1.0f, 1.0f));
        PlayerMotionPose.PartTransform lArmFb = new PlayerMotionPose.PartTransform(new Vector3f(mcLeftShoulder.x * 16.0f, mcLeftShoulder.y * 16.0f, mcLeftShoulder.z * 16.0f), lUpperRot, new Vector3f(1.0f, 1.0f, 1.0f));
        PlayerMotionPose.PartTransform rLegFb = new PlayerMotionPose.PartTransform(new Vector3f(mcRightHip.x * 16.0f, mcRightHip.y * 16.0f, mcRightHip.z * 16.0f), rThighRot, new Vector3f(1.0f, 1.0f, 1.0f));
        PlayerMotionPose.PartTransform lLegFb = new PlayerMotionPose.PartTransform(new Vector3f(mcLeftHip.x * 16.0f, mcLeftHip.y * 16.0f, mcLeftHip.z * 16.0f), lThighRot, new Vector3f(1.0f, 1.0f, 1.0f));
        return new PlayerMotionPose(headTx, bodyTx, rArmFb, lArmFb, rLegFb, lLegFb, rightUpperArmMat, rightForearmMat, leftUpperArmMat, leftForearmMat, rightThighMat, rightShinMat, leftThighMat, leftShinMat, weaponAttach, overrideArms, hasCustomWeapon, weaponId, weaponClip, weaponClipTime, weaponHasGlint);
    }

    private static Vector3f toMc(Vector3f bdp, float scaleY) {
        return new Vector3f(bdp.x, 1.5f - bdp.y * scaleY, -bdp.z);
    }

    private static Vector3f safeDir(Vector3f to, Vector3f from, Vector3f fallback) {
        Vector3f d = new Vector3f((Vector3fc)to).sub((Vector3fc)from);
        if (d.lengthSquared() < 1.0E-6f) {
            return new Vector3f((Vector3fc)fallback);
        }
        return d.normalize();
    }

    private static Quaternionf basisFromDownAndLeft(Vector3f downAxis, Vector3f leftHint) {
        Vector3f y = new Vector3f((Vector3fc)downAxis).normalize();
        Vector3f x = new Vector3f((Vector3fc)leftHint);
        float dot = x.dot((Vector3fc)y);
        x.fma(-dot, (Vector3fc)y);
        if (x.lengthSquared() < 1.0E-5f) {
            x.set(1.0f, 0.0f, 0.0f);
            x.fma(-x.dot((Vector3fc)y), (Vector3fc)y);
            if (x.lengthSquared() < 1.0E-5f) {
                x.set(0.0f, 0.0f, 1.0f);
                x.fma(-x.dot((Vector3fc)y), (Vector3fc)y);
            }
        }
        x.normalize();
        Vector3f z = new Vector3f((Vector3fc)x).cross((Vector3fc)y).normalize();
        Matrix4f m = new Matrix4f(x.x, x.y, x.z, 0.0f, y.x, y.y, y.z, 0.0f, z.x, z.y, z.z, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f);
        return m.getNormalizedRotation(new Quaternionf());
    }

    private static Matrix4f matrixAt(Vector3f pos, Quaternionf rot) {
        return new Matrix4f().translationRotate(pos.x, pos.y, pos.z, (Quaternionfc)rot);
    }

    static {
        for (int i = 0; i < 27; ++i) {
            PlayerMotionController.FK_POS[i] = new Vector3f();
            PlayerMotionController.FK_ROT[i] = new Quaternionf();
        }
    }

    private static final class TrackState {
        String currentClip = "common/idle";
        double clipStartTime;
        String prevClip;
        double prevClipTime;
        double blendStartTime;
        boolean wasOnGround = true;
        double airStartTime;
        double lastLandTime = -10.0;
        double lastUpdateTime = -1.0;
        Vec3 lastPos;
        double smoothForward;
        double smoothStrafe;
        float lastBodyYaw;
        float smoothTurnRate;

        private TrackState() {
        }
    }
}

