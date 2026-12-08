package me.sorihiko.dango.augustus

import me.sorihiko.dango.DangoLogger
import me.sorihiko.dango.DangoMusic
import me.sorihiko.dango.events.HudRenderEvent
import me.sorihiko.dango.events.TickEvent
import me.sorihiko.dango.events.WorldRenderEndEvent
import me.sorihiko.dango.legacy.LegacyDango
import me.sorihiko.dango.legacy.LegacyGl
import me.sorihiko.dango.platform.VanillaMusicHold

import net.augustus.events.listeners.RenderListener
import net.augustus.events.listeners.TickListener
import net.augustus.modules.Categorys
import net.augustus.modules.Module
import net.augustus.settings.BooleanValue
import net.minecraft.client.gui.ScaledResolution

/**
 * Dango Music 的 Augustus 入口。
 *
 * 默认只保留基础功能：音乐播放、歌单、账号登录（按快捷键打开播放器界面）。
 *
 * HUD 浮层（Song card / 灵动岛 / Now playing）和 3D 歌词默认关闭：
 * 它们直接在共享 GL 纹理状态上作画，画完不还原绑定，安卓的 GLES 翻译层上
 * 会让后面所有 2D 绘制采样到错误纹理（HUD 图标变成物品图集里的鱼）。
 * 想要特效可以在设置里单独打开。
 */
class AugustusModule : Module("DangoMusic", "Dango Music", COLOR, Categorys.RENDER),
    TickListener, RenderListener {

    companion object {
        private val COLOR = java.awt.Color(0x4F, 0xC3, 0xF7)
        private var booted = false
    }

    private val enabled: BooleanValue = BooleanValue(this, "Enabled", true)
    private val hudOverlay: BooleanValue = BooleanValue(this, "HudOverlay", false)
    private val worldLyrics: BooleanValue = BooleanValue(this, "WorldLyrics", false)

    init {
        // 常开、不进 ArrayList：它只是驱动播放器，没有可切换的战斗功能。
        setShowInArrayList(false)
        setToggled(true)
    }

    override fun onEnable() {
    }

    override fun onDisable() {
    }

    override fun updateEventSubscriptions() {
        toggleEventSubscription(40)
        toggleEventSubscription(32)
    }

    /** TickListener：TickPhase.TICK 分发到 onTick2() */
    override fun onTick2() {
        if (!enabled.value) return

        if (!booted) {
            booted = true
            try {
                LegacyDango.start()
            } catch (t: Throwable) {
                DangoLogger.error("Dango Music start failed: {}", t)
            }
        }

        try {
            LegacyGl.init()
        } catch (t: Throwable) {
            DangoLogger.error("Dango Music GL init failed: {}", t)
        }

        // 播放进度、网络请求、按键状态都在这里推进；不碰任何 GL。
        DangoMusic.callEvent(TickEvent)
    }

    /** RENDER3D：仅在世界歌词开启时绘制 */
    override fun onRender(partialTicks: Float) {
        if (!enabled.value) return

        if (worldLyrics.value) {
            try {
                DangoMusic.callEvent(WorldRenderEndEvent)
            } catch (t: Throwable) {
                DangoLogger.error("Dango Music world render failed: {}", t)
            }
        }

        if (VanillaMusicHold.active) {
            DangoHooks.holdVanillaMusic()
        }
    }

    /** RENDER2D_POST：仅在 HUD 浮层开启时绘制 */
    override fun onRender(partialTicks: Float, sr: ScaledResolution) {
        if (!enabled.value || !hudOverlay.value) return

        try {
            DangoMusic.callEvent(HudRenderEvent)
        } catch (t: Throwable) {
            DangoLogger.error("Dango Music hud render failed: {}", t)
        }
    }
}
