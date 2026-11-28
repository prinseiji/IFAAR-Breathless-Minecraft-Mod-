package com.kodari.breathless.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.kodari.breathless.SculkCreatures;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.monster.warden.Warden;

/**
 * Two changes to the Warden.
 * 1. It no longer wipes out the other sculk creatures the moment it sees them. It only goes for them once it has been out for WARDEN_SCULK_DELAY, and never while a player
 *    is near: the sound of a player always comes first. After that it still kills them.
 * 2. It sinks back into the ground sooner. Vanilla waits 60 s after the last thing that disturbed it (the DIG_COOLDOWN memory); here that is cut to WARDEN_QUIET_LIMIT.
 *    Anything that angers it (a player, or a sculk creature it is fighting) restarts the count, so it never leaves in the middle of a fight.
 * The sculk delay is shorter than the quiet limit on purpose, so it has time to act on the sculk creatures before it sinks.
 */
@Mixin(Warden.class)
public abstract class WardenTargetMixin {
   /** Ticks the Warden must have been out before it will attack other sculk creatures (25 s), and how near a player must be for it to ignore them. */
   private static final int WARDEN_SCULK_DELAY = 500;
   private static final double PLAYER_PRIORITY_RANGE = 32.0;
   /** Ticks with nothing angering it before it is allowed to sink back down (30 s, was 60 s). */
   private static final int WARDEN_QUIET_LIMIT = 600;

   @Unique
   private int breathless$quiet;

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

   @Inject(method = "tick", at = @At("TAIL"))
   private void breathless$sinkSooner(CallbackInfo ci) {
      Warden self = (Warden)(Object)this;
      if (self.level().isClientSide() || self.tickCount % 20 != 0) {
         return;
      }
      if (self.hasPose(Pose.EMERGING) || self.hasPose(Pose.DIGGING) || self.getEntityAngryAt().isPresent()) {
         this.breathless$quiet = 0;
         return;
      }
      this.breathless$quiet += 20;
      if (this.breathless$quiet >= WARDEN_QUIET_LIMIT) {
         // Lifts the dig cooldown, so the Warden's own digging behaviour takes over.
         self.getBrain().eraseMemory(MemoryModuleType.DIG_COOLDOWN);
      }
   }
}
