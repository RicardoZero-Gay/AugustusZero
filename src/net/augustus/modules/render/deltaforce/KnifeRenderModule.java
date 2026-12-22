package net.augustus.modules.render.deltaforce;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.util.EnumChatFormatting;

/**
 * Delta Force Melee (lite, phase 1): replaces the first-person held sword with a
 * custom render. This build proves the hook and the transform space with a
 * test cube; the knife mesh + animations arrive in phase 2.
 */
public class KnifeRenderModule extends Module {
   public final DoubleValue offsetX;
   public final DoubleValue offsetY;
   public final DoubleValue offsetZ;
   public final DoubleValue scale;
   public final BooleanValue testCube;

   private static final float VANILLA_ITEM_X = 0.56F;
   private static final float VANILLA_ITEM_Y = -0.52F;
   private static final float VANILLA_ITEM_Z = -0.72F;

   public KnifeRenderModule() {
       super("KnifeRender", "DeltaForceMelee", new Color(255, 140, 60), Categorys.RENDER);
      this.offsetX = new DoubleValue(this, "OffsetX", 0.0, -1.0, 1.0, 2);
      this.offsetY = new DoubleValue(this, "OffsetY", 0.0, -1.0, 1.0, 2);
      this.offsetZ = new DoubleValue(this, "OffsetZ", 0.0, -1.0, 1.0, 2);
      this.scale = new DoubleValue(this, "Scale", 1.0, 0.25, 2.0, 2);
      this.testCube = (BooleanValue)new BooleanValue(this, "TestCube", true).withDisplayName("TestCube");
   }

   @Override
   public void updateEventSubscriptions() {
   }

   @Override
   public void onEnable() {
      this.sendChatMessage2(EnumChatFormatting.GRAY + "[KnifeRender] 持剑切换到第一人称测试渲染");
   }

   @Override
   public void onDisable() {
   }

   public static KnifeRenderModule get() {
      try {
         return net.augustus.ClientManagers.moduleManager.knifeRender;
      } catch (Throwable throwable) {
         return null;
      }
   }

   public boolean shouldOverrideFirstPerson(ItemStack stack) {
      return this.isToggled() && stack != null && stack.getItem() instanceof ItemSword;
   }

   /**
    * Called from ItemRenderer.renderItemInFirstPerson before the vanilla held
    * item path. Renders in the raw camera space (the vanilla item offset) and
    * returns without touching the vanilla pipeline.
    */
   public void renderFirstPerson(ItemRenderer itemRenderer, float partialTicks) {
      EntityPlayerSP player = Minecraft.getMinecraft().thePlayer;
      if (player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now - this.lastHookLog > 1000L) {
         this.lastHookLog = now;
         System.out.println("[KnifeRender] hook fired, item=" + (player.getCurrentEquippedItem() == null ? "null" : player.getCurrentEquippedItem().getItem().getUnlocalizedName()));
      }

      // bulletproof test: no rotations, dead center 1 block in front of the camera,
      // depth cleared first - cannot be occluded or off-screen
      GlStateManager.clear(256);
      GlStateManager.pushMatrix();
      GlStateManager.translate(0.0F, 0.0F, -1.0F);
      GlStateManager.disableTexture2D();
      GlStateManager.disableCull();
      GlStateManager.disableDepth();

      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer wr = tessellator.getWorldRenderer();
      wr.begin(7, DefaultVertexFormats.POSITION_COLOR);
      float s = 0.3F;
      wr.pos(-s, -s, 0.0).color(255, 140, 60, 255).endVertex();
      wr.pos(s, -s, 0.0).color(255, 140, 60, 255).endVertex();
      wr.pos(s, s, 0.0).color(200, 90, 255, 255).endVertex();
      wr.pos(-s, s, 0.0).color(200, 90, 255, 255).endVertex();
      tessellator.draw();

      GlStateManager.enableDepth();
      GlStateManager.enableCull();
      GlStateManager.enableTexture2D();
      GlStateManager.popMatrix();
   }

   private long lastHookLog;

   /** Phase 2 placeholder: the parsed knife mesh render. */
   private void renderKnifeMesh(float partialTicks) {
      // implemented in phase 2 once the transform space is confirmed
   }
}
