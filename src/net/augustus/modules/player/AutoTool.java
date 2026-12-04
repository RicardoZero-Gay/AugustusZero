package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.events.listeners.TickListener;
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
 * Driven entirely from the tick event: the previous version relied on the silent
 * slot pipeline to decide, which meant nothing happened whenever the slot manager
 * was busy with another module (Scaffold, AutoGapple, ...).
 */
public class AutoTool extends Module implements TickListener {
   private static final int SLOT_PRIORITY = 40;

   /** Set by Baritone while it is mining, so the client keeps the best tool out. */
   public static boolean forceToolSwitch = false;

   private final BooleanValue tools;
   private final BooleanValue sword;
   private final BooleanValue silent;
   private final BooleanValue onlyAtSneak;

   private int selectedSlot = -1;
   private int previousSilentSlot = -1;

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
   }

   @Override
   public void onDisable() {
      this.selectedSlot = -1;
      SilentSlotManager.resetSlot(mc.thePlayer == null ? 0 : mc.thePlayer.inventory.currentItem);
   }

   @Override
   public void updateEventSubscriptions() {
      // TickPhase.TICK dispatches to onTick2() (case 5) and runs inside runTick, before
      // the click packets for that tick are sent. PRE runs before runTick entirely, so
      // a slot change applied there arrived one tick late and lost the mining action.
      
      this.toggleEventSubscription((byte)40);
   }

   /**
    * Phase bridge: the event bus only dispatches to the TickListener, so every phase
    * (PRE / TICK / POST) ends up here. Only the TICK phase is used.
    */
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

      if (this.onlyAtSneak.getValue() && !mc.gameSettings.keyBindSneak.isKeyDown()) {
         this.selectedSlot = -1;
         this.applySlot(-1);
         return;
      }

      boolean mining = forceToolSwitch || mc.gameSettings.keyBindAttack.isKeyDown();

      if (!mining) {
         this.selectedSlot = -1;
         this.applySlot(-1);
         return;
      }

      MovingObjectPosition hit = mc.objectMouseOver;

      if (hit == null || hit.typeOfHit != MovingObjectType.BLOCK || hit.getBlockPos() == null) {
         this.selectedSlot = -1;
         this.applySlot(-1);
         return;
      }

      IBlockState state = mc.theWorld.getBlockState(hit.getBlockPos());

      if (state == null) {
         this.selectedSlot = -1;
         this.applySlot(-1);
         return;
      }

      Block block = state.getBlock();

      if (block == null) {
         this.selectedSlot = -1;
         this.applySlot(-1);
         return;
      }

      // Compare against the tool that is actually in hand. Inventory stacks report a
      // strength for every block (their getItem().getStrVsBlock), while the vanilla
      // ItemTool path returns 1.0 unless the block is in its effective set, so the
      // old "current item" baseline was always inflated and nothing ever scored higher.
      double best = this.scoreMiningTool(mc.thePlayer.inventory.getCurrentItem(), block);
      int bestSlot = -1;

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
      this.applySlot(bestSlot);
   }

   /**
    * Applies the chosen slot. The tick event runs after Minecraft has already
    * resolved the silent slot for this tick, so a request issued here would never be
    * read - the held item has to be set directly.
    */
   /**
    * Applies the chosen slot. TickPhase.TICK runs before runTick's slot resolution,
    * so the change has to go through the silent slot request; the held item is also
    * set so the player sees the switch, but the packet side comes from the manager.
    */
   private void applySlot(int slot) {
      if (slot < 0) {
         this.previousSilentSlot = -1;
         SilentSlotManager.resetSlot(mc.thePlayer.inventory.currentItem);

         int real = SilentSlotManager.realHotbarSlot;

         if (mc.thePlayer.inventory.currentItem != real) {
            mc.thePlayer.inventory.currentItem = real;
            mc.playerController.syncCurrentPlayItem();
         }

         return;
      }

      // The manager works with the real hotbar slot; AutoTool always chooses one of
      // 0..8, so realHotbarSlot is left alone and the mapping stays 1:1.
      SilentSlotManager.requestSlot(this, (byte)SLOT_PRIORITY, slot, this.silent.getValue());
      this.previousSilentSlot = slot;

      if (mc.thePlayer.inventory.currentItem != slot) {
         mc.thePlayer.inventory.currentItem = slot;
      }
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
