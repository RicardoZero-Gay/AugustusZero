package net.augustus.render;

import java.util.ArrayList;
import java.util.List;

/**
 * Defers emoji drawing to the very end of the frame.
 *
 * Drawing inside the world pass flipped texture2D, depth, blend and the active
 * texture unit on the shared state, and on the Android GL translation layer the
 * leak made every later sprite renderer sample the wrong texture. Queuing keeps
 * the world pass clean and lets the flush restore the state around a single draw.
 */
public final class EmojiDrawQueue {
   private static final List PLAYERS = new ArrayList();
   private static float partialTicks;
   private static boolean installed;
   private static boolean pending;

   private EmojiDrawQueue() {
   }

   public static void install() {
      installed = true;
   }

   public static boolean isInstalled() {
      return installed;
   }

   public static synchronized void submit(List players, float ticks) {
      if (!installed) {
         return;
      }

      PLAYERS.clear();
      if (players != null) {
         PLAYERS.addAll(players);
      }

      partialTicks = ticks;
      pending = true;
   }

   public static synchronized boolean isPending() {
      return pending && !PLAYERS.isEmpty();
   }

   /** Hands the queued players to the sink and clears the queue. */
   public static synchronized void flush(EmojiDrawQueueSink sink) {
      if (!pending || PLAYERS.isEmpty()) {
         pending = false;
         return;
      }

      List copy = new ArrayList(PLAYERS);
      PLAYERS.clear();
      pending = false;

      try {
         sink.draw(copy, partialTicks);
      } catch (Throwable throwable) {
         System.err.println("[Emojify] draw failed: " + throwable);
      }
   }

   public interface EmojiDrawQueueSink {
      void draw(List players, float partialTicks);
   }
}
