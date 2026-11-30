package com.kodari.breathless;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

/** Damage types of the Mistake and the Ire (data/breathless/damage_type), so they get their own death messages. */
public final class SculkDamage {
   public static final ResourceKey<DamageType> MISTAKE = ResourceKey.create(Registries.DAMAGE_TYPE, Breathless.id("mistake"));
   public static final ResourceKey<DamageType> IRE = ResourceKey.create(Registries.DAMAGE_TYPE, Breathless.id("ire"));

   private SculkDamage() {
   }

   public static DamageSource mistake(ServerLevel level, Entity attacker) {
      return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(MISTAKE), attacker);
   }

   public static DamageSource ire(ServerLevel level, Entity attacker) {
      return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(IRE), attacker);
   }
}
