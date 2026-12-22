package net.augustus.utils.audio;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import javazoom.jl.player.Player;
import net.augustus.Augustus;
import net.augustus.utils.file.ClientFileUtil;

/**
 * Lightweight MP3 player used for the client start-up sound, MLG music and the
 * shuffle module. The original implementation wrapped JavaFX's AudioClip, which
 * is unavailable on Android game runtimes, so this version decodes with the
 * bundled JLayer (javazoom) decoder and plays through javax.sound.
 * Any audio backend failure is swallowed: the client stays usable without sound.
 */
public class JavaFxAudioPlayer {
   private volatile Player player;
   private volatile Thread worker;
   private volatile boolean playing;
   private int cycleCount = 1;
   private double volume = 1.0D;

   public void playResource(String str, boolean flag) {
      if (str.startsWith("assets/augustus/")) {
         str = str.replace("assets/augustus/", "");
      }

      String[] strings = str.split("/");
      StringBuilder sb = new StringBuilder(Augustus.getInstance().getName().toLowerCase() + "/temp/musicplayer/");

      for (int i = 0; i < strings.length - 1; i++) {
         sb.append(strings[i]);
      }

      ClientFileUtil.extractResource("assets/augustus/" + str, sb.toString(), flag);
      this.playFile(ClientFileUtil.WORKING_DIR + sb + "/" + strings[strings.length - 1]);
   }

   public void stop() {
      this.playing = false;
      Player current = this.player;
      this.player = null;

      if (current != null) {
         try {
            current.close();
         } catch (Throwable throwable) {
            System.err.println("Failed to stop music player");
         }
      }

      Thread thread = this.worker;
      this.worker = null;
      if (thread != null) {
         thread.interrupt();
      }
   }

   public void playResource(String str) {
      this.playResource(str, false);
   }

   public boolean isPlaying() {
      return this.playing;
   }

   public void playFile(String str) {
      this.stop();
      final File file = new File(str);
      if (!file.isFile()) {
         return;
      }

      this.playing = true;
      Thread thread = new Thread(new Runnable() {
         @Override
         public void run() {
            int played = 0;

            try {
               while (JavaFxAudioPlayer.this.playing && (JavaFxAudioPlayer.this.cycleCount < 0 || played < JavaFxAudioPlayer.this.cycleCount)) {
                  BufferedInputStream bufferedInputStream = new BufferedInputStream(new FileInputStream(file));
                  Player decoder = new Player(bufferedInputStream);
                  JavaFxAudioPlayer.this.player = decoder;
                  decoder.play();
                  decoder.close();
                  bufferedInputStream.close();
                  played++;
               }
            } catch (Throwable throwable) {
               // No audio device (typical on Android JREs) or unsupported stream: fail silently.
            } finally {
               JavaFxAudioPlayer.this.playing = false;
               JavaFxAudioPlayer.this.player = null;
            }
         }
      }, "Augustus-AudioPlayer");
      thread.setDaemon(true);
      this.worker = thread;
      thread.start();
   }

   public void setCycleCount(int n) {
      this.cycleCount = n;
   }

   public void setVolume(double d) {
      this.volume = d;
   }

   public double getVolume() {
      return this.volume;
   }
}
