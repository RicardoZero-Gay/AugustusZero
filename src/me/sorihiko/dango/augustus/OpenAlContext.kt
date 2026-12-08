package me.sorihiko.dango.augustus

import org.lwjgl.openal.ALC10
import org.lwjgl.openal.ALCcontext
import org.lwjgl.openal.ALCdevice

/**
 * 用 Android 游戏运行时的 OpenAL 播放音频。
 *
 * Android 的 JRE 通常没有 JavaFX，也缺少可用的 JavaSound 线路，所以只能靠 OpenAL。
 * 这个类负责自己开一个 OpenAL 上下文，完全不碰游戏的声道。
 *
 * 设备或上下文打不开时不抛异常，而是标记 failed = true，所有方法都静默失败，
 * 这样客户端永远不会因为音频模块不可用而崩溃。
 */
object OpenAlContext {
   private var device: Any? = null
   private var context: Any? = null
   @Volatile private var failed = false

   @Synchronized
   fun ensureCurrent(): Boolean {
      if (failed) return false

      val ctx = context

      if (ctx != null) {
         if (AlcReflect.isSameContext(AlcReflect.currentContext(), ctx)) {
            return true
         }

         AlcReflect.makeCurrent(ctx)
         return AlcReflect.sameContext(AlcReflect.currentContext(), ctx)
      }

      return try {
         val dev = AlcReflect.openDevice()
            ?: throw IllegalStateException("no OpenAL device")

         val created = AlcReflect.createContext(dev)
            ?: throw IllegalStateException("no OpenAL context")

         device = dev
         context = created

         if (!AlcReflect.makeCurrent(created)) {
            throw IllegalStateException("context did not become current")
         }

         true
      } catch (t: Throwable) {
         failed = true
         context = null
         device = null
         DangoLogger.warn("OpenAL init failed: $t", t)
         false
      }
   }

   /** 供日志用：这条上下文是否已经建好 */
   fun isReady(): Boolean = context != null && !failed
}
