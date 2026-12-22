/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.entity.AbstractClientPlayer
 *  net.minecraft.client.model.ModelBase
 *  net.minecraft.client.model.ModelPlayer
 *  net.minecraft.client.renderer.GlStateManager
 *  net.minecraft.client.renderer.entity.Render
 *  net.minecraft.client.renderer.entity.RenderPlayer
 *  net.minecraft.entity.Entity
 *  net.minecraft.entity.player.EnumPlayerModelParts
 *  org.joml.Matrix4f
 *  org.joml.Quaternionf
 *  org.joml.Vector3f
 *  org.joml.Vector3fc
 *  org.lwjgl.opengl.GL11
 */
package xyz.daikirai.render.weaponmodel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EnumPlayerModelParts;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.lwjgl.opengl.GL11;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.PlayerLimbSlicer;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;
import xyz.daikirai.render.weaponmodel.WeaponMeshRenderer;

public final class FirstPersonWeaponRenderer {
    private FirstPersonWeaponRenderer() {
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void render(AbstractClientPlayer player, BlockDeltaAssetManager.LoadedWeapon weapon, WeaponAnimationSet.HandPose pose, String clip, double time, boolean metallic, float glint, float weaponScale, float handScale, boolean renderLeftArm, float light) {
        block16: {
            GlStateManager.pushMatrix();
            try {
                GlStateManager.scale((float)-1.0f, (float)1.0f, (float)-1.0f);
                GlStateManager.pushMatrix();
                try {
                    WeaponMeshRenderer.multiply(pose.knife);
                    GlStateManager.scale((float)weaponScale, (float)weaponScale, (float)weaponScale);
                    WeaponMeshRenderer.draw(weapon.firstPersonModel, weapon, clip, metallic, glint, light);
                }
                finally {
                    GlStateManager.popMatrix();
                }
                for (BlockDeltaAssetManager.LoadedProp prop : weapon.props) {
                    WeaponAnimationSet.BoneClip propClip;
                    WeaponAnimationSet.PropClipWindow window = prop.clipWindows.get(clip);
                    if (window == null || time < (double)window.start || time > (double)window.end) continue;
                    WeaponAnimationSet.BoneClip boneClip = propClip = prop.anims != null && prop.anims.boneCount == prop.model.bones.length ? prop.anims.getClip(clip) : null;
                    if (propClip != null) {
                        prop.anims.sample(propClip, time, false, prop.boneTrsScratch);
                    }
                    prop.model.skin(propClip == null ? null : prop.boneTrsScratch);
                    GlStateManager.pushMatrix();
                    try {
                        GlStateManager.scale((float)weaponScale, (float)weaponScale, (float)weaponScale);
                        WeaponMeshRenderer.draw(prop.model, weapon, clip, metallic, 0.0f, light);
                    }
                    finally {
                        GlStateManager.popMatrix();
                    }
                }
                if (player.isInvisible()) break block16;
                Render renderer = Minecraft.getMinecraft().getRenderManager().getEntityRenderObject((Entity)player);
                ModelBase rawModel = renderer instanceof RenderPlayer ? ((RenderPlayer)renderer).getMainModel() : null;
                ModelPlayer model = rawModel instanceof ModelPlayer ? (ModelPlayer)rawModel : null;
                // ENABLE|DEPTH|TEXTURE bits so every reset below is restored on pop
                GL11.glPushAttrib((int)270656);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_CULL_FACE);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_LIGHTING);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_COLOR_MATERIAL);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_FOG);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_ALPHA_TEST);
                GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_BLEND);
                GL11.glDepthFunc((int)org.lwjgl.opengl.GL11.GL_LEQUAL);
                GL11.glDepthMask((boolean)true);
                GL11.glMatrixMode((int)org.lwjgl.opengl.GL11.GL_TEXTURE);
                GL11.glLoadIdentity();
                GL11.glMatrixMode((int)org.lwjgl.opengl.GL11.GL_MODELVIEW);
                GL11.glTexEnvi((int)org.lwjgl.opengl.GL11.GL_TEXTURE_ENV, (int)org.lwjgl.opengl.GL11.GL_TEXTURE_ENV_MODE, (int)org.lwjgl.opengl.GL11.GL_MODULATE);
                try {
                    FirstPersonWeaponRenderer.renderArm(model, player, true, pose.rightWrist, pose.rightForearm, handScale);
                    if (renderLeftArm) {
                        FirstPersonWeaponRenderer.renderArm(model, player, false, pose.leftWrist, pose.leftForearm, handScale);
                    }
                }
                finally {
                    GL11.glPopAttrib();
                }
            }
            finally {
                GlStateManager.popMatrix();
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    private static void renderArm(ModelPlayer model, AbstractClientPlayer player, boolean right, Matrix4f wrist, Matrix4f forearm, float scale) {
        Matrix4f armPose = FirstPersonWeaponRenderer.buildFirstPersonArmMatrix(wrist, forearm, right, scale);
        if (model == null) {
            return;
        }
        GlStateManager.pushMatrix();
        try {
            WeaponMeshRenderer.multiply(armPose);
            PlayerLimbSlicer.SegmentedLimb arm = PlayerLimbSlicer.getSegmented(right ? model.bipedRightArm : model.bipedLeftArm, true);
            if (arm == null) {
                return;
            }
            PlayerLimbSlicer.SegmentedLimb sleeve = player.isWearing(right ? EnumPlayerModelParts.RIGHT_SLEEVE : EnumPlayerModelParts.LEFT_SLEEVE) ? PlayerLimbSlicer.getSegmented(right ? model.bipedRightArmwear : model.bipedLeftArmwear, true) : null;
            Minecraft.getMinecraft().getTextureManager().bindTexture(player.getLocationSkin());
            GlStateManager.color((float)1.0f, (float)1.0f, (float)1.0f, (float)1.0f);
            arm.draw(false);
            if (sleeve != null) {
                sleeve.draw(false);
            }
            GlStateManager.translate((float)0.0f, (float)0.375f, (float)0.0f);
            arm.draw(true);
            if (sleeve != null) {
                sleeve.draw(true);
            }
        }
        finally {
            GlStateManager.popMatrix();
        }
    }

    private static Matrix4f buildFirstPersonArmMatrix(Matrix4f wristMat, Matrix4f forearmMat, boolean isRight, float scale) {
        Vector3f forearmPos;
        Vector3f wristPos = wristMat.getTranslation(new Vector3f());
        Vector3f armDir = new Vector3f((Vector3fc)wristPos).sub((Vector3fc)(forearmPos = forearmMat.getTranslation(new Vector3f())));
        float rawLen = armDir.length();
        if (rawLen < 1.0E-4f) {
            armDir.set(0.0f, 0.0f, 1.0f);
            rawLen = 0.25f;
        } else {
            armDir.mul(1.0f / rawLen);
        }
        Vector3f sideHint = new Vector3f(wristMat.m00(), wristMat.m01(), wristMat.m02());
        if (!isRight) {
            sideHint.negate();
        }
        float dot = sideHint.dot((Vector3fc)armDir);
        sideHint.fma(-dot, (Vector3fc)armDir);
        if (sideHint.lengthSquared() < 1.0E-4f) {
            if (Math.abs(armDir.x) < 0.9f) {
                sideHint.set(1.0f, 0.0f, 0.0f).fma(-armDir.x, (Vector3fc)armDir);
            } else {
                sideHint.set(0.0f, 0.0f, 1.0f).fma(-armDir.z, (Vector3fc)armDir);
            }
        }
        sideHint.normalize();
        Vector3f zAxis = new Vector3f((Vector3fc)sideHint).cross((Vector3fc)armDir).normalize();
        Matrix4f rotMat = new Matrix4f(sideHint.x, sideHint.y, sideHint.z, 0.0f, armDir.x, armDir.y, armDir.z, 0.0f, zAxis.x, zAxis.y, zAxis.z, 0.0f, 0.0f, 0.0f, 0.0f, 1.0f);
        Quaternionf rot = rotMat.getNormalizedRotation(new Quaternionf());
        float thickness = 0.72f * scale;
        float lengthScale = Math.max(0.55f, Math.min(1.25f, rawLen / 0.55f)) * scale;
        float totalArmLen = 0.75f * lengthScale;
        Vector3f startPos = new Vector3f((Vector3fc)wristPos).fma(-(totalArmLen - 0.055f * scale), (Vector3fc)armDir);
        return new Matrix4f().translationRotateScale(startPos.x, startPos.y, startPos.z, rot.x, rot.y, rot.z, rot.w, thickness, lengthScale, thickness);
    }
}

