package com.kodari.breathless;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The sculk creatures (Stagnated and Elijah, Anathema, Carrion, Odium, Ire and the fakes, and the Warden) share three weaknesses:
 * fire and lava hurt them badly (an extra bite every 0.5 s on top of the normal burning), soul fire and soul campfires do not hurt them and heal them instead,
 * and healing turns on them: anything that would heal them (Instant Health, Regeneration, golden apples...) damages them (see SculkHealMixin), so a splash potion of healing is a weapon and Regeneration works like poison.
 * Instant Harming does not heal them: this only reverses healing.
 */
public final class SculkCreatures {
   /** Extra damage every 10 ticks while burning or in lava: this share of their maximum health (at least the minimum). Soul fire heals this share instead. */
   static final float FIRE_SHARE = 0.025F;
   static final float FIRE_MINIMUM = 2.0F;
   static final float SOUL_HEAL_SHARE = 0.03F;
   /** Healing that lands on them does this many times as much damage. */
   static final float HEAL_BACKFIRE = 1.5F;

   /** Set while this mod itself is healing one (soul fire), so that the heal is not turned into damage. */
   private static final ThreadLocal<Boolean> HEALING = ThreadLocal.withInitial(() -> false);

   private SculkCreatures() {
   }

   public static boolean is(Entity entity) {
      return entity instanceof Stagnated || entity instanceof Anathema || entity instanceof Carrion || entity instanceof Odium
         || entity instanceof OdiumHusk || entity instanceof Ire || entity instanceof Warden;
   }

   /** True while this mod is healing one on purpose (read by SculkHealMixin). */
   public static boolean isHealingOnPurpose() {
      return HEALING.get();
   }

   public static void heal(LivingEntity entity, float amount) {
      HEALING.set(true);
      try {
         entity.heal(amount);
      } finally {
         HEALING.set(false);
      }
   }

   private static boolean inSoulFire(LivingEntity e) {
      return soul(e.level().getBlockState(e.blockPosition())) || soul(e.level().getBlockState(BlockPos.containing(e.getX(), e.getEyeY(), e.getZ())));
   }

   private static boolean soul(BlockState st) {
      return st.is(Blocks.SOUL_FIRE) || (st.is(Blocks.SOUL_CAMPFIRE) && st.getValue(net.minecraft.world.level.block.CampfireBlock.LIT));
   }

   private static boolean inOrdinaryFire(LivingEntity e) {
      BlockState st = e.level().getBlockState(e.blockPosition());
      return (st.is(BlockTags.FIRE) && !st.is(Blocks.SOUL_FIRE)) || e.isInLava();
   }

   public static void init() {
      // Soul fire does no damage to them.
      ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !(source.is(DamageTypeTags.IS_FIRE) && is(entity) && inSoulFire(entity)));
      ServerTickEvents.END_SERVER_TICK.register(SculkCreatures::tick);
   }

   private static void tick(MinecraftServer server) {
      if (server.getTickCount() % 10 != 0) {
         return;
      }
      for (ServerLevel level : server.getAllLevels()) {
         for (Entity entity : level.getAllEntities()) {
            if (!(entity instanceof LivingEntity living) || !living.isAlive() || !is(living)) {
               continue;
            }
            if (inSoulFire(living)) {
               living.clearFire();
               if (living.getHealth() < living.getMaxHealth()) {
                  heal(living, Math.max(1.0F, living.getMaxHealth() * SOUL_HEAL_SHARE));
                  level.sendParticles(ParticleTypes.SOUL, living.getX(), living.getY() + living.getBbHeight() * 0.5, living.getZ(), 3, 0.3, 0.4, 0.3, 0.02);
               }
            } else if (living.isOnFire() || inOrdinaryFire(living)) {
               // The extra bite, on top of the normal burning (which ignores the short invulnerability so it keeps landing).
               living.invulnerableTime = 0;
               living.hurtServer(level, level.damageSources().magic(), Math.max(FIRE_MINIMUM, living.getMaxHealth() * FIRE_SHARE));
            }
         }
      }
   }
}
