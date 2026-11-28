package com.kodari.breathless;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

/** The Engram's sounds (the Sarcophagus ones come with the Sarcophagus). */
public final class OrganSounds {
   private OrganSounds() {
   }

   public static SoundEvent ENGRAM_STORE;
   public static SoundEvent ENGRAM_WITHDRAW;
   public static SoundEvent ENGRAM_REJECT;

   private static SoundEvent reg(String name) {
      return Registry.register(BuiltInRegistries.SOUND_EVENT, Breathless.id(name), SoundEvent.createVariableRangeEvent(Breathless.id(name)));
   }

   public static void register() {
      ENGRAM_STORE = reg("engram_store");
      ENGRAM_WITHDRAW = reg("engram_withdraw");
      ENGRAM_REJECT = reg("engram_reject");
   }
}
