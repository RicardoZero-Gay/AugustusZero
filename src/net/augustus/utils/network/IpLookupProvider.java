package net.augustus.utils.network;

/**
 * Placeholder for the IP lookup providers.
 *
 * The original implementations queried api.incolumitas.com and ip-api.com with
 * the address of every server you pinged, which leaked your server list to a
 * third party. Both services were removed; the enum only keeps the setting
 * labels so existing configs still load.
 */
public enum IpLookupProvider {
   INCOLUMITAS("Incolumitas.com (disabled)"),
   IP_API("ip api (disabled)");

   private final String displayName;

   public String getDisplayName() {
      return this.displayName;
   }

   private IpLookupProvider(String str) {
      this.displayName = str;
   }
}
