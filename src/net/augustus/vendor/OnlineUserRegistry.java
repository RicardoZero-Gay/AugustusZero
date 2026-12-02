package net.augustus.vendor;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.entity.player.EntityPlayer;

/**
 * Local-only stand-in for the removed online user registry.
 * The vendor server used to push entries here; the maps now stay empty.
 */
public class OnlineUserRegistry {
   public static final ConcurrentHashMap usersBySessionId = new ConcurrentHashMap();
   public static final ConcurrentHashMap usersByIngameName = new ConcurrentHashMap();

   public static void registerUser(
      String str, char ch, int n, String str2, String str3, int n2, int n3, String str4, String str5, String str6, long l, int n4
   ) {
   }

   public static boolean matchesPlayerIdentity(EntityPlayer player, int n, String str) {
      return player != null && player.getGameProfile() != null ? n == player.getEntityId() : false;
   }

   public static void removeUser(long l) {
   }

   public static String formatUserTag(String str, String str2, String str3, String str4, int n, String str5) {
      return str2;
   }

   public static void clearUsers() {
   }

   public static String applyCustomNameTag(String str) {
      return str;
   }

   public static Map snapshot() {
      return Collections.emptyMap();
   }
}
