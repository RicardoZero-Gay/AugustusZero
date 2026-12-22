package net.augustus.font;

import net.augustus.Augustus;
import net.augustus.events.EventManager;
import net.augustus.events.listeners.GameLoopListener;
import net.augustus.utils.file.ClientFileUtil;
import java.awt.Font;
import java.awt.FontFormatException;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;

public class FontManager {
   public static CustomFontUtil consolas30MultiMode;
   public static CustomFontUtil consolas30Booleans;
   public static CustomFontUtil consolas30MultiOption;
   public static DynamicFontUtil tahomaBoldArrayList;
   public static DynamicFontUtil verdanaArrayList;
   public static DynamicFontUtil espArrayList;
   public static CustomFontUtil esp32;
   public static CustomFontUtil consolas30;
   public static CustomFontUtil consolas30BooleanValue;
   public static CustomFontUtil consolas30TextField;
   public static CustomFontUtil rubikBold32;
   public static HashMap customFormattedFonts;
   public static DynamicFontUtil tahomaArrayList;
   public static DynamicFontUtil productSansArrayList;
   public static DynamicFontUtil rubikArrayList;
   public static DynamicFontUtil robotoArrayList;
   public static CustomFontUtil consolas40;
   public static CustomFontUtil esp44;
   public static DynamicFontUtil rubikBoldHud;
   public static DynamicFontUtil arialArrayList;
   public static DynamicFontUtil borelArrayList;
   private static final java.util.LinkedHashMap<String, java.io.File> customFontFiles = new java.util.LinkedHashMap<>();

   public static FormattedUnicodeFontRenderer getCustomFormattedFont(String str) {
      FormattedUnicodeFontRenderer renderer = (FormattedUnicodeFontRenderer)customFormattedFonts.get(str);
      if (renderer != null) {
         return renderer;
      }

      java.io.File file = customFontFiles.get(str);
      if (file == null) {
         return null;
      }

      try {
         Font font = loadRawFontFile(file);
         return (FormattedUnicodeFontRenderer)customFormattedFonts.computeIfAbsent(str, obj2 -> createFormattedFont(font, str));
      } catch (Throwable throwable) {
         return null;
      }
   }
   private static HashSet loadedFontFiles;
   public static CustomFontUtil consolas30Default;
   public static CustomFontUtil esp60;
   public static DynamicFontUtil rubikBoldArrayList;
   public static DynamicFontUtil museoSansArrayList;
   public static CustomFontUtil esp16;
   public static DynamicFontUtil goldBillArrayList;
   public static DynamicFontUtil jelloArrayList;
   public static HashMap customDynamicFonts;
   public static CustomFontUtil consolas32;
   public static final String CLIENT_DATA_DIR;
   public static DynamicFontUtil comfortaaArrayList;

   public static void initFonts() {
      long stageStart = System.nanoTime();
      long last = stageStart;
      esp44 = new CustomFontUtil("Esp", loadFontResource("esp.ttf", 44));
      System.out.println("[FontDebug] esp44 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      esp16 = new CustomFontUtil("Esp", loadFontResource("esp.ttf", 16));
      System.out.println("[FontDebug] esp16 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      rubikBoldHud = new DynamicFontUtil("rubikboldhud", "rubik-bold.ttf", 32, 1);
      esp60 = new CustomFontUtil("Esp", loadFontResource("esp.ttf", 60));
      System.out.println("[FontDebug] esp60 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      consolas30 = new CustomFontUtil("Consolas30", loadFontResource("consolas.ttf", 30), 1);
      System.out.println("[FontDebug] consolas30 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      consolas40 = new CustomFontUtil("Consolas40", loadFontResource("consolas.ttf", 40), 1);
      System.out.println("[FontDebug] consolas40 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      consolas30Booleans = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas30Default = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas30MultiMode = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas30MultiOption = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas30BooleanValue = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas30TextField = new CustomFontUtil("Consolas301", loadFontResource("consolas.ttf", 30), 1);
      consolas32 = new CustomFontUtil("Consolas32", loadFontResource("consolas.ttf", 32), 1);
      System.out.println("[FontDebug] consolas32 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      esp32 = new CustomFontUtil("Esp", loadFontResource("esp.ttf", 32), 1);
      System.out.println("[FontDebug] esp32 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      rubikBold32 = new CustomFontUtil("RubikBold32", loadFontResource("rubik-bold.ttf", 32), 1);
      System.out.println("[FontDebug] rubikBold32 " + ((System.nanoTime() - last) / 1000000L) + " ms (total " + ((System.nanoTime() - stageStart) / 1000000L) + ")");
      last = System.nanoTime();
      reloadCustomFonts();

      // PATCH(startup): fill the queued glyph pages (0-255 are eager; 256-8302
      // load in the background) - 96 glyphs per font per frame.
      EventManager.getEventBus().subscribe(68, (GameLoopListener) event -> UnicodeFontRenderer.pumpGlyphQueues(96));
   }

   private static FormattedUnicodeFontRenderer createFormattedFont(Font font, String str) {
      return new FormattedUnicodeFontRenderer(font.deriveFont(16.0F), 16.0F);
   }

   public static Font loadRawFontResource(String str) throws IOException, FontFormatException {
      try (InputStream resourceAsStream = FontManager.class.getClassLoader().getResourceAsStream("assets/augustus/fonts/" + str)) {
         return Font.createFont(0, resourceAsStream);
      }
   }

   public static Font loadRawFontFile(File file) throws IOException, FontFormatException {
      try (InputStream in = Files.newInputStream(file.toPath())) {
         return Font.createFont(0, in);
      }
   }

   public static Font loadFontResource(String str, int n) {

      try {
         return deriveFontSize(loadRawFontResource(str), n);
      } catch (Exception e) {
         e.printStackTrace();
         return null;
      }
   }

   /** PATCH(startup): ArrayList fonts are built on first use - 14 font atlases
    * were taking ~12 s of startup while the default ArrayList font is vanilla. */
   public static DynamicFontUtil getArrayListFont(String fontName) {
      switch (fontName) {
         case "Verdana":
            if (verdanaArrayList == null) {
               verdanaArrayList = new DynamicFontUtil("verdanaArrayList", "verdana.ttf", 32, 1);
            }
            return verdanaArrayList;
         case "Roboto":
            if (robotoArrayList == null) {
               robotoArrayList = new DynamicFontUtil("robotoArrayList", "roboto.ttf", 32, 1);
            }
            return robotoArrayList;
         case "Arial":
            if (arialArrayList == null) {
               arialArrayList = new DynamicFontUtil("arialArrayList", "arial.ttf", 32, 1);
            }
            return arialArrayList;
         case "Comfortaa":
            if (comfortaaArrayList == null) {
               comfortaaArrayList = new DynamicFontUtil("comfortaaArrayList", "comfortaa.ttf", 32, 1);
            }
            return comfortaaArrayList;
         case "Esp":
            if (espArrayList == null) {
               espArrayList = new DynamicFontUtil("espArrayList", "esp.ttf", 32, 1);
            }
            return espArrayList;
         case "GoldBil":
            if (goldBillArrayList == null) {
               goldBillArrayList = new DynamicFontUtil("goldBilArrayList", "goldbill-xsextrabold.ttf", 32, 1);
            }
            return goldBillArrayList;
         case "Jello":
            if (jelloArrayList == null) {
               jelloArrayList = new DynamicFontUtil("jelloArrayList", "jello.ttf", 32, 1);
            }
            return jelloArrayList;
         case "ProductSans":
            if (productSansArrayList == null) {
               productSansArrayList = new DynamicFontUtil("productSansArrayList", "productsans.ttf", 32, 1);
            }
            return productSansArrayList;
         case "MuseoSans":
            if (museoSansArrayList == null) {
               museoSansArrayList = new DynamicFontUtil("museosansarraylist", "museosans.ttf", 32, 1);
            }
            return museoSansArrayList;
         case "Borel":
            if (borelArrayList == null) {
               borelArrayList = new DynamicFontUtil("borelarraylist", "borel.ttf", 32, 1);
            }
            return borelArrayList;
         case "Rubik":
            if (rubikArrayList == null) {
               rubikArrayList = new DynamicFontUtil("rubikarraylist", "rubik.ttf", 32, 1);
            }
            return rubikArrayList;
         case "RubikBold":
            if (rubikBoldArrayList == null) {
               rubikBoldArrayList = new DynamicFontUtil("rubikboldarraylist", "rubik-bold.ttf", 32, 1);
            }
            return rubikBoldArrayList;
         case "Tahoma":
            if (tahomaArrayList == null) {
               tahomaArrayList = new DynamicFontUtil("tahomaarraylist", "tahoma.ttf", 32, 1);
            }
            return tahomaArrayList;
         case "TahomaBold":
            if (tahomaBoldArrayList == null) {
               tahomaBoldArrayList = new DynamicFontUtil("tahomaboldarraylist", "tahoma-bold.ttf", 32, 1);
            }
            return tahomaBoldArrayList;
         default:
            return null;
      }
   }

   public static void reloadCustomFonts() {

      try {
         File file = new File(CLIENT_DATA_DIR, "fonts");
         if (!file.exists()) {
            file.mkdirs();
         }

         File[] files = file.listFiles((File file2) -> {
            return isVisibleDirectory(file, file2);
         });
         if (files == null) {
            return;
         }

         for (File file3 : files) {
            // PATCH(startup): register the file name only - the old code parsed
            // every font file here (Font.createFont on FUSE storage, several
            // hundred ms per CJK ttf), which cost ~15 s at startup. The fonts
            // are built lazily by getCustomDynamicFont/getCustomFormattedFont
            // when actually selected.
            String fileName = file3.getName();
            int dot = fileName.lastIndexOf('.');
            if (dot > 0) {
               fileName = fileName.substring(0, dot);
            }

            if (!fileName.isEmpty()) {
               customFontFiles.put(fileName, file3);
            }
         }
      } catch (Throwable e2) {
         e2.printStackTrace();
      }
   }

   public static DynamicFontUtil getCustomDynamicFont(String str) {
      DynamicFontUtil util = (DynamicFontUtil)customDynamicFonts.get(str);
      if (util != null) {
         return util;
      }

      java.io.File file = customFontFiles.get(str);
      if (file == null) {
         return null;
      }

      try {
         return (DynamicFontUtil)customDynamicFonts.computeIfAbsent(str, obj -> createCustomDynamicFont(file, str));
      } catch (Throwable throwable) {
         return null;
      }
   }

   /** PATCH(startup): custom font names for the dropdowns (no font parsing). */
   public static java.util.Set<String> getCustomFontNames() {
      return customFontFiles.keySet();
   }

   public static Font deriveFontSize(Font font, int n) {
      try {
         return font.deriveFont(0, (float)n);
      } catch (Exception e) {
         e.printStackTrace();
         System.err.println("Error loading font");
         return new Font("default", 0, 10);
      }
   }

   private static boolean isVisibleDirectory(File file, File file2) {
      return file.isDirectory() && !file.isHidden();
   }

   public static Font loadFontFile(File file, int n) {

      try {
         return deriveFontSize(loadRawFontFile(file), n);
      } catch (Exception e) {
         e.printStackTrace();
         return null;
      }
   }

   private static DynamicFontUtil createCustomDynamicFont(File file, String str) {
      return new DynamicFontUtil(str, file, 32, 1);
   }



   static {
      customDynamicFonts = new HashMap();
      customFormattedFonts = new HashMap();
      loadedFontFiles = new HashSet();
      CLIENT_DATA_DIR = ClientFileUtil.WORKING_DIR + Augustus.getInstance().getDataFolder();
   }
}
