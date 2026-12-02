package net.augustus.render;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;

/** Draws the queued emoji after the frame's sprite work is finished. */
public final class EmojiFrameFlusher {
   private static long lastLogMs;
   private static int flushCount;
   private static int drawCount;

   private EmojiFrameFlusher() {
   }

   public static void flush() {
      ModuleSuffixTicker.tick();

      if (!EmojiDrawQueue.isPending()) {
         return;
      }

      EmojiDrawQueue.flush((players, partialTicks) -> {
         Minecraft mc = Minecraft.getMinecraft();
         EmojifyRenderer renderer = getRenderer();
         if (mc == null || mc.thePlayer == null || renderer == null) {
            return;
         }

         for (int i = 0; i < players.size(); i++) {
            Object object = players.get(i);
            if (!(object instanceof EntityPlayer)) {
               continue;
            }

            EntityPlayer player = (EntityPlayer)object;
            if (player.equals(mc.thePlayer) || player.isInvisibleToPlayer(mc.thePlayer)) {
               continue;
            }

            double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * (double)partialTicks - mc.getRenderManager().viewerPosX;
            double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * (double)partialTicks - mc.getRenderManager().viewerPosY;
            double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * (double)partialTicks - mc.getRenderManager().viewerPosZ;
            renderer.renderEmoji(player, x, y, z);
            drawCount++;
         }
      });

      flushCount++;

      // One line every 5 s so the log shows whether the deferred pass actually runs.
      long now = System.currentTimeMillis();
      if (now - lastLogMs > 5000L) {
         lastLogMs = now;
         org.apache.logging.log4j.LogManager.getLogger("Emojify")
            .info("flush=" + flushCount + " draws=" + drawCount + " glError=" + org.lwjgl.opengl.GL11.glGetError());
      }
   }

   private static EmojifyRenderer getRenderer() {
      if (net.augustus.ClientManagers.moduleManager == null) {
         return null;
      }
      Object module = net.augustus.ClientManagers.moduleManager.emojify;
      return module == null ? null : ((net.augustus.modules.render.Emojify)module).getRenderer();
   }
}
