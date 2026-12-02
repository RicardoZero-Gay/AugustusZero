package net.augustus.utils;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Hosts the client is allowed to contact for its remaining online features.
 * The vendor control server and the IRC relay were removed, so this list only
 * keeps the cosmetic texture hosts that are rendered into the game.
 */
public final class TrustedHostWhitelist {
   private static final Set OFFICIAL_HOSTS = Collections.unmodifiableSet(new HashSet());

   private TrustedHostWhitelist() {
   }

   public static boolean isOfficialHost(String host) {
      return host != null && OFFICIAL_HOSTS.contains(host.toLowerCase());
   }

   public static Set getOfficialHosts() {
      return OFFICIAL_HOSTS;
   }
}
