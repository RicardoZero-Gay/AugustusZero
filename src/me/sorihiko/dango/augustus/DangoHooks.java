package me.sorihiko.dango.augustus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.MusicTicker;

/**
 * Augustus 版的原版钩子。
 *
 * 原版 Dango 用 Forge 的 PlaySoundEvent 拦掉背景音乐，并在开始放歌时调用
 * MusicTicker.func_181557_a() 停掉当前这首。这里提供等价的静态入口。
 *
 * 注意：这个 MCP 版本里 Minecraft 的字段叫 mcMusicTicker（没有 getter），
 * 所以用反射取。
 */
public final class DangoHooks {
   private static boolean holding;
   private static java.lang.reflect.Field tickerField;
   private static boolean fieldResolved;

   private DangoHooks() {
   }

   public static boolean isMusicHeld() {
      return holding;
   }

   public static void setMusicHeld(boolean held) {
      holding = held;
   }

   private static MusicTicker musicTicker(Minecraft mc) {
      if (!fieldResolved) {
         fieldResolved = true;

         for (String name : new String[]{"mcMusicTicker", "musicTicker", "field_147126_aw"}) {
            try {
               java.lang.reflect.Field field = Minecraft.class.getDeclaredField(name);
               field.setAccessible(true);
               tickerField = field;
               break;
            } catch (Throwable ignored) {
               // 试下一个名字
            }
         }
      }

      if (tickerField == null) {
         return null;
      }

      try {
         return (MusicTicker)tickerField.get(mc);
      } catch (Throwable throwable) {
         return null;
      }
   }

   /** 停掉原版当前正在播放的背景音乐。 */
   public static void holdVanillaMusic() {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }

      holding = true;

      try {
         MusicTicker ticker = musicTicker(mc);
         if (ticker != null) {
            java.lang.reflect.Method stop = ticker.getClass().getDeclaredMethod("func_181557_a");
            stop.setAccessible(true);
            stop.invoke(ticker);
         }
      } catch (Throwable throwable) {
         // 拿不到就算了，最多和 Dango 一起响。
      }
   }
}
