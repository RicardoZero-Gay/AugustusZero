package me.sorihiko.dango.legacy

import net.minecraft.client.renderer.GlStateManager
import org.lwjgl.opengl.GL11

/**
 * 保存/恢复共享 GL 状态。
 *
 * Dango 的界面和歌词直接调用 GL11 画四边形，并自己绑定纹理；画完必须把
 * 「绑定哪张纹理」「纹理开关」「混合」「深度」放回去，否则后面 Augustus 的
 * HUD 会继续用 Dango 留下的绑定，采到错误的图集（图标变成别的贴图）。
 */
object GlGuard {
    private var textureId = 0
    private var texture2d = false
    private var blend = false
    private var depth = false
    private var alpha = false
    private var blendSrc = 0
    private var blendDst = 0
    private var activeTexture = 0

    fun save() {
        try {
            textureId = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
            activeTexture = GL11.glGetInteger(34016) // GL_ACTIVE_TEXTURE
            texture2d = GL11.glIsEnabled(GL11.GL_TEXTURE_2D)
            blend = GL11.glIsEnabled(GL11.GL_BLEND)
            depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST)
            alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST)
            blendSrc = GL11.glGetInteger(GL11.GL_BLEND_SRC)
            blendDst = GL11.glGetInteger(GL11.GL_BLEND_DST)
        } catch (_: Throwable) {
        }
    }

    fun restore() {
        try {
            GlStateManager.setActiveTexture(activeTexture)

            if (texture2d) GlStateManager.enableTexture2D() else GlStateManager.disableTexture2D()
            if (blend) GlStateManager.enableBlend() else GlStateManager.disableBlend()
            if (depth) GlStateManager.enableDepth() else GlStateManager.disableDepth()
            if (alpha) GlStateManager.enableAlpha() else GlStateManager.disableAlpha()

            GL11.glBlendFunc(blendSrc, blendDst)
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, textureId)
            // 让 GlStateManager 的缓存重新和真实绑定对齐
            net.minecraft.client.renderer.GlStateManager.invalidateTextureCache()

            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f)
            GlStateManager.setActiveTexture(33984)
        } catch (_: Throwable) {
        }
    }

    inline fun <T> around(block: () -> T): T {
        save()
        return try {
            block()
        } finally {
            restore()
        }
    }
}
