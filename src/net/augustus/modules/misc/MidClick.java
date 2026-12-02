package net.augustus.modules.misc;

import java.awt.Color;
import java.util.HashSet;
import java.util.Set;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringSetSetting;
import net.minecraft.entity.Entity;

/**
 * Middle-click friend trigger, local only.
 *
 * The original module also mirrored the friend list to the vendor IRC server and
 * queried an online user registry on every check; both were removed, so the
 * friend state is now just the local "Friends" setting.
 */
public class MidClick extends Module {
   public final BooleanValue reverse;
   public final BooleanValue simple;
   public final Set savedFriendsCache = new HashSet();
   private final StringSetSetting friendsSetting;
   public boolean autoUnfriendTriggered;
   private boolean friendsLoaded;

   public MidClick() {
      super("MidClick", "Friend trigger on middle click", new Color(120, 200, 255), Categorys.MISC);
      this.reverse = (BooleanValue)new BooleanValue(this, "Reverse", false).markVisualOnly();
      this.simple = (BooleanValue)new BooleanValue(this, "Simple", false).markVisualOnly();
      this.friendsSetting = (StringSetSetting)new StringSetSetting(this, "Friends").withChangeListener(this::reloadFriendsFromSetting);
   }

   private void reloadFriendsFromSetting() {
      this.friendsLoaded = false;
   }

   @Override
   public void onEnable() {
      this.reloadFriendsFromSetting();
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
   }

   public boolean isFriend(Entity entity) {
      return entity != null && this.isFriend2(entity.getName());
   }

   public boolean isFriend(String str, boolean flag) {
      if (str == null || !this.isToggled()) {
         return false;
      }

      return this.reverse.getValue() != this.friendsSetting.getSet().contains(str);
   }

   public boolean isFriend2(String str) {
      return this.isFriend(str, false);
   }

   public final java.util.List friends = new java.util.ArrayList();

   public void saveFriend(String str) {
      this.addFriend(str);
   }

   public void removeSavedFriend(String str) {
      this.removeFriend(str);
   }

   public void clearAllFriends() {
      this.friendsSetting.clear();
      this.friends.clear();
      this.savedFriendsCache.clear();
   }

   public void addFriend(String str) {
      this.friendsSetting.add(str);
      if (!this.friends.contains(str)) {
         this.friends.add(str);
      }
      this.friendsSetting.updateDisplayName(str);
      this.savedFriendsCache.add(str);
   }

   public void removeFriend(String str) {
      this.friendsSetting.remove(str);
      this.friends.remove(str);
      this.savedFriendsCache.remove(str);
   }
}
