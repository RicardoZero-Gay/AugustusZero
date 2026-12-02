package net.augustus.utils;

import java.awt.Image;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.TrayIcon.MessageType;
import java.io.InputStream;
import java.util.Objects;
import javax.imageio.ImageIO;
import net.augustus.Augustus;
import net.augustus.ui.UiIconResources;

/**
 * Windows/macOS tray balloon notifications.
 *
 * Android and other headless runtimes throw UnsupportedOperationException from
 * the TrayIcon constructor, and a failure here must never abort client startup,
 * so every step is guarded and every entry point is null safe.
 */
public class SystemTrayNotifier {
   private static TrayIcon trayIcon;
   private static boolean initialised;

   public static void displayNotification(String str, String str2) {
      TrayIcon icon = trayIcon;
      if (icon == null) {
         return;
      }

      try {
         icon.displayMessage(str, str2, MessageType.INFO);
      } catch (Throwable throwable) {
         // notifications are cosmetic
      }
   }

   public static synchronized void init() {
      if (initialised) {
         return;
      }

      initialised = true;

      try {
         if (!SystemTray.isSupported()) {
            return;
         }

         InputStream stream = UiIconResources.class.getClassLoader().getResourceAsStream("assets/augustus/pictures/logoWindows.png");
         Image image = stream == null ? null : ImageIO.read(Objects.requireNonNull(stream));
         TrayIcon icon = new TrayIcon(image, "Augustus Message");
         icon.setImageAutoSize(true);
         icon.setToolTip("Message from " + Augustus.getInstance().getName() + " hack client");
         SystemTray.getSystemTray().add(icon);
         trayIcon = icon;
      } catch (Throwable throwable) {
         // No tray on this platform: silently skip notifications.
      }
   }

   public static boolean isAvailable() {
      return trayIcon != null;
   }
}
