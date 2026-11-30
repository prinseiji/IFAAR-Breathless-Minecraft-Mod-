package com.kodari.breathless;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Advancements for the sculk organs, the Mistake, the Sarcophagus and the harder Elijah feats.
 * The simple ones (eating, crafting, picking up a Rib) are plain JSON; this class hands out the rest.
 * Listed as its own entrypoint in fabric.mod.json.
 */
public class AchievementsExtra implements ModInitializer {
   /** Parries in a row that earn "I'm Invincible!". */
   public static final int PARRY_CHAIN = 10;

   /** Players that Elijah has hit, per Elijah (so a fight with no hit can be told). */
   private static final Map<UUID, Set<UUID>> HIT = new HashMap<>();
   /** Parries in a row, per player (a hit from Elijah resets it). */
   private static final Map<UUID, Integer> CHAIN = new HashMap<>();

   /** Called by EliSummon each time a player parries. */
   public static void parried(ServerPlayer player, Entity attacker) {
      if (attacker instanceof Stagnated eli && eli.isElijah() && CHAIN.merge(player.getUUID(), 1, Integer::sum) >= PARRY_CHAIN) {
         Achievements.award(player, "im_invincible");
      }
   }

   /** Called by Stagnated right after the Hard fight's blast: whoever is still standing nearby somehow lived. */
   public static void survivedBlast(ServerLevel level, Entity blast) {
      for (Player p : level.players()) {
         if (p instanceof ServerPlayer player && player.isAlive() && !player.isSpectator() && player.distanceToSqr(blast) <= 64.0 * 64.0) {
            Achievements.award(player, "howd_you_manage_that");
         }
      }
   }

   @Override
   public void onInitialize() {
      // Elijah landing a hit on a player: that fight is no longer "no hit", and the parry chain breaks.
      ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
         if (entity instanceof ServerPlayer player && source.getEntity() instanceof Stagnated eli && eli.isElijah()) {
            HIT.computeIfAbsent(eli.getUUID(), k -> new HashSet<>()).add(player.getUUID());
            CHAIN.remove(player.getUUID());
         }
      });
      ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
         Entity killer = source.getEntity();
         if (entity instanceof ServerPlayer player && source.is(ModDamage.SLOTH_BLAST)) {
            Achievements.award(player, "blown_to_smithereens");
         }
         if (entity instanceof Mistake mistake && killer instanceof ServerPlayer slayer && mistake.ownerId() != null && mistake.ownerId().equals(slayer.getUUID())) {
            Achievements.award(slayer, "a_necessary_evil");
         }
         if (entity instanceof Stagnated eli && eli.isElijah()) {
            Set<UUID> hit = HIT.remove(eli.getUUID());
            for (Player other : eli.level().players()) {
               if (other instanceof ServerPlayer near && near.distanceToSqr(eli) <= 32.0 * 32.0) {
                  if (hit == null || !hit.contains(near.getUUID())) {
                     Achievements.award(near, "no_hit_world_record");
                  }
                  if (eli.isOnFire()) {
                     Achievements.award(near, "keep_me_on_fire");
                  }
                  if (eli.hardStage() > 0 && killer instanceof ServerPlayer) {
                     Achievements.award(near, "deicide");
                  }
               }
            }
         }
      });
   }
}
