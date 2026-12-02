package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.EventPacket;
import net.augustus.events.EventRenderEntity;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.RenderListener;
import net.augustus.render.EmojifyRenderer;
import net.augustus.settings.StringValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S19PacketEntityStatus;

/**
 * Draws a small emoji over other players.
 *
 * Every callback is guarded: the event bus dispatches listeners in one loop, so an
 * exception escaping one listener silently stops delivery to the rest of the
 * modules registered for the same event.
 */
public class Emojify extends Module implements PacketListener, AttackEntityListener, RenderEntityListener, RenderListener {
   public final StringValue modes;
   public final DoubleValue comboHits;
   public final DoubleValue comboTime;
   private final EmojifyRenderer renderer;

   public Emojify() {
      super("Emojify", "Emojify", new Color(66, 135, 245), Categorys.RENDER);
      this.modes = new StringValue(
         this, "Modes", "default1", new String[]{"default1", "default2", "default3", "angry", "pogchamp", "prettygood", "trashmeme"}
      );
      this.comboHits = new DoubleValue(this, "ComboHits", 2.0, 0.0, 5.0, 0);
      this.comboTime = new DoubleValue(this, "ComboTime", 2.0, 0.0, 5.0, 0);
      this.renderer = new EmojifyRenderer();
   }

   public EmojifyRenderer getRenderer() {
      return this.renderer;
   }

   @Override
   public void onEnable() {
      try {
         this.renderer.emojiRegistry.registerDefaultSprites();
         net.augustus.render.EmojiDrawQueue.install();
      } catch (Throwable throwable) {
         System.err.println("[Emojify] enable failed: " + throwable);
      }
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
      // Packet (26) counts hits, Attack (1) remembers the target, Render (32) queues
      // the glyph. Do NOT subscribe Tick (40): this class does not implement
      // TickListener, and EventTick.call() casts, so every tick threw a
      // ClassCastException that aborted the dispatch loop and silently starved
      // KillAura / AutoTool / Scaffold of their tick events.
      this.toggleEventSubscription((byte)1);
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)32);
   }

   @Override
   public void onPacket(EventPacket event) {
      try {
         Packet packet = event.getPacket();

         if (!(packet instanceof S19PacketEntityStatus)) {
            return;
         }

         S19PacketEntityStatus status = (S19PacketEntityStatus)packet;

         if (status.getOpCode() != 2 || mc.theWorld == null) {
            return;
         }

         Entity entity = status.getEntity(mc.theWorld);

         if (entity != null) {
            this.renderer.onEntityHurt(entity);
         }
      } catch (Throwable throwable) {
         // Never let this bubble into the event bus.
      }
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      try {
         this.renderer.onAttackEntity(event.getTarget());
      } catch (Throwable throwable) {
         // Never let this bubble into the event bus.
      }
   }

   @Override
   public void onRenderEntity(EventRenderEntity event) {
      // Drawing happens in onRender(); the entity pass must stay untouched.
   }

   @Override
   public void onRender(float f) {
      // Drawn inline, inside the world 3D pass, exactly like NameTags/Tracers: the
      // matrices and projection are the camera ones there, so the glyph lines up with
      // the player. renderEmoji uses immediate-mode GL (never the shared Tessellator)
      // and restores every GL flag it touches, so it cannot disturb other modules.
      try {
         if (mc.theWorld == null || mc.thePlayer == null) {
            return;
         }

         if (mc.gameSettings.thirdPersonView != 0) {
            return;
         }

         if (this.renderer.emojiRegistry.getSelectedSprite() == null) {
            return;
         }

         int drawn = 0;
         for (int i = 0; i < mc.theWorld.playerEntities.size() && drawn < 4; i++) {
            Object object = mc.theWorld.playerEntities.get(i);
            if (!(object instanceof EntityPlayer) || object == mc.thePlayer) {
               continue;
            }

            EntityPlayer player = (EntityPlayer)object;
            if (player.isInvisibleToPlayer(mc.thePlayer) || mc.thePlayer.getDistanceToEntity(player) > 24.0F) {
               continue;
            }

            double x = player.lastTickPosX + (player.posX - player.lastTickPosX) * (double)f - mc.getRenderManager().viewerPosX;
            double y = player.lastTickPosY + (player.posY - player.lastTickPosY) * (double)f - mc.getRenderManager().viewerPosY;
            double z = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * (double)f - mc.getRenderManager().viewerPosZ;
            this.renderer.renderEmoji(player, x, y, z);
            drawn++;
         }
      } catch (Throwable throwable) {
         // Never let this bubble into the event bus.
      }
   }


}
