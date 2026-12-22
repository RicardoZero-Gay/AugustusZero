package net.augustus.modules.render;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.utils.TuplePair;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.util.EnumParticleTypes;

public class AttackEffects extends Module implements AttackEntityListener {
   private final Map particleSettingsMap;
   public BooleanValue noColorFilterOnCrits;

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
      // Attack (event 1) is what feeds onAttackEntity(); the decompiled body only
      // called the interface's no-argument default, so nothing was ever subscribed
      // and the module never spawned a particle.
      this.toggleEventSubscription((byte)1);
   }

   public AttackEffects() {
       super("AttackEffects", "AngriffEffekte", new Color(36, 169, 176), Categorys.RENDER);
      this.particleSettingsMap = new HashMap();

      for (EnumParticleTypes enumParticleTypes : EnumParticleTypes.values()) {
         if (enumParticleTypes.getParticleID() >= 36 && enumParticleTypes.getParticleID() <= 38) {
            break;
         }

         StringBuilder sb = new StringBuilder().append("Use ");
         String str = enumParticleTypes.name();
         BooleanValue booleanValue = new BooleanValue(this, sb.append(this.formatEnumName(str)).toString(), false);
         sb = new StringBuilder();
         String str2 = enumParticleTypes.name();
         DoubleValue stringValue = new DoubleValue(
            this, sb.append(this.formatEnumName(str2)).append(" Count").toString(), 1.0, 1.0, 20.0, 0
         );
         booleanValue.getClass();
         DoubleValue stringValue2 = stringValue.visibleWhen(() -> booleanValue.getValue());
         this.particleSettingsMap.put(enumParticleTypes, new TuplePair(booleanValue, stringValue2));
      }

      this.noColorFilterOnCrits = new BooleanValue(this, "No color filter on crits", false);
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      if (event.getTarget() != null) {
         net.minecraft.entity.Entity target = event.getTarget();
         java.util.Random random = mc.thePlayer != null ? mc.thePlayer.getRNG() : new java.util.Random();
         double cx = target.posX;
         double cy = target.getEntityBoundingBox().minY + target.height / 2.0;
         double cz = target.posZ;

         for (Entry entry : (Iterable<Entry>)(this.particleSettingsMap.entrySet())) {
            if (((BooleanValue)((TuplePair)entry.getValue()).getFirst()).getValue()) {
               EnumParticleTypes type = (EnumParticleTypes)entry.getKey();
               int count = (int)((DoubleValue)((TuplePair)entry.getValue()).getSecond()).getValue();

               try {
                  // PATCH: spawn through EffectRenderer.spawnEffectParticle (the
                  // S2APacketParticles path) - the old emitParticleAtEntity route
                  // goes through World.spawnParticle -> RenderGlobal, which drops
                  // particles when the video setting Particles = Minimal.
                  for (int i = 0; i < count; i++) {
                     double vx = (random.nextDouble() - 0.5) * 0.3;
                     double vy = random.nextDouble() * 0.3;
                     double vz = (random.nextDouble() - 0.5) * 0.3;
                     double px = cx + (random.nextDouble() - 0.5) * (double)target.width;
                     double py = cy + (random.nextDouble() - 0.5) * (double)target.height * 0.6;
                     double pz = cz + (random.nextDouble() - 0.5) * (double)target.width;
                     mc.effectRenderer.spawnEffectParticle(type.getParticleID(), px, py, pz, vx, vy, vz, new int[0]);
                  }
               } catch (Throwable throwable) {
               }
            }
         }
      }
   }

   private String formatEnumName(String str) {
      str = str.replace("_", " ");
      StringBuilder sb = new StringBuilder();
      char[] chars = str.toCharArray();

      for (int i = 0; i < chars.length; i++) {
         char ch = chars[i];
         if (i != 0 && chars[i - 1] != ' ') {
            sb.append(String.valueOf(ch).toLowerCase());
         } else {
            sb.append(ch);
         }
      }

      return sb.toString();
   }

}
