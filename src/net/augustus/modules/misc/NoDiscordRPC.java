package net.augustus.modules.misc;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;

/**
 * Discord Rich Presence is gone: the vendor Discord client reported the player's
 * Discord tag to the removed control server, so the whole RPC stack was deleted.
 * The module stays registered so old configs load, but does nothing.
 */
public class NoDiscordRPC extends Module {

   public NoDiscordRPC() {
      super("NoDiscordRPC", "Disabled: Discord RPC removed", new Color(180, 246, 250), Categorys.MISC);
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
   }
}
