package net.augustus.utils;

import net.augustus.ui.account.AccountEntry;
import net.augustus.ui.account.AccountManagerScreen;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.IImageBuffer;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.util.ResourceLocation;

public class MinotarAvatarCache {
   public static final Map headCache = new HashMap();
   public static final Map skinCache = new HashMap();
   public static final Map avatarCache = new HashMap();

   public static ResourceLocation getAvatar(String str, int n) {
      ResourceLocation location = (ResourceLocation)avatarCache.get(str);
      if (location != null) {
         return location;
      } else {
         // Third-party avatar service removed: account heads now use the vanilla
         // skin texture that the game already downloads for the current account.
         ResourceLocation location2 = AbstractClientPlayer.getLocationSkin(str);
         avatarCache.put(str, location2);
         return location2;
      }
   }

   public static void preloadAccountAvatars() {
      for (Object obj : AccountManagerScreen.accounts) {
         AccountEntry accountEntry = (AccountEntry)obj;
         ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());

         try {
            getAvatar(accountEntry.getUsername(), accountEntry.getRenderHeight() * sr.getScaleFactor());
         } catch (Exception e) {
            System.err.println("Failed to load Skins!");
         }
      }
   }
}
