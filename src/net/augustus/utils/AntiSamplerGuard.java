package net.augustus.utils;

/**
 * Neutralised remote punishment hook.
 *
 * The original class let an external party degrade the client: activateGuard(1)
 * swapped the global DefaultRandomGenerator for DeterministicRandomProvider (all
 * "random" values become a fixed constant) and switched the Noise3 rotation engine
 * to a hard-pinned DynamicAimController, which is what made the rotation look
 * mechanical. The trigger was a chat message containing "/sampler start", i.e. any
 * server or player could apply it and nothing ever cleared it again.
 *
 * The public API is kept so existing call sites still compile, but the guard can no
 * longer be activated.
 */
public class AntiSamplerGuard {
   public static void clearAll() {
   }

   /** Always false: no degraded rendering / rotation path is ever selected. */
   public static boolean isGuardActive(int n) {
      return false;
   }

   /** No-op: the client can no longer be degraded from the outside. */
   public static void activateGuard(int n) {
   }
}
