package net.augustus;

import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.commands.CommandManager;
import net.augustus.config.ConfigManager;
import net.augustus.cosmetics.MoreCosmeticsBootstrap;
import net.augustus.font.FontManager;
import net.augustus.modules.ModuleRegistry;
import net.augustus.modules.misc.helper.EventWarmupDummyModule;
import net.augustus.quests.QuestManager;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingDescriptionManager;
import net.augustus.settings.SettingManager;
import net.augustus.settings.SettingNameManager;
import net.augustus.settings.options.NotificationCategoryOption;
import net.augustus.ui.menu.ChangeLogLoader;
import net.augustus.ui.menu.ClientTabManager;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.notifications.NotificationManager;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.MouseWheelTracker;
import net.augustus.utils.PlayerRotationHandler;
import net.augustus.utils.ProtectorManager;
import net.augustus.utils.SystemTrayNotifier;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.file.ClientFileUtil;
import net.augustus.utils.file.ClientPaths;
import net.augustus.utils.network.ProxyEntry;
import net.augustus.utils.rotation.RotationController;
import net.augustus.utils.rotation.YawPitchHelper;
import net.augustus.utils.shader.BackgroundShaderManager;
import net.augustus.viaversion.ViaAugustus;
import java.awt.Color;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.render.IRCTag;
import net.augustus.discord.DiscordRpcManager;
import net.augustus.utils.TimeHelper;
import net.minecraft.client.Minecraft;

public class Augustus {
   public final boolean devMode;
   public final boolean betaMode;
   private static final Augustus INSTANCE = new Augustus();
   private final String name;
   private final String version;
   private final String authors;
   private int clientColor;
   private final ModuleRegistry moduleRegistry;
   private ModuleManager moduleManager;
   private SettingManager settingManager;
   private CommandManager commandManager;
   private final ClientTabManager clientTabManager;
   private final ChangeLogLoader changeLogLoader;
   private ClickGuiScreen clickGui;
   private ClientPaths clientPaths;
   private BackgroundShaderManager backgroundShaderManager;
   private RotationController rotationController;
   private SettingDescriptionManager settingDescriptionManager;
   private SettingNameManager settingNameManager;
   private ConfigManager configManager;
   private YawPitchHelper yawPitchHelper;
   private ProxyEntry proxy;
   private MouseWheelTracker mouseWheelTracker;
   public boolean firstStart;
   private final TimeHelper timeHelper;
   private final ProtectorManager protectorManager;
   private QuestManager questManager;
   private EventWarmupDummyModule eventWarmupDummyModule;
   private boolean configEditingEnabled;
   private boolean shuttingDown;
   private String sessionToken;
   private static boolean initialized = false;
   /** Usernames/API keys typed into the account command, used for the local menu label. */
   private final java.util.List apiKeys = new java.util.concurrent.CopyOnWriteArrayList();

   public java.util.List getApiKeys() {
      return this.apiKeys;
   }

   public static byte[] handshakeKeyBytes;

   public static Augustus getInstance() {
      return INSTANCE;
   }

   public Augustus() {
      super();
      this.devMode = false;
      this.betaMode = false;
      this.name = "Augustus";
      this.version = "261221";
      this.authors = "E-sound, DasNeueUpdate, EnZaXD";
      this.clientColor = new Color(41, 146, 222).getRGB();
      this.proxy = null;
      this.firstStart = true;
      this.questManager = null;
      this.configEditingEnabled = true;
      this.shuttingDown = false;
      this.moduleRegistry = new ModuleRegistry();
      this.clientTabManager = new ClientTabManager();
      this.changeLogLoader = new ChangeLogLoader();
      this.timeHelper = new TimeHelper();
      this.protectorManager = new ProtectorManager();
   }

   public void preStart() {
   }

   public void start() {
      try {
         this.initializeClient();
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   private void initializeClient() throws IOException, InterruptedException {
      if (initialized) {
         return;
      }

      initialized = true;
      Setting.notifyListenersOnConfigLoad = true;
      this.yawPitchHelper = new PlayerRotationHandler();
      this.mouseWheelTracker = new MouseWheelTracker();
      this.shuttingDown = false;
      runStage("system tray", SystemTrayNotifier::init);
      runStage("fonts", FontManager::initFonts);
      runStage("protector", () -> this.protectorManager.init());
      this.rotationController = new RotationController(this.getVersion());
      this.settingManager = new SettingManager();
      this.settingManager.updateSessionToken(this.getName());
      this.moduleManager = new ModuleManager();
      this.configManager = new ConfigManager();
      this.moduleManager.initModules();
      this.settingDescriptionManager = new SettingDescriptionManager();
      this.settingNameManager = new SettingNameManager();
      runStage("auto disable settings", () -> this.moduleManager.autoDisable.initModuleSettings(this.moduleManager));
      runStage("commands", () -> this.commandManager = new CommandManager());
      runStage("changelog", () -> this.changeLogLoader.loadChangelog());
      this.clientPaths = new ClientPaths();
      runStage("client paths", ClientPaths::init);
      runStage("background shaders", () -> this.backgroundShaderManager = new BackgroundShaderManager());
      ClientManagers.init();
      runStage("click gui", () -> this.clickGui = new ClickGuiScreen());
      // PATCH(startup): the two yaml/text managers take ~2.5 s together and are
      // only consumed by GUI tooltips - load them off-thread. Their internal
      // file watchers already reload asynchronously, so this matches the
      // existing design. The GUI briefly shows unlocalized entries if opened
      // within the first seconds.
      java.util.concurrent.CompletableFuture.runAsync(() -> runStage("setting descriptions", () -> this.settingDescriptionManager.initialize()));
      java.util.concurrent.CompletableFuture.runAsync(() -> runStage("setting names", () -> this.settingNameManager.initialize()));
      runStage("tabs", () -> this.clientTabManager.initTabs());
      runStage("configs", () -> this.configManager.loadAll());
      

      try {
         ClientFileUtil.extractResource(
            "assets/augustus/sounds/alarm.ogg",
            this.getDataFolder() + "/sounds",
            false
         );
      } catch (Exception e) {
         System.err.println("Failed to save sound");
      }

      // cosmetics core is not needed during startup - build it last
      MoreCosmeticsBootstrap.initialize(1);

      CompletableFuture.runAsync(() -> {
         try {
            ViaAugustus.initialize();
         } catch (Throwable e2) {
            e2.printStackTrace();
         }
      });
   }

   private static void runStage(String label, Runnable action) {
      long startNanos = System.nanoTime();
      try {
         action.run();
      } catch (Throwable throwable) {
         System.err.println("[Augustus] optional stage failed: " + label + " (" + throwable + ")");
         throwable.printStackTrace();
      } finally {
         long tookMs = (System.nanoTime() - startNanos) / 1000000L;
         if (tookMs >= 1L) {
            System.out.println("[Augustus] startup stage '" + label + "' took " + tookMs + " ms");
         }
      }
   }

   public static byte[] longToBytes(long l, long l2) {
      byte[] bytes = new byte[8];

      for (int i = 7; i >= 0; i--) {
         bytes[i] = (byte)((int)(l & 255L));
         l >>= 8;
      }

      return bytes;
   }

   private void sleepTick() {
      try {
         Thread.sleep(1L);
      } catch (InterruptedException e) {
         throw new RuntimeException(e);
      }
   }

   public void stop() {
      if (Minecraft.getMinecraft() != null && Minecraft.getMinecraft().getSession() != null) {
         Minecraft.getMinecraft().getSession().updatePlayTime(false);
      }

      if (getInstance().getQuestManager() != null) {
         getInstance().getQuestManager().deactivateAllQuests();
      }

      this.configManager.saveAll();

      try {
         Thread.sleep(200L);
      } catch (InterruptedException e) {
         throw new RuntimeException(e);
      }
   }

   /** Display name used by the main menu, the window title and the HUD watermark. */
   public String getName() {
      return "AugustusZero";
   }

   /**
    * On-disk folder name. Existing configs live under "augustus", so the display
    * rename above must not move the data directory.
    */
   public String getDataFolder() {
      return "augustus";
   }

   public String getVersion() {
      return "261221";
   }

   public String getAuthors() {
      return "E-sound, DasNeueUpdate, EnZaXD";
   }

   public int getClientColor() {
      return this.clientColor;
   }

   public void setClientColor(int n) {
      this.clientColor = n;
   }

   public ModuleManager getModuleManager() {
      return this.moduleManager;
   }

   public SettingManager getSettingManager() {
      return this.settingManager;
   }

   public CommandManager getCommandManager() {
      return this.commandManager;
   }

   public ClientPaths getClientPaths() {
      return this.clientPaths;
   }

   public BackgroundShaderManager getBackgroundShaderManager() {
      return this.backgroundShaderManager;
   }

   public YawPitchHelper getYawPitchHelper() {
      return this.yawPitchHelper;
   }

   public ModuleRegistry getModuleRegistry() {
      return this.moduleRegistry;
   }

   public ClickGuiScreen getClickGui() {
      return this.clickGui;
   }

   public MouseWheelTracker getMouseWheelTracker() {
      return this.mouseWheelTracker;
   }


   public RotationController getRotationController() {
      return this.rotationController;
   }

   public void setBackgroundShaderManager(BackgroundShaderManager backgroundShaderManager2) {
      this.backgroundShaderManager = backgroundShaderManager2;
   }

   public void setMouseWheelTracker(MouseWheelTracker mouseWheelTracker2) {
      this.mouseWheelTracker = mouseWheelTracker2;
   }

   public TimeHelper getTimeHelper() {
      return this.timeHelper;
   }

   public ClientTabManager getClientTabManager() {
      return this.clientTabManager;
   }

   public ChangeLogLoader getChangeLogLoader() {
      return this.changeLogLoader;
   }

   public static byte[] readAllBytes(InputStream in, int n, long l) throws IOException {
      int n2 = 2147483639;
      int n4 = n;
      byte[] bytes = new byte[n];
      int n5 = 0;

      while (true) {
         int n6;
         while ((n6 = in.read(bytes, n5, n4 - n5)) > 0) {
            n5 += n6;
         }

         if (n6 < 0 || (n6 = in.read()) < 0) {
            return n4 == n5 ? bytes : Arrays.copyOf(bytes, n5);
         }

         if (n4 <= n2 - n4) {
            n4 = Math.max(n4 << 1, 8192);
         } else {
            if (n4 == n2) {
               throw new OutOfMemoryError("Required array size too large");
            }

            n4 = n2;
         }

         bytes = Arrays.copyOf(bytes, n4);
         bytes[n5++] = (byte)n6;
      }
   }

   public ProtectorManager getProtectorManager() {
      return this.protectorManager;
   }

   public String getUsername() {
      if (!apiKeys.isEmpty()) {
         return (String)apiKeys.get(0);
      }

      try {
         return Minecraft.getMinecraft().getSession().getUsername();
      } catch (Throwable throwable) {
         return "";
      }
   }

   private DiscordRpcManager discordRpcManager;

   public DiscordRpcManager getDiscordRpcManager() {
      if (this.discordRpcManager == null) {
         try {
            this.discordRpcManager = new DiscordRpcManager();
         } catch (Throwable throwable) {
         }
      }

      return this.discordRpcManager;
   }

   public int getUserLevel() {
      return -1;
   }

   /** Colored "[IRCID][Rank]" tag from the IRCTag module, or "" while disabled. */
   public String getUserTagPrefix() {
      try {
         IRCTag ircTag = this.getModuleManager().ircTag;
         if (ircTag != null && ircTag.isToggled() && ircTag.mainMenu.getValue()) {
            return ircTag.getTag();
         }
      } catch (Throwable throwable) {
      }

      return "";
   }

   public int getUserExperience() {
      return -1;
   }

   public ProxyEntry getProxy() {
      return this.proxy;
   }

   public synchronized void setProxy(ProxyEntry proxyEntry) {
      this.proxy = proxyEntry;
   }

   public void setYawPitchHelper(PlayerRotationHandler playerRotationHandler) {
      this.yawPitchHelper = playerRotationHandler;
   }

   public SettingDescriptionManager getSettingDescriptionManager() {
      return this.settingDescriptionManager;
   }

   public SettingNameManager getSettingNameManager() {
      return this.settingNameManager;
   }

   public String getSessionToken() {
      return this.sessionToken;
   }

   public ConfigManager getConfigManager() {
      return this.configManager;
   }


   public QuestManager getQuestManager() {
      return this.questManager;
   }

   public void setQuestManager(QuestManager questManager2) {
      this.questManager = questManager2;
   }

   public EventWarmupDummyModule getEventWarmupDummyModule() {
      return this.eventWarmupDummyModule;
   }

   public void setEventWarmupDummyModule(EventWarmupDummyModule event) {
      this.eventWarmupDummyModule = event;
   }

   public boolean isConfigEditingEnabled() {
      return this.configEditingEnabled;
   }

   public void setConfigEditingEnabled(boolean flag) {
      this.configEditingEnabled = flag;
   }
}
