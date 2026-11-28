package com.kodari.breathless;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The Mistake's sounds. Idle, hurt, death and attack each hold two variations (picked at random by sounds.json). */
public final class MistakeSounds {
   private MistakeSounds() {
   }

   public static SoundEvent IDLE;
   public static SoundEvent HURT;
   public static SoundEvent DEATH;
   public static SoundEvent ATTACK;
   public static SoundEvent EMERGE;
   public static SoundEvent BURROW;
   /** Digging towards you underground: far (over 24 blocks), closer (over 16) and closest. */
   public static SoundEvent DIG_FAR;
   public static SoundEvent DIG_CLOSER;
   public static SoundEvent DIG_CLOSEST;

   private static SoundEvent reg(String name) {
      return Registry.register(BuiltInRegistries.SOUND_EVENT, Breathless.id(name), SoundEvent.createVariableRangeEvent(Breathless.id(name)));
   }

   public static void register() {
      IDLE = reg("mistake_idle");
      HURT = reg("mistake_hurt");
      DEATH = reg("mistake_death");
      ATTACK = reg("mistake_attack");
      EMERGE = reg("mistake_emerge");
      BURROW = reg("mistake_burrow");
      DIG_FAR = reg("mistake_dig_far");
      DIG_CLOSER = reg("mistake_dig_closer");
      DIG_CLOSEST = reg("mistake_dig_closest");
   }
}
