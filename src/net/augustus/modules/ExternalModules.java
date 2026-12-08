package net.augustus.modules;

import net.augustus.modules.player.ThrowPearl;

/**
 * 外部模块的注册入口。
 *
 * Dango Music 是 Kotlin 写的（me.sorihiko.dango.augustus.AugustusModule），而 ModuleManager
 * 是纯 Java 编译的，直接 new 会形成 Java→Kotlin→Java 的循环依赖。这里用反射在运行时创建，
 * 编译期只依赖 Object，两边都能各自编译。
 */
final class ExternalModules {
   private ExternalModules() {
   }

   /** 反射创建 Dango Music 模块；类不存在（比如精简构建）时返回 null。 */
   static Object createDangoMusic() {
      try {
         Class<?> type = Class.forName("me.sorihiko.dango.augustus.AugustusModule");
         return type.getConstructor().newInstance();
      } catch (Throwable throwable) {
         return null;
      }
   }
}
