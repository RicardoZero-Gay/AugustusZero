/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.model.ModelBiped
 *  net.minecraft.client.model.ModelPlayer
 *  net.minecraft.client.model.ModelRenderer
 *  net.minecraft.client.renderer.GlStateManager
 *  org.joml.Matrix4f
 *  org.joml.Quaternionf
 *  org.joml.Quaternionfc
 */
package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.PlayerLimbSlicer;
import xyz.daikirai.render.weaponmodel.PlayerMotionPose;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;
import xyz.daikirai.render.weaponmodel.WeaponMeshRenderer;

public final class ThirdPersonWeaponRenderer {
    private ThirdPersonWeaponRenderer() {
    }

    public static void drawPose(ModelPlayer model, PlayerMotionPose pose, float yaw, float pitch, float scale) {
        Quaternionf head = new Quaternionf((Quaternionfc)pose.head.rotation).rotateYXZ((float)Math.toRadians(yaw), (float)Math.toRadians(pitch), 0.0f);
        ThirdPersonWeaponRenderer.drawPart(model.bipedHead, pose.head, head, scale);
        ThirdPersonWeaponRenderer.drawPart(model.bipedHeadwear, pose.head, head, scale);
        ThirdPersonWeaponRenderer.drawPart(model.bipedBody, pose.body, pose.body.rotation, scale);
        ThirdPersonWeaponRenderer.drawPart(model.bipedBodyWear, pose.body, pose.body.rotation, scale);
        if (pose.overrideArms) {
            ThirdPersonWeaponRenderer.drawLimb(model.bipedRightArm, pose.rightUpperArm, pose.rightForearm, true);
            ThirdPersonWeaponRenderer.drawLimb(model.bipedRightArmwear, pose.rightUpperArm, pose.rightForearm, true);
            ThirdPersonWeaponRenderer.drawLimb(model.bipedLeftArm, pose.leftUpperArm, pose.leftForearm, true);
            ThirdPersonWeaponRenderer.drawLimb(model.bipedLeftArmwear, pose.leftUpperArm, pose.leftForearm, true);
        } else {
            model.bipedRightArm.render(scale);
            model.bipedRightArmwear.render(scale);
            model.bipedLeftArm.render(scale);
            model.bipedLeftArmwear.render(scale);
        }
        ThirdPersonWeaponRenderer.drawLimb(model.bipedRightLeg, pose.rightThigh, pose.rightShin, false);
        ThirdPersonWeaponRenderer.drawLimb(model.bipedRightLegwear, pose.rightThigh, pose.rightShin, false);
        ThirdPersonWeaponRenderer.drawLimb(model.bipedLeftLeg, pose.leftThigh, pose.leftShin, false);
        ThirdPersonWeaponRenderer.drawLimb(model.bipedLeftLegwear, pose.leftThigh, pose.leftShin, false);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void drawPart(ModelRenderer part, PlayerMotionPose.PartTransform pose, Quaternionf rotation, float scale) {
        if (!part.showModel || part.isHidden) {
            return;
        }
        float px = part.rotationPointX;
        float py = part.rotationPointY;
        float pz = part.rotationPointZ;
        float ax = part.rotateAngleX;
        float ay = part.rotateAngleY;
        float az = part.rotateAngleZ;
        GlStateManager.pushMatrix();
        try {
            part.setRotationPoint(0.0f, 0.0f, 0.0f);
            part.rotateAngleZ = 0.0f;
            part.rotateAngleY = 0.0f;
            part.rotateAngleX = 0.0f;
            GlStateManager.translate((float)(pose.originPx.x * scale), (float)(pose.originPx.y * scale), (float)(pose.originPx.z * scale));
            WeaponMeshRenderer.multiply(new Matrix4f().rotation((Quaternionfc)rotation));
            part.render(scale);
        }
        finally {
            part.setRotationPoint(px, py, pz);
            part.rotateAngleX = ax;
            part.rotateAngleY = ay;
            part.rotateAngleZ = az;
            GlStateManager.popMatrix();
        }
    }

    private static void drawLimb(ModelRenderer part, Matrix4f upper, Matrix4f lower, boolean arm) {
        if (!part.showModel || part.isHidden) {
            return;
        }
        PlayerLimbSlicer.SegmentedLimb limb = PlayerLimbSlicer.getSegmented(part, arm);
        if (limb == null) {
            return;
        }
        ThirdPersonWeaponRenderer.drawHalf(limb, upper, false);
        ThirdPersonWeaponRenderer.drawHalf(limb, lower, true);
    }

    private static void drawHalf(PlayerLimbSlicer.SegmentedLimb limb, Matrix4f matrix, boolean lower) {
        GlStateManager.pushMatrix();
        try {
            WeaponMeshRenderer.multiply(matrix);
            limb.draw(lower);
        }
        finally {
            GlStateManager.popMatrix();
        }
    }

    public static void drawWeapon(ModelBiped model, PlayerMotionPose pose, BlockDeltaAssetManager.LoadedWeapon weapon, String clip, double time, float scale, boolean metallic, float glint, float light, boolean sneaking) {
        if (pose != null && pose.overrideArms && pose.hasCustomWeapon) {
            WeaponMeshRenderer.multiply(pose.weaponAttachMatrix);
        } else {
            if (sneaking) {
                GlStateManager.translate((float)0.0f, (float)0.203125f, (float)0.0f);
            }
            model.postRenderArm(0.0625f);
            GlStateManager.translate((float)0.0f, (float)0.625f, (float)0.0f);
            GlStateManager.rotate((float)-90.0f, (float)1.0f, (float)0.0f, (float)0.0f);
            GlStateManager.rotate((float)180.0f, (float)0.0f, (float)1.0f, (float)0.0f);
        }
        ThirdPersonWeaponRenderer.drawMesh(weapon, clip, time, scale, metallic, glint, light);
    }

    public static void drawMesh(BlockDeltaAssetManager.LoadedWeapon weapon, String clip, double time, float scale, boolean metallic, float glint, float light) {
        WeaponAnimationSet.BoneClip active;
        GlStateManager.scale((float)scale, (float)scale, (float)scale);
        WeaponAnimationSet.BoneTrackSet tracks = weapon.thirdPersonAnims;
        WeaponAnimationSet.BoneClip boneClip = active = tracks == null ? null : tracks.getClip(clip);
        if (active == null && tracks != null) {
            active = tracks.getClip("idle");
        }
        if (active != null && tracks.boneCount == weapon.worldModel.bones.length) {
            tracks.sample(active, time, active.name.endsWith("idle"), weapon.tpBoneTrsScratch);
            weapon.worldModel.skin(weapon.tpBoneTrsScratch);
        } else {
            weapon.worldModel.skin(null);
        }
        WeaponMeshRenderer.draw(weapon.worldModel, weapon, clip, metallic, glint, light);
    }
}

