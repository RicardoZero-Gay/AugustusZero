package net.augustus.commands.impl;

import net.augustus.Augustus;
import net.augustus.commands.AbstractIrcCommand;
import net.augustus.modules.misc.AIChat;
import net.minecraft.util.EnumChatFormatting;

public class IrcCommand extends AbstractIrcCommand {

   public void commandAction(String[] strings, String str) {
      AIChat aiChat = Augustus.getInstance().getModuleManager().aiChat;
      if (aiChat == null || !aiChat.isToggled()) {
         this.sendChat("§7请先启用 AIChat 模块");
         return;
      }

      if (strings.length > 1) {
         StringBuilder sb = new StringBuilder();

         for (int i = 1; i < strings.length; i++) {
            sb.append(strings[i]).append(" ");
         }

         sb.setLength(Math.max(0, sb.length() - 1));
         String str3 = sb.toString();

         for (EnumChatFormatting enumChatFormatting : EnumChatFormatting.values()) {
            String str4 = "&" + enumChatFormatting.getFormattingCode();
            if (str3.contains(str4)) {
               str3 = sb.toString().replace(str4, "§" + enumChatFormatting.getFormattingCode());
            }
         }

         aiChat.send(str3, true);
      } else {
         this.sendChat("§7.irc [§2message§7] §f- 发送给 AI");
      }
   }

   public IrcCommand() {
      super("irc");
   }

   public void helpMessage() {
      this.sendChat("§c.irc§7 (发送消息给 AI)");
   }

}
