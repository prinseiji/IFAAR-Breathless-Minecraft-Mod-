package com.kodari.breathless;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.item.v1.EnchantmentEvents;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.ShriekParticleOption;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

/**
 * The Rotting Heart and Eli's Sword. A heart that lies in fire, lava or a lit campfire is destroyed: it shrieks, the fire goes out, the ground
 * around it turns to sculk and Elijah climbs out of it. Eli's Sword makes its victims bleed (Hemorrhage) and cannot be enchanted.
 */
public final class EliSummon {
   private EliSummon() {
   }

   private static final Set<ItemEntity> HEARTS = new HashSet<>();
   private static final List<Object[]> LATER = new ArrayList<>();

   public static void init() {
      ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
         if (entity instanceof ItemEntity item && item.getItem().is(ModItems.ROTTING_HEART)) {
            HEARTS.add(item);
         }
      });
      ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
         if (entity instanceof ItemEntity item) {
            HEARTS.remove(item);
         }
      });
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         Iterator<ItemEntity> it = HEARTS.iterator();
         List<ItemEntity> burning = new ArrayList<>();
         while (it.hasNext()) {
            ItemEntity item = it.next();
            if (item.isRemoved()) {
               it.remove();
            } else if (item.tickCount % 4 == 0 && inFire(item)) {
               burning.add(item);
            }
         }
         for (ItemEntity item : burning) {
            if (item.isRemoved() || !(item.level() instanceof ServerLevel level)) {
               continue;
            }
            item.getItem().shrink(1);
            if (item.getItem().isEmpty()) {
               item.discard();
               HEARTS.remove(item);
            }
            summon(level, item.blockPosition());
         }
         // Work on a copy: a task may schedule another task (the sculk spread does), and adding to LATER while looping over it crashed the game.
         for (Object[] task : new ArrayList<>(LATER)) {
            if (--((int[])task[0])[0] <= 0) {
               LATER.remove(task);
               ((Runnable)task[1]).run();
            }
         }
      });
      // Eli's Sword: bleeding on a clean hit.
      ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
         if (!blocked && source.getEntity() instanceof LivingEntity attacker && source.getDirectEntity() == attacker && attacker.getMainHandItem().is(ModItems.ELI_SWORD)) {
            entity.addEffect(new MobEffectInstance(ModEffects.HEMORRHAGE, Tuning.HEMORRHAGE_TICKS, 0, false, false, true));
            if (attacker instanceof net.minecraft.server.level.ServerPlayer bleeder) {
               Achievements.award(bleeder, "bled_dry");
            }
         }
      });
      // Parry: blocking with Eli's Sword right as the hit lands (first PARRY_TICKS of the block) cancels it, knocks the attacker back, flashes white and freezes time for half a second.
      ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
         // Only Eli's Sword parries count toward his rage (never against the stun slam).
         if (entity instanceof net.minecraft.server.level.ServerPlayer blocker && source.getEntity() instanceof Stagnated eli && eli.isSweaty() && !eli.isStunSmash() && !eli.isRelicSwing() && !source.is(ModDamage.ELI_BARRAGE) && !source.is(ModDamage.PARRY_REFLECT) && blocker.isBlocking()) {
            int held = blocker.getTicksUsingItem();
            boolean swordBlock = blocker.getUseItem().is(ModItems.ELI_SWORD) && held <= Tuning.PARRY_TICKS && parryReady(blocker);
            if (swordBlock) {
               eli.onParried(eli.getMainHandItem().is(net.minecraft.world.item.Items.MACE));
            }
         }
         if (entity instanceof net.minecraft.server.level.ServerPlayer player && player.isBlocking() && player.getUseItem().is(ModItems.ELI_SWORD)
            && player.getTicksUsingItem() <= Tuning.PARRY_TICKS && parryReady(player) && parryable(source) && !(source.getEntity() instanceof Stagnated st && (st.isStunSmash() || st.isRelicSwing())) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
            && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)) {
            if (source.getEntity() instanceof Stagnated st && st.isSweaty()) {
               Achievements.award(player, "stop_hitting_yourself");
            }
            float after = amount * (1.0F - Math.min(20.0F, (float)player.getArmorValue()) / 25.0F);
            if (after >= player.getHealth() + player.getAbsorptionAmount()) {
               Achievements.award(player, "plus_parry");
            }
            parry(player, source);
            if (source.getEntity() != null) {
               AchievementsExtra.parried(player, source.getEntity());
            }
            reflectParried(player, source, amount);
            return false;
         }
         return true;
      });
      // Legacy: typing "give me your best" or anything with "legacy" near Elijah, before the fight is really on, asks for the old, unnerfed fight.
      net.fabricmc.fabric.api.message.v1.ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) -> {
         String text = message.signedContent().toLowerCase(java.util.Locale.ROOT);
         if (!text.contains("legacy") && !text.contains("give me your best")) {
            return;
         }
         sender.level().getServer().execute(() -> {
            ServerLevel level = (ServerLevel)sender.level();
            for (Stagnated eli : level.getEntitiesOfClass(Stagnated.class, sender.getBoundingBox().inflate(48.0))) {
               if (eli.askLegacy(level)) {
                  break;
               }
            }
         });
      });
      PARRY_COOLDOWN = net.minecraft.core.Registry.register(net.minecraft.core.registries.BuiltInRegistries.DATA_COMPONENT_TYPE, Breathless.id("parry_cooldown"),
         net.minecraft.core.component.DataComponentType.<Integer>builder().networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.VAR_INT).build());
      net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
         if (PARRY_READY.isEmpty()) {
            return;
         }
         java.util.Iterator<java.util.Map.Entry<java.util.UUID, Long>> it = PARRY_READY.entrySet().iterator();
         while (it.hasNext()) {
            java.util.Map.Entry<java.util.UUID, Long> e = it.next();
            net.minecraft.server.level.ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null) {
               it.remove();
            } else if (p.level().getGameTime() >= e.getValue()) {
               markCooldown(p, false);
               it.remove();
            }
         }
      });
      // Whatever got onto the sword anyway (an older anvil enchant, a command) is taken off again.
      net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server -> {
         if (server.getTickCount() % 20 != 0) {
            return;
         }
         for (net.minecraft.server.level.ServerPlayer player : server.getPlayerList().getPlayers()) {
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
               net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(i);
               if (stack.is(ModItems.ELI_SWORD) && stack.isEnchanted()) {
                  stack.remove(net.minecraft.core.component.DataComponents.ENCHANTMENTS);
               }
            }
         }
      });
      EnchantmentEvents.ALLOW_ENCHANTING.register((enchantment, target, context) -> target.is(ModItems.ELI_SWORD) ? TriState.FALSE : TriState.DEFAULT);
      // Ancient city chests now and then hold a heart; so do the chests of the trial chambers (the other structure that always sits down in the spore layer).
      java.util.Set<net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable>> layered = new java.util.HashSet<>();
      for (String trial : new String[] {"entrance", "corridor", "intersection", "intersection_barrel", "supply"}) {
         layered.add(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "chests/trial_chambers/" + trial)));
      }
      LootTableEvents.MODIFY.register((key, table, tableSource, registries) -> {
         if (!tableSource.isBuiltin()) {
            return;
         }
         if (key.equals(BuiltInLootTables.ANCIENT_CITY) || key.equals(BuiltInLootTables.ANCIENT_CITY_ICE_BOX)) {
            table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
               .when(LootItemRandomChanceCondition.randomChance(Tuning.HEART_CHEST_CHANCE))
               .add(LootItem.lootTableItem(ModItems.ROTTING_HEART)));
         } else if (layered.contains(key)) {
            table.withPool(LootPool.lootPool().setRolls(ConstantValue.exactly(1.0F))
               .when(LootItemRandomChanceCondition.randomChance(Tuning.HEART_LAYER_CHEST_CHANCE))
               .add(LootItem.lootTableItem(ModItems.ROTTING_HEART)));
         }
      });
   }

   /**
    * A parried hit goes back. Damage returns to whoever dealt it (Tuning.PARRY_REFLECT_MULT of it, capped), and an arrow or other projectile is turned round and sent back at whoever fired it
    * (a tick later, because the game bounces it off first). Eli's rockets come back as damage, since they are not entities.
    */
   private static void reflectParried(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.damagesource.DamageSource source, float amount) {
      if (!(player.level() instanceof ServerLevel level)) {
         return;
      }
      net.minecraft.world.entity.Entity shooter = source.getEntity();
      net.minecraft.world.entity.Entity direct = source.getDirectEntity();
      if (shooter == null) {
         return;
      }
      // Arrows, tridents, fireballs, snowballs and the like are all projectiles (this version's EntityType has no tag lookup to ask).
      boolean projectile = direct != null && direct != shooter && direct instanceof net.minecraft.world.entity.projectile.Projectile;
      if (projectile) {
         net.minecraft.world.phys.Vec3 dir = shooter.getBoundingBox().getCenter().subtract(direct.position()).normalize();
         double speed = Math.max(1.6, direct.getDeltaMovement().length());
         later(1, () -> {
            if (direct.isAlive()) {
               direct.setDeltaMovement(dir.scale(speed));
               direct.hurtMarked = true;
            }
         });
         return;
      }
      float back = Math.min(amount * Tuning.PARRY_REFLECT_MULT, Tuning.PARRY_REFLECT_CAP);
      if (back > 0.0F && shooter instanceof LivingEntity foe && foe.isAlive()) {
         foe.hurtServer(level, ModDamage.parryReflect(level, player), back);
         level.sendParticles(ParticleTypes.CRIT, foe.getX(), foe.getY() + foe.getBbHeight() * 0.6, foe.getZ(), 12, 0.3, 0.3, 0.3, 0.2);
      }
   }

   /** Marks the sword while it recovers from a parry; the item model flickers while it is there. Not saved. */
   public static net.minecraft.core.component.DataComponentType<Integer> PARRY_COOLDOWN;
   private static final java.util.Map<java.util.UUID, Long> PARRY_READY = new java.util.HashMap<>();

   private static boolean parryReady(net.minecraft.server.level.ServerPlayer player) {
      Long at = PARRY_READY.get(player.getUUID());
      return at == null || player.level().getGameTime() >= at;
   }

   private static void markCooldown(net.minecraft.server.level.ServerPlayer player, boolean on) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         net.minecraft.world.item.ItemStack stack = player.getInventory().getItem(i);
         if (stack.is(ModItems.ELI_SWORD)) {
            if (on) {
               stack.set(PARRY_COOLDOWN, 1);
            } else {
               stack.remove(PARRY_COOLDOWN);
            }
         }
      }
   }

   /** What can be parried: nearly any blow, burst or fall; not the slow, constant kinds (poison, wither, fire, drowning, cold, hunger and the like). */
   private static boolean parryable(net.minecraft.world.damagesource.DamageSource source) {
      return !source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && !source.is(net.minecraft.tags.DamageTypeTags.IS_DROWNING) && !source.is(net.minecraft.tags.DamageTypeTags.IS_FREEZING)
         && !source.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) && !source.is(net.minecraft.world.damagesource.DamageTypes.WITHER) && !source.is(net.minecraft.world.damagesource.DamageTypes.STARVE)
         && !source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL) && !source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING) && !source.is(net.minecraft.world.damagesource.DamageTypes.DRY_OUT)
         && !source.is(ModDamage.PARRY_REFLECT);
   }

   /** A slow drag along the ground: the speed fades out, the height is never raised, and the block under the feet kicks up as it goes. */
   private static void slide(net.minecraft.world.entity.Entity mover, double dirX, double dirZ, double speed, int ticks, int step, int delay) {
      later(step == 0 ? delay : 1, () -> {
         if (!mover.isAlive() || !(mover.level() instanceof ServerLevel level)) {
            return;
         }
         double v = speed * (1.0 - (double)step / ticks);
         net.minecraft.world.phys.Vec3 m = mover.getDeltaMovement();
         mover.setDeltaMovement(dirX * v, Math.min(0.0, m.y), dirZ * v);
         mover.hurtMarked = true;
         if (mover.onGround()) {
            BlockState under = level.getBlockState(mover.blockPosition().below());
            if (!under.isAir()) {
               level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), mover.getX(), mover.getY() + 0.15, mover.getZ(), 14, 0.35, 0.08, 0.35, 0.09);
            }
         }
         if (step + 1 < ticks) {
            slide(mover, dirX, dirZ, speed, ticks, step + 1, 0);
         }
      });
   }

   private static void parry(net.minecraft.server.level.ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
      net.minecraft.world.entity.Entity attacker = source.getEntity();
      PARRY_READY.put(player.getUUID(), player.level().getGameTime() + Tuning.PARRY_COOLDOWN_TICKS);
      markCooldown(player, true);
      // The vanilla cooldown too, like a shield: the sword cannot be raised again until it ends.
      for (net.minecraft.world.InteractionHand hand : net.minecraft.world.InteractionHand.values()) {
         if (player.getItemInHand(hand).is(ModItems.ELI_SWORD)) {
            player.getCooldowns().addCooldown(player.getItemInHand(hand), Tuning.PARRY_COOLDOWN_TICKS);
         }
      }
      ServerLevel level = (ServerLevel)player.level();
      level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.PARRY, SoundSource.PLAYERS, 1.6F, 1.0F);
      level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getEyeY(), player.getZ(), 20, 0.4, 0.3, 0.4, 0.3);
      net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new ParryPayload());
      int delay = Tuning.PARRY_FREEZE_TICKS + 1;
      if (attacker instanceof LivingEntity victim && source.getDirectEntity() == attacker) {
         // A melee blow: the attacker is dragged away along the ground and the parrier slides back a little.
         double dx = victim.getX() - player.getX();
         double dz = victim.getZ() - player.getZ();
         double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
         slide(victim, dx / dl, dz / dl, Tuning.PARRY_SLIDE_SPEED, Tuning.PARRY_SLIDE_TICKS, 0, delay);
         slide(player, -dx / dl, -dz / dl, Tuning.PARRY_RECOIL_SPEED, Tuning.PARRY_RECOIL_TICKS, 0, delay);
      } else {
         // A projectile, a blast or a fall: no one to drag, so the parrier skids the way they are facing, with a burst of dust.
         net.minecraft.world.phys.Vec3 look = player.getLookAngle();
         double lx = look.x;
         double lz = look.z;
         double ll = Math.max(0.01, Math.sqrt(lx * lx + lz * lz));
         slide(player, -lx / ll, -lz / ll, Tuning.PARRY_RECOIL_SPEED, Tuning.PARRY_RECOIL_TICKS, 0, delay);
         BlockState under = level.getBlockState(player.blockPosition().below());
         if (!under.isAir()) {
            level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, under), player.getX(), player.getY() + 0.1, player.getZ(), 24, 0.5, 0.1, 0.5, 0.08);
         }
      }
      player.invulnerableTime = Math.max(player.invulnerableTime, 10);
      net.minecraft.server.ServerTickRateManager rate = level.getServer().tickRateManager();
      if (!rate.isFrozen()) {
         rate.setFrozen(true);
         later(Tuning.PARRY_FREEZE_TICKS, () -> rate.setFrozen(false));
      }
   }

   /** Natural ground only: the sculk never eats a player's builds. */
   public static boolean natural(BlockState state) {
      return state.is(BlockTags.BASE_STONE_OVERWORLD) || state.is(BlockTags.DIRT) || state.is(BlockTags.SAND) || state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY)
         || state.is(Blocks.TUFF) || state.is(Blocks.DEEPSLATE) || state.is(Blocks.MUD) || state.is(Blocks.GRASS_BLOCK);
   }

   /** A splotch of this many sculk blocks on the natural ground around a spot, nearest first. */
   public static void splotch(ServerLevel level, BlockPos center, int count) {
      java.util.List<BlockPos> spots = new ArrayList<>();
      int r = 5;
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            for (int dy = 2; dy >= -3; dy--) {
               BlockPos p = center.offset(dx, dy, dz);
               BlockState here = level.getBlockState(p);
               if ((here.isAir() || here.canBeReplaced()) && natural(level.getBlockState(p.below()))) {
                  spots.add(p.below());
                  break;
               }
            }
         }
      }
      // Each spot gets its random nudge once, before sorting. (Drawing a new random number inside the comparator gave the sort a different answer for the same pair
      // every time it asked, which makes Java's sort throw "Comparison method violates its general contract!" once there are more than about 30 spots.)
      java.util.Map<BlockPos, Double> rank = new java.util.HashMap<>();
      for (BlockPos spot : spots) {
         rank.put(spot, spot.distSqr(center) + level.getRandom().nextDouble() * 3.0);
      }
      spots.sort(java.util.Comparator.comparingDouble(spot -> rank.get(spot)));
      for (int i = 0; i < Math.min(count, spots.size()); i++) {
         level.setBlock(spots.get(i), Blocks.SCULK.defaultBlockState(), 3);
      }
   }

   private static boolean inFire(ItemEntity item) {
      ServerLevel level = (ServerLevel)item.level();
      BlockPos pos = item.blockPosition();
      BlockState state = level.getBlockState(pos);
      return state.is(BlockTags.FIRE) || (state.is(BlockTags.CAMPFIRES) && state.hasProperty(CampfireBlock.LIT) && state.getValue(CampfireBlock.LIT))
         || level.getFluidState(pos).is(FluidTags.LAVA) || item.isOnFire();
   }

   /** A hit-stop: the white flash on this player's screen and the whole world frozen for a few ticks. */
   public static void hitstop(net.minecraft.server.level.ServerPlayer player, int ticks) {
      if (ticks <= 0) {
         return;
      }
      net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player, new ParryPayload());
      net.minecraft.server.ServerTickRateManager rate = ((ServerLevel)player.level()).getServer().tickRateManager();
      if (!rate.isFrozen()) {
         rate.setFrozen(true);
         later(ticks, () -> rate.setFrozen(false));
      }
   }

   /** For other classes: run something after a number of server ticks. */
   public static void schedule(int ticks, Runnable run) {
      later(ticks, run);
   }

   private static void later(int ticks, Runnable run) {
      LATER.add(new Object[] {new int[] {ticks}, run});
   }

   /** The first air spot above solid ground in this column, looking a few blocks up and down from y. Null when there is none. */
   private static BlockPos groundAt(ServerLevel level, int x, int y, int z) {
      for (int dy = 3; dy >= -3; dy--) {
         BlockPos p = new BlockPos(x, y + dy, z);
         BlockState here = level.getBlockState(p);
         BlockState below = level.getBlockState(p.below());
         if ((here.isAir() || here.canBeReplaced()) && here.getFluidState().isEmpty() && !below.isAir() && !below.canBeReplaced() && below.getFluidState().isEmpty()) {
            return p;
         }
      }
      return null;
   }

   private static boolean blocked(ServerLevel level, BlockPos p) {
      return !level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(p)).isEmpty();
   }

   /**
    * A low mound of sculk heaped on top of the ground around a spot, with sensors on it and a catalyst beside it. Nothing is replaced, and nothing is put where something stands.
    * Returns the y that Elijah stands at on top of it, or -1 when there is no ground in the middle (then the caller keeps the old behaviour).
    */
   private static int mound(ServerLevel level, BlockPos pos) {
      BlockPos mid = groundAt(level, pos.getX(), pos.getY(), pos.getZ());
      if (mid == null) {
         return -1;
      }
      int r = Tuning.MOUND_RADIUS;
      int top = mid.getY();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > r) {
               continue;
            }
            BlockPos g = groundAt(level, pos.getX() + dx, mid.getY(), pos.getZ() + dz);
            if (g == null || Math.abs(g.getY() - mid.getY()) > 2) {
               continue;
            }
            int h = (int)Math.round(Tuning.MOUND_HEIGHT * (1.0 - d / (r + 1.0)));
            for (int i = 0; i < h; i++) {
               BlockPos b = g.above(i);
               BlockState st = level.getBlockState(b);
               if (!(st.isAir() || st.canBeReplaced()) || !st.getFluidState().isEmpty() || blocked(level, b)) {
                  break;
               }
               level.setBlock(b, Blocks.SCULK.defaultBlockState(), 3);
               if (dx == 0 && dz == 0) {
                  top = b.getY() + 1;
               }
            }
         }
      }
      // Two sensors on the slope and a catalyst on the ground beside it.
      int[][] sensors = {{2, 1}, {-2, -1}};
      for (int[] s : sensors) {
         BlockPos g = groundAt(level, pos.getX() + s[0], mid.getY(), pos.getZ() + s[1]);
         if (g == null) {
            continue;
         }
         BlockPos on = g;
         while (level.getBlockState(on).is(Blocks.SCULK)) {
            on = on.above();
         }
         if (level.getBlockState(on).isAir() && !blocked(level, on)) {
            level.setBlock(on, Blocks.SCULK_SENSOR.defaultBlockState(), 3);
         }
      }
      BlockPos cat = groundAt(level, pos.getX() + r + 1, mid.getY(), pos.getZ() - 1);
      if (cat != null && level.getBlockState(cat).isAir() && !blocked(level, cat)) {
         level.setBlock(cat, Blocks.SCULK_CATALYST.defaultBlockState(), 3);
      }
      return top;
   }

   /** The heart bursts at this spot: shriek, put out the fire, sculk splotch, and Elijah arrives. */
   public static void summon(ServerLevel level, BlockPos pos) {
      double x = pos.getX() + 0.5;
      double y = pos.getY() + 0.3;
      double z = pos.getZ() + 0.5;
      level.playSound(null, x, y, z, ModSounds.HEART_DESTROYED, SoundSource.HOSTILE, 2.0F, 1.0F);
      level.playSound(null, x, y, z, SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 1.0F, 0.7F);
      for (int i = 0; i < 3; i++) {
         final int delay = i * 6;
         level.sendParticles(new ShriekParticleOption(delay), x, y + 0.2, z, 1, 0.0, 0.0, 0.0, 0.0);
      }
      level.sendParticles(ParticleTypes.SCULK_SOUL, x, y + 0.5, z, 50, 0.5, 0.7, 0.5, 0.05);
      level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, x, y + 0.2, z, 30, 0.8, 0.3, 0.8, 0.05);
      // Fire out.
      for (BlockPos near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
         BlockState st = level.getBlockState(near);
         if (st.is(BlockTags.FIRE)) {
            level.setBlock(near, Blocks.AIR.defaultBlockState(), 3);
         } else if (st.is(BlockTags.CAMPFIRES) && st.hasProperty(CampfireBlock.LIT) && st.getValue(CampfireBlock.LIT)) {
            level.setBlock(near, st.setValue(CampfireBlock.LIT, false), 3);
         }
      }
      // Sculk splotch.
      int r = Tuning.HEART_SPLOTCH_RADIUS;
      int surface = pos.getY();
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            if (d > r - level.getRandom().nextDouble() * 1.6) {
               continue;
            }
            for (int dy = 2; dy >= -3; dy--) {
               BlockPos p = pos.offset(dx, dy, dz);
               BlockState here = level.getBlockState(p);
               BlockState below = level.getBlockState(p.below());
               if ((here.isAir() || here.canBeReplaced()) && natural(below)) {
                  level.setBlock(p.below(), Blocks.SCULK.defaultBlockState(), 3);
                  if (dx == 0 && dz == 0) {
                     surface = p.getY();
                  }
                  break;
               }
            }
         }
      }
      // The mound he climbs out of (on top of the ground, nothing replaced).
      int moundTop = mound(level, pos);
      if (moundTop >= 0) {
         surface = moundTop;
      }
      // Elijah.
      Stagnated eli = ModEntities.STAGNATED.create(level, EntitySpawnReason.EVENT);
      if (eli == null) {
         return;
      }
      eli.snapTo(x, surface, z, level.getRandom().nextFloat() * 360.0F, 0.0F);
      eli.makeSweaty();
      // The difficulty is read once, when he is summoned: a Hard fight stays a Hard fight.
      eli.setHardFight(level.getDifficulty() == net.minecraft.world.Difficulty.HARD);
      eli.setSummoned();
      if (Tuning.SUMMON_OPENER_SLAM) {
         eli.setOpenerSlam();
      }
      level.addFreshEntity(eli);
      Achievements.awardNear(eli, 32.0, "here_burns_the_wicked");
      eli.startEmerging();
      eli.pingBoss(level, eli.bossPhase());
      level.playSound(null, x, y, z, ModSounds.ETHAN_SUMMON, SoundSource.HOSTILE, 3.0F, 1.0F);
      Component name = Component.literal("xX_ELIJ4H_Xx");
      level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("multiplayer.player.joined", name).withStyle(ChatFormatting.YELLOW), false);
      later(25, () -> level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("chat.type.text", name, "You called?"), false));
   }
}
