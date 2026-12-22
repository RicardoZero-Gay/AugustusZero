package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.events.EventClick;
import net.augustus.events.listeners.ClickListener;
import net.augustus.events.listeners.SilentSlotListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.utils.player.SilentSlotManager;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemStack;

/**
 * Middle-click ender pearl throw, ported from Unfair's ThrowPearl module.
 *
 * The slot switch has to go through the silent slot manager: runTick snaps
 * inventory.currentItem back to the real hotbar slot on every tick (resetSlot +
 * tickAndResolveSlot), so a direct slot write between two tick events is undone
 * before the use-item step can read it. The middle click only arms the state
 * machine here; the slot requests are issued from onSilentSlot(), the manager
 * hook that runs after resetSlot() and before the per-tick resolution.
 */
public class ThrowPearl extends Module implements ClickListener, TickListener, SilentSlotListener {
   private static final int SLOT_PRIORITY = 40;

   private final BooleanValue swing;
   private final BooleanValue restore;

   /** 1 = pearl slot requested, 2 = pearl in hand, throw now, 3 = restore original slot. */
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
      this.toggleEventSubscription((byte)34);
   }

   @Override
   public void onClick(EventClick event) {
   }

   /**
    * Middle clicks are dispatched to the no-arg onClick(): ClickButtonType.MID maps
    * to case 2 in EventClick.call2.
    */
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

   /**
    * Runs between SilentSlotManager.resetSlot() and tickAndResolveSlot() on every
    * tick - the only point where a slot request survives the per-tick wipe.
    */
   @Override
   public void onSilentSlot() {
      if (mc.thePlayer == null) {
         this.reset();
         return;
      }

      if (this.stage == 1) {
         SilentSlotManager.requestSlot(this, SLOT_PRIORITY, this.pearlSlot, false);
         this.stage = 2;
      } else if (this.stage == 3) {
         SilentSlotManager.requestSlot(this, SLOT_PRIORITY, this.originalSlot, false);
         this.stage = 0;
         this.originalSlot = -1;
         this.pearlSlot = -1;
      }
   }

   @Override
   public void onTick() {
      if (this.stage != 2) {
         return;
      }

      if (mc.theWorld == null || mc.thePlayer == null || mc.thePlayer.isDead) {
         this.reset();
         return;
      }

      ItemStack held = mc.thePlayer.inventory.getCurrentItem();
      if (held != null && held.getItem() instanceof ItemEnderPearl && mc.playerController != null) {
         if (mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, held) && this.swing.getValue()) {
            mc.thePlayer.swingItem();
         }
      }

      this.stage = this.restore.getValue() ? 3 : 0;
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
