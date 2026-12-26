package com.kodari.breathless;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The Mistake: the corrupted corpse of a baby sniffer that climbs out of the spot where you died with an Aberration on you. It holds everything you were carrying
 * and hates you for it. It cannot walk: it is half stuck in the ground and only turns to face you, and bites what comes close. Killing it drops every item. It can only be hurt while it is up: fire, lava, falls, drowning and the void cannot touch it, so your things cannot be lost to the place you died.
 * If nothing hurts it (and it hurts nothing) for NEGLECT_TICKS it burrows. Burrowed, it digs towards you (you hear it) and comes back up close to you after RETURN_DELAY_TICKS.
 * It is saved with its items, so it survives unloading and restarts. It is a Monster only for its behaviour: it never spawns by itself.
 */
public class Mistake extends Monster {
   public static final int IDLE = 0;
   public static final int HUNT = 1;
   public static final int ATTACK = 2;
   public static final int EMERGE = 3;
   public static final int BURROW = 4;
   public static final int BURROWED = 5;

   private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Mistake.class, EntityDataSerializers.INT);

   // ---- Numbers to tune. Times are ticks (20 per second) and match the clip lengths. ----
   static final double HEALTH = 40.0;
   static final double SPEED = 0.0;
   static final double FOLLOW_RANGE = 40.0;
   static final float ATTACK_DAMAGE = 5.0F;
   /** It bites when this close (blocks, centre to centre). Clip is 0.5 s and the jaws land at 0.2 s. */
   static final double ATTACK_RANGE = 3.0;
   static final int ATTACK_TICKS = 10;
   static final int HIT_AT = 4;
   static final int ATTACK_COOLDOWN = 20;
   /** Emerge clip is 2.33 s, burrow clip 1.29 s, death clip 2 s. */
   static final int EMERGE_TICKS = 47;
   static final int BURROW_TICKS = 26;
   static final int DEATH_TICKS = 40;
   /** Nothing hurt (either way) for this long and it burrows: 20 s. */
   static final int NEGLECT_TICKS = 400;
   /** Burrowed: at least this long before it comes back up (20 s), it must be within RETURN_RANGE of you to dig towards you, and it digs this many blocks per tick. */
   static final int RETURN_DELAY_TICKS = 400;
   static final double RETURN_RANGE = 80.0;
   static final double DIG_SPEED = 0.25;
   /** It comes up between these distances from you. */
   static final double EMERGE_MIN = 3.5;
   static final double EMERGE_MAX = 6.0;
   /** How many stacks it can hold (a player has 41 slots). */
   static final int LOOT_SLOTS = 64;

   private final NonNullList<ItemStack> loot = NonNullList.withSize(LOOT_SLOTS, ItemStack.EMPTY);
   private UUID ownerId;
   private int stateTicks;
   private int hitTicks = -1;
   private int cooldown;
   private int neglect;
   private int burrowedTicks;
   private int digSoundTicks;
   private int safeTicks;
   private Vec3 lastSafe;

   public Mistake(EntityType<? extends Mistake> type, Level level) {
      super(type, level);
      this.setPersistenceRequired();
   }

   public static AttributeSupplier.Builder createAttributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, HEALTH)
         .add(Attributes.MOVEMENT_SPEED, SPEED)
         .add(Attributes.FOLLOW_RANGE, FOLLOW_RANGE)
         .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
         .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
   }

   @Override
   protected void defineSynchedData(SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(STATE, IDLE);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(1, new FaceGoal());
      this.goalSelector.addGoal(3, new RandomLookAroundGoal(this));
      this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
      this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, (target, level) -> this.isQuarry(target)));
   }

   // ---- state ----

   public int getState() {
      return this.entityData.get(STATE);
   }

   private void setState(int state) {
      this.entityData.set(STATE, state);
      this.stateTicks = 0;
   }

   public float stateSeconds(float partialTick) {
      return (this.stateTicks + partialTick) / 20.0F;
   }

   public float hitSeconds(float partialTick) {
      return this.hitTicks < 0 ? -1.0F : (this.hitTicks + partialTick) / 20.0F;
   }

   @Override
   public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
      super.onSyncedDataUpdated(accessor);
      if (STATE.equals(accessor)) {
         this.stateTicks = 0;
      }
   }

   @Override
   public void handleEntityEvent(byte id) {
      if (id == 2) {
         this.hitTicks = 0;
      }
      super.handleEntityEvent(id);
   }

   private boolean locked() {
      int s = this.getState();
      return s == EMERGE || s == BURROW || s == BURROWED;
   }

   // ---- who it hates ----

   public UUID ownerId() {
      return this.ownerId;
   }

   public void setOwner(UUID owner) {
      this.ownerId = owner;
   }

   /** Starts the emerge clip (used when it is made by a death). */
   public void beginEmerging() {
      this.setState(EMERGE);
   }

   /** Puts what the player was carrying into it. Anything that does not fit is dropped where it stands. */
   public void fill(List<ItemStack> stacks) {
      int slot = 0;
      for (ItemStack stack : stacks) {
         if (stack.isEmpty()) {
            continue;
         }
         if (slot < LOOT_SLOTS) {
            this.loot.set(slot++, stack);
         } else if (this.level() instanceof ServerLevel level) {
            Containers.dropItemStack(level, this.getX(), this.getY(), this.getZ(), stack);
         }
      }
   }

   private boolean isQuarry(LivingEntity target) {
      if (!(target instanceof ServerPlayer player) || !player.isAlive() || player.isCreative() || player.isSpectator()) {
         return false;
      }
      return this.ownerId == null || this.ownerId.equals(player.getUUID());
   }

   private ServerPlayer findQuarry(ServerLevel level) {
      if (this.ownerId != null) {
         Player owner = level.getPlayerByUUID(this.ownerId);
         return owner instanceof ServerPlayer player && this.isQuarry(player) ? player : null;
      }
      Player nearest = level.getNearestPlayer(this, RETURN_RANGE);
      return nearest instanceof ServerPlayer player && this.isQuarry(player) ? player : null;
   }

   /** It should never be picked as an enemy by other mobs (the Stagnated would otherwise attack it). */
   public boolean canBeSeenAsEnemy() {
      return false;
   }

   @Override
   public boolean isPickable() {
      return this.getState() != BURROWED && super.isPickable();
   }

   @Override
   public boolean isPushable() {
      return !this.locked();
   }

   @Override
   public boolean fireImmune() {
      return true;
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      return false;
   }

   // ---- damage ----

   @Override
   public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
      if (this.locked() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
         return false;
      }
      if (source.is(DamageTypeTags.IS_FIRE) || source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL)
            || source.is(DamageTypes.CRAMMING)) {
         return false;
      }
      boolean hurt = super.hurtServer(level, source, amount);
      if (hurt) {
         this.neglect = 0;
      }
      return hurt;
   }

   // ---- the brain ----

   @Override
   public void tick() {
      super.tick();
      this.stateTicks++;
      if (this.hitTicks >= 0 && ++this.hitTicks > 20) {
         this.hitTicks = -1;
      }
      if (!(this.level() instanceof ServerLevel level) || !this.isAlive()) {
         return;
      }
      if (this.cooldown > 0) {
         this.cooldown--;
      }
      switch (this.getState()) {
         case EMERGE -> this.tickEmerge(level);
         case BURROW -> this.tickBurrow(level);
         case BURROWED -> this.tickBurrowed(level);
         case ATTACK -> this.tickAttack(level);
         default -> this.tickAlive(level);
      }
      this.keepSafe();
   }

   private void freeze() {
      this.getNavigation().stop();
      Vec3 v = this.getDeltaMovement();
      this.setDeltaMovement(0.0, v.y, 0.0);
   }

   private void tickEmerge(ServerLevel level) {
      this.freeze();
      if (this.stateTicks % 2 == 0 && this.stateTicks < EMERGE_TICKS - 6) {
         this.groundParticles(level, 8);
      }
      if (this.stateTicks >= EMERGE_TICKS) {
         this.neglect = 0;
         this.setState(HUNT);
      }
   }

   private void tickBurrow(ServerLevel level) {
      this.freeze();
      this.setTarget(null);
      if (this.stateTicks % 2 == 0) {
         this.groundParticles(level, 8);
      }
      if (this.stateTicks >= BURROW_TICKS) {
         this.goUnderground();
      }
   }

   private void goUnderground() {
      this.burrowedTicks = 0;
      this.digSoundTicks = 20;
      this.setInvisible(true);
      this.noPhysics = true;
      this.setNoGravity(true);
      this.setDeltaMovement(Vec3.ZERO);
      this.setState(BURROWED);
   }

   private void tickBurrowed(ServerLevel level) {
      this.setTarget(null);
      this.setDeltaMovement(Vec3.ZERO);
      this.noPhysics = true;
      this.burrowedTicks++;
      ServerPlayer quarry = this.findQuarry(level);
      if (quarry == null) {
         return;
      }
      double dx = quarry.getX() - this.getX();
      double dz = quarry.getZ() - this.getZ();
      double dist = Math.sqrt(dx * dx + dz * dz);
      if (dist > RETURN_RANGE) {
         return;
      }
      if (dist > EMERGE_MAX) {
         // Digging towards you, a little under your feet. You hear it get closer.
         double step = Math.min(DIG_SPEED, dist - EMERGE_MAX);
         double nx = this.getX() + dx / dist * step;
         double nz = this.getZ() + dz / dist * step;
         double ny = this.getY() + Mth.clamp((quarry.getY() - 2.0) - this.getY(), -0.1, 0.1);
         if (level.isLoaded(BlockPos.containing(nx, ny, nz))) {
            this.setPos(nx, ny, nz);
         }
         if (this.tickCount % 2 == 0) {
            this.trailParticles(level, quarry);
         }
         if (--this.digSoundTicks <= 0) {
            SoundEvent sound = dist > 24.0 ? MistakeSounds.DIG_FAR : dist > 16.0 ? MistakeSounds.DIG_CLOSER : MistakeSounds.DIG_CLOSEST;
            float volume = dist > 24.0 ? 1.0F : 1.4F;
            level.playSound(null, this.getX(), this.getY(), this.getZ(), sound, SoundSource.HOSTILE, volume, 0.9F + this.random.nextFloat() * 0.2F);
            this.digSoundTicks = 50 + this.random.nextInt(30);
         }
      } else if (this.burrowedTicks >= RETURN_DELAY_TICKS && this.tickCount % 20 == 0) {
         this.tryEmerge(level, quarry);
      }
   }

   /** Comes up on solid ground EMERGE_MIN to EMERGE_MAX blocks from you. Tries again a second later when there is no room. */
   private void tryEmerge(ServerLevel level, ServerPlayer quarry) {
      for (int attempt = 0; attempt < 10; attempt++) {
         double angle = this.random.nextDouble() * Math.PI * 2.0;
         double radius = EMERGE_MIN + this.random.nextDouble() * (EMERGE_MAX - EMERGE_MIN);
         double x = quarry.getX() + Math.cos(angle) * radius;
         double z = quarry.getZ() + Math.sin(angle) * radius;
         Vec3 spot = findGround(level, x, quarry.getBlockY() + 4, z, 10, false);
         if (spot != null) {
            this.noPhysics = false;
            this.setNoGravity(false);
            this.setInvisible(false);
            this.setPos(spot.x, spot.y, spot.z);
            this.faceTowards(quarry);
            this.neglect = 0;
            this.lastSafe = spot;
            level.playSound(null, spot.x, spot.y, spot.z, MistakeSounds.EMERGE, SoundSource.HOSTILE, 1.6F, 1.0F);
            this.setState(EMERGE);
            return;
         }
      }
   }

   private void faceTowards(Entity target) {
      double dx = target.getX() - this.getX();
      double dz = target.getZ() - this.getZ();
      float yaw = (float) (Mth.atan2(dz, dx) * (180.0F / (float) Math.PI)) - 90.0F;
      this.setYRot(yaw);
      this.yBodyRot = yaw;
      this.yHeadRot = yaw;
   }

   private void tickAlive(ServerLevel level) {
      if (this.tickCount % 10 == 0 && this.getTarget() == null) {
         ServerPlayer quarry = this.findQuarry(level);
         if (quarry != null && this.distanceTo(quarry) < FOLLOW_RANGE) {
            this.setTarget(quarry);
         }
      }
      LivingEntity target = this.getTarget();
      int wanted = target != null && target.isAlive() ? HUNT : IDLE;
      if (this.getState() != wanted) {
         this.setState(wanted);
      }
      if (++this.neglect >= NEGLECT_TICKS) {
         this.neglect = 0;
         this.setTarget(null);
         this.getNavigation().stop();
         level.playSound(null, this.getX(), this.getY(), this.getZ(), MistakeSounds.BURROW, SoundSource.HOSTILE, 1.6F, 1.0F);
         if (this.ownerId != null && level.getPlayerByUUID(this.ownerId) instanceof ServerPlayer owner) {
            Achievements.award(owner, "run_from_your_demons");
         }
         this.setState(BURROW);
         return;
      }
      if (wanted == HUNT && this.cooldown == 0 && this.distanceTo(target) < ATTACK_RANGE) {
         this.getNavigation().stop();
         this.faceTowards(target);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), MistakeSounds.ATTACK, SoundSource.HOSTILE, 1.0F, 1.0F);
         this.setState(ATTACK);
      }
   }

   private void tickAttack(ServerLevel level) {
      this.freeze();
      LivingEntity target = this.getTarget();
      if (target != null) {
         this.getLookControl().setLookAt(target, 60.0F, 60.0F);
      }
      if (this.stateTicks == HIT_AT && target != null && target.isAlive() && this.distanceTo(target) < ATTACK_RANGE + 0.9) {
         if (target.hurtServer(level, level.damageSources().mobAttack(this), ATTACK_DAMAGE)) {
            this.neglect = 0;
         }
      }
      if (this.stateTicks >= ATTACK_TICKS) {
         this.cooldown = ATTACK_COOLDOWN;
         this.setState(HUNT);
      }
   }

   /** Dirt thrown up on the surface above it while it digs towards you, so you can see where it is heading. */
   private void trailParticles(ServerLevel level, ServerPlayer quarry) {
      BlockPos p = BlockPos.containing(this.getX(), quarry.getY() + 1.0, this.getZ());
      for (int i = 0; i < 8; i++) {
         BlockState st = level.getBlockState(p);
         if (!st.isAir() && st.getFluidState().isEmpty()) {
            double top = p.getY() + 1.0;
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, st), this.getX(), top + 0.1, this.getZ(), 6, 0.45, 0.05, 0.45, 0.06);
            if (this.random.nextInt(4) == 0) {
               level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), top + 0.2, this.getZ(), 1, 0.3, 0.1, 0.3, 0.02);
            }
            return;
         }
         p = p.below();
      }
   }

   private void groundParticles(ServerLevel level, int count) {
      BlockState below = level.getBlockState(this.blockPosition().below());
      if (below.isAir()) {
         below = Blocks.SCULK.defaultBlockState();
      }
      level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, below), this.getX(), this.getY() + 0.1, this.getZ(), count, 0.7, 0.1, 0.7, 0.05);
      if (this.random.nextInt(3) == 0) {
         level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 0.3, this.getZ(), 1, 0.5, 0.2, 0.5, 0.02);
      }
   }

   /** Void guard: remembers the last solid spot it stood on and goes back to it if it ever falls out of the world. */
   private void keepSafe() {
      if (this.locked()) {
         return;
      }
      if (this.onGround() && !this.isInLava() && !this.isInWater()) {
         if (++this.safeTicks >= 20) {
            this.safeTicks = 0;
            this.lastSafe = this.position();
         }
      }
      if (this.lastSafe != null && this.getY() < this.lastSafe.y - 48.0) {
         this.setPos(this.lastSafe.x, this.lastSafe.y, this.lastSafe.z);
         this.setDeltaMovement(Vec3.ZERO);
         this.resetFallDistance();
      }
   }

   /** Solid ground with room for it at x/z, searching downwards from startY. Dry unless wet is set (then water is fine, lava never is). */
   static Vec3 findGround(ServerLevel level, double x, int startY, double z, int depth, boolean wet) {
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(Mth.floor(x), startY, Mth.floor(z));
      for (int i = 0; i < depth + 4; i++, pos.move(0, -1, 0)) {
         if (!level.isLoaded(pos)) {
            return null;
         }
         BlockPos floor = pos.below();
         if (level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)
               && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
               && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
               && (wet ? !level.getFluidState(pos).is(net.minecraft.tags.FluidTags.LAVA) && !level.getFluidState(pos.above()).is(net.minecraft.tags.FluidTags.LAVA)
                       : level.getFluidState(pos).isEmpty() && level.getFluidState(pos.above()).isEmpty())) {
            return new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
         }
      }
      return null;
   }

   // ---- it never moves: it only turns to face you ----

   private class FaceGoal extends Goal {
      FaceGoal() {
         this.setFlags(EnumSet.of(Goal.Flag.LOOK));
      }

      @Override
      public boolean canUse() {
         LivingEntity target = Mistake.this.getTarget();
         return target != null && target.isAlive() && !Mistake.this.locked();
      }

      @Override
      public void tick() {
         LivingEntity target = Mistake.this.getTarget();
         if (target != null) {
            Mistake.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
         }
      }
   }

   /** Half stuck in the ground, it can only turn: knockback, pushing and explosions cannot move it sideways (it can still fall). */
   @Override
   public void setDeltaMovement(Vec3 movement) {
      super.setDeltaMovement(new Vec3(0.0, movement.y, 0.0));
   }

   /** Its body always faces the same way as its head, so it really turns to face you. */
   @Override
   protected BodyRotationControl createBodyControl() {
      return new BodyRotationControl(this) {
         @Override
         public void clientTick() {
            Mistake.this.yBodyRot = Mistake.this.getYRot();
            Mistake.this.yHeadRot = Mistake.this.getYRot();
         }
      };
   }

   // ---- death and saving ----

   /** A longer death than the usual second: the death clip (2 s) while it sinks into the ground. Its items are dropped when it dies, not when it finishes sinking, so they cannot be lost in between. */
   @Override
   protected void tickDeath() {
      this.deathTime++;
      if (this.level() instanceof ServerLevel dying && this.deathTime % 3 == 0 && this.deathTime > 10 && this.deathTime < DEATH_TICKS) {
         this.groundParticles(dying, 6);
      }
      if (this.deathTime >= DEATH_TICKS && !this.level().isClientSide() && !this.isRemoved()) {
         this.remove(Entity.RemovalReason.KILLED);
      }
   }

   @Override
   protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
      super.dropCustomDeathLoot(level, source, killedByPlayer);
      for (int i = 0; i < this.loot.size(); i++) {
         ItemStack stack = this.loot.get(i);
         if (!stack.isEmpty()) {
            this.spawnAtLocation(level, stack);
            this.loot.set(i, ItemStack.EMPTY);
         }
      }
   }

   /** Lets go of the held items without dropping them (used when it is removed by a command, so nothing is lost). */
   public List<ItemStack> heldItems() {
      List<ItemStack> held = new ArrayList<>();
      for (ItemStack stack : this.loot) {
         if (!stack.isEmpty()) {
            held.add(stack);
         }
      }
      return held;
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return this.locked() ? null : MistakeSounds.IDLE;
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return MistakeSounds.HURT;
   }

   @Override
   protected SoundEvent getDeathSound() {
      return MistakeSounds.DEATH;
   }

   @Override
   protected void addAdditionalSaveData(ValueOutput output) {
      super.addAdditionalSaveData(output);
      ContainerHelper.saveAllItems(output, this.loot);
      if (this.ownerId != null) {
         output.putString("Owner", this.ownerId.toString());
      }
      output.putInt("Neglect", this.neglect);
      output.putInt("Burrowed", this.burrowedTicks);
      // Mid-clip states are saved as what they lead to.
      int state = this.getState();
      output.putInt("MistakeState", state == BURROW ? BURROWED : state == EMERGE || state == ATTACK ? HUNT : state);
   }

   @Override
   protected void readAdditionalSaveData(ValueInput input) {
      super.readAdditionalSaveData(input);
      ContainerHelper.loadAllItems(input, this.loot);
      String owner = input.getStringOr("Owner", "");
      try {
         this.ownerId = owner.isEmpty() ? null : UUID.fromString(owner);
      } catch (IllegalArgumentException e) {
         this.ownerId = null;
      }
      this.neglect = input.getIntOr("Neglect", 0);
      this.burrowedTicks = input.getIntOr("Burrowed", 0);
      int state = input.getIntOr("MistakeState", IDLE);
      this.entityData.set(STATE, state);
      if (state == BURROWED) {
         this.setInvisible(true);
         this.noPhysics = true;
         this.setNoGravity(true);
      }
   }
}
