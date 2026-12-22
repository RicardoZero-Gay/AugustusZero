package net.augustus.modules.render;

import java.awt.Color;
import java.nio.ByteBuffer;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.StringValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Port of Milltina's MotionBlur (feedback-accumulation blur).
 *
 * A full-screen texture keeps a copy of the previous frame; every frame the
 * module blends that copy over the current framebuffer with a damped alpha and
 * copies the result back (glCopyTexSubImage2D). Works on every GPU/back end
 * (GLES friendly - no accumulation buffer, unlike the old glAccum version).
 *
 * Modes ported 1:1 from Milltina: Lunar, Badlion, CheatBreaker, Milltina
 * (the Milltina mode adds camera-motion sampling and FPS-adaptive damping).
 */
public class MotionBlur extends Module {
   public final StringValue mode;
   public final DoubleValue amount;

   private final Minecraft mc = Minecraft.getMinecraft();
   private int textureID = -1;
   private int lastWidth = 0;
   private int lastHeight = 0;
   private float lastStrength = 0.0F;
   private float milltinaMotion = 0.0F;
   private float smoothedFPS = 60.0F;
   private long lastFrameNanos = 0L;
   private float lastYaw = Float.NaN;
   private float lastPitch = Float.NaN;
   private ScaledResolution cachedResolution = null;
   private int cachedDisplayWidth = -1;
   private int cachedDisplayHeight = -1;

   public MotionBlur() {
       super("MotionBlur", "BewegungsUnschärfe", new Color(50, 168, 151), Categorys.RENDER);
      this.mode = new StringValue(this, "Mode", "Lunar", new String[]{"Lunar", "Badlion", "CheatBreaker", "Milltina"});
      this.amount = new DoubleValue(this, "Amount", 75.0, 0.0, 95.0, 0);
   }

   @Override
   public void updateEventSubscriptions() {
      // applyMotionBlur() is invoked directly from Minecraft.runGameLoop
      // (post framebufferRender, pre updateDisplay) - no event bus needed.
   }

   @Override
   public void onEnable() {
      this.resetTemporalState();
   }

   @Override
   public void onDisable() {
      this.cleanup();
      this.resetTemporalState();
   }

   /**
    * Called from Minecraft.runGameLoop after the frame is on the default
    * framebuffer and before updateDisplay(), mirroring Milltina's hook point.
    */
   public void applyMotionBlur() {
      if (!this.isToggled() || this.mc.thePlayer == null || this.mc.theWorld == null) {
         this.cleanup();
         this.resetTemporalState();
         return;
      }

      if (this.textureID == -1 || this.lastWidth != this.mc.displayWidth || this.lastHeight != this.mc.displayHeight) {
         this.setupTexture();
      }

      float frameTime = this.updateFrameTiming();

      if (this.mc.currentScreen != null) {
         this.captureCameraState();
         this.updateTexture();
         return;
      }

      float target = this.getCurrentStrength(frameTime);
      float damping = this.getStyleDamping(target);
      this.lastStrength = this.damp(this.lastStrength, target, damping, frameTime);
      float alpha = this.clamp(this.lastStrength, 0.0F, 0.98F);

      if (this.cachedResolution == null || this.cachedDisplayWidth != this.mc.displayWidth || this.cachedDisplayHeight != this.mc.displayHeight) {
         this.cachedResolution = new ScaledResolution(this.mc);
         this.cachedDisplayWidth = this.mc.displayWidth;
         this.cachedDisplayHeight = this.mc.displayHeight;
      }

      double w = (double)this.cachedResolution.getScaledWidth_double();
      double h = (double)this.cachedResolution.getScaledHeight_double();

      // NOTE: no glPushAttrib/glPopAttrib here - popAttrib bypasses the
      // GlStateManager caches and leaves the real GL state desynced from them,
      // which corrupts every later draw. All state is set and restored through
      // GlStateManager instead.
      GL11.glPushMatrix();
      GL11.glMatrixMode(5889);
      GL11.glPushMatrix();
      GL11.glLoadIdentity();
      GL11.glOrtho(0.0D, w, h, 0.0D, -1.0D, 1.0D);
      GL11.glMatrixMode(5888);
      GL11.glLoadIdentity();
      GlStateManager.disableDepth();
      GlStateManager.disableBlend();
      GlStateManager.disableLighting();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.enableTexture2D();
      GlStateManager.depthMask(false);
      GlStateManager.bindTexture(this.textureID);
      GlStateManager.color(1.0F, 1.0F, 1.0F, alpha);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer worldRenderer = tessellator.getWorldRenderer();
      worldRenderer.setTranslation(0.0D, 0.0D, 0.0D);
      worldRenderer.begin(7, DefaultVertexFormats.POSITION_TEX);
      worldRenderer.pos(0.0D, h, 0.0D).tex(0.0D, 0.0D).endVertex();
      worldRenderer.pos(w, h, 0.0D).tex(1.0D, 0.0D).endVertex();
      worldRenderer.pos(w, 0.0D, 0.0D).tex(1.0D, 1.0D).endVertex();
      worldRenderer.pos(0.0D, 0.0D, 0.0D).tex(0.0D, 1.0D).endVertex();
      tessellator.draw();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.depthMask(true);
      GlStateManager.enableDepth();
      GlStateManager.disableBlend();
      GlStateManager.enableLighting();
      GL11.glMatrixMode(5889);
      GL11.glPopMatrix();
      GL11.glMatrixMode(5888);
      GL11.glPopMatrix();
      this.updateTexture();
   }

   private float getCurrentStrength(float frameTime) {
      String m = this.mode.getSelectedValue() == null ? "" : this.mode.getSelectedValue().toLowerCase();
      if (m.equals("badlion")) {
         return this.getBadlionStrength();
      }

      if (m.equals("cheatbreaker") || m.equals("cb")) {
         return this.getCheatBreakerStrength();
      }

      if (m.equals("milltina")) {
         return this.getMilltinaStrength(frameTime);
      }

      return this.getLunarStrength();
   }

   private float getAmount() {
      return (float)(this.amount.getValue() / 100.0);
   }

   private float getBadlionStrength() {
      float limiter = this.getLegacyFpsLimiter(0.74F, 52.0F, 30.0F);
      float f = this.getAmount() * 0.93F * limiter;
      return this.clamp(f, 0.0F, 0.88F);
   }

   private float getCheatBreakerStrength() {
      float limiter = this.getLegacyFpsLimiter(0.78F, 50.0F, 28.0F);
      float f = this.getAmount() * 0.9F * limiter;
      return this.clamp(f, 0.0F, 0.78F);
   }

   private float getLunarStrength() {
      float limiter = this.getLegacyFpsLimiter(0.82F, 48.0F, 26.0F);
      float f = this.getAmount() * 0.88F * limiter;
      return this.clamp(f, 0.0F, 0.7F);
   }

   private float getMilltinaStrength(float frameTime) {
      float f;
      float base = this.clamp(this.getAmount(), 0.0F, 0.84F);
      float motion = this.sampleMilltinaMotion();
      float damping = motion > this.milltinaMotion ? 16.0F : 8.5F;
      this.milltinaMotion = this.damp(this.milltinaMotion, motion, damping, frameTime);
      float fpsFactor = 1.0F;
      if (this.smoothedFPS < 60.0F) {
         f = this.clamp((this.smoothedFPS - 28.0F) / 32.0F, 0.0F, 1.0F);
         fpsFactor = 0.76F + f * 0.24F;
      }

      f = (base + this.milltinaMotion * 0.55F) * fpsFactor;
      return this.clamp(f, 0.0F, 0.86F);
   }

   private float sampleMilltinaMotion() {
      if (this.mc.thePlayer == null) {
         this.lastYaw = Float.NaN;
         this.lastPitch = Float.NaN;
         return 0.0F;
      }

      double horizontal = Math.sqrt(this.mc.thePlayer.motionX * this.mc.thePlayer.motionX + this.mc.thePlayer.motionZ * this.mc.thePlayer.motionZ);
      double vertical = Math.abs(this.mc.thePlayer.motionY);
      float yaw = this.mc.thePlayer.rotationYaw;
      float pitch = this.mc.thePlayer.rotationPitch;
      float dYaw = 0.0F;
      float dPitch = 0.0F;
      if (!Float.isNaN(this.lastYaw)) {
         dYaw = this.wrapDegrees(yaw - this.lastYaw);
      }

      if (!Float.isNaN(this.lastPitch)) {
         dPitch = pitch - this.lastPitch;
      }

      this.lastYaw = yaw;
      this.lastPitch = pitch;
      float look = this.clamp(Math.abs(dYaw) / 180.0F + Math.abs(dPitch) / 220.0F, 0.0F, 0.07F);
      float move = this.clamp((float)(horizontal * 0.9 + vertical * 0.2), 0.0F, 0.08F);
      return this.clamp(look + move, 0.0F, 0.1F);
   }

   private float updateFrameTiming() {
      long now = System.nanoTime();
      if (this.lastFrameNanos == 0L) {
         this.lastFrameNanos = now;
         return 0.016666668F;
      }

      float frameTime = (float)(now - this.lastFrameNanos) / 1.0E9F;
      this.lastFrameNanos = now;
      if (frameTime < 0.004166667F) {
         frameTime = 0.004166667F;
      } else if (frameTime > 0.05F) {
         frameTime = 0.05F;
      }

      float fps = 1.0F / frameTime;
      this.smoothedFPS = this.damp(this.smoothedFPS, fps, 8.0F, frameTime);
      return frameTime;
   }

   private void updateTexture() {
      GL11.glBindTexture(3553, this.textureID);
      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.mc.displayWidth, this.mc.displayHeight);
   }

   private void setupTexture() {
      if (this.textureID != -1) {
         GL11.glDeleteTextures(this.textureID);
      }

      this.textureID = GL11.glGenTextures();
      GL11.glBindTexture(3553, this.textureID);
      GL11.glTexImage2D(3553, 0, 32856, this.mc.displayWidth, this.mc.displayHeight, 0, 6408, 5121, (ByteBuffer)null);
      GL11.glTexParameteri(3553, 10241, 9729);
      GL11.glTexParameteri(3553, 10240, 9729);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
      this.lastWidth = this.mc.displayWidth;
      this.lastHeight = this.mc.displayHeight;
      GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, this.mc.displayWidth, this.mc.displayHeight);
   }

   private void cleanup() {
      if (this.textureID != -1) {
         GL11.glDeleteTextures(this.textureID);
         this.textureID = -1;
      }

      this.cachedResolution = null;
      this.cachedDisplayWidth = -1;
      this.cachedDisplayHeight = -1;
   }

   private void resetTemporalState() {
      this.lastStrength = 0.0F;
      this.milltinaMotion = 0.0F;
      this.smoothedFPS = 60.0F;
      this.lastFrameNanos = 0L;
      this.lastYaw = Float.NaN;
      this.lastPitch = Float.NaN;
   }

   private void captureCameraState() {
      if (this.mc.thePlayer == null) {
         this.lastYaw = Float.NaN;
         this.lastPitch = Float.NaN;
         return;
      }

      this.lastYaw = this.mc.thePlayer.rotationYaw;
      this.lastPitch = this.mc.thePlayer.rotationPitch;
   }

   private boolean isMilltinaMode() {
      String m = this.mode.getSelectedValue();
      return m != null && m.equalsIgnoreCase("milltina");
   }

   private float getStyleDamping(float target) {
      float fall;
      if (this.isMilltinaMode()) {
         return this.getMilltinaDamping();
      }

      String m = this.mode.getSelectedValue() == null ? "" : this.mode.getSelectedValue().toLowerCase();
      fall = target < this.lastStrength ? 1.5F : 0.0F;
      if (m.equals("badlion")) {
         return this.smoothedFPS >= 90.0F ? 13.5F + fall : 11.5F + fall;
      }

      if (m.equals("cheatbreaker") || m.equals("cb")) {
         return this.smoothedFPS >= 90.0F ? 12.5F + fall : 10.5F + fall;
      }

      return this.smoothedFPS >= 90.0F ? 14.0F + fall : 12.0F + fall;
   }

   private float getLegacyFpsLimiter(float floor, float fullAt, float span) {
      if (this.smoothedFPS >= fullAt) {
         return 1.0F;
      }

      float f = this.clamp((this.smoothedFPS - (fullAt - span)) / span, 0.0F, 1.0F);
      return floor + f * (1.0F - floor);
   }

   private float getMilltinaDamping() {
      if (this.smoothedFPS >= 110.0F) {
         return 16.0F;
      }

      if (this.smoothedFPS >= 80.0F) {
         return 14.0F;
      }

      if (this.smoothedFPS >= 55.0F) {
         return 12.0F;
      }

      return 9.5F;
   }

   private float damp(float current, float target, float speed, float frameTime) {
      float blend = 1.0F - (float)Math.exp((double)(-speed * frameTime));
      return current + (target - current) * this.clamp(blend, 0.0F, 1.0F);
   }

   private float wrapDegrees(float f) {
      while (f <= -180.0F) {
         f += 360.0F;
      }

      while (f > 180.0F) {
         f -= 360.0F;
      }

      return f;
   }

   private float clamp(float v, float min, float max) {
      if (v < min) {
         return min;
      }

      if (v > max) {
         return max;
      }

      return v;
   }
}
