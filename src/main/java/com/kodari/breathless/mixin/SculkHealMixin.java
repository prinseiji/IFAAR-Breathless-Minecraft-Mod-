package com.kodari.breathless.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.kodari.breathless.SculkCreatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;

/** On a sculk creature, healing turns into damage (1.5 times as much): healing splash potions hurt them a lot and Regeneration works like poison. Healing this mod does on purpose (soul fire) goes through. */
@Mixin(LivingEntity.class)
public abstract class SculkHealMixin {
   @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
   private void breathless$healBackfires(float amount, CallbackInfo ci) {
      LivingEntity self = (LivingEntity)(Object)this;
      if (amount <= 0.0F || SculkCreatures.isHealingOnPurpose() || !SculkCreatures.is(self)) {
         return;
      }
      // Elijah eating a golden apple heals him as normal.
      if (self instanceof com.kodari.breathless.Stagnated eli && eli.tickCount < eli.ownHealingUntil) {
         return;
      }
      ci.cancel();
      if (self.level() instanceof ServerLevel level && self.isAlive()) {
         self.hurtServer(level, level.damageSources().magic(), amount * 1.5F);
      }
   }
}
