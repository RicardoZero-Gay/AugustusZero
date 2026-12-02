package net.augustus.modules.misc;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;

/**
 * Placeholder for the old Augustus IRC module.
 *
 * The real implementation connected to a plaintext relay (AquaMessenger,
 * 162.212.154.28:12777) and injected whatever lines the relay sent into chat.
 * That client was removed, so the module keeps its toggle for settings
 * compatibility but performs no networking.
 */
public class IRC extends Module {
   public final BooleanValue clientFriends;
   public final BooleanValue yourFriendsOnly;

   public IRC() {
      super("IRC", "Disabled: the online relay was removed", new Color(120, 160, 255), Categorys.MISC);
      this.clientFriends = (BooleanValue)new BooleanValue(this, "ClientFriends", false).markVisualOnly();
      this.yourFriendsOnly = (BooleanValue)new BooleanValue(this, "YourFriendsOnly", false).markVisualOnly();
   }

   @Override
   public void onEnable() {
      this.setToggled(false);
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
   }
}
