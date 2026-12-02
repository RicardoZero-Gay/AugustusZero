package net.augustus.vendor;

import java.util.Collection;
import java.util.concurrent.ConcurrentHashMap;

/** Local-only friend list shell. Nothing is downloaded or uploaded any more. */
public class ElectricFriendManager {
   private static final ConcurrentHashMap friends = new ConcurrentHashMap();

   public static void removeFriend(String str) {
      friends.remove(str);
   }

   public static void clearFriends() {
      friends.clear();
   }

   public static ConcurrentHashMap getFriends2() {
      return friends;
   }

   public static Collection getFriends() {
      return friends.values();
   }

   public static void upsertFriend(String str, int n, int n2) {
      friends.put(str, new ElectricFriend(str, n, n2));
   }

   public static void setOpaqueStateFlag(int n) {
   }

   public static int getOpaqueStateFlag() {
      return 0;
   }

   public static int getOpaqueGuardValue() {
      return 0;
   }
}
