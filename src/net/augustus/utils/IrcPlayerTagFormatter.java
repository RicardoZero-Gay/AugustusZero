package net.augustus.utils;

import net.minecraft.client.Minecraft;

/**
 * Name tag formatter for the old Augustus IRC overlay.
 *
 * The IRC relay and the online user registry it depended on were removed from
 * this build, so the registry lookups are gone; the trie used to underline
 * tracked names is kept because it is also used by the local name replacer.
 */
public class IrcPlayerTagFormatter {
   public static final StringBuilder TAG_BUILDER = new StringBuilder(" [");
   public static final PlayerNameReplacerTrie PLAYER_NAME_TRIE = new PlayerNameReplacerTrie();

   public static String getRelationTag(String str) {
      TAG_BUILDER.delete(2, TAG_BUILDER.length());
      return "";
   }

   public static boolean isRegisteredPlayer(String str) {
      return false;
   }

   public static boolean shouldFormatNames() {
      return false;
   }

   public static String formatName(String str) {
      return str;
   }
}
