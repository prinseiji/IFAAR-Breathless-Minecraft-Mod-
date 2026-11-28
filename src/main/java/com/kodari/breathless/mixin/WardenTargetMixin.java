package com.kodari.breathless.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.kodari.breathless.SculkCreatures;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * The Warden no longer wipes out the other sculk creatures the moment it sees them. It only goes for them once it has been around for a while (WARDEN_SCULK_DELAY),
 * and never while a player is near: the sound of a player always comes first, and it will still kill them afterwards.
 */
@Mixin(Warden.class)
public abstract class WardenTargetMixin {
   /** Ticks the Warden must have been around before it will attack other sculk creatures (4 minutes), and how near a player must be for it to ignore them. */
   private static final int WARDEN_SCULK_DELAY = 4800;
   private static final double PLAYER_PRIORITY_RANGE = 32.0;

   @Inject(method = "canTargetEntity", at = @At("HEAD"), cancellable = true)
   private void breathless$sculkLast(Entity target, CallbackInfoReturnable<Boolean> cir) {
      if (target == null || target instanceof Warden || !SculkCreatures.is(target)) {
         return;
      }
      Warden self = (Warden)(Object)this;
      if (self.tickCount < WARDEN_SCULK_DELAY || self.level().getNearestPlayer(self, PLAYER_PRIORITY_RANGE) != null) {
         cir.setReturnValue(false);
      }
   }
}
