package net.augustus.vendor;

import java.util.ArrayList;
import java.util.Collections;
import net.minecraft.entity.player.EntityPlayer;
import java.util.List;

/** Local-only effect registry; the server push was removed. */
public class PlayerEffectRegistry {
   private static final List entries = new ArrayList();

   public static void addEffect(PlayerEffectEntry playerEffectEntry) {
      if (playerEffectEntry != null) {
         entries.add(playerEffectEntry);
      }
   }

   public static void removeEffect(int n) {
      entries.removeIf(entry -> ((PlayerEffectEntry)entry).getEntityId() == n);
   }

   public static void clear() {
      entries.clear();
   }

   public static PlayerEffectEntry getPlayerEffect(EntityPlayer player, int n) {
      // Effects used to be pushed by the vendor server; nothing to look up now.
      return null;
   }

   public static List getEntries() {
      return Collections.unmodifiableList(entries);
   }
}
