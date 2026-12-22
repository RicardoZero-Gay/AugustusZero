package net.augustus.modules.misc;

import java.awt.Color;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import javax.net.ssl.HostnameVerifier;
import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManager;
import javax.net.ssl.X509TrustManager;
import net.augustus.Augustus;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.ui.menu.AIChatTab;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.StringValue;
import net.augustus.settings.TextInputSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketThreadUtil;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Talk with an AI from the client menu ("AI" tab).
 *
 * Protocols: OpenAI-compatible chat completions (OpenAI / DeepSeek / one-api /
 * LM Studio / Ollama's OpenAI endpoint ...) and Anthropic messages. The
 * endpoint, API key, model and system prompt are all configurable; the
 * conversation keeps the last HistoryLength exchanges as context.
 *
 * All requests run off-thread; responses are dispatched back to the render
 * thread through PacketThreadUtil before touching the tab's message list.
 */
public class AIChat extends Module {
   public final TextInputSetting endpoint;
   public final TextInputSetting apiKey;
   public final TextInputSetting model;
   public final StringValue protocol;
   public final TextInputSetting systemPrompt;
   public final DoubleValue historyLength;
   public final BooleanValue insecureTLS;

   private final List<String[]> history = new ArrayList<>();
   private volatile boolean pending;
   private boolean replyToChat;

   public AIChat() {
       super("AIChat", "KIChat", new Color(140, 120, 255), Categorys.MISC);
      this.endpoint = (TextInputSetting)new TextInputSetting(this, "Endpoint", "https://api.openai.com/v1").withDisplayName("Endpoint");
      this.apiKey = (TextInputSetting)new TextInputSetting(this, "APIKey", true).withDisplayName("API Key");
      this.model = (TextInputSetting)new TextInputSetting(this, "Model", "gpt-4o-mini").withDisplayName("Model");
      this.protocol = new StringValue(this, "Protocol", "OpenAI", new String[]{"OpenAI", "Anthropic"});
      this.systemPrompt = (TextInputSetting)new TextInputSetting(this, "SystemPrompt", "你是一个有帮助的助手，用中文简短回答。").withDisplayName("SystemPrompt");
      this.historyLength = new DoubleValue(this, "HistoryLength", 10.0, 2.0, 30.0, 0);
      this.insecureTLS = (BooleanValue)new BooleanValue(this, "SkipTLSVerify", false).withDisplayName("SkipTLSVerify");
   }

   private static volatile SSLContext trustAllContext;
   private static volatile HostnameVerifier trustAllVerifier;

   private static synchronized void initTrustAll() throws Exception {
      if (trustAllContext != null) {
         return;
      }

      TrustManager[] trustAll = new TrustManager[]{ new X509TrustManager() {
         @Override
         public void checkClientTrusted(java.security.cert.X509Certificate[] chain, String authType) {
         }

         @Override
         public void checkServerTrusted(java.security.cert.X509Certificate[] chain, String authType) {
         }

         @Override
         public java.security.cert.X509Certificate[] getAcceptedIssuers() {
            return new java.security.cert.X509Certificate[0];
         }
      }};
      SSLContext ctx = SSLContext.getInstance("TLS");
      ctx.init(null, trustAll, new java.security.SecureRandom());
      trustAllContext = ctx;
      trustAllVerifier = (hostname, session) -> true;
   }

   private void applyInsecureTLS(HttpURLConnection connection) throws Exception {
      if (this.insecureTLS.getValue() && connection instanceof HttpsURLConnection) {
         HttpsURLConnection https = (HttpsURLConnection)connection;
         initTrustAll();
         https.setSSLSocketFactory(trustAllContext.getSocketFactory());
         https.setHostnameVerifier(trustAllVerifier);
      }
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

   public boolean isPending() {
      return this.pending;
   }

   public void clearHistory() {
      this.history.clear();
      this.pending = false;
      this.appendToTab("§7已清空对话历史");
   }

   public void send(String message) {
      this.send(message, false);
   }

   /**
    * @param replyToChat true = the reply goes to the vanilla chat bar (the .irc
    *                    command flow), false = the AI tab.
    */
   public void send(String message, boolean replyToChat) {
      if (message == null || message.isEmpty()) {
         return;
      }

      if ("/clear".equalsIgnoreCase(message.trim())) {
         this.clearHistory();
         return;
      }

      String endpoint = this.endpoint.getValue() == null ? "" : this.endpoint.getValue().trim();
      if (endpoint.isEmpty()) {
         this.appendToTab("§c请先在 ClickGUI → AIChat 设置里填写 Endpoint 和 API Key");
         return;
      }

      if (this.pending) {
         this.appendToTab("§7上一条还在等回复...");
         return;
      }

      this.pending = true;
      this.replyToChat = replyToChat;
      this.history.add(new String[]{"user", message});
      this.trimHistory();
      if (replyToChat) {
         this.reply("§7[AI] 思考中...");
      } else {
         this.appendToTab("§b你: §f" + message);
         this.appendToTab("§7[AI 思考中...]");
      }

      String protocol = this.protocol.getSelectedValue();
      String key = this.apiKey.getValue() == null ? "" : this.apiKey.getValue().trim();
      String mdl = this.model.getValue() == null ? "" : this.model.getValue().trim();
      String sys = this.systemPrompt.getValue() == null ? "" : this.systemPrompt.getValue();
      List<String[]> context = new ArrayList<>(this.history);

      CompletableFuture.runAsync(() -> {
         try {
            String reply = "Anthropic".equals(protocol) ? this.requestAnthropic(endpoint, key, mdl, sys, context) : this.requestOpenAI(endpoint, key, mdl, sys, context);
            this.history.add(new String[]{"assistant", reply});
            this.trimHistory();
            if (replyToChat) {
               this.reply("§6[§9" + mdl + "§6]§r: §f" + reply);
            } else {
               this.reply("§aAI: §f" + reply);
            }
         } catch (Throwable throwable) {
            this.reply("§cAI 请求失败: " + throwable.getMessage() + (throwable.getMessage() != null && throwable.getMessage().contains("PKIX") ? " §7(可在设置开启 SkipTLSVerify)" : ""));
         } finally {
            this.pending = false;
         }
      });
   }

   private void trimHistory() {
      int max = (int)(this.historyLength.getValue() * 2.0);
      while (this.history.size() > max) {
         this.history.remove(0);
      }
   }

   private String requestOpenAI(String endpoint, String key, String model, String systemPrompt, List<String[]> context) throws Exception {
      String url = this.joinPath(endpoint, "chat/completions");
      JsonObject body = new JsonObject();
      body.addProperty("model", model);
      JsonArray messages = new JsonArray();
      if (systemPrompt != null && !systemPrompt.isEmpty()) {
         JsonObject system = new JsonObject();
         system.addProperty("role", "system");
         system.addProperty("content", systemPrompt);
         messages.add(system);
      }

      for (String[] message : context) {
         JsonObject entry = new JsonObject();
         entry.addProperty("role", message[0]);
         entry.addProperty("content", message[1]);
         messages.add(entry);
      }

      body.add("messages", messages);
      String response = this.post(url, "Bearer " + key, body.toString());
      JsonObject root = new JsonParser().parse(response).getAsJsonObject();
      if (root.has("error")) {
         throw new IllegalStateException(root.getAsJsonObject("error").get("message").getAsString());
      }

      return root.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
   }

   private String requestAnthropic(String endpoint, String key, String model, String systemPrompt, List<String[]> context) throws Exception {
      String url = this.joinPath(endpoint, "v1/messages");
      JsonObject body = new JsonObject();
      body.addProperty("model", model);
      body.addProperty("max_tokens", 1024);
      if (systemPrompt != null && !systemPrompt.isEmpty()) {
         body.addProperty("system", systemPrompt);
      }

      JsonArray messages = new JsonArray();
      for (String[] message : context) {
         JsonObject entry = new JsonObject();
         entry.addProperty("role", message[0]);
         entry.addProperty("content", message[1]);
         messages.add(entry);
      }

      body.add("messages", messages);
      String response = this.postAnthropic(url, key, body.toString());
      JsonObject root = new JsonParser().parse(response).getAsJsonObject();
      if (root.has("error")) {
         throw new IllegalStateException(root.getAsJsonObject("error").get("message").getAsString());
      }

      return root.getAsJsonArray("content").get(0).getAsJsonObject().get("text").getAsString();
   }

   private String joinPath(String base, String path) {
      String trimmed = base;
      while (trimmed.endsWith("/")) {
         trimmed = trimmed.substring(0, trimmed.length() - 1);
      }

      return trimmed + "/" + path;
   }

   private String post(String url, String authorization, String json) throws Exception {
      return this.postRaw(url, json, conn -> {
         conn.setRequestProperty("Authorization", authorization);
         conn.setRequestProperty("Content-Type", "application/json");
      });
   }

   private String postAnthropic(String url, String key, String json) throws Exception {
      return this.postRaw(url, json, conn -> {
         conn.setRequestProperty("x-api-key", key);
         conn.setRequestProperty("anthropic-version", "2023-06-01");
         conn.setRequestProperty("Content-Type", "application/json");
      });
   }

   private interface HeaderAppender {
      void apply(HttpURLConnection connection);
   }

   private String postRaw(String url, String json, HeaderAppender headers) throws Exception {
      HttpURLConnection connection = (HttpURLConnection)new URL(url).openConnection();
      connection.setRequestMethod("POST");
      connection.setConnectTimeout(10000);
      connection.setReadTimeout(120000);
      connection.setDoOutput(true);
      headers.apply(connection);
      this.applyInsecureTLS(connection);

      try (OutputStream stream = connection.getOutputStream()) {
         stream.write(json.getBytes(StandardCharsets.UTF_8));
         stream.flush();
      }

      int code = connection.getResponseCode();
      StringBuilder response = new StringBuilder();
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(code >= 400 ? connection.getErrorStream() : connection.getInputStream(), StandardCharsets.UTF_8))) {
         String line;
         while ((line = reader.readLine()) != null) {
            response.append(line);
         }
      }

      if (code >= 400) {
         throw new IllegalStateException("HTTP " + code + ": " + response.substring(0, Math.min(300, response.length())));
      }

      return response.toString();
   }

   private void dispatch(String message) {
      this.reply(message);
   }

   private void reply(String message) {
      if (this.replyToChat) {
         PacketThreadUtil.runOnMainThreadImmediate(() -> Minecraft.getMinecraft().ingameGUI.getChatGUI().printChatMessage(new net.minecraft.util.ChatComponentText(message)));
      } else {
         this.appendToTab(message);
      }
   }

   private void appendToTab(String message) {
      try {
         AIChatTab tab = Augustus.getInstance().getClientTabManager().aiChatTab;
         if (tab != null) {
            tab.appendMessage(message);
         } else {
            this.sendChatMessage2(message);
         }
      } catch (Throwable throwable) {
         System.err.println("[AIChat] append failed: " + throwable);
      }
   }
}
