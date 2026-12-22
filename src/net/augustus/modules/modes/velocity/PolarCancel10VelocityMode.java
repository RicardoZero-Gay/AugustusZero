package net.augustus.modules.modes.velocity;

import java.util.function.BiFunction;
import net.augustus.ClientManagers;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.PacketListener;
import net.augustus.modules.combat.KillAura;
import net.augustus.modules.combat.Velocity;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.rotation.RayTraceUtil;
import net.augustus.utils.rotation.Rotation;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.util.MovingObjectPosition;

/**
 * Port of Unfair's Polar "Cancel10%" velocity mode.
 *
 * Cancels the whole S12 knockback packet, but only during an actual melee fight
 * (crosshair on a player within cancel range, active KillAura target further
 * away than the minimum distance) and only while the cancel budget allows it.
 * A cancel costs 1.0 budget, every received knockback packet that is not
 * cancelled refunds 0.1, so after one cancel ten more knockback packets have to
 * arrive before the next one - roughly 10% of all knockbacks in a 1v1. Two
 * additional time-based gates keep the rate down against several attackers,
 * where the packet budget alone would let the cancel frequency (and with it the
 * client/server position desyncs that make Polar rubberband) scale with the
 * number of opponents:
 * - a cooldown window (default 5s) between two cancels, and
 * - a burst gap: hits from several attackers often land within a few ticks of
 *   each other; cancelling one knockback of such a stacked burst produces the
 *   largest movement mismatch, so only the first hit of a burst is considered.
 */
public class PolarCancel10VelocityMode extends VelocityMode implements PacketListener {
   private final DoubleValue cancelRange;
   private final DoubleValue minDistance;
   private final DoubleValue cancelCooldown;
   private final DoubleValue burstGapTicks;
   private double cancelBuffer;
   private long lastCancelTime;
   private long lastKbPacketTime;

   public PolarCancel10VelocityMode(Velocity velocity, SettingGroup doubleValue) {
      super(velocity, doubleValue, "PolarCancel10");
      this.cancelRange = new DoubleValue(
         this.parentModule, "PolarCancelRange", 2.9, 1.0, 4.5, 2, this.modeSetting
      ).visibleWhen(this::isSelected);
      this.minDistance = new DoubleValue(
         this.parentModule, "PolarCancelMinDistance", 1.0, 0.0, 3.0, 2, this.modeSetting
      ).visibleWhen(this::isSelected);
      this.cancelCooldown = new DoubleValue(
         this.parentModule, "PolarCancelCooldown", 5000.0, 0.0, 15000.0, 0, this.modeSetting
      ).visibleWhen(this::isSelected);
      this.burstGapTicks = new DoubleValue(
         this.parentModule, "PolarBurstGapTicks", 5.0, 0.0, 20.0, 0, this.modeSetting
      ).visibleWhen(this::isSelected);
   }

   public static BiFunction factory() {
      return (obj, obj2) -> new PolarCancel10VelocityMode((Velocity)obj, (SettingGroup)obj2);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)26);
   }

   @Override
   public void onEnable() {
      this.cancelBuffer = 0.0;
      this.lastCancelTime = 0L;
      this.lastKbPacketTime = 0L;
   }

   @Override
   public void onDisable() {
      this.cancelBuffer = 0.0;
      this.lastCancelTime = 0L;
      this.lastKbPacketTime = 0L;
   }

   @Override
   public void onPacket(EventPacket event) {
      if (!this.canApplyVelocity() || event.isCancelled() || mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      if (!(event.getPacket() instanceof S12PacketEntityVelocity)) {
         return;
      }

      S12PacketEntityVelocity packet = (S12PacketEntityVelocity)event.getPacket();
      if (packet.getEntityID() != mc.thePlayer.getEntityId()) {
         return;
      }

      // Knockback in liquids/webs behaves differently server-side; leave it alone.
      if (mc.thePlayer.isInWater() || mc.thePlayer.isInLava() || mc.thePlayer.isInWeb) {
         return;
      }

      long now = System.currentTimeMillis();
      long sinceLastKb = this.lastKbPacketTime == 0L ? Long.MAX_VALUE : now - this.lastKbPacketTime;
      this.lastKbPacketTime = now;

      if (this.shouldCancel(now, sinceLastKb)) {
         event.cancel();
         this.cancelBuffer = Math.min(this.cancelBuffer + 1.0, 1.0);
         this.lastCancelTime = now;
      } else {
         this.cancelBuffer = Math.max(0.0, this.cancelBuffer - 0.1);
      }
   }

   private boolean shouldCancel(long now, long sinceLastKb) {
      if (this.cancelBuffer >= 1.0) {
         return false;
      }

      // At most one cancel per cooldown window, independent of how many
      // knockback packets a group of attackers produces.
      if (this.lastCancelTime != 0L && now - this.lastCancelTime < this.cancelCooldown.getValue()) {
         return false;
      }

      // Never cancel a knockback stacked on top of a recent one; one tick is 50ms.
      double gapTicks = this.burstGapTicks.getValue();
      if (gapTicks > 0.0 && (double)sinceLastKb < gapTicks * 50.0) {
         return false;
      }

      KillAura killAura = ClientManagers.moduleManager.killAura;
      EntityLivingBase target = killAura.target;
      if (target == null) {
         return false;
      }

      if (mc.thePlayer.getDistanceToEntityBox(target) <= this.minDistance.getValue()) {
         return false;
      }

      Rotation rotation = new Rotation(mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch);
      MovingObjectPosition hit = RayTraceUtil.rayTraceEntity(1.0F, rotation, this.cancelRange.getValue(), 1.0);
      return hit != null
         && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
         && hit.entityHit instanceof EntityPlayer;
   }
}
