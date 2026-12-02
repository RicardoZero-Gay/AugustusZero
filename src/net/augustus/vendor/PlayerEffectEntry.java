package net.augustus.vendor;

/** Plain data holder for the local player effect list. */
public class PlayerEffectEntry {
   private final int entityId;
   private final String playerName;
   private final String playerUuid;
   private final int effectType;
   private final long expiryTime;

   public PlayerEffectEntry(int n, String str, String str2, int n2, long l) {
      this.entityId = n;
      this.playerName = str;
      this.playerUuid = str2;
      this.effectType = n2;
      this.expiryTime = l;
   }

   public int getEntityId() {
      return this.entityId;
   }

   public String getPlayerName() {
      return this.playerName;
   }

   public String getPlayerUuid() {
      return this.playerUuid;
   }

   public int getEffectType() {
      return this.effectType;
   }

   public long getExpiryTime() {
      return this.expiryTime;
   }
}
