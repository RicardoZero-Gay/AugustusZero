package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.events.listeners.SilentSlotListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.ClientManagers;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.utils.player.SilentSlotManager;
import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.MovingObjectPosition.MovingObjectType;

/**
 * Switches to the best tool for the block under the crosshair.
 *
 * Slot requests go through the silent slot POST hook (onSilentSlot), which runs
 * between SilentSlotManager.resetSlot() and tickAndResolveSlot() on every tick -
 * the only point where a request survives the per-tick wipe.
 *
 * Anti-flap: while mining, the currently held slot is treated as the baseline
 * and kept (requested every tick) unless another slot clearly scores better.
 * When mining stops the module waits a short grace period before releasing, so
 * click-based mining (press/release cycles) does not rapidly flip the hotbar
 * back and forth.
 *
 * Yields to KillAura: while KillAura is toggled with a BlockMode other than
 * "None", AutoTool makes no requests at all so the autoblock owns the slot.
 */
public class AutoTool extends Module implements TickListener, SilentSlotListener {
   private static final int SLOT_PRIORITY = 40;
   private static final int RELEASE_DELAY_TICKS = 10;

   /** Set by Baritone while it is mining, so the client keeps the best tool out. */
   public static boolean forceToolSwitch = false;

   private final BooleanValue tools;
   private final BooleanValue sword;
   private final BooleanValue silent;
   private final BooleanValue onlyAtSneak;

   private int selectedSlot = -1;
   private int releaseCountdown;

   public AutoTool() {
      super("AutoTool", "AutoWerkzeug", new Color(237, 237, 0), Categorys.PLAYER);
      this.tools = (BooleanValue)new BooleanValue(this, "Tools", true).markVisualOnly();
      this.sword = (BooleanValue)new BooleanValue(this, "Sword", false).markVisualOnly();
      this.silent = (BooleanValue)new BooleanValue(this, "Silent", true).markVisualOnly();
      this.onlyAtSneak = (BooleanValue)new BooleanValue(this, "OnlyAtSneak", false).markVisualOnly();
   }

   @Override
   public void onEnable() {
      this.selectedSlot = -1;
      this.releaseCountdown = 0;
   }

   @Override
   public void onDisable() {
      this.selectedSlot = -1;
      this.releaseCountdown = 0;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)34);
   }

   @Override
   public void onSilentSlot() {
      try {
         this.applySlot(this.selectedSlot);
      } catch (Throwable throwable) {
         System.err.println("[AutoTool] slot apply failed: " + throwable);
      }
   }

   @Override
   public void onTick() {
   }

   @Override
   public void onTick2() {
      try {
         this.tickOnce();
      } catch (Throwable throwable) {
         System.err.println("[AutoTool] tick failed: " + throwable);
      }
   }

   @Override
   public void onTick3() {
   }

   @Override
   public void onTick4() {
   }

   @Override
   public void onTick5() {
   }

   private void tickOnce() {
      if (mc.thePlayer == null || mc.theWorld == null || mc.playerController == null) {
         return;
      }

      // yield the slot to KillAura's autoblock while it needs one
      if (ClientManagers.moduleManager.killAura.isToggled()
         && !ClientManagers.moduleManager.killAura.blockMode.getSelectedValue().equals("None")) {
         if (this.releaseCountdown > 0) {
            this.releaseCountdown--;
         }

         if (this.releaseCountdown == 0) {
            this.selectedSlot = -1;
         }

         return;
      }

      if (this.onlyAtSneak.getValue() && !mc.gameSettings.keyBindSneak.isKeyDown()) {
         this.selectedSlot = -1;
         return;
      }

      boolean mining = forceToolSwitch || mc.gameSettings.keyBindAttack.isKeyDown();

      if (!mining) {
         if (this.releaseCountdown > 0) {
            this.releaseCountdown--;
            return;
         }

         this.selectedSlot = -1;
         return;
      }

      MovingObjectPosition hit = mc.objectMouseOver;

      if (hit == null || hit.typeOfHit != MovingObjectType.BLOCK || hit.getBlockPos() == null) {
         if (this.releaseCountdown > 0) {
            this.releaseCountdown--;
            return;
         }

         this.selectedSlot = -1;
         return;
      }

      IBlockState state = mc.theWorld.getBlockState(hit.getBlockPos());

      if (state == null) {
         this.selectedSlot = -1;
         return;
      }

      Block block = state.getBlock();

      if (block == null) {
         this.selectedSlot = -1;
         return;
      }

      // The held slot is the baseline and stays selected while mining - only a
      // clearly better tool takes over. This keeps the hotbar stable while the
      // best tool is already in hand.
      double best = this.scoreMiningTool(mc.thePlayer.inventory.getCurrentItem(), block);
      int bestSlot = mc.thePlayer.inventory.currentItem;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.thePlayer.inventory.getStackInSlot(i);

         if (stack == null) {
            continue;
         }

         double score = this.scoreMiningTool(stack, block);

         if (score > best + 0.01) {
            best = score;
            bestSlot = i;
         }
      }

      this.selectedSlot = bestSlot;
   }

   /**
    * Applies the chosen slot through the manager (POST hook). Requesting nothing
    * (-1) lets the resolver fall back to the real hotbar slot on its own.
    */
   private void applySlot(int slot) {
      if (mc.thePlayer == null || mc.playerController == null) {
         return;
      }

      if (slot < 0 || slot > 8) {
         return;
      }

      SilentSlotManager.requestSlot(this, SLOT_PRIORITY, slot, this.silent.getValue());
   }

   /** Mining score: real block strength, tool enchantments, minus wear. */
   private double scoreMiningTool(ItemStack stack, Block block) {
      if (stack == null || !this.tools.getValue()) {
         return 0.0;
      }

      boolean tool = stack.getItem() instanceof ItemTool;
      boolean shears = stack.getItem() instanceof ItemShears;

      if (!tool && !shears) {
         return 0.0;
      }

      float strength = stack.getStrVsBlock(block);

      if (strength <= 1.0F) {
         return (double)strength;
      }

      double score = (double)strength;
      score += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) * 1.5;
      score += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, stack) / 11.0;
      score += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.fortune.effectId, stack) / 13.0;
      score += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 17.0;
      return score - (double)stack.getItemDamage() / 10000.0;
   }
}
