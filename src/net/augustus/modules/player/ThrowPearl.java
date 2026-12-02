package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.events.EventClick;
import net.augustus.events.listeners.ClickListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemStack;

/**
 * Middle-click ender pearl throw, ported from Unfair's ThrowPearl module.
 *
 * One middle click switches to the pearl slot, throws it and (optionally)
 * restores the previous hotbar slot, spread over three ticks so the server sees
 * a normal slot change and use instead of a burst of packets.
 */
public class ThrowPearl extends Module implements ClickListener, TickListener {
   private final BooleanValue swing;
   private final BooleanValue restore;

   private int stage;
   private int originalSlot = -1;
   private int pearlSlot = -1;

   public ThrowPearl() {
      super("ThrowPearl", "Enderperle mit Mittelklick", new Color(110, 150, 255), Categorys.PLAYER);
      this.swing = (BooleanValue)new BooleanValue(this, "Swing", true).markVisualOnly();
      this.restore = (BooleanValue)new BooleanValue(this, "RestoreSlot", true).markVisualOnly();
   }

   @Override
   public void onEnable() {
      this.reset();
   }

   @Override
   public void onDisable() {
      this.reset();
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)7);
      this.toggleEventSubscription((byte)40);
   }

   @Override
   public void onClick(EventClick event) {
      // A middle click is dispatched to onClick() with no event, so this callback
      // itself is the trigger; left clicks arrive in the EventClick overload.
   }

   @Override
   public void onClick() {
      if (this.stage != 0) {
         return;
      }

      if (mc.theWorld == null || mc.thePlayer == null || mc.thePlayer.isDead) {
         return;
      }

      int pearl = this.findPearlSlot();
      if (pearl == -1) {
         return;
      }

      this.originalSlot = mc.thePlayer.inventory.currentItem;
      this.pearlSlot = pearl;
      this.stage = 1;
   }

   @Override
   public void onTick() {
      if (this.stage == 0) {
         return;
      }

      if (mc.theWorld == null || mc.thePlayer == null || mc.thePlayer.isDead) {
         this.reset();
         return;
      }

      switch (this.stage) {
         case 1:
            if (mc.thePlayer.inventory.currentItem != this.pearlSlot) {
               mc.thePlayer.inventory.currentItem = this.pearlSlot;
               if (mc.playerController != null) {
                  mc.playerController.syncCurrentPlayItem();
               }
            }
            this.stage = 2;
            break;
         case 2:
            ItemStack held = mc.thePlayer.inventory.getCurrentItem();
            if (held != null && held.getItem() instanceof ItemEnderPearl && mc.playerController != null && mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, held)) {
               if (this.swing.getValue()) {
                  mc.thePlayer.swingItem();
               }
            }

            this.stage = this.restore.getValue() ? 3 : 0;
            if (this.stage == 0) {
               this.reset();
            }
            break;
         case 3:
            if (mc.thePlayer.inventory.currentItem != this.originalSlot) {
               mc.thePlayer.inventory.currentItem = this.originalSlot;
               if (mc.playerController != null) {
                  mc.playerController.syncCurrentPlayItem();
               }
            }
            this.reset();
            break;
         default:
            this.reset();
      }
   }

   private void reset() {
      this.stage = 0;
      this.originalSlot = -1;
      this.pearlSlot = -1;
   }

   private int findPearlSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);
         if (stack != null && stack.getItem() instanceof ItemEnderPearl) {
            return i;
         }
      }

      return -1;
   }
}
