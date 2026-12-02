package net.augustus.utils.network;

import java.lang.reflect.Field;
import java.net.InetAddress;
import java.util.Map;

/**
 * Drops the JVM's cached DNS answers so a reconnected server can resolve to a
 * fresh address. The OS-level "ipconfig /flushdns" shell call was removed with
 * the rest of the process-spawning code; the JVM cache is what this client reads.
 */
public class DnsCacheFlusher {

   private static void clearJvmAddressCache() {
      try {
         Field addressCacheField = InetAddress.class.getDeclaredField("addressCache");
         addressCacheField.setAccessible(true);
         Object addressCache = addressCacheField.get(null);
         synchronized (addressCache) {
            Field cacheField = addressCache.getClass().getDeclaredField("cache");
            cacheField.setAccessible(true);
            ((Map)cacheField.get(addressCache)).clear();
         }
      } catch (Throwable throwable) {
         // Reflection surface changed; the OS cache will expire on its own.
      }
   }

   public static void flushDns() {
      clearJvmAddressCache();
   }
}
