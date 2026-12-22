package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.Augustus;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringValue;
import net.augustus.settings.TextInputSetting;

/**
 * Renders the IRC tag next to the local player's name: 游戏id[IRCID][身份组]
 *
 * Colors (fixed per spec):
 *  - IRCID text: blue (§9), IRCID brackets: yellow (§e)
 *  - Rank text: blue (§9), Rank brackets: gray (§7)
 *  - the game id itself keeps its default color
 *
 * MainMenu: appends the tag to the menu account lines.
 * InGame: prepends it wherever the name is rendered (nametags, chat, tab list)
 * through the FontRenderer hook.
 */
public class IRCTag extends Module {
   public final TextInputSetting ircId;
   public final StringValue rank;
   public final TextInputSetting level;
   public final BooleanValue mainMenu;
   public final BooleanValue inGame;

   public IRCTag() {
       super("IRCTag", "IRC Tag", new Color(120, 190, 255), Categorys.RENDER);
      this.ircId = (TextInputSetting)new TextInputSetting(this, "IRCID", "").withDisplayName("IRCID");
      this.rank = new StringValue(this, "Rank", "User", new String[]{"User", "Dev"});
      this.level = (TextInputSetting)new TextInputSetting(this, "Level", "4").withDisplayName("Level");
      this.mainMenu = (BooleanValue)new BooleanValue(this, "MainMenu", true).withDisplayName("MainMenu");
      this.inGame = (BooleanValue)new BooleanValue(this, "InGame", true).withDisplayName("InGame");
   }

   @Override
   public void updateEventSubscriptions() {
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   /**
    * Tag layout: 游戏id[IRCID][身份组][Level]
    * - IRCID text blue (§9), IRCID brackets gold (§6)
    * - Rank text blue (§9), Rank brackets gray (§7)
    * - Level segment: gray brackets, yellow value
    * - the game id itself keeps its default color
    */
   public String getTag() {
      String idText = this.ircId.getValue();
      String rankText = this.rank.getSelectedValue();
      String levelText = this.level.getValue();
      StringBuilder sb = new StringBuilder();
      if (idText != null && !idText.isEmpty()) {
         sb.append("§6[§9").append(idText).append("§6]");
      }

      sb.append("§7[§9").append(rankText).append("§7]");
      if (levelText != null && !levelText.isEmpty()) {
         sb.append("§7[§e").append(levelText).append("§7]");
      }

      sb.append("§r");
      return sb.toString();
   }

   /**
    * FontRenderer hook: appends the tag after the local player's name in
    * rendered text (nametags, chat, tab list). Cheap no-op while disabled.
    */
   public static String applyNameTag(String str) {
      try {
         IRCTag ircTag = Augustus.getInstance().getModuleManager().ircTag;
         if (ircTag == null || !ircTag.isToggled() || !ircTag.inGame.getValue() || str == null || str.isEmpty()) {
            return str;
         }

         String name = Augustus.getInstance().getUsername();
         if (name == null || name.length() < 3 || !str.contains(name)) {
            return str;
         }

         String tag = ircTag.getTag();
         if (str.contains(tag)) {
            // already tagged at the source (e.g. the vanilla nametag path) -
            // appending again would duplicate it.
            return str;
         }

         return replaceName(str, name, name + tag);
      } catch (Throwable throwable) {
         return str;
      }
   }

   /** Word-boundary replace so numeric names are not hit inside coordinates. */
   private static String replaceName(String str, String name, String replacement) {
      StringBuilder sb = new StringBuilder(str.length() + 32);
      int i = 0;
      int found;
      while ((found = str.indexOf(name, i)) >= 0) {
         char before = found == 0 ? ' ' : str.charAt(found - 1);
         int end = found + name.length();
         char after = end >= str.length() ? ' ' : str.charAt(end);
         boolean boundaryBefore = !Character.isLetterOrDigit(before) && before != '_';
         boolean boundaryAfter = !Character.isLetterOrDigit(after) && after != '_';
         sb.append(str, i, found);
         if (boundaryBefore && boundaryAfter) {
            sb.append(replacement);
         } else {
            sb.append(name);
         }

         i = end;
      }

      sb.append(str, i, str.length());
      return sb.toString();
   }
}
