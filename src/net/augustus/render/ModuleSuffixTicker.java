package net.augustus.render;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.augustus.Augustus;
import net.augustus.modules.Module;
import net.augustus.settings.ModeSetting;
import net.augustus.settings.StringValue;

/**
 * Keeps "Module (Mode)" suffixes on the ArrayList for every module that does not
 * already manage its own suffix. Several selected modes collapse to "(Multi)".
 */
public final class ModuleSuffixTicker {
   /** Modules whose suffix is a live value (target count, delay, ...). */
   private static final Set SELF_MANAGED = new HashSet(
      Arrays.asList("KillAura", "MoreKB", "BackTrack", "Criticals", "SkinDerp",
                    "Blink", "Scaffold", "Velocity", "TargetStrafe", "AutoGapple")
   );
   private static long lastUpdateMs;
   private static boolean installed;

   private ModuleSuffixTicker() {
   }

   public static void install() {
      installed = true;
   }

   public static void tick() {
      if (!installed) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now - lastUpdateMs < 200L) {
         return;
      }

      lastUpdateMs = now;

      try {
         if (Augustus.getInstance().getModuleManager() == null) {
            return;
         }

         List modules = Augustus.getInstance().getModuleManager().getModules();

         for (int i = 0; i < modules.size(); i++) {
            Module module = (Module)modules.get(i);
            if (module == null || !module.isToggled()) {
               continue;
            }

            if (SELF_MANAGED.contains(module.getName2())) {
               continue;
            }

            module.setSuffix(build(module));
         }
      } catch (Throwable throwable) {
         // Suffixes are cosmetic; never let them break the tick.
      }
   }

   private static String build(Module module) {
      String mode = null;

      List settings = module.getSettings();
      for (int i = 0; i < settings.size(); i++) {
         Object setting = settings.get(i);
         if (!(setting instanceof StringValue)) {
            continue;
         }

         StringValue value = (StringValue)setting;
         if (!value.getName().toLowerCase().contains("mode")) {
            continue;
         }

         String selected = value.getSelectedValue();
         if (selected == null || selected.isEmpty() || selected.equals("None") || selected.equals("Off")) {
            continue;
         }

         if (mode == null) {
            mode = selected;
         } else if (!mode.equals(selected)) {
            return " (Multi)";
         }
      }

      return mode == null ? "" : " (" + mode + ")";
   }
}
