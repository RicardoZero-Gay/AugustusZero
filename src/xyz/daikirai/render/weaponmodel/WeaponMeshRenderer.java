/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  net.minecraft.client.Minecraft
 *  net.minecraft.client.renderer.OpenGlHelper
 *  net.minecraft.client.renderer.texture.ITextureObject
 *  net.minecraft.client.renderer.texture.TextureManager
 *  net.minecraft.util.ResourceLocation
 *  org.joml.Matrix4f
 *  org.lwjgl.BufferUtils
 *  org.lwjgl.opengl.GL11
 *  org.lwjgl.opengl.GL13
 */
package xyz.daikirai.render.weaponmodel;

import java.nio.FloatBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import xyz.daikirai.gui.onyx.render.Shader;
import xyz.daikirai.render.weaponmodel.BlockDeltaAssetManager;
import xyz.daikirai.render.weaponmodel.RbmModel;
import xyz.daikirai.render.weaponmodel.WeaponAnimationSet;

public final class WeaponMeshRenderer {
    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer((int)16);
    private static Shader materialShader;

    private WeaponMeshRenderer() {
    }

    static void multiply(Matrix4f matrix) {
        MATRIX.clear();
        matrix.get(MATRIX);
        GL11.glMultMatrix((FloatBuffer)MATRIX);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void draw(RbmModel model, BlockDeltaAssetManager.LoadedWeapon weapon, String clip, boolean metallic, float glint, float light) {
        boolean shaded;
        if (model == null || weapon.materialTextures.isEmpty()) {
            return;
        }
        if (materialShader == null) {
            materialShader = Shader.load("weapon_model");
        }
        int previousProgram = (shaded = materialShader.valid()) ? GL11.glGetInteger((int)35725) : 0;
        TextureManager textures = Minecraft.getMinecraft().getTextureManager();
        BlockDeltaAssetManager assets = BlockDeltaAssetManager.getInstance();
        GL11.glPushAttrib((int)286977);
        try {
            // Reset render state leaked from the engine's previous pass; the pushed
            // attrib bits (enable/depth/current/texture) restore all of this on pop.
            GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_LIGHTING);
            GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_COLOR_MATERIAL);
            GL11.glDisable((int)org.lwjgl.opengl.GL11.GL_FOG);
            GL11.glDepthFunc((int)org.lwjgl.opengl.GL11.GL_LEQUAL);
            GL11.glDepthMask((boolean)true);
            GL11.glMatrixMode((int)org.lwjgl.opengl.GL11.GL_TEXTURE);
            GL11.glLoadIdentity();
            GL11.glMatrixMode((int)org.lwjgl.opengl.GL11.GL_MODELVIEW);
            GL11.glTexEnvi((int)org.lwjgl.opengl.GL11.GL_TEXTURE_ENV, (int)org.lwjgl.opengl.GL11.GL_TEXTURE_ENV_MODE, (int)org.lwjgl.opengl.GL11.GL_MODULATE);
            if (shaded) {
                GL11.glDisable((int)3008);
                materialShader.use();
                materialShader.uniform1i("blade", 0);
                materialShader.uniform1i("mraMap", 2);
                materialShader.uniform1i("normalMap", 3);
                materialShader.uniform1i("maskMap", 4);
                materialShader.uniform1i("patternMap", 5);
                materialShader.uniform1f("worldLight", light);
                materialShader.uniform1f("time", (float)(System.nanoTime() % 100000000000L) / 1.0E9f);
            }
            GL11.glDisable((int)2884);
            ResourceLocation fallback = weapon.materialTextures.values().iterator().next();
            for (int pass = 0; pass < 2; ++pass) {
                boolean translucent;
                boolean bl = translucent = pass == 1;
                if (translucent) {
                    GL11.glEnable((int)3042);
                    GL11.glBlendFunc((int)770, (int)771);
                } else {
                    GL11.glDisable((int)3042);
                }
                GL11.glDepthMask((!translucent ? 1 : 0) != 0);
                for (RbmModel.Primitive primitive : model.primitives) {
                    String mat = primitive.material;
                    boolean blur = "motion_blur".equalsIgnoreCase(mat);
                    if (blur && (clip == null || !clip.contains("attack"))) continue;
                    boolean screen = "screen".equalsIgnoreCase(mat) || "logo".equalsIgnoreCase(mat);
                    WeaponAnimationSet.MaterialFlags flags = weapon.metadata.getMaterialFlags(mat);
                    if (translucent != (flags.translucent || blur || screen || "glass".equalsIgnoreCase(mat))) continue;
                    if (shaded) {
                        boolean energy;
                        WeaponMeshRenderer.bind(textures, 2, weapon.materialMraTextures.getOrDefault(mat, assets.getDefaultMraTexture()));
                        WeaponMeshRenderer.bind(textures, 3, weapon.materialNormalTextures.getOrDefault(mat, assets.getDefaultNormalTexture()));
                        ResourceLocation mask = weapon.materialMaskTextures.get(mat);
                        ResourceLocation pattern = weapon.materialPatternTextures.get(mat);
                        boolean bl2 = energy = metallic && flags.isBloodProfile() && mask != null && pattern != null;
                        if (energy) {
                            WeaponMeshRenderer.bind(textures, 4, mask);
                            WeaponMeshRenderer.bind(textures, 5, pattern);
                        }
                        materialShader.uniform1i("energy", energy ? 1 : 0);
                        materialShader.uniform1i("metallic", metallic && !screen ? 1 : 0);
                        materialShader.uniform1i("emissive", screen ? 1 : 0);
                        materialShader.uniform1f("alphaCutoff", translucent ? 0.02f : flags.alphaCutoff);
                        materialShader.uniform1f("glint", !translucent && !screen ? glint : 0.0f);
                    } else {
                        GL11.glEnable((int)3008);
                        GL11.glAlphaFunc((int)516, (float)(translucent ? 0.02f : flags.alphaCutoff));
                    }
                    WeaponMeshRenderer.bind(textures, 0, weapon.materialTextures.getOrDefault(mat, fallback));
                    GL11.glEnable((int)3553);
                    int color = weapon.metadata.materialColors.getOrDefault(mat, -1);
                    GL11.glColor4ub((byte)((byte)(color >> 16)), (byte)((byte)(color >> 8)), (byte)((byte)color), (byte)((byte)(color >> 24)));
                    WeaponMeshRenderer.triangles(primitive);
                }
            }
        }
        finally {
            if (shaded) {
                OpenGlHelper.glUseProgram((int)previousProgram);
            }
            GL11.glPopAttrib();
        }
    }

    private static void bind(TextureManager textures, int unit, ResourceLocation id) {
        GL13.glActiveTexture((int)(33984 + unit));
        ITextureObject texture = textures.getTexture(id);
        if (texture != null) {
            GL11.glBindTexture((int)3553, (int)texture.getGlTextureId());
        }
    }

    private static void triangles(RbmModel.Primitive primitive) {
        GL11.glBegin((int)4);
        int count = primitive.indexCount - primitive.indexCount % 3;
        for (int i = 0; i < count; ++i) {
            int vertex = primitive.indices[i];
            int p = vertex * 3;
            int uv = vertex * 2;
            GL11.glNormal3f((float)primitive.skinnedNorm[p], (float)primitive.skinnedNorm[p + 1], (float)primitive.skinnedNorm[p + 2]);
            GL11.glTexCoord2f((float)primitive.uvs[uv], (float)primitive.uvs[uv + 1]);
            GL11.glVertex3f((float)primitive.skinnedPos[p], (float)primitive.skinnedPos[p + 1], (float)primitive.skinnedPos[p + 2]);
        }
        GL11.glEnd();
    }
}

