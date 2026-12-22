package net.augustus.ui.menu;

import net.augustus.Augustus;
import net.augustus.render.RenderUtil;
import net.augustus.ui.AugustusGuiScreen;
import net.augustus.ui.GuiButtonClickHandler;
import net.augustus.ui.widgets.ScrollBar;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiTextField;
import org.lwjgl.opengl.GL11;

public class AIChatTab extends ClientMenuTab {
   private GuiTextField chatInputField;
   private final List wrappedMessages;
   private final List rawMessages;
   private final ScrollBar scrollBar;

   public void handleMouseInput() throws IOException {
      super.handleMouseInput();
      this.scrollBar.handleMouseWheel();
   }

   public AIChatTab() {
       super("AI");
      this.scrollBar = new ScrollBar(Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT + 1);
      this.rawMessages = new ArrayList();
      this.wrappedMessages = new ArrayList();
   }

   public void initContent() {
      super.initContent();
      int n = this.width - 15 - 2;
      int n2 = this.width - 15;
      int n3 = this.height - 15 - 20 - 5 - 1;
      this.scrollBar.setBounds(n2, (byte)67, n, n3);
      int n6 = this.height - 30 - 10 + 1;
      n2 = this.width - 102 - 30 - 40 - 2;
      this.chatInputField = ((AugustusGuiScreen)this).addTextField((byte)119, n6, n2, (byte)18);
      int n9 = this.width - 15 - 40;
      n = this.height - 30 - 10;
      GuiButtonClickHandler sendHandler = button -> this.submitInput(this.chatInputField.getText().trim());
      ((AugustusGuiScreen)this).addButton(n9, n, (byte)40, (byte)20, "Send", sendHandler);
      int n10 = n9 - 45;
      GuiButtonClickHandler clearHandler = button -> {
         this.rawMessages.clear();
         this.wrappedMessages.clear();
         this.getModule().clearHistory();
      };
      ((AugustusGuiScreen)this).addButton(n10, n, (byte)40, (byte)20, "Clear", clearHandler);
      this.rewrapMessages();
   }

   public void appendMessage(String str) {
      this.rawMessages.add(str);
      this.rewrapMessages();
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == 28 || keyCode == 156) {
         String text = this.chatInputField.getText().trim();
         if (!text.isEmpty()) {
            this.submitInput(text);
            return;
         }
      }

      super.keyTyped(typedChar, keyCode);
   }

   @Override
   public void onGuiClosed() {
      super.onGuiClosed();
   }

   private void rewrapMessages() {
      this.wrappedMessages.clear();

      for (String str : (Iterable<String>)(this.rawMessages)) {
         if (this.mc.fontRendererObj.getStringWidth(str) > this.width - 102 - 30 - 5) {
            this.wrappedMessages.addAll(this.mc.fontRendererObj.listFormattedStringToWidth(str, this.width - 102 - 30 - 5));
         } else {
            this.wrappedMessages.add(str);
         }
      }

      this.scrollBar.setItemCount(this.wrappedMessages.size());
      this.scrollBar.scrollToBottom();
   }

   public void clearMessages() {
      this.rawMessages.clear();
      this.wrappedMessages.clear();
   }

   private void submitInput(String str) {
      if (str.isEmpty()) {
         return;
      }

      this.chatInputField.setText("");
      this.getModule().send(str);
   }

   private net.augustus.modules.misc.AIChat getModule() {
      return Augustus.getInstance().getModuleManager().aiChat;
   }

   private void onSendButtonClick(GuiButton button) {
      this.submitInput(this.chatInputField.getText().trim());
   }

   public void drawContent(int n, int n2, float f) {
      this.scrollBar.updateAndDraw();
      AugustusGuiScreen.enableScissor(102, 67, this.width - 15 - 2 - 1 + (this.scrollBar.fitsWithoutScrolling() ? 3 : 0), this.height - 15 - 20 - 5 - 1);
      GL11.glPushMatrix();
      GL11.glTranslatef(117.0F, 67.0F, 0.0F);
      RenderUtil.drawRect3(0, (byte)0, this.width - 102 - 30 + (this.scrollBar.fitsWithoutScrolling() ? 3 : 0), this.height - 52 - 30 - 20 - 5, -2147483648);

      for (int i = 0; i < this.wrappedMessages.size(); i++) {
         String str = (String)this.wrappedMessages.get(i);
         Minecraft.getMinecraft()
            .fontRendererObj
            .drawString(str, 2, (int)((double)(2 + i * (Minecraft.getMinecraft().fontRendererObj.FONT_HEIGHT + 1)) + this.scrollBar.getClampedScrollOffset()), -1);
      }

      GL11.glPopMatrix();
      AugustusGuiScreen.disableScissor();
   }

}
