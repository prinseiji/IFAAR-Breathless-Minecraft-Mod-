package com.kodari.breathless;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.VibrationParticleOption;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.SculkSensorBlock;
import net.minecraft.world.level.block.state.properties.SculkSensorPhase;
import net.minecraft.world.level.gameevent.EntityPositionSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.chat.Component;

/** 5-L0's puppet: a Steve with a chest cavity engulfed in sculk. Stays calm until something disturbs the layer. */
public class Stagnated extends Monster {
   /** Phase two: synced to every client (teal outline, no more voicelines, netherite). */
   private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> ENRAGED = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
   /** Synced so clients draw Elijah's own skin and spot pose. */
   private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> RAGING = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
   private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> PARRYING = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
   private static final net.minecraft.network.syncher.EntityDataAccessor<String> PREVIEW = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.STRING);
   private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> ELIJAH = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
   /** Server-side: ticks left of the enrage intro (invulnerable and busy until then). Client-side clock for the animation, -1 when not playing. */
   private int enrageTicks;
   // ---- Hard difficulty (Tuning HARD_*): Elijah, then SLOTH after the self-stab, then the adrenaline timer and the blast ----
   /** Synced stage: 0 = not a Hard fight, 1 Elijah, 2 stabbing himself, 3 SLOTH, 4 injecting, 5 the timer is running, 6 the final charge. */
   private static final net.minecraft.network.syncher.EntityDataAccessor<Integer> HARD_STAGE = net.minecraft.network.syncher.SynchedEntityData.defineId(Stagnated.class, net.minecraft.network.syncher.EntityDataSerializers.INT);
   private boolean hardFight;
   /** Ticks into the running scene (-1 = none) and which scene it is: 1 the stab, 2 the injection, 3 the charge. */
   private int hardTicks = -1;
   private int hardSeq;
   private int hardTimer;
   private boolean hardSelfHit;
   private Component hardOldName = Component.empty();
   public int enrageClock = -1;
   /** Client-side: ticks since the "spots you" pose began, -1 when idle. */
   public int spotClock = -1;
   /** Server-side: ticks left frozen in place after spotting a target. */
   private int spotTicks;
   /** Client-side: ticks since it began to climb out of the ground, -1 when not emerging. */
   public int emergeClock = -1;
   /** Server-side: ticks left of the emerge animation (immobile and untouchable until then). */
   private int emergeTicks;
   /** What this one does when it meets something: 0 none, 1 soldier (armor), 2 excavator (breaks and builds). */
   private int role;
   /** Client-side: ticks into the armoring animation, -1 when not armoring. */
   public int armoringClock = -1;
   /** Server-side: ticks left of the armoring animation. */
   private int armoringTicks;
   /** Excavator work in progress: 0 none, 1 breaking a block, 2 placing a bridge / step, 3 pillaring up. */
   private int action;
   private BlockPos actionPos;
   private int actionTicks;
   private int placed;
   /** Can it walk to its target? Refreshed every 5 ticks. Also how long it has been standing still while chasing. */
   private boolean unreachable;
   // Anti-stuck teleport: ticks spent unable to reach the target, cooldown, wind-up ticks left (-1 = none) and the spot he will appear at.
   private ServerPlayer fightTarget;
   private int tpStuck;
   private int tpIdle;
   // Stun slam burst: three slams in a row, then he is burnt out for a while.
   private boolean burstActive;
   private int burstLeft;
   private int windTotal = Tuning.SWEATY_WIND_TICKS;
   private int launchAt = Tuning.SWEATY_LAUNCH_AT;
   private int exhaustTicks;
   private int burstAge;
   /** Client: ticks left of the eye star during a burst (set by event 107, cleared by 108). */
   private int burstEyeTicks;
   private int tpCooldown;
   private int tpWind = -1;
   private net.minecraft.world.phys.Vec3 tpSpot;
   /** True if the chosen landing spot has no ground (the target is up on a pillar): he drifts down slowly after landing. */
   private boolean tpAir;
   private int stuckTicks;
   private Vec3 lastPos = Vec3.ZERO;
   /** Client-side clocks for the looping mining / placing animations, -1 when not doing it. */
   public int mineClock = -1;
   public int placeClock = -1;
   /** Where an active sculk sensor made it curious, and when it should start walking there. */
   private BlockPos investigate;
   private int investigateAt;
   private int heardCooldown;
   /** Server-side bookkeeping for the advancements and for giving up a chase. */
   private boolean armoredFlag;
   private int pillared;
   private ServerPlayer chased;
   private int chaseTicks;
   private int lostTicks;
   private boolean chaseSprinted;
   /** The way it was bridging, kept so a diagonal bridge does not flip direction every block. */
   private Direction heading;
   /** Soldier weapon: 0 none, 1 iron sword, 2 stone axe. Equipped in the main hand when it spots a target. */
   private int weapon;
   /** Soldier weapon handling (server): drawing it during the armed spot pose, stashing it after losing the target. */
   private boolean drawPending;
   private int unarmTicks;
   private boolean hadTarget;
   /** Server-side: ticks left of the axe's shield-break move. Client-side clock for the animation, -1 when not doing it. */
   private int shieldTicks;
   public int shieldClock = -1;
   /** Client-side clocks for the armed spot pose and the unarm, -1 when not doing it. */
   public int spotArmedClock = -1;
   public int unarmClock = -1;
   /** The rare diamond-armored mace variant ("sweaty"): wind-charge launch, mace smash, water-bucket clutch. */
   private boolean sweaty;
   /** Until this tick the healing he gets from the golden apple he just ate is his own and goes through (healing from anyone else still backfires, see SculkHealMixin). */
   public int ownHealingUntil;
   /** True when a Rotting Heart brought him (false = he spawned on his own). */
   private boolean summoned;
   /** A Warden that hit him: the one thing he will fight back against. */
   private LivingEntity wardenGrudge;
   public void setSummoned() {
      this.summoned = true;
   }
   private boolean geared;
   private int windTicks;
   /** Sweaty attack cycle: sword fight, swap to the mace, launch + smash/clutch, swap back. */
   private int surfaceTicks;
   /** The wind charge hop is a retreat before eating (away from the target, no smash). */
   private boolean fleeing;
   /** Sword fight: hits since the last heavy swing, ticks left of the heavy swing's wind-up, crit hop cooldown, strafe direction/ticks. */
   private int combo;
   /** Ticks left of the ordinary sword swing's wind-up (0 = not swinging). */
   private int lightWind;
   /** The coming wind-up is the Eli's Sword swing, not the axe heavy. */
   private boolean relicPlan;
   private boolean inRelic;

   public boolean isRelicSwing() {
      return this.inRelic;
   }
   private int comboWind;
   /** The mace parry: ticks since it started (-1 when not parrying), who swung the mace, and the pause before he speaks again. */
   private int maceParryTicks = -1;
   private Player maceParryFoe;
   private int maceParryTalk;
   /** The damage of the mace hit being parried, sent back to the attacker at the moment the blades meet. */
   private float maceParryBack;
   /** Ticks since his last sword hit (the sword charge, as the cooldown bar is for a player). */
   private int swordSince = 100;
   private int critCool;
   private int strafeDir = 1;
   private int strafeTicks;
   /** Axe against a long-held shield: ticks the target has kept blocking, whether he is carrying the axe for it, idle ticks with the axe out, cooldown. */
   private int blockTicks;
   private boolean axeSwap;
   private int axeIdle;
   private int axeCool;
   /** Shield: ticks it must stay up before he lowers it for the next swing. */
   private int guardHold;
   /** Shield: engaged once he has been hit twice quickly, then held up (lowered only for each swing) until a player's axe disables it. */
   private boolean engaged;
   private boolean guardUp;
   private int guardDown;
   private int guardCooldown;
   private int recentHits;
   private int hitWindow;
   /** The last player he fought, and the countdown until he leaves the "game" after winning. */
   private ServerPlayer lastPlayer;
   /** The landing spot is locked at the top of the arc (no steering after that). */
   private boolean locked;
   private double lockVx;
   private double lockVz;
   private double markX;
   private double markY;
   private double markZ;
   private BlockPos groundPos;
   private BlockPos placedPos;
   private boolean hopDone;
   private int voiceCooldown;
   private int eatTicks;
   /** Set by the client: a red "!" on the HUD whenever a heavy hit or stun slam is coming. */
   public static java.util.function.Consumer<Stagnated> warnHook;
   // Rhythm: swing and strafe in a timed pattern (1 = a swing, 0 = a strafe) instead of swinging whenever he can.
   private int[] rhythm = {1, 1, 0};
   private int rhythmStep;
   private int rhythmStrafe;
   /** The pattern is done: the next swing is the telegraphed heavy one. */
   private boolean heavyDue;
   /** The standoff after a heavy swing: ticks left, ticks since it began, and which way he circles. */
   private int standoff;
   private int standoffAge;
   private int standoffDir = 1;
   private int voiceCool;
   private static final String[] STANDOFF_TEXT_P2 = {"YOU HAVE NO IDEA HOW GOOD THIS FEELS FOR ME.", "GET BACK UP, I'M NOT DONE WITH YOU."};
   // Food: a pearl away to a safe distance, then a bite of ordinary food. A fixed number per fight.
   private int foodLeft = Tuning.ELI_FOOD;
   private int foodCool;
   private int foodWind = -1;
   private int foodEat;
   private net.minecraft.world.phys.Vec3 foodSpot;
   // Putting himself out: standing still with a bucket while he burns.
   private int burnTicks;
   private int outTicks;
   private int outCool;
   private int applesLeft = Tuning.SWEATY_APPLES;
   private int noTargetTicks;
   private int swordTicks;
   private int swordHits;
   private int swapTicks;
   private boolean swapToMace;
   private int maceStuck;
   private boolean decided;
   /** This round's launch is a stun slam: axe in hand and red glow on the way down, mace on the landing, and it breaks a raised shield. */
   private boolean stunPlan;
   /** Set when a Rotting Heart summoned him: his first heavy attack is a stun slam. */
   private boolean openerSlam;

   public void setOpenerSlam() {
      this.openerSlam = true;
   }
   /** Client-side: red glow while it is about to stun slam. */
   public boolean stunning;
   /** Client-side: orange outline while he is burnt out after a stun slam burst. */
   public boolean exhausted;

   /** The stun slam telegraph: a red outline like a spectral arrow's (client-side only, since only the client sets stunning). In phase two he also glows dark sculk teal the whole time. */
   @Override
   public boolean isCurrentlyGlowing() {
      return this.stunning || this.exhausted || this.isEnraged() || super.isCurrentlyGlowing();
   }

   @Override
   public int getTeamColor() {
      if (this.exhausted) {
         return 0xFF8C00;
      }
      if (this.stunning) {
         return 0xFF2020;
      }
      return this.isEnraged() ? 0x0F7F7A : super.getTeamColor();
   }
   private boolean diving;
   private boolean smashing;
   private boolean smashAnim;
   private boolean landed;
   private float landedFall;
   private int airTicks;
   private int clutchTicks;
   private BlockPos clutchPos;
   private boolean clutchPlaced;
   /** Client-side clocks for the sweaty moves (-1 when not doing it) and whether it is in its airborne pose. */
   public int windClock = -1;
   public int smashClock = -1;
   public int clutchClock = -1;
   public boolean flying;
   /** Client-side clocks for the shield animations (raising it, it being broken, a blocked hit), -1 when not playing. */
   public int shieldUpClock = -1;
   public int shieldDisClock = -1;
   public int shieldHitClock = -1;
   private int flyTicks;

   public Stagnated(EntityType<? extends Stagnated> type, Level level) {
      super(type, level);
      this.role = level.getRandom().nextInt(2) + 1;
      float roll = level.getRandom().nextFloat();
      this.weapon = roll < Tuning.STAGNATED_SWORD_CHANCE ? 1 : (roll < Tuning.STAGNATED_SWORD_CHANCE + Tuning.STAGNATED_AXE_CHANCE ? 2 : 0);
      // About 1 in 150 soldiers is the sweaty one (saved data overrides this when a world loads).
      if (!level.isClientSide() && this.role == 1 && level.getRandom().nextFloat() < Tuning.SWEATY_CHANCE) {
         this.sweaty = true;
         this.weapon = 0;
      }
   }

   public static AttributeSupplier.Builder createAttributes() {
      return Monster.createMonsterAttributes()
         .add(Attributes.MAX_HEALTH, Tuning.STAGNATED_HEALTH)
         .add(Attributes.MOVEMENT_SPEED, Tuning.STAGNATED_SPEED)
         .add(Attributes.ATTACK_DAMAGE, Tuning.STAGNATED_DAMAGE)
         .add(Attributes.FOLLOW_RANGE, Tuning.STAGNATED_MAX_SIGHT)
         .add(Attributes.KNOCKBACK_RESISTANCE, 0.4);
   }

   @Override
   protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
      super.defineSynchedData(builder);
      builder.define(ENRAGED, false);
      builder.define(HARD_STAGE, 0);
      builder.define(ELIJAH, false);
      builder.define(PREVIEW, "");
      builder.define(RAGING, false);
      builder.define(PARRYING, false);
   }

   /** The clip a preview dummy plays on a loop (empty = normal behavior). Set only by /breathless preview. */
   public String previewName() {
      return this.entityData.get(PREVIEW);
   }

   public void setPreview(String name) {
      this.entityData.set(PREVIEW, name);
   }

   public boolean isElijah() {
      return this.entityData.get(ELIJAH);
   }

   /** True while he holds the sword up in the rage parry (client: block pose). */
   public boolean isParrying() {
      return this.entityData.get(PARRYING);
   }

   /** True while the parry rage is on (the left eye glows red). */
   public boolean isRaging() {
      return this.entityData.get(RAGING);
   }

   public boolean isEnraged() {
      return this.entityData.get(ENRAGED);
   }

   @Override
   protected void registerGoals() {
      this.goalSelector.addGoal(0, new FloatGoal(this));
      this.goalSelector.addGoal(2, new MeleeAttackGoal(this, Tuning.STAGNATED_CHASE_MODIFIER, true));
      this.goalSelector.addGoal(3, new InvestigateGoal());
      this.goalSelector.addGoal(4, new ApproachGoal());
      this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
      this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
      // Players first (how far depends on their exposure), then anything else living that disturbs the layer.
      this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, (target, level) -> this.canSense(target)));
      this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, false, false, (target, level) -> !(target instanceof Player) && this.canSense(target)));
   }

   /** How close a target must be before the Stagnated notices it. */
   private boolean canSense(LivingEntity target) {
      if (target == this.wardenGrudge && target.isAlive()) {
         return true;
      }
      // Elijah does not lose the player he is fighting (the regular Stagnated still does): while the fight is on he keeps sensing them at any distance and height.
      if (this.isElijah() && target == this.getTarget() && target instanceof Player fighting && fighting.isAlive() && !fighting.isCreative() && !fighting.isSpectator()) {
         return true;
      }
      if (target instanceof Stagnated || target instanceof Anathema || target instanceof Carrion || target instanceof Odium || target instanceof Ire || target instanceof Warden || !target.isAlive()) {
         return false;
      }
      if (this.emergeTicks > 0 || Math.abs(target.getY() - this.getY()) > Tuning.STAGNATED_VERTICAL) {
         return false;
      }
      // Height is ignored within that reach: it is oblivious, not precise.
      double dx = target.getX() - this.getX();
      double dz = target.getZ() - this.getZ();
      double dist = Math.sqrt(dx * dx + dz * dz);
      if (target instanceof Player player) {
         if (player.isCreative() || player.isSpectator()) {
            return false;
         }
         boolean hush = Silence.silenced(player);
         if (hush && !this.isElijah() && player.isInvisible() && !this.getBoundingBox().inflate(Tuning.SILENCE_BUMP_MARGIN).intersects(player.getBoundingBox())) {
            // Silent and unseen: only bumping into him gives you away.
            return false;
         }
         double sight = Tuning.stagnatedSight(Hazard.getExposure(player), Masks.hasWorkingMask(player));
         return dist <= (player.isSprinting() && !hush ? sight * Tuning.STAGNATED_NOISE_FACTOR : sight);
      }
      if (target instanceof Zombie || target instanceof AbstractSkeleton) {
         return dist <= Tuning.STAGNATED_UNDEAD_SIGHT;
      }
      return dist <= Tuning.STAGNATED_OTHER_SIGHT;
   }

   @Override
   public void setTarget(LivingEntity target) {
      boolean first = target != null && this.getTarget() == null;
      super.setTarget(target);
      if (first && !this.level().isClientSide()) {
         if (this.unarmTicks > 0) {
            this.unarmTicks = 0;
            this.level().broadcastEntityEvent(this, (byte)73);
         }
         // A soldier with a weapon uses the longer spot pose and draws the weapon in the middle of it.
         boolean drawing = this.role == 1 && this.weapon != 0 && this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty();
         this.drawPending = drawing;
         this.spotTicks = drawing ? Tuning.STAGNATED_SPOT_ARMED_TICKS : (this.sweaty ? Tuning.SWEATY_SPOT_TICKS : Tuning.STAGNATED_SPOT_TICKS);
         this.level().broadcastEntityEvent(this, drawing ? (byte)75 : (byte)61);
         this.playSound(ModSounds.STAGNATED_SPOT, 1.2F, 1.0F);
         this.say(ModSounds.ETHAN_SPOT);
         this.placed = 0;
         this.heading = null;
         if (this.getItemBySlot(EquipmentSlot.OFFHAND).isEmpty() && this.role == 2) {
            // Held in the left hand (off-hand, so a tool adds no attack damage). It swaps between pickaxe and sculk as it works.
            this.hold(Items.IRON_PICKAXE);
            this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         }
         this.getNavigation().stop();
         if (target instanceof ServerPlayer player) {
            ServerPlayNetworking.send(player, new SpotPayload(0.0F));
            Achievements.award(player, "not_alone");
            if (this.sweaty && !this.summoned) {
               Achievements.award(player, "organic_encounter");
            }
         }
      }
   }

   /** Starts the climb-out-of-the-ground animation (used by 5-L0's spawns and the Stagnated Head). */
   public void startEmerging() {
      this.emergeTicks = Tuning.STAGNATED_EMERGE_TICKS;
      this.level().broadcastEntityEvent(this, (byte)62);
      this.playSound(ModSounds.STAGNATED_EMERGE, 1.5F, 1.0F);
   }

   @Override
   public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
      if (this.emergeTicks > 0 || ((this.enrageTicks > 0 || (this.hardTicks >= 0 && !this.hardSelfHit)) && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))) {
         return false;
      }
      // A mace attack from a player is parried with his sword: no damage at all.
      if (this.sweaty && source.getEntity() instanceof Player maceUser && source.getDirectEntity() == maceUser && maceUser.getMainHandItem().is(net.minecraft.world.item.Items.MACE) && this.exhaustTicks <= 0) {
         this.maceParry(level, maceUser, amount);
         return false;
      }
      if (this.sweaty && this.guardUp && this.exhaustTicks <= 0 && this.blocksShield(source)) {
         if (source.getEntity() instanceof LivingEntity attacker && attacker.getMainHandItem().is(net.minecraft.tags.ItemTags.AXES)) {
            // An axe breaks the shield: it goes down for a while and he cannot raise it again until the cooldown is over.
            this.dropGuard();
            this.engaged = false;
            this.recentHits = 0;
            this.guardCooldown = Tuning.SWEATY_GUARD_DISABLE_TICKS;
            // Played from the server so every nearby player hears it: the shield break plus a tool-break crack.
            this.playSound(SoundEvents.SHIELD_BREAK.value(), 1.3F, 1.0F);
            this.playSound(SoundEvents.ITEM_BREAK.value(), 1.0F, 0.9F);
            level.broadcastEntityEvent(this, (byte)83);
         } else if (this.rageTicks > 0 && this.parryWin > 0) {
            this.rageParry(level, source);
         } else {
            // The thunk of a blocked hit.
            this.playSound(SoundEvents.SHIELD_BLOCK.value(), 1.2F, 0.8F + this.random.nextFloat() * 0.4F);
            level.broadcastEntityEvent(this, (byte)84);
         }
         return false;
      }
      boolean hurt = super.hurtServer(level, source, amount * this.takenMultiplier() * (this.sweaty && source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) ? Tuning.ELI_FIRE_TAKEN : 1.0F));
      if (hurt && this.standoff > 0 && this.standoffAge >= Tuning.ELI_STANDOFF_DELAY && source.getEntity() instanceof Player) {
         // The truce is broken: back to the next pattern.
         this.endStandoff();
      }
      if (this.sweaty && hurt && source.getEntity() instanceof LivingEntity foe && !(foe instanceof Player) && !(foe instanceof Stagnated) && !(foe instanceof Warden)) {
         this.foes.put(foe, this.tickCount);
      }
      if (this.sweaty && hurt && source.getEntity() instanceof Warden warden) {
         // Ego: he hits back at a Warden, and anyone close gets to watch.
         this.wardenGrudge = warden;
         this.setTarget(warden);
         Achievements.awardNear(this, 32.0, "unstoppable_object");
      }
      if (this.sweaty && hurt && source.getEntity() instanceof Player) {
         this.hitWindow = Tuning.SWEATY_GUARD_WINDOW;
         if (++this.recentHits >= Tuning.SWEATY_GUARD_HITS && this.guardCooldown <= 0 && !this.engaged) {
            this.engaged = true;
            this.guardDown = 0;
         }
      }
      // A soldier puts its iron on the moment anything hits it (a player or a mob).
      if (hurt && this.role == 1 && !this.sweaty && this.armoringTicks <= 0 && this.getItemBySlot(EquipmentSlot.CHEST).isEmpty() && source.getEntity() instanceof LivingEntity && this.isAlive()) {
         this.armoringTicks = Tuning.STAGNATED_ARMOR_TICKS;
         this.level().broadcastEntityEvent(this, (byte)70);
      }
      return hurt;
   }

   /** True once it has put its iron on (used by the Bravery advancement). */
   public boolean isArmored() {
      return this.armoredFlag || !this.getItemBySlot(EquipmentSlot.CHEST).isEmpty();
   }

   /**
    * Follows the player it is chasing. If it cannot sense that player any more for a few seconds it gives up,
    * and a player who sprinted away gets "Run Rabbit, Run Rabbit".
    */
   private void trackChase() {
      LivingEntity target = this.getTarget();
      if (target instanceof ServerPlayer player && player.isAlive() && !player.isCreative() && !player.isSpectator()) {
         if (this.chased != player) {
            this.chased = player;
            this.chaseTicks = 0;
            this.chaseSprinted = false;
         }
         this.chaseTicks++;
         if (player.isSprinting()) {
            this.chaseSprinted = true;
         }
         if (this.spotTicks <= 0 && this.action == 0 && !this.canSense(player)) {
            if (++this.lostTicks >= Tuning.STAGNATED_GIVE_UP_TICKS) {
               if (this.chaseSprinted && this.chaseTicks >= 100) {
                  Achievements.award(player, "run_rabbit");
               }
               this.setTarget(null);
               this.getNavigation().stop();
               this.lostTicks = 0;
               this.chased = null;
            }
         } else {
            this.lostTicks = 0;
         }
      } else {
         this.chased = null;
         this.chaseTicks = 0;
         this.lostTicks = 0;
         this.chaseSprinted = false;
      }
   }

   private void putOnArmor() {
      this.armoredFlag = true;
      this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
      this.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
      this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
      this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
      for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
         this.setDropChance(slot, 0.0F);
      }
      this.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), 1.0F, 1.0F);
      this.refreshStats();
   }

   private void equipWeapon() {
      if (this.weapon == 0) {
         return;
      }
      this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(this.weapon == 2 ? Items.STONE_AXE : Items.IRON_SWORD));
      this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
      this.refreshStats();
   }

   /**
    * Damage and speed follow what it is carrying: a held weapon lowers the base damage (the weapon adds its own),
    * the armor slows it down, and the axe slows it down a little more.
    */
   private void refreshStats() {
      if (this.level().isClientSide()) {
         return;
      }
      ItemStack main = this.getItemBySlot(EquipmentSlot.MAINHAND);
      boolean armed = main.is(Items.IRON_SWORD) || main.is(Items.STONE_AXE) || main.is(Items.MACE) || main.is(Items.NETHERITE_SWORD);
      AttributeInstance damage = this.getAttribute(Attributes.ATTACK_DAMAGE);
      if (damage != null) {
         damage.setBaseValue(armed ? Tuning.STAGNATED_ARMED_BASE_DAMAGE : Tuning.STAGNATED_DAMAGE);
      }
      AttributeInstance speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
      if (speed != null) {
         slow(speed, "stagnated_armor_slow", this.isArmored() && !this.sweaty ? Tuning.STAGNATED_ARMOR_SLOW : 0.0);
         slow(speed, "stagnated_axe_slow", main.is(Items.STONE_AXE) ? Tuning.STAGNATED_AXE_SLOW : 0.0);
      }
   }

   private static void slow(AttributeInstance attribute, String name, double amount) {
      Identifier id = Breathless.id(name);
      if (amount <= 0.0) {
         attribute.removeModifier(id);
      } else {
         attribute.addOrUpdateTransientModifier(new AttributeModifier(id, -amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
      }
   }

   @Override
   protected void addAdditionalSaveData(ValueOutput output) {
      super.addAdditionalSaveData(output);
      output.putInt("StagnatedRole", this.role);
      output.putInt("StagnatedWeapon", this.weapon);
      output.putBoolean("Sweaty", this.sweaty);
      output.putBoolean("SweatyGeared", this.geared);
      output.putBoolean("SweatyEnraged", this.isEnraged());
      output.putBoolean("SweatyHard", this.hardFight);
      output.putBoolean("SweatySummoned", this.summoned);
      output.putBoolean("EliLegacy", this.legacy);
   }

   @Override
   protected void readAdditionalSaveData(ValueInput input) {
      super.readAdditionalSaveData(input);
      int saved = input.getIntOr("StagnatedRole", 0);
      // The old builder role (3) became part of the excavator.
      this.role = saved == 3 ? 2 : saved;
      this.weapon = input.getIntOr("StagnatedWeapon", 0);
      this.sweaty = input.getBooleanOr("Sweaty", false);
      this.entityData.set(ELIJAH, this.sweaty);
      this.geared = input.getBooleanOr("SweatyGeared", false);
      this.entityData.set(ENRAGED, input.getBooleanOr("SweatyEnraged", false));
      this.hardFight = input.getBooleanOr("SweatyHard", false);
      this.entityData.set(HARD_STAGE, this.hardFight ? (this.isEnraged() ? 3 : 1) : 0);
      this.summoned = input.getBooleanOr("SweatySummoned", false);
      this.legacy = input.getBooleanOr("EliLegacy", false);
      this.refreshStats();
   }

   @Override
   protected boolean isImmobile() {
      return super.isImmobile() || this.spotTicks > 0 || this.emergeTicks > 0 || this.armoringTicks > 0 || this.shieldTicks > 0 || this.unarmTicks > 0 || this.maceParryTicks >= 0 || this.action != 0 || this.windTicks > 0 || this.diving || this.swapTicks > 0 || this.eatTicks > 0 || this.enrageTicks > 0 || this.hardTicks >= 0 || this.comboWind > 0 || this.lightWind > 0 || this.parryStagger > 0 || this.xbState != XB_NONE || this.tpWind >= 0 || this.exhaustTicks > 0 || this.foodWind >= 0 || this.foodEat > 0 || this.outTicks > 0;
   }

   @Override
   public void aiStep() {
      super.aiStep();
      if (this.sweaty && !this.level().isClientSide()) {
         this.diveGravity();
      }
      if (this.swordSince < 200) {
         this.swordSince++;
      }
      if (this.pearlTicks > 0) {
         this.pearlTicks--;
      }
      if (this.burstEyeTicks > 0) {
         this.burstEyeTicks--;
         if (this.level().isClientSide() && this.isAlive()) {
            // The turning star in the left eye (it follows him, see EyeMarkParticle) and a few red sparks.
            this.level().addParticle(ModParticles.EYE_MARK, this.getX(), this.getY() + Tuning.EYE_MARK_UP, this.getZ(), this.getId(), 0.4, 0.0);
            double hr = Math.toRadians(this.getYHeadRot());
            double ex = this.getX() + Math.cos(hr) * Tuning.EYE_MARK_SIDE - Math.sin(hr) * Tuning.EYE_MARK_FORWARD;
            double ez = this.getZ() + Math.sin(hr) * Tuning.EYE_MARK_SIDE + Math.cos(hr) * Tuning.EYE_MARK_FORWARD;
            for (int i = 0; i < 2; i++) {
               this.level().addParticle(new net.minecraft.core.particles.DustParticleOptions(0xFF1010, 0.6F), ex + (this.random.nextDouble() - 0.5) * 0.06, this.getY() + Tuning.EYE_MARK_UP + (this.random.nextDouble() - 0.5) * 0.06, ez + (this.random.nextDouble() - 0.5) * 0.06, 0.0, 0.0, 0.0);
            }
         }
      }
      if (!this.level().isClientSide() && this.isAlive() && this.isElijah()) {
         // The pearl teleport is Elijah's (and SLOTH's on Hard), not the regular Stagnated's.
         this.tickTeleport((ServerLevel)this.level());
         this.burstFx((ServerLevel)this.level());
      }
      if (!this.level().isClientSide()) {
         if (this.maceParryTalk > 0) {
            this.maceParryTalk--;
         }
         if (this.maceParryTicks >= 0) {
            this.tickMaceParry((ServerLevel)this.level());
         }
      }
      if (!this.level().isClientSide() && !this.strikes.isEmpty()) {
         this.tickStrikes((ServerLevel)this.level());
      }
      if (this.level().isClientSide() && this.isRaging() && this.isAlive()) {
         // The enrage ring: ONE particle that follows him by itself while the rage lasts (see RingParticle), made here on the client.
         long now = this.level().getGameTime();
         if (now - this.ringSeen > 3) {
            this.ringSeen = now;
            this.level().addParticle(ModParticles.RAGE_RING, this.getX(), this.getY() + 0.95, this.getZ(), this.getId(), 0.0, 0.0);
         }
      }
      if (this.level().isClientSide() && this.wantsBloodWings()) {
         long now = this.level().getGameTime();
         if (now - this.wingsSeen > 3) {
            this.wingsSeen = now;
            double wy = this.getY() + 1.45;
            // Two copies of the same picture back to back (one for each side to look at), both following him.
            this.level().addParticle(ModParticles.BLOOD_WINGS, this.getX(), wy, this.getZ(), this.getId(), 0.0, 0.0);
            this.level().addParticle(ModParticles.BLOOD_WINGS, this.getX(), wy, this.getZ(), this.getId(), 1.0, 0.0);
         }
      }
      if (this.sweaty && !this.level().isClientSide() && this.xbStock > 0 && this.tickCount % 40 == 0) {
         // Anyone who just came into view gets the count too.
         this.syncStock((ServerLevel)this.level());
      }
      if (this.sweaty && !this.level().isClientSide() && this.tickCount % 10 == 0) {
         // Always, even while he climbs out: the client stops the music if the updates stop for 3 seconds.
         this.pingBoss((ServerLevel)this.level(), this.bossPhase());
      }
      if (this.sweaty && !this.level().isClientSide() && !this.rockets.isEmpty()) {
         EliRockets.tick((ServerLevel)this.level(), this, this.rockets);
      }
      if (this.level().isClientSide()) {
         if (this.emergeClock >= 0) {
            this.emergeParticles();
            if (++this.emergeClock > Tuning.STAGNATED_EMERGE_TICKS) {
               this.emergeClock = -1;
            }
         }
         if (this.armoringClock >= 0 && ++this.armoringClock > Tuning.STAGNATED_ARMOR_TICKS) {
            this.armoringClock = -1;
         }
         if (this.mineClock >= 0) {
            this.mineClock++;
         }
         if (this.placeClock >= 0) {
            this.placeClock++;
         }
         if (this.spotClock >= 0 && ++this.spotClock > (this.isElijah() ? Tuning.SWEATY_SPOT_TICKS : Tuning.STAGNATED_SPOT_TICKS)) {
            this.spotClock = -1;
         }
         if (this.shieldClock >= 0 && ++this.shieldClock > Tuning.STAGNATED_SHIELD_TICKS) {
            this.shieldClock = -1;
         }
         if (this.spotArmedClock >= 0 && ++this.spotArmedClock > Tuning.STAGNATED_SPOT_ARMED_TICKS) {
            this.spotArmedClock = -1;
         }
         if (this.unarmClock >= 0 && ++this.unarmClock > Tuning.STAGNATED_UNARM_TICKS) {
            this.unarmClock = -1;
         }
         if (this.xbKind >= 0) {
            this.xbClock++;
            // How long each clip plays: reloads, shots, the two barrage animations, the parry and the swing back (the held parry pose and the aim pose wait for the next event).
            int len = switch (this.xbKind) {
               case 0, 2 -> Tuning.XB_LOAD_TICKS;
               case 1, 3 -> Tuning.XB_FAST_LOAD_TICKS;
               case 5, 6 -> Tuning.XB_SHOT_TICKS;
               case 7 -> Tuning.BARRAGE_GROUND_LEN;
               case 8 -> Tuning.BARRAGE_AIR_LEN;
               case 9 -> this.isElijah() ? Tuning.MACE_PARRY_ANIM_TICKS * 2 + Tuning.MACE_PARRY_HOLD_TICKS : Tuning.MACE_PARRY_ANIM_TICKS;
               case 10 -> Tuning.MACE_PARRY_ANIM_TICKS;
               case 19 -> Tuning.ELI_RELIC_TOTAL;
               case 12 -> Tuning.HARD_STAB_TICKS;
               case 13 -> Tuning.HARD_ADRENALINE_TICKS;
               case 17 -> 31;
               case 18 -> 22;
               default -> 100000;
            };
            if (this.xbClock > len) {
               // A reload ends in the aim pose, a shot ends the sequence.
               this.xbKind = this.xbKind <= 3 ? 4 : -1;
               this.xbClock = this.xbKind == 4 ? 0 : -1;
            }
         }
         if (this.windClock >= 0 && ++this.windClock > Tuning.SWEATY_WIND_TICKS) {
            this.windClock = -1;
         }
         if (this.smashClock >= 0 && ++this.smashClock > Tuning.SWEATY_SMASH_TICKS) {
            this.smashClock = -1;
         }
         if (this.clutchClock >= 0 && ++this.clutchClock > Tuning.SWEATY_CLUTCH_TICKS) {
            this.clutchClock = -1;
         }
         if (this.enrageClock >= 0 && ++this.enrageClock > Tuning.SWEATY_ENRAGE_TICKS) {
            this.enrageClock = -1;
         }
         if (this.shieldUpClock >= 0 && ++this.shieldUpClock > 10) {
            this.shieldUpClock = -1;
         }
         if (this.shieldDisClock >= 0 && ++this.shieldDisClock > 10) {
            this.shieldDisClock = -1;
         }
         if (this.shieldHitClock >= 0 && ++this.shieldHitClock > 10) {
            this.shieldHitClock = -1;
         }
         if (this.flying && ++this.flyTicks > 8 && this.onGround()) {
            this.flying = false;
         }
      } else if (this.emergeTicks > 0) {
         this.emergeTicks--;
      } else {
         if (this.sweaty) {
            this.tickSweaty((ServerLevel)this.level());
         } else if (Masks.isHazardLevel(this.level()) && this.getY() >= Tuning.HAZARD_Y) {
            // Every Stagnated except Elijah withers away once it is out of the spore layer.
            if (++this.surfaceTicks > Tuning.STAGNATED_SURFACE_GRACE_TICKS && this.tickCount % 20 == 0) {
               ((ServerLevel)this.level()).sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 6, 0.3, 0.6, 0.3, 0.02);
               this.hurtServer((ServerLevel)this.level(), this.damageSources().magic(), Tuning.STAGNATED_SURFACE_DAMAGE);
            }
         } else {
            this.surfaceTicks = 0;
         }
         if (this.armoringTicks > 0) {
            this.armoringTicks--;
            if (Tuning.STAGNATED_ARMOR_TICKS - this.armoringTicks == Tuning.STAGNATED_ARMOR_EQUIP_AT) {
               this.putOnArmor();
            }
         }
         if (this.action != 0) {
            this.tickAction((ServerLevel)this.level());
         } else if (this.tickCount % 5 == 0) {
            this.refreshReach();
            this.unstick();
            if (this.role == 2) {
               this.considerAction((ServerLevel)this.level());
            }
         }
         this.trackChase();
         if (this.shieldTicks > 0) {
            this.shieldTicks--;
            this.faceTarget();
            if (Tuning.STAGNATED_SHIELD_TICKS - this.shieldTicks == Tuning.STAGNATED_SHIELD_STRIKE_AT) {
               this.shieldStrike();
            }
         }
         if (this.spotTicks > 0) {
            this.faceTarget();
         }
         if (this.heardCooldown > 0) {
            this.heardCooldown--;
         } else if (this.getTarget() == null && this.tickCount % 10 == 0) {
            this.listen((ServerLevel)this.level());
         }
         if (this.spotTicks > 0 && --this.spotTicks == 0) {
            this.playSound(ModSounds.STAGNATED_GROWL, 1.2F, 1.0F);
         }
         if (this.drawPending && Tuning.STAGNATED_SPOT_ARMED_TICKS - this.spotTicks >= Tuning.STAGNATED_DRAW_AT) {
            this.drawPending = false;
            this.equipWeapon();
            this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 1.0F, 1.0F);
         }
         // Lost or finished with its target: it puts the weapon away.
         boolean hasTarget = this.getTarget() != null;
         if (this.hadTarget && !hasTarget && this.role == 1 && !this.sweaty && this.unarmTicks <= 0 && !this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) {
            this.unarmTicks = Tuning.STAGNATED_UNARM_TICKS;
            this.getNavigation().stop();
            this.level().broadcastEntityEvent(this, (byte)76);
         }
         this.hadTarget = hasTarget;
         if (this.unarmTicks > 0) {
            this.unarmTicks--;
            if (Tuning.STAGNATED_UNARM_TICKS - this.unarmTicks == Tuning.STAGNATED_UNARM_AT) {
               this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
               this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, 0.8F);
               this.refreshStats();
            }
         }
      }
   }


   // ---------------------------------------------------------------- the sweaty variant

   public boolean isSweaty() {
      return this.sweaty;
   }

   /** For testing (/breathless sweaty): turns it into the sweaty one, it puts its gear on next tick. */
   public void makeSweaty() {
      this.role = 1;
      this.weapon = 0;
      this.sweaty = true;
      this.entityData.set(ELIJAH, true);
      this.geared = false;
   }

   private void gear() {
      // He never wears a soldier's iron: cancel it if a hit started it before his own gear went on.
      this.armoringTicks = 0;
      this.geared = true;
      this.armoredFlag = true;
      this.setItemSlot(EquipmentSlot.HEAD, this.protectedPiece(Items.DIAMOND_HELMET));
      this.setItemSlot(EquipmentSlot.CHEST, this.protectedPiece(Items.DIAMOND_CHESTPLATE));
      this.setItemSlot(EquipmentSlot.LEGS, this.protectedPiece(Items.DIAMOND_LEGGINGS));
      this.setItemSlot(EquipmentSlot.FEET, this.protectedPiece(Items.DIAMOND_BOOTS));
      this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansSword());
      for (EquipmentSlot slot : EquipmentSlot.values()) {
         this.setDropChance(slot, 0.0F);
      }
      this.setCustomName(Component.literal("xX_ELIJ4H_Xx"));
      this.setCustomNameVisible(true);
      AttributeInstance health = this.getAttribute(Attributes.MAX_HEALTH);
      if (health != null) {
         health.setBaseValue(Tuning.SWEATY_HEALTH);
      }
      this.setHealth((float)Tuning.SWEATY_HEALTH);
      this.refreshStats();
   }

   /** Items it holds for a moment (wind charge, water bucket) go in the off hand, which the renderer shows in the left hand instead of the mace. */
   private void holdTemp(net.minecraft.world.item.Item item) {
      this.setItemSlot(EquipmentSlot.OFFHAND, item == null ? ItemStack.EMPTY : new ItemStack(item));
      this.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
   }

   @Override
   public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
      if (this.sweaty) {
         this.landed = true;
         this.landedFall = (float)distance;
         return false;
      }
      return super.causeFallDamage(distance, multiplier, source);
   }

   /**
    * Breach II made real: the smash ignores part of the victim's armor. Vanilla armor takes off min(20, max(armor / 5, armor - damage / (2 + toughness / 4))) / 25
    * of the damage; with Breach the armor counts for 30% less. Returns how much more damage that is (1.0 with no armor).
    */
   private static float breachFactor(LivingEntity victim, float damage) {
      double armor = victim.getAttributeValue(Attributes.ARMOR);
      if (armor <= 0.0) {
         return 1.0F;
      }
      double toughness = victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
      double normal = 1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - damage / (2.0 + toughness / 4.0))) / 25.0;
      double weakened = armor * (1.0 - Tuning.SWEATY_BREACH);
      double breached = 1.0 - Math.min(20.0, Math.max(weakened / 5.0, weakened - damage / (2.0 + toughness / 4.0))) / 25.0;
      return (float)(breached / normal);
   }

   /**
    * The raw damage that, after the difficulty multiplier (x1.5 on Hard) and vanilla armor, does what the hit would do if the victim's armor counted for `ignore` less.
    * Worked out by searching, because armor takes off less of a bigger hit, so a simple multiplier would hit harder than intended (as on Hard). Returns the damage unchanged with no armor.
    */
   private static float ignoreArmor(ServerLevel level, LivingEntity victim, float damage, double ignore) {
      double armor = victim.getAttributeValue(Attributes.ARMOR);
      if (armor <= 0.0 || ignore <= 0.0) {
         return damage;
      }
      double toughness = victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
      double mult = level.getDifficulty() == net.minecraft.world.Difficulty.HARD ? 1.5 : 1.0;
      double y = damage * mult;
      double weak = armor * (1.0 - ignore);
      double target = y * (1.0 - Math.min(20.0, Math.max(weak / 5.0, weak - y / (2.0 + toughness / 4.0))) / 25.0);
      double lo = y;
      double hi = y * 6.0;
      for (int i = 0; i < 30; i++) {
         double mid = (lo + hi) / 2.0;
         double taken = mid * (1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - mid / (2.0 + toughness / 4.0))) / 25.0);
         if (taken < target) {
            lo = mid;
         } else {
            hi = mid;
         }
      }
      return (float)(((lo + hi) / 2.0) / mult);
   }

   /**
    * The heavy swing's floor: whatever armor the victim wears, it takes at least `share` of what the hit would do with no armor at all.
    * Light armor is unaffected (armor takes off less than the floor allows anyway), and full netherite stops feeling like a slap. Returns the raw damage to send.
    */
   private static float armorFloor(ServerLevel level, LivingEntity victim, float damage, double share) {
      double armor = victim.getAttributeValue(Attributes.ARMOR);
      if (armor <= 0.0) {
         return damage;
      }
      double toughness = victim.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
      double mult = level.getDifficulty() == net.minecraft.world.Difficulty.HARD ? 1.5 : 1.0;
      double y = damage * mult;
      double now = y * (1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - y / (2.0 + toughness / 4.0))) / 25.0);
      double target = y * share;
      if (now >= target) {
         return damage;
      }
      double lo = y;
      double hi = y * 8.0;
      for (int i = 0; i < 30; i++) {
         double mid = (lo + hi) / 2.0;
         double taken = mid * (1.0 - Math.min(20.0, Math.max(armor / 5.0, armor - mid / (2.0 + toughness / 4.0))) / 25.0);
         if (taken < target) {
            lo = mid;
         } else {
            hi = mid;
         }
      }
      return (float)(((lo + hi) / 2.0) / mult);
   }

   /** A stronger pull of gravity while he is up on a wind-charge hop, so the rise and the fall read as a launch and a drop and not a float. */
   private void diveGravity() {
      AttributeInstance gravity = this.getAttribute(Attributes.GRAVITY);
      if (gravity == null) {
         return;
      }
      Identifier id = Breathless.id("dive_gravity");
      if (this.diving && !this.isInWater()) {
         gravity.addOrUpdateTransientModifier(new AttributeModifier(id, Tuning.DIVE_GRAVITY_EXTRA, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
      } else {
         gravity.removeModifier(id);
      }
   }

   /** An armor piece with Protection II (Tuning.SWEATY_PROTECTION). */
   private ItemStack protectedPiece(net.minecraft.world.item.Item item) {
      ItemStack piece = new ItemStack(item);
      var enchants = this.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
      piece.enchant(enchants.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.PROTECTION), Tuning.SWEATY_PROTECTION);
      return piece;
   }

   /** His sword: netherite with Fire Aspect (the fire itself is applied on his hit, see doHurtTarget). */
   private ItemStack ethansSword() {
      ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
      var enchants = this.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
      sword.enchant(enchants.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT), 1);
      return sword;
   }

   /** The mace he carries and drops: Breach III, Unbreaking III, named Elijah's Mace. */
   private ItemStack ethansMace() {
      ItemStack mace = new ItemStack(Items.MACE);
      var enchants = this.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
      mace.enchant(enchants.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.BREACH), 3);
      mace.enchant(enchants.getOrThrow(net.minecraft.world.item.enchantment.Enchantments.UNBREAKING), 3);
      mace.set(net.minecraft.core.component.DataComponents.ITEM_NAME, Component.literal("Elijah's Mace"));
      return mace;
   }

   /** One voiceline at a time: skipped if he spoke less than 1.5 seconds ago. */
   private void say(SoundEvent line) {
      if (!this.sweaty || this.voiceCooldown > 0 || this.isEnraged()) {
         return;
      }
      this.voiceCooldown = 30;
      this.playSound(line, 1.6F, 1.0F);
   }

   /** The stun slam is wider than the plain smash, except in phase two where it comes often. */
   private float stunRadius() {
      return this.isEnraged() ? (float)Tuning.SWEATY_SMASH_RADIUS : (float)Tuning.SWEATY_STUN_RADIUS;
   }

   /** A phase change or a scene cuts a slam chain short: the chain is cleared whole, so no stray slam without its burnout can follow. */
   private void cancelBurst(ServerLevel level) {
      this.lightWind = 0;
      if (!this.burstActive && this.burstLeft <= 0) {
         return;
      }
      this.burstActive = false;
      this.burstLeft = 0;
      this.windTotal = Tuning.SWEATY_WIND_TICKS;
      this.launchAt = Tuning.SWEATY_LAUNCH_AT;
      this.exhaustTicks = 0;
      this.exhausted = false;
      level.broadcastEntityEvent(this, (byte)97);
   }

   /** Phase two. Called when his health would reach zero for the first time (or by /breathless enrage). */
   private void startEnrage(ServerLevel level) {
      this.startEnrage(level, false);
   }

   /** hard = the Hard fight's takeover: no golden apple and no animation of its own (the stab scene is already playing), a full health bar, no effects yet. */
   private void startEnrage(ServerLevel level, boolean hard) {
      this.abortCrossbow(level);
      this.cancelBurst(level);
      this.entityData.set(ENRAGED, true);
      if (hard) {
         this.entityData.set(HARD_STAGE, 3);
      }
      // Phase two: 5L0TH has taken over, and the name tag says so.
      this.setCustomName(Component.literal("xX_5L0TH_Xx"));
      Achievements.awardNear(this, 48.0, "rematch");
      this.pingBoss(level, this.bossPhase());
      this.setHealth(this.getMaxHealth() * (hard ? Tuning.HARD_SLOTH_HEALTH : Tuning.SWEATY_ENRAGE_HEALTH));
      this.removeAllEffects();
      this.pickUpWater(level);
      this.diving = false;
      this.windTicks = 0;
      this.swapTicks = 0;
      this.eatTicks = 0;
      this.clutchTicks = 0;
      this.stunPlan = false;
      this.fleeing = false;
      this.locked = false;
      this.decided = false;
      this.smashing = false;
      this.smashAnim = false;
      this.landed = false;
      this.engaged = false;
      this.guardUp = false;
      this.guardCooldown = 0;
      this.recentHits = 0;
      this.getNavigation().stop();
      if (hard) {
         this.holdTemp(null);
         level.broadcastEntityEvent(this, (byte)80);
      } else {
         this.holdTemp(Items.ENCHANTED_GOLDEN_APPLE);
         this.enrageTicks = Tuning.SWEATY_ENRAGE_TICKS;
         level.broadcastEntityEvent(this, (byte)80);
         level.broadcastEntityEvent(this, (byte)85);
      }
      // The vanilla totem pop (particles and sound, played on every nearby client).
      level.broadcastEntityEvent(this, (byte)35);
      if (!hard) {
         this.playSound(ModSounds.ETHAN_ENRAGED_SFX, 2.5F, 1.0F);
         this.playSound(ModSounds.ETHAN_ENRAGE, 2.0F, 1.0F);
      }
   }

   // ======================= Hard difficulty =======================

   public void setHardFight(boolean hard) {
      this.hardFight = hard;
      this.entityData.set(HARD_STAGE, hard ? 1 : 0);
   }

   public int hardStage() {
      return this.entityData.get(HARD_STAGE);
   }

   /** What the music and the bar are told: 1 and 2 on a normal fight, 11 (Elijah), 12 (SLOTH) and 13 (adrenaline, the timer) on Hard. */
   public int bossPhase() {
      int stage = this.hardStage();
      if (stage == 0) {
         return (this.isEnraged() ? 2 : 1) + (this.legacy ? 20 : 0);
      }
      return stage <= 2 ? 11 : (stage <= 4 ? 12 : 13);
   }

   /** Legacy: the old, unnerfed fight. Asked for in chat before the fight really starts (see EliSummon's chat hook). */
   private boolean legacy;

   public boolean isLegacy() {
      return this.legacy;
   }

   /** Called from the chat hook. Only before he has been hurt: while he emerges or in phase one at full health. Returns whether it took. */
   public boolean askLegacy(ServerLevel level) {
      if (!this.isElijah() || this.legacy || this.isEnraged() || this.hardStage() != 0 || this.hardFight) {
         return false;
      }
      if (!(this.emergeTicks > 0 || this.getHealth() >= this.getMaxHealth() - 0.01F)) {
         return false;
      }
      this.legacy = true;
      this.hardChat(level, "You want to see legacy? I'll give you legacy.");
      this.pingBoss(level, this.bossPhase());
      return true;
   }

   /** How much harder he hits on Hard (his sword, mace, rockets and barrage). */
   public float hardMult() {
      if (this.hardStage() == 0 && this.isElijah() && !this.legacy) {
         return Tuning.ELI_STANDARD_DAMAGE;
      }
      return switch (this.hardStage()) {
         case 1, 2 -> Tuning.HARD_P1_DAMAGE;
         case 3, 4 -> Tuning.HARD_P2_DAMAGE;
         case 5, 6 -> Tuning.HARD_P3_DAMAGE;
         default -> 1.0F;
      };
   }

   private static final String[] HARD_TEXT_STAB = {"You've outlasted your usefulness.", "I've been patient long enough.", "I will take it from here."};
   private static final String[] HARD_TEXT_START = {"The fight's between you and me now.", "You are mine now.", "Let's really start this now.", "Show me what you've got."};
   private static final String[] HARD_TEXT_RAGE = {"LET'S DIE TOGETHER", "I'M DRAGGING YOU TO HELL WITH ME.", "YOU WANT IT?! YOU COME AND GET IT."};

   /** One of SLOTH's voicelines, picked at random, with its caption for the players nearby. */
   private void hardVoice(ServerLevel level, net.minecraft.sounds.SoundEvent[] sounds, String[] texts) {
      int pick = this.random.nextInt(sounds.length);
      this.playSound(sounds[pick], 3.0F, 1.0F);
      if (texts == null) {
         return;
      }
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(this) < 48.0 * 48.0) {
            // The leading \u0001 asks the client for the plain black and white caption (see EliBoss.caption).
            ServerPlayNetworking.send(player, new CaptionPayload("\u0001" + texts[pick], 70));
         }
      }
   }

   /**
    * Anti-bug failsafe: if he cannot get to his target (no path for about 3 seconds, stuck in place, or more than 28 blocks away) he pulls out an ender pearl and
    * teleports next to it. The landing spot is always free, on solid ground, 3 to 8 blocks from the target and in its line of sight, so he never lands inside a wall
    * or behind one. If the target is sealed in where no such spot exists he does not teleport and tries again later.
    */
   private void tickTeleport(ServerLevel level) {
      if (this.tpCooldown > 0) {
         this.tpCooldown--;
      }
      LivingEntity target = this.getTarget();
      if (this.isElijah()) {
         // Insistent: the target goals drop a player who is out of their follow range, so Elijah puts the player he was fighting back as his target.
         // super.setTarget on purpose: setTarget plays the spotted pose and sound again when the target comes back from nothing.
         if (target instanceof ServerPlayer fighting && fighting.isAlive() && !fighting.isCreative() && !fighting.isSpectator()) {
            this.fightTarget = fighting;
         } else if (target == null && this.fightTarget != null) {
            ServerPlayer back = this.fightTarget;
            if (back.isAlive() && !back.isRemoved() && !back.isCreative() && !back.isSpectator() && back.level() == this.level()) {
               super.setTarget(back);
               target = back;
            } else {
               this.fightTarget = null;
            }
         }
      }
      if (this.tpWind >= 0) {
         if (target == null || !target.isAlive()) {
            this.tpWind = -1;
            return;
         }
         if (--this.tpWind < 0) {
            this.firePearlTeleport(level);
         }
         return;
      }
      if (target == null || !target.isAlive() || this.hardTicks >= 0) {
         this.tpStuck = 0;
         return;
      }
      double dist = this.distanceTo(target);
      // Time since he last attacked (a smash, a combo, the crossbow or a parry): after about 8 s of nothing he pearls to the player.
      if (this.action != 0 || this.xbState != XB_NONE || this.comboWind > 0 || this.maceParryTicks >= 0) {
         this.tpIdle = 0;
      } else if (this.tpIdle < 1000) {
         this.tpIdle++;
      }
      boolean cannotReach = (this.unreachable && dist > 2.0) || this.stuckTicks >= 80 || dist > 24.0
         || (target.getY() - this.getY() > 3.5 && dist > 2.0) || (this.tpIdle >= 160 && dist > 6.0);
      if (!cannotReach) {
         this.tpStuck = Math.max(0, this.tpStuck - 2);
         return;
      }
      int needed = this.tpIdle >= 160 ? 10 : (dist > 40.0 ? 15 : (dist > 24.0 ? 40 : 60));
      if (this.tpStuck < needed) {
         this.tpStuck++;
      }
      // The 3 s keep counting while he shoots or smashes; the windup starts as soon as he is between attacks.
      if (this.tpStuck < needed || this.tpCooldown > 0 || this.tpBusy()) {
         return;
      }
      this.tpStuck = 0;
      net.minecraft.world.phys.Vec3 spot = this.pickTeleportSpot(level, target);
      if (spot == null) {
         this.tpCooldown = 100;
         return;
      }
      this.tpSpot = spot;
      this.tpWind = 12;
      this.getNavigation().stop();
      this.playSound(net.minecraft.sounds.SoundEvents.ENDER_PEARL_THROW, 1.2F, 1.0F);
      level.broadcastEntityEvent(this, (byte)106);
   }

   /**
    * Where he lands: ground beside the target first, then in the air beside it (pillars), and as a last resort on the target's own spot, so there is nearly
    * always somewhere. Sets tpAir when the spot has no ground under it.
    */
   private net.minecraft.world.phys.Vec3 pickTeleportSpot(ServerLevel level, LivingEntity target) {
      this.tpAir = false;
      net.minecraft.world.phys.Vec3 spot = this.findTeleportSpot(level, target, true);
      if (spot == null) {
         spot = this.findTeleportSpot(level, target, false);
         this.tpAir = spot != null;
      }
      if (spot == null) {
         net.minecraft.world.phys.Vec3 own = target.position();
         if (this.spotIsFree(level, own.x, own.y, own.z, false)) {
            spot = own;
            this.tpAir = !this.spotIsFree(level, own.x, own.y, own.z, true);
         }
      }
      return spot;
   }

   /** Anything that should not be cut off by the pearl (he may keep shooting, which is not in this list). */
   private boolean tpBusy() {
      return this.spotTicks > 0 || this.emergeTicks > 0 || this.armoringTicks > 0 || this.shieldTicks > 0 || this.unarmTicks > 0 || this.maceParryTicks >= 0
         || this.action != 0 || this.windTicks > 0 || this.diving || this.swapTicks > 0 || this.eatTicks > 0 || this.enrageTicks > 0 || this.hardTicks >= 0
         || this.comboWind > 0 || this.parryStagger > 0 || this.exhaustTicks > 0 || this.foodWind >= 0 || this.foodEat > 0 || this.outTicks > 0;
   }

   private void firePearlTeleport(ServerLevel level) {
      net.minecraft.world.phys.Vec3 spot = this.tpSpot;
      this.tpSpot = null;
      this.tpCooldown = 100;
      this.tpIdle = 0;
      LivingEntity target = this.getTarget();
      if (target != null) {
         // The target has moved during the windup: look again.
         boolean oldAir = this.tpAir;
         net.minecraft.world.phys.Vec3 fresh = this.pickTeleportSpot(level, target);
         if (fresh != null) {
            spot = fresh;
         } else {
            this.tpAir = oldAir;
         }
      }
      if (spot == null || !this.spotIsFree(level, spot.x, spot.y, spot.z, !this.tpAir)) {
         // Nowhere to land: the pearl fizzles (smoke and a hiss) and he tries again soon.
         level.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 14, 0.3, 0.5, 0.3, 0.02);
         this.playSound(net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.0F);
         this.tpCooldown = 40;
         return;
      }
      level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 50, 0.4, 0.9, 0.4, 0.7);
      this.playSound(net.minecraft.sounds.SoundEvents.PLAYER_TELEPORT, 1.2F, 1.0F);
      if (!this.randomTeleport(spot.x, spot.y, spot.z, false)) {
         this.setPos(spot.x, spot.y, spot.z);
      }
      this.getNavigation().stop();
      // No shot straight out of a teleport: he lands, and the crossbow stays down for a moment so you can react.
      this.xbCool = Math.max(this.xbCool, Tuning.TP_SHOT_GRACE_TICKS);
      this.xbStockCool = Math.max(this.xbStockCool, Tuning.TP_SHOT_GRACE_TICKS);
      this.stuckTicks = 0;
      this.unreachable = false;
      if (this.tpAir) {
         this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 100, 0, false, false));
         this.fallDistance = 0.0;
      }
      level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 50, 0.4, 0.9, 0.4, 0.7);
      this.playSound(net.minecraft.sounds.SoundEvents.PLAYER_TELEPORT, 1.2F, 1.0F);
   }

   /** Room for his body, solid ground under it and no liquid. */
   private boolean spotIsFree(ServerLevel level, double x, double y, double z, boolean needGround) {
      net.minecraft.world.phys.AABB box = this.getDimensions(this.getPose()).makeBoundingBox(x, y, z);
      if (!level.noCollision(this, box)) {
         return false;
      }
      net.minecraft.core.BlockPos feet = net.minecraft.core.BlockPos.containing(x, y, z);
      net.minecraft.core.BlockPos below = feet.below();
      if (!level.getFluidState(feet).isEmpty() || !level.getFluidState(below).isEmpty()) {
         return false;
      }
      return !needGround || level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP);
   }

   /** A free spot 2 to 8 blocks from the target that has a clear line to it, nearest ring first, random within the ring. Null if there is none. */
   private net.minecraft.world.phys.Vec3 findTeleportSpot(ServerLevel level, LivingEntity target, boolean needGround) {
      net.minecraft.world.phys.Vec3 targetEye = target.getEyePosition();
      int baseY = net.minecraft.util.Mth.floor(target.getY());
      for (int radius : needGround ? new int[] {1, 2, 3, 4, 5, 6, 8} : new int[] {2, 3, 4}) {
         java.util.List<net.minecraft.world.phys.Vec3> spots = new java.util.ArrayList<>();
         for (int a = 0; a < 12; a++) {
            double angle = (a + (radius % 2) * 0.5) * (Math.PI / 6.0);
            double x = net.minecraft.util.Mth.floor(target.getX() + Math.cos(angle) * radius) + 0.5;
            double z = net.minecraft.util.Mth.floor(target.getZ() + Math.sin(angle) * radius) + 0.5;
            if (Math.hypot(x - target.getX(), z - target.getZ()) < 1.3) {
               continue;
            }
            for (int dy : needGround ? new int[] {0, 1, -1, 2, -2, 3, -3, 4, -4} : new int[] {0, -1, 1}) {
               double y = baseY + dy;
               if (!this.spotIsFree(level, x, y, z, needGround)) {
                  continue;
               }
               net.minecraft.world.phys.Vec3 eye = new net.minecraft.world.phys.Vec3(x, y + this.getEyeHeight(), z);
               boolean clear = level.clip(new net.minecraft.world.level.ClipContext(eye, targetEye, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
               if (clear) {
                  spots.add(new net.minecraft.world.phys.Vec3(x, y, z));
               }
               break;
            }
         }
         if (!spots.isEmpty()) {
            return spots.get(this.random.nextInt(spots.size()));
         }
      }
      return null;
   }

   private static final String[] BURST_TEXT_IN_P1 = {"Watch this, I'm finna lock in.", "Ready up those ender pearls."};
   private static final String[] BURST_TEXT_IN_P2 = {"*laughs*", "*laughs*"};
   private static final String[] BURST_TEXT_EX_P1 = {"Hold up... give me a sec..", "Man that was not worth it.."};
   private static final String[] BURST_TEXT_EX_P2 = {"WEAK BODY", "DAMNIT"};

   /** How much damage he takes: a bit less than normal (tanky), less again on Hard, and a lot more while he is burnt out. */
   private float takenMultiplier() {
      if (!this.sweaty) {
         return 1.0F;
      }
      float base = this.hardStage() > 0 ? Tuning.ELI_TAKEN_HARD : Tuning.ELI_TAKEN_NORMAL;
      return this.exhaustTicks > 0 ? base * Tuning.ELI_EXHAUST_TAKEN : base;
   }

   /** Phase two voices: the enraged fight, or SLOTH on Hard. */
   private boolean phaseTwoVoice() {
      return this.hardStage() > 0 ? this.hardStage() >= 3 : this.isEnraged();
   }

   /** The telegraph of a stun slam burst: the 2 s clip, the warning, the red outline and the line. The first slam launches at the end of it. */
   private void startBurst(ServerLevel level) {
      this.burstActive = true;
      this.burstLeft = Tuning.BURST_SLAMS;
      this.windTicks = Tuning.BURST_WIND_TICKS;
      this.windTotal = Tuning.BURST_WIND_TICKS;
      this.launchAt = Tuning.BURST_LAUNCH_AT;
      level.broadcastEntityEvent(this, (byte)81);
      level.broadcastEntityEvent(this, (byte)107);
      this.holdTemp(null);
      this.burstAge = 0;
      this.playSound(ModSounds.BURST_WARNING, 3.0F, 1.0F);
      if (this.phaseTwoVoice()) {
         this.hardVoice(level, ModSounds.BURST_IN_P2, null);
      } else {
         this.hardVoice(level, ModSounds.BURST_IN_P1, null);
      }
   }

   /** After each slam lands: the next one after a short crouch, or burnout after the last. */
   private void burstNext(ServerLevel level) {
      if (--this.burstLeft > 0) {
         this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
         this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
         this.stunPlan = true;
         this.windTicks = Tuning.BURST_WIND_TICKS - Tuning.BURST_FOLLOW_CLOCK;
         this.windTotal = this.windTicks;
         this.launchAt = this.windTicks - 2;
         this.getNavigation().stop();
         this.holdTemp(Items.WIND_CHARGE);
         // Between slams: no clip of its own, the usual windburst clip (77) and then the airborne pose.
         level.broadcastEntityEvent(this, (byte)97);
         level.broadcastEntityEvent(this, (byte)77);
         level.broadcastEntityEvent(this, (byte)81);
         return;
      }
      this.burstActive = false;
      this.windTotal = Tuning.SWEATY_WIND_TICKS;
      this.launchAt = Tuning.SWEATY_LAUNCH_AT;
      this.exhaustTicks = this.hardStage() > 0 ? Tuning.EXHAUST_TICKS_HARD : Tuning.EXHAUST_TICKS;
      this.getNavigation().stop();
      level.broadcastEntityEvent(this, (byte)108);
      this.playSound(ModSounds.BURST_BURNOUT, 3.0F, 1.0F);
      if (this.phaseTwoVoice()) {
         this.hardVoice(level, ModSounds.BURST_EX_P2, BURST_TEXT_EX_P2);
      } else {
         this.hardVoice(level, ModSounds.BURST_EX_P1, null);
      }
   }

   /** Burnt out: he stands still, takes extra damage and cannot parry or guard. The recovery clip plays in the last 23 ticks. */
   private void tickExhaust(ServerLevel level) {
      this.getNavigation().stop();
      this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
      this.exhaustTicks--;
      if (this.exhaustTicks == 23) {
         level.broadcastEntityEvent(this, (byte)109);
      } else if (this.exhaustTicks <= 0) {
         this.exhaustTicks = 0;
         level.broadcastEntityEvent(this, (byte)97);
         this.startSwap(false);
      }
   }

   /** The left eye during a burst: the turning mark and red sparks (same spot as the parry rage eye). */
   private void burstFx(ServerLevel level) {
      if (!this.burstActive) {
         return;
      }
      // Safety: if a burst never finishes (the dive was cancelled), end it so it cannot stay on.
      if (++this.burstAge > 400) {
         this.burstActive = false;
         this.windTotal = Tuning.SWEATY_WIND_TICKS;
         this.launchAt = Tuning.SWEATY_LAUNCH_AT;
         return;
      }

   }

   /** SLOTH glitching: error windows scattered around his body (see ErrorWindowParticle). */
   private void hardErrors(ServerLevel level, int count) {
      level.sendParticles(ModParticles.ERROR_WINDOW, this.getX(), this.getY() + 1.1, this.getZ(), count, 1.0, 0.9, 1.0, 0.0);
   }

   /** Blood at his chest: dark red dust that bursts out and falls, plus a few drops. */
   private void hardBlood(ServerLevel level, int count) {
      level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0x8A0303, 1.8F), this.getX(), this.getY() + 1.2, this.getZ(), count, 0.35, 0.45, 0.35, 0.0);
      level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, this.getX(), this.getY() + 1.2, this.getZ(), count / 6, 0.3, 0.4, 0.3, 0.1);
   }

   private void hardChat(ServerLevel level, String line) {
      level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("chat.type.text", this.isElijah() ? Component.literal("Elijah") : this.getDisplayName(), line), false);
   }

   /** Starts a scene: he drops whatever he was doing, cannot be hurt or moved, and the clients play the animation (event, 0 = none). */
   private void hardBegin(ServerLevel level, int stage, int seq, int event) {
      this.abortCrossbow(level);
      this.cancelBurst(level);
      this.dropGuard();
      this.pickUpWater(level);
      this.holdTemp(null);
      this.diving = false;
      this.windTicks = 0;
      this.swapTicks = 0;
      this.eatTicks = 0;
      this.clutchTicks = 0;
      this.stunPlan = false;
      this.fleeing = false;
      this.locked = false;
      this.decided = false;
      this.smashing = false;
      this.smashAnim = false;
      this.landed = false;
      this.engaged = false;
      this.guardCooldown = 0;
      this.recentHits = 0;
      this.maceParryTicks = -1;
      this.maceParryFoe = null;
      this.getNavigation().stop();
      level.broadcastEntityEvent(this, (byte)80);
      this.entityData.set(HARD_STAGE, stage);
      this.hardSeq = seq;
      this.hardTicks = 0;
      if (event > 0) {
         level.broadcastEntityEvent(this, (byte)event);
      }
      this.pingBoss(level, this.bossPhase());
   }

   private void hardEnd(ServerLevel level) {
      int endedSeq = this.hardSeq;
      this.hardTicks = -1;
      this.hardSeq = 0;
      if (endedSeq == 1) {
         this.hardVoice(level, ModSounds.HARD_VOICE_START, HARD_TEXT_START);
      } else if (endedSeq == 2) {
         this.hardVoice(level, ModSounds.HARD_VOICE_RAGE, HARD_TEXT_RAGE);
      }
      level.broadcastEntityEvent(this, (byte)97);
      this.refreshStats();
   }

   /** Elijah plunges the sword into himself: the hurt, the second stab, the totem, the leave notice. SLOTH is what stands up. */
   private void beginStab(ServerLevel level) {
      this.hardOldName = this.getDisplayName();
      this.hardBegin(level, 2, 1, 104);
   }

   private void beginAdrenaline(ServerLevel level) {
      this.hardBegin(level, 4, 2, 105);
   }

   private void tickHard(ServerLevel level) {
      int t = ++this.hardTicks;
      this.faceTarget();
      this.getNavigation().stop();
      if (this.hardSeq == 1) {
         switch (t) {
            case 8 -> this.hardChat(level, "Wait, what?");
            case 24 -> this.hardChat(level, "No, I didn't do that.");
            case 40 -> this.hardChat(level, "Why is my hand moving?");
            case 54 -> this.hardChat(level, "Stop. Stop it.");
            case 60 -> this.hardVoice(level, ModSounds.HARD_VOICE_STAB, HARD_TEXT_STAB);
            case Tuning.HARD_STAB_FIRST -> {
               this.playSound(ModSounds.SLOTH_STAB, 1.8F, 1.0F);
               float amount = Math.min(this.getMaxHealth() * Tuning.HARD_STAB_DAMAGE, this.getHealth() - 1.0F);
               if (amount > 0.0F) {
                  // A real hit, so the hurt sound and the red flash come with it.
                  this.hardSelfHit = true;
                  this.hurtServer(level, this.damageSources().generic(), amount);
                  this.hardSelfHit = false;
               }
               this.hardBlood(level, 36);
            }
            case Tuning.HARD_STAB_FIRST + 6 -> this.hardChat(level, "I'M NOT DOING THIS.");
            case Tuning.HARD_STAB_SECOND -> {
               this.playSound(ModSounds.SLOTH_STAB, 2.0F, 0.85F);
               this.hardBlood(level, 60);
               Component old = this.hardOldName;
               this.startEnrage(level, true);
               net.minecraft.server.players.PlayerList players = level.getServer().getPlayerList();
               players.broadcastSystemMessage(Component.literal(old.getString() + " was slain by " + this.getDisplayName().getString()), false);
               players.broadcastSystemMessage(Component.translatable("multiplayer.player.left", old).withStyle(net.minecraft.ChatFormatting.YELLOW), false);
            }
            default -> { }
         }
         if (t >= Tuning.HARD_STAB_TICKS) {
            this.hardEnd(level);
         }
      } else if (this.hardSeq == 2) {
         switch (t) {
            case Tuning.HARD_INJECT_AT -> this.playSound(ModSounds.SLOTH_INJECT, 2.0F, 1.0F);
            case Tuning.HARD_GLITCH_AT -> {
               this.playSound(ModSounds.SLOTH_GLITCH, 2.5F, 1.0F);
               // Adrenaline: stronger and faster for the rest of the fight (the vanilla effect swirl shows it).
               this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 24000, Tuning.SWEATY_STRENGTH));
               this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 24000, Tuning.SWEATY_SPEED));
               level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 40, 0.4, 0.8, 0.4, 0.08);
               // The glitch: a big burst of error windows around him.
               this.hardErrors(level, 36);
            }
            case Tuning.HARD_ARMOR_AT -> {
               this.setItemSlot(EquipmentSlot.HEAD, this.protectedPiece(Items.NETHERITE_HELMET));
               this.setItemSlot(EquipmentSlot.CHEST, this.protectedPiece(Items.NETHERITE_CHESTPLATE));
               this.setItemSlot(EquipmentSlot.LEGS, this.protectedPiece(Items.NETHERITE_LEGGINGS));
               this.setItemSlot(EquipmentSlot.FEET, this.protectedPiece(Items.NETHERITE_BOOTS));
               for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                  this.setDropChance(slot, 0.0F);
               }
               this.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.5F, 1.0F);
            }
            default -> { }
         }
         if (t >= Tuning.HARD_ADRENALINE_TICKS) {
            this.entityData.set(HARD_STAGE, 5);
            this.hardTimer = Tuning.HARD_TIMER_TICKS;
            this.hardEnd(level);
            this.pingBoss(level, this.bossPhase());
         }
      } else if (this.hardSeq == 3) {
         this.nukeMarker(level);
         if (t == 1) {
            this.playSound(ModSounds.SLOTH_GLITCH, 3.0F, 0.8F);
         }
         if (t % 8 == 0) {
            this.playSound(ModSounds.STUN_WARNING, 3.0F, 1.0F + t * 0.01F);
         }
         level.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 6, 0.5, 0.9, 0.5, 0.1);
         // The last sequence: he is swarmed by error windows.
         this.hardErrors(level, 6);
         if (t >= Tuning.HARD_CHARGE_TICKS) {
            this.detonate(level);
         }
      } else {
         this.hardEnd(level);
      }
   }

   /** Phase three: the clock runs down while the fight goes on. At zero the final charge starts. */
   private void tickTimer(ServerLevel level) {
      this.nukeMarker(level);
      if (--this.hardTimer <= 0) {
         this.hardBegin(level, 6, 3, 0);
         return;
      }
      // Error windows: one every ~2 s at the start, one every ~4 ticks at the end, and more of them at a time as the clock runs down.
      float left = Math.max(0.0F, Math.min(1.0F, this.hardTimer / (float)Tuning.HARD_TIMER_TICKS));
      int every = 4 + Math.round(36.0F * left);
      if (this.hardTimer % every == 0) {
         this.hardErrors(level, 1 + Math.round((1.0F - left) * 4.0F));
      }
      if (this.hardTimer <= 200 && this.hardTimer % 20 == 0) {
         this.playSound(ModSounds.STUN_WARNING, 2.5F, 1.0F);
      }
   }

   /** The rotating danger zone, as wide as the blast (the same marker as the stun slam). */
   private void nukeMarker(ServerLevel level) {
      if (this.tickCount % 2 == 0) {
         double reach = Tuning.HARD_NUKE_RADIUS + 64.0;
         for (net.minecraft.server.level.ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(this) < reach * reach) {
               // overrideLimiter = true: without it a player more than 32 blocks from the middle never gets the particle, so the ring vanished at its edge.
               level.sendParticles(sp, ModParticles.BLAST_MARK, true, false, this.getX(), this.getY() + 0.1, this.getZ(), 0, Tuning.HARD_NUKE_RADIUS * 1.04, 0.0, 0.0, 1.0);
            }
         }
      }
   }

   /** The timer ran out: the mass of SLOTH goes off. Everything alive in the radius dies (nothing stops it), and a patch of sculk stays behind. */
   private void detonate(ServerLevel level) {
      Vec3 c = this.position();
      double r = Tuning.HARD_NUKE_RADIUS;
      EliRockets.burst(level, this, c.add(0.0, 1.0, 0.0));
      level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y + 1.0, c.z, 8, 6.0, 1.0, 6.0, 0.0);
      level.sendParticles(ParticleTypes.SCULK_SOUL, c.x, c.y + 1.0, c.z, 200, 3.0, 1.5, 3.0, 0.2);
      level.playSound(null, c.x, c.y, c.z, SoundEvents.MACE_SMASH_GROUND_HEAVY, SoundSource.HOSTILE, 8.0F, 0.5F);
      AABB box = new AABB(c.x - r, c.y - r, c.z - r, c.x + r, c.y + r, c.z + r);
      for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, box, e -> e != this && e.isAlive() && !e.isSpectator() && !(e instanceof Player p && p.isCreative()))) {
         if (e.distanceToSqr(c) <= r * r) {
            e.hurtServer(level, ModDamage.slothBlast(level, this), 1.0E6F);
         }
      }
      AchievementsExtra.survivedBlast(level, this);
      BlockPos center = this.blockPosition();
      int ri = (int)Math.ceil(Tuning.HARD_SCULK_RADIUS);
      java.util.List<BlockPos> cols = new java.util.ArrayList<>();
      for (int dx = -ri; dx <= ri; dx++) {
         for (int dz = -ri; dz <= ri; dz++) {
            if (dx * dx + dz * dz <= ri * ri) {
               cols.add(new BlockPos(center.getX() + dx, center.getY(), center.getZ() + dz));
            }
         }
      }
      // Spreads outward from the middle, a few hundred columns a tick, so the world does not stall.
      cols.sort(java.util.Comparator.comparingInt(p -> (p.getX() - center.getX()) * (p.getX() - center.getX()) + (p.getZ() - center.getZ()) * (p.getZ() - center.getZ())));
      sculkBatch(level, cols, 0, center);
      this.discard();
   }

   private static void sculkBatch(ServerLevel level, java.util.List<BlockPos> cols, int from, BlockPos center) {
      int to = Math.min(cols.size(), from + Tuning.HARD_SCULK_PER_TICK);
      double r = Tuning.HARD_SCULK_RADIUS;
      for (int i = from; i < to; i++) {
         BlockPos col = cols.get(i);
         double dx = col.getX() - center.getX();
         double dz = col.getZ() - center.getZ();
         if (level.getRandom().nextDouble() > 1.0 - 0.55 * Math.sqrt(dx * dx + dz * dz) / r) {
            continue;
         }
         for (int y = center.getY() + 8; y >= center.getY() - 8; y--) {
            BlockPos p = new BlockPos(col.getX(), y, col.getZ());
            BlockState state = level.getBlockState(p);
            if (state.isAir()) {
               continue;
            }
            if (state.blocksMotion() && !state.hasBlockEntity() && state.getDestroySpeed(level, p) >= 0.0F && !state.is(Blocks.SCULK) && level.getBlockState(p.above()).isAir()) {
               level.setBlock(p, Blocks.SCULK.defaultBlockState(), 3);
            }
            break;
         }
      }
      if (to < cols.size()) {
         EliSummon.schedule(1, () -> sculkBatch(level, cols, to, center));
      }
   }

   /** For testing (/breathless enrage). */
   public void forceEnrage() {
      if (this.sweaty && this.geared && !this.isEnraged() && this.level() instanceof ServerLevel level) {
         this.startEnrage(level);
      }
   }

   private boolean roomAbove(int height) {
      BlockPos base = this.blockPosition();
      for (int i = 1; i <= height; i++) {
         if (!this.level().getBlockState(base.above(i)).getCollisionShape(this.level(), base.above(i)).isEmpty()) {
            return false;
         }
      }
      return true;
   }

   /** Distance from its feet to the top of the first solid block below, or -1 if nothing within 12 blocks. Sets clutchPos to the air block above it. */
   private double groundBelow() {
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(this.getBlockX(), this.getBlockY(), this.getBlockZ());
      for (int i = 0; i < 40; i++) {
         if (solid((ServerLevel)this.level(), pos)) {
            this.groundPos = pos.above().immutable();
            return this.getY() - (pos.getY() + 1.0);
         }
         pos.move(0, -1, 0);
      }
      return -1.0;
   }

   private void tickSweaty(ServerLevel level) {
      if (this.exhaustTicks > 0) {
         this.tickExhaust(level);
         return;
      }
      if (!this.geared) {
         this.gear();
      }
      if (this.voiceCooldown > 0) {
         this.voiceCooldown--;
      }
      LivingEntity target = this.getTarget();
      // The enrage intro: invulnerable and busy for the whole animation. He eats the enchanted golden apple, then the netherite goes on.
      if (this.enrageTicks > 0) {
         this.enrageTicks--;
         int at = Tuning.SWEATY_ENRAGE_TICKS - this.enrageTicks;
         this.faceTarget();
         if (at == Tuning.SWEATY_ENRAGE_EAT_DONE) {
            this.holdTemp(null);
            this.ownHealingUntil = this.tickCount + 400;
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 400, 1));
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 2400, 3));
            // Phase two: stronger and faster for the rest of the fight (the vanilla effect swirl shows it).
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.STRENGTH, 24000, Tuning.SWEATY_STRENGTH));
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, 24000, Tuning.SWEATY_SPEED));
            this.playSound(SoundEvents.PLAYER_BURP, 1.0F, 0.8F);
         }
         if (at == Tuning.SWEATY_ENRAGE_ARMOR_AT) {
            this.setItemSlot(EquipmentSlot.HEAD, this.protectedPiece(Items.NETHERITE_HELMET));
            this.setItemSlot(EquipmentSlot.CHEST, this.protectedPiece(Items.NETHERITE_CHESTPLATE));
            this.setItemSlot(EquipmentSlot.LEGS, this.protectedPiece(Items.NETHERITE_LEGGINGS));
            this.setItemSlot(EquipmentSlot.FEET, this.protectedPiece(Items.NETHERITE_BOOTS));
            for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
               this.setDropChance(slot, 0.0F);
            }
            this.playSound(SoundEvents.ARMOR_EQUIP_NETHERITE.value(), 1.5F, 1.0F);
         }
         if (this.enrageTicks == 0) {
            this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansSword());
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            this.refreshStats();
            this.swordTicks = 0;
            this.swordHits = 0;
         }
         return;
      }
      if (this.hardFight) {
         if (this.hardTicks >= 0) {
            this.tickHard(level);
            return;
         }
         if (this.hardStage() == 1 && this.getHealth() <= this.getMaxHealth() * Tuning.HARD_STAB_AT) {
            this.beginStab(level);
            return;
         }
         if (this.hardStage() == 3 && this.getHealth() <= this.getMaxHealth() * Tuning.HARD_ADRENALINE_AT) {
            this.beginAdrenaline(level);
            return;
         }
         if (this.hardStage() == 5) {
            this.tickTimer(level);
            if (this.hardTicks >= 0) {
               return;
            }
         }
      }
      if (target instanceof ServerPlayer fighting) {
         this.lastPlayer = fighting;
      }
      if (this.lastPlayer != null && (this.lastPlayer.isDeadOrDying() || !this.lastPlayer.isAlive())) {
         // He leaves after a win, right away: nothing ticks near a dead player, so a countdown would never finish.
         this.lastPlayer = null;
         if (!this.isEnraged()) {
            level.getServer().getPlayerList().broadcastSystemMessage(Component.translatable("chat.type.text", this.getDisplayName(), "gg ez"), false);
         }
         this.announceLeave(level);
         level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0, this.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
         this.discard();
         return;
      }
      // Shield: while he is in his sword phase and engaged it is up, except for a moment around each swing.
      if (this.guardCooldown > 0) {
         this.guardCooldown--;
      }
      if (this.hitWindow > 0 && --this.hitWindow == 0) {
         this.recentHits = 0;
      }
      if (this.guardUp && this.guardHold > 0) {
         this.guardHold--;
      }
      this.tickMelee(level, target);
      boolean swordPhase = this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD) && this.swapTicks <= 0 && !this.diving
         && this.windTicks <= 0 && this.eatTicks <= 0 && target != null && this.onGround();
      if (this.engaged && swordPhase && this.rageTicks <= 0) {
         if (this.guardDown > 0) {
            this.guardDown--;
         }
         boolean want = this.guardDown <= 0 && this.guardCooldown <= 0;
         if (want != this.guardUp) {
            this.setGuard(want);
         }
      } else if (this.guardUp && this.parryWin <= 0) {
         this.setGuard(false);
      }
      // Golden apple when low: stands still for the whole bite. The apples refill once the fight has been over for 10 seconds.
      if (target == null) {
         if (++this.noTargetTicks > 200) {
            this.applesLeft = Tuning.SWEATY_APPLES;
         }
      } else {
         this.noTargetTicks = 0;
      }
      if (this.eatTicks > 0) {
         this.faceTarget();
         if (--this.eatTicks % 4 == 0) {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 1.0F);
         }
         if (this.eatTicks == 0) {
            this.holdTemp(null);
            this.ownHealingUntil = this.tickCount + 100;
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 100, 1));
            this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.ABSORPTION, 2400, 0));
            this.playSound(SoundEvents.PLAYER_BURP, 0.8F, 1.0F);
         }
         return;
      }
      if (this.tickDailyLife(level, target)) {
         return;
      }
      if (target != null && this.applesLeft > 0 && this.getHealth() <= this.getMaxHealth() * Tuning.SWEATY_EAT_BELOW && this.onGround() && !this.diving
         && this.windTicks <= 0 && this.swapTicks <= 0 && this.spotTicks <= 0 && this.armoringTicks <= 0) {
         if (!this.hopDone && this.distanceTo(target) < Tuning.SWEATY_EAT_SAFE && this.roomAbove(7)) {
            // Too close to eat in peace: hop away with a wind charge first, then eat where it landed.
            this.hopDone = true;
            this.fleeing = true;
            this.windTicks = Tuning.SWEATY_WIND_TICKS;
            this.getNavigation().stop();
            this.holdTemp(Items.WIND_CHARGE);
            this.level().broadcastEntityEvent(this, (byte)77);
            return;
         }
         this.hopDone = false;
         this.applesLeft--;
         this.eatTicks = Tuning.SWEATY_EAT_TICKS;
         this.getNavigation().stop();
         this.holdTemp(Items.GOLDEN_APPLE);
         return;
      }
      if (this.tickCrossbow(level, target)) {
         return;
      }
      boolean mace = this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.MACE) || this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE);

      // The swap between the sword and the mace (reuses the unarm animation: the item changes at tick 7).
      if (this.swapTicks > 0) {
         this.swapTicks--;
         this.faceTarget();
         if (Tuning.STAGNATED_UNARM_TICKS - this.swapTicks == Tuning.STAGNATED_UNARM_AT) {
            // Going for the heavy hit: sometimes it is a stun slam (axe on the way down), more often against a raised shield.
            this.stunPlan = this.swapToMace && (this.openerSlam || this.random.nextFloat() < (this.isEnraged() ? Tuning.SWEATY_ENRAGED_STUN_CHANCE : (target instanceof Player blocker && blocker.isBlocking() ? Tuning.SWEATY_STUN_CHANCE_SHIELD : Tuning.SWEATY_STUN_CHANCE)));
            if (this.swapToMace) {
               this.openerSlam = false;
            }
            this.setItemSlot(EquipmentSlot.MAINHAND, this.swapToMace ? (this.stunPlan ? new ItemStack(Items.DIAMOND_AXE) : this.ethansMace()) : (this.axeSwap ? new ItemStack(Items.DIAMOND_AXE) : this.ethansSword()));
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, 1.0F);
            this.refreshStats();
            this.swordTicks = 0;
            this.swordHits = 0;
            this.maceStuck = 0;
         }
      } else if (!this.diving && this.windTicks <= 0 && target != null && this.onGround() && this.spotTicks <= 0 && this.armoringTicks <= 0 && this.action == 0 && !this.axeSwap && this.rageTicks <= 0) {
         if (!mace) {
            // Sword phase: fight for a while, then go for the mace.
            if (this.openerSlam || ++this.swordTicks >= (this.isEnraged() ? Tuning.SWEATY_ENRAGED_SWORD_TICKS : Tuning.SWEATY_SWORD_TICKS) || this.swordHits >= (this.isEnraged() ? Tuning.SWEATY_ENRAGED_SWORD_HITS : Tuning.SWEATY_SWORD_HITS)) {
               this.startSwap(true);
            }
         } else {
            // Mace phase: launch right away (from any distance within reach). If it cannot (low ceiling, too far), go back to the sword.
            double dx = target.getX() - this.getX();
            double dz = target.getZ() - this.getZ();
            double dist = Math.sqrt(dx * dx + dz * dz);
            if (dist <= Tuning.SWEATY_RANGE_MAX && Math.abs(target.getY() - this.getY()) < 6.0 && this.roomAbove(this.stunPlan ? 12 : 7)) {
               this.windTicks = Tuning.SWEATY_WIND_TICKS;
               this.getNavigation().stop();
               this.holdTemp(Items.WIND_CHARGE);
               this.level().broadcastEntityEvent(this, (byte)77);
               this.windTotal = Tuning.SWEATY_WIND_TICKS;
               this.launchAt = Tuning.SWEATY_LAUNCH_AT;
               if (this.stunPlan && this.random.nextFloat() < (this.hardStage() > 0 ? Tuning.BURST_CHANCE_HARD : Tuning.BURST_CHANCE)) {
                  this.startBurst(level);
               } else {
                  if (this.stunPlan) {
                     this.level().broadcastEntityEvent(this, (byte)81);
                     this.playSound(ModSounds.STUN_WARNING, 3.0F, 1.0F);
                  }
                  if (this.isEnraged()) {
                     this.sloth(this.stunPlan ? SlothLines.STUN : SlothLines.MACE);
                  } else {
                     this.say(this.stunPlan ? ModSounds.ETHAN_STUN : ModSounds.ETHAN_WIND);
                  }
               }
            } else if (++this.maceStuck >= 40) {
               this.startSwap(false);
            }
         }
      }
      if (this.windTicks > 0) {
         this.windTicks--;
         this.faceTarget();
         if (this.burstActive && this.windTotal == Tuning.BURST_WIND_TICKS && this.windTotal - this.windTicks == 14) {
            // The new clip pulls the wind charge out at 0.71 s.
            this.holdTemp(Items.WIND_CHARGE);
         }
         if (this.windTotal - this.windTicks == this.launchAt) {
            this.launch(target);
         }
      }

      if (!this.diving) {
         return;
      }
      this.airTicks++;
      this.faceTarget();
      Vec3 motion = this.getDeltaMovement();
      // A little steering toward the target on the way up and down.
      if (target != null && !this.fleeing && motion.y > 0.0 && this.airTicks > 4 && !this.landed) {
         double dx = target.getX() - this.getX();
         double dz = target.getZ() - this.getZ();
         double len = Math.sqrt(dx * dx + dz * dz);
         if (len > 0.5) {
            double hx = motion.x + dx / len * Tuning.SWEATY_STEER;
            double hz = motion.z + dz / len * Tuning.SWEATY_STEER;
            double speed = Math.sqrt(hx * hx + hz * hz);
            double cap = Math.min(Tuning.SWEATY_STEER_CAP, len / 5.0 + 0.1);
            if (speed > cap) {
               hx = hx / speed * cap;
               hz = hz / speed * cap;
            }
            this.setDeltaMovement(hx, motion.y, hz);
         }
      }
      // At the top of the arc the landing spot is locked: it works out the speed that brings it down on the target's spot of that moment.
      if (!this.locked && !this.fleeing && motion.y <= 0.0 && this.airTicks > 3 && !this.landed) {
         this.locked = true;
         double h = this.groundBelow();
         if (this.forceClutch) {
            // Straight down into the water.
            this.lockVx = 0.0;
            this.lockVz = 0.0;
            this.markY = Double.NaN;
         } else if (target != null && h >= 0.0) {
            double vy = motion.y;
            double y = h;
            int t = 0;
            while (y > 0.0 && t < 100) {
               vy = (vy - 0.08) * 0.98;
               y += vy;
               t++;
            }
            t = Math.max(t, 1);
            this.lockVx = (target.getX() - this.getX()) / t;
            this.lockVz = (target.getZ() - this.getZ()) / t;
            double sp = Math.sqrt(this.lockVx * this.lockVx + this.lockVz * this.lockVz);
            if (sp > 0.9) {
               this.lockVx *= 0.9 / sp;
               this.lockVz *= 0.9 / sp;
            }
            this.markX = this.getX() + this.lockVx * t;
            this.markZ = this.getZ() + this.lockVz * t;
            this.markY = this.getY() - h + 0.1;
         } else {
            this.lockVx = motion.x;
            this.lockVz = motion.z;
            this.markY = Double.NaN;
         }
      }
      if (this.locked && !this.landed && !this.fleeing) {
         this.setDeltaMovement(this.lockVx, this.getDeltaMovement().y, this.lockVz);
         // The stun slam shows where it is coming down: a ring of red dust on the ground, and 
         if (this.stunPlan && !Double.isNaN(this.markY)) {
            this.stunRing(level, this.markX, this.markY, this.markZ);
         }
      } else if (this.stunPlan && !this.locked && !this.landed && !this.fleeing && target != null && this.airTicks % 2 == 0) {
         // On the way up the ring already follows his target, so it never appears out of nowhere.
         double rg = target.getY();
         this.stunRing(level, target.getX(), rg + 0.1, target.getZ(), this.stunRadius(), true, target.getId());
      }
      // On the way down: the smash swing, or (with no one to smash) the water bucket clutch.
      if (motion.y < -0.2 && this.airTicks > 8 && !this.landed) {
         double ground = this.groundBelow();
         if (ground >= 0.0) {
            if (!this.decided && ground <= -motion.y * 4.2 + 1.0) {
               // Late decision: smash only if the target is under it, otherwise it is an MLG water clutch.
               this.decided = true;
               double ddx = target == null ? 99.0 : target.getX() - this.getX();
               double ddz = target == null ? 99.0 : target.getZ() - this.getZ();
               this.smashing = !this.forceClutch && target != null && !this.fleeing && Math.sqrt(ddx * ddx + ddz * ddz) <= Tuning.SWEATY_SMASH_REACH;
            }
            if (!this.decided) {
               // not close to the ground yet
            } else if (this.smashing && target != null) {
               if (!this.smashAnim && ground <= -motion.y * 3.4 + 0.5) {
                  this.smashAnim = true;
                  this.level().broadcastEntityEvent(this, (byte)78);
               }
            } else if (this.clutchTicks <= 0 && !this.clutchPlaced && ground <= -motion.y * 4.2 + 1.0) {
               this.clutchPos = this.groundPos;
               this.clutchTicks = Tuning.SWEATY_CLUTCH_TICKS;
               this.holdTemp(Items.WATER_BUCKET);
               this.say(ModSounds.ETHAN_CLUTCH);
               this.level().broadcastEntityEvent(this, (byte)79);
            }
         }
      }
      if (this.clutchTicks > 0) {
         this.clutchTicks--;
         int at = Tuning.SWEATY_CLUTCH_TICKS - this.clutchTicks;
         if (at == Tuning.SWEATY_CLUTCH_PLACE_AT && this.clutchPos != null) {
            this.playSound(SoundEvents.BUCKET_EMPTY, 1.0F, 1.0F);
            if (level.getGameRules().get(GameRules.MOB_GRIEFING) && level.getBlockState(this.clutchPos).isAir()) {
               level.setBlock(this.clutchPos, Blocks.WATER.defaultBlockState(), 3);
               this.clutchPlaced = true;
               this.placedPos = this.clutchPos;
            }
            // The water is what catches it: no fall damage either way, and the fall counts as broken.
            this.fallDistance = 0.0;
         } else if (at == Tuning.SWEATY_CLUTCH_PICKUP_AT) {
            this.pickUpWater(level);
         }
      }
      boolean done = this.landed || (this.airTicks > 6 && this.isInWater()) || (this.airTicks > 6 && this.onGround()) || this.airTicks > 140;
      if (done && this.clutchTicks <= 0) {
         this.finishDive(level);
      } else if (done && this.landed) {
         // Landed in the middle of the clutch: carry the pickup through.
         this.landed = false;
      }
   }

   @Override
   public void remove(Entity.RemovalReason reason) {
      // Never leave his clutch water behind if he dies or leaves in the middle of it.
      if (!this.level().isClientSide() && this.placedPos != null) {
         this.pickUpWater((ServerLevel)this.level());
      }
      if (this.sweaty && this.level() instanceof ServerLevel bossLevel) {
         this.pingBoss(bossLevel, 0);
         if (this.isEnraged() && reason == Entity.RemovalReason.KILLED) {
            // He bursts into sculk when he is finally gone.
            bossLevel.sendParticles(ParticleTypes.SCULK_SOUL, this.getX(), this.getY() + 1.0, this.getZ(), 90, 0.5, 0.9, 0.5, 0.12);
            bossLevel.sendParticles(ParticleTypes.SCULK_CHARGE_POP, this.getX(), this.getY() + 1.0, this.getZ(), 70, 0.6, 0.9, 0.6, 0.1);
            bossLevel.playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.SCULK_BLOCK_BREAK, net.minecraft.sounds.SoundSource.HOSTILE, 2.0F, 0.8F);
         }
      }
      super.remove(reason);
   }

   /** Does his raised shield stop this hit? Only things that come at him from the front, and not what bypasses shields. */
   private boolean blocksShield(DamageSource source) {
      Entity direct = source.getDirectEntity();
      if (direct == null || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_SHIELD)) {
         return false;
      }
      Vec3 to = direct.position().subtract(this.position());
      Vec3 look = this.getViewVector(1.0F);
      return to.x * look.x + to.z * look.z > 0.0;
   }

   /** While his shield is up it has to stay up for a while before he lowers it to swing. */
   @Override
   public boolean isWithinMeleeAttackRange(LivingEntity target) {
      return !(this.sweaty && ((this.guardUp && this.guardHold > 0) || this.comboWind > 0 || this.xbState != XB_NONE || this.rhythmStrafe > 0 || this.standoff > 0 || (this.heavyDue && this.rageTicks <= 0) || this.outTicks > 0 || this.foodEat > 0 || this.foodWind >= 0)) && super.isWithinMeleeAttackRange(target);
   }

   /** The rage parry: he swaps the axe for his sword and holds it up in the blocking pose. */
   private void startSwordGuard() {
      this.guardUp = true;
      this.guardHold = Tuning.SWEATY_GUARD_HOLD_TICKS;
      this.entityData.set(PARRYING, true);
      this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansSword());
      this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
      this.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, 1.3F);
   }

   private void endSwordGuard() {
      this.parryWin = 0;
      this.guardUp = false;
      this.guardHold = 0;
      if (this.entityData.get(PARRYING)) {
         this.entityData.set(PARRYING, false);
         if (this.rageTicks > 0 && !this.axeSwap) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
         }
      }
   }

   private void setGuard(boolean up) {
      if (!up && this.entityData.get(PARRYING)) {
         this.endSwordGuard();
      }
      this.guardUp = up;
      if (up) {
         this.guardHold = Tuning.SWEATY_GUARD_HOLD_TICKS;
         this.holdTemp(Items.SHIELD);
         this.level().broadcastEntityEvent(this, (byte)82);
      } else if (this.getItemBySlot(EquipmentSlot.OFFHAND).is(Items.SHIELD)) {
         this.holdTemp(null);
      }
   }

   private void dropGuard() {
      this.setGuard(false);
   }

   private void announceLeave(ServerLevel level) {
      level.getServer().getPlayerList().broadcastSystemMessage(
         Component.translatable("multiplayer.player.left", this.getDisplayName()).withStyle(net.minecraft.ChatFormatting.YELLOW), false);
   }

   @Override
   public void die(DamageSource source) {
      // First lethal hit: no death, phase two instead (like a totem). /kill and the void still kill him.
      if (this.sweaty && this.geared && !this.isEnraged() && this.enrageTicks <= 0 && this.hardTicks < 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
         && this.level() instanceof ServerLevel enrageLevel) {
         if (this.hardFight) {
            // A hit that skipped past the stab: he still plunges the sword in, with what is left.
            this.setHealth(1.0F);
            this.beginStab(enrageLevel);
         } else {
            this.startEnrage(enrageLevel);
         }
         return;
      }
      super.die(source);
      // Dying counts as leaving too.
      if (this.sweaty && this.level() instanceof ServerLevel level) {
         this.pingBoss(level, 0);
         level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ELI_DEATH_SFX, net.minecraft.sounds.SoundSource.HOSTILE, 2.5F, 1.0F);
         this.announceLeave(level);
      }
   }

   private void pickUpWater(ServerLevel level) {
      if (this.clutchPlaced && this.placedPos != null && level.getBlockState(this.placedPos).is(Blocks.WATER)) {
         level.setBlock(this.placedPos, Blocks.AIR.defaultBlockState(), 3);
         this.playSound(SoundEvents.BUCKET_FILL, 1.0F, 1.0F);
      }
      this.clutchPlaced = false;
      this.placedPos = null;
   }

   /** Starts the swap animation: to the mace (true) or back to the sword (false). */
   private void startSwap(boolean toMace) {
      this.swapToMace = toMace;
      this.swapTicks = Tuning.STAGNATED_UNARM_TICKS;
      this.getNavigation().stop();
      this.level().broadcastEntityEvent(this, (byte)76);
   }

   private void stunRing(ServerLevel level, double x, double y, double z) {
      this.stunRing(level, x, y, z, this.stunRadius());
   }

   /** The stun slam marker at any radius: the barrage uses it too, so both warnings look the same. */
   private void stunRing(ServerLevel level, double x, double y, double z, double r) {
      this.stunRing(level, x, y, z, r, true);
   }

   /** haze = false leaves out the red dust drifting over the marker (the barrage has many markers, and the haze hides them). */
   private void stunRing(ServerLevel level, double x, double y, double z, double r, boolean haze) {
      this.stunRing(level, x, y, z, r, haze, 0);
   }

   /** followId is the entity the marker slides along with (0 = it stays where it is), so it never trails behind a moving target. */
   private void stunRing(ServerLevel level, double x, double y, double z, double r, boolean haze, int followId) {
      // The rotating target on the ground (its size and the entity to follow travel as the particle's velocity), with red dust drifting up from it.
      level.sendParticles(ModParticles.STUN_MARK, x, y, z, 0, r * 1.7, followId, 0.0, 1.0);
      if (haze) {
         level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFF2020, 1.2F), x, y + 0.3, z, 8, r * 0.7, 0.35, r * 0.7, 0.0);
      }
      // The barrage has many markers at once: a few small dots instead of the full red ring, so you can see.
      int dots = haze ? 28 : 6;
      float dotSize = haze ? 2.5F : 0.9F;
      for (int i = 0; i < dots; i++) {
         double a = i * Math.PI * 2.0 / dots;
         level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFF2020, dotSize), x + Math.cos(a) * r, y, z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
      }
   }

   private void launch(LivingEntity target) {
      if (this.burstActive) {
         this.playSound(ModSounds.BURST_ALERT, 3.0F, 1.0F);
         // The telegraph clip ends here: from now on the normal airborne pose shows.
         this.level().broadcastEntityEvent(this, (byte)97);
      }
      this.holdTemp(null);
      this.diving = true;
      this.smashing = target != null && !this.fleeing;
      this.locked = false;
      this.decided = false;
      this.smashAnim = false;
      this.landed = false;
      this.landedFall = 0.0F;
      this.airTicks = 0;
      this.clutchTicks = 0;
      this.clutchPlaced = false;
      this.clutchPos = null;
      double dx = target == null ? 0.0 : target.getX() - this.getX();
      double dz = target == null ? 0.0 : target.getZ() - this.getZ();
      if (this.fleeing) {
         dx = -dx;
         dz = -dz;
      }
      double dist = Math.sqrt(dx * dx + dz * dz);
      double k = Tuning.DIVE_SPEED_K;
      double speed = this.fleeing ? Tuning.SWEATY_FLEE_SPEED * k : Math.min(0.9 * k, dist / 9.0 * k);
      double hx = dist > 0.01 ? dx / dist * speed : 0.0;
      double hz = dist > 0.01 ? dz / dist * speed : 0.0;
      this.setDeltaMovement(hx, (this.stunPlan ? Tuning.SWEATY_STUN_LAUNCH_UP : Tuning.SWEATY_LAUNCH_UP) * k, hz);
      this.fallDistance = 0.0;
      this.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.5F, 1.0F);
      ((ServerLevel)this.level()).sendParticles(ParticleTypes.GUST_EMITTER_SMALL, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
   }

   private void finishDive(ServerLevel level) {
      this.forceClutch = false;
      float fall = this.landedFall;
      boolean smash = this.smashing && this.smashAnim && fall >= 1.5F;
      if (this.smashing && !smash && this.landed && fall >= 1.5F) {
         smash = true;
      }
      this.diving = false;
      this.smashing = false;
      this.smashAnim = false;
      this.landed = false;
      this.airTicks = 0;
      this.pickUpWater(level);
      this.holdTemp(null);
      this.level().broadcastEntityEvent(this, (byte)80);
      this.decided = false;
      boolean stun = this.stunPlan;
      this.stunPlan = false;
      if (stun) {
         // The axe turns into the mace on the landing.
         this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansMace());
      }
      this.fleeing = false;
      if (!(stun && this.burstActive) && !this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD)) {
         this.startSwap(false);
      }
      if (smash && !this.smash(level, fall, stun) && (!stun || Tuning.STUN_WHIFF_FALL_DAMAGE)) {
         // The smash did nothing (a shield soaked it, or you dodged): the fall is its own to take. Stun slams skip this unless Tuning says otherwise.
         this.hurtServer(level, this.damageSources().fall(), Math.max(0.0F, (float)Math.ceil(fall - 3.0F)));
      }
      if (stun && this.burstActive) {
         this.burstNext(level);
      }
   }

   /**
    * The landing: damage grows with the fall (capped), everything close is thrown back. The sound and the particles only
    * happen if it really hurt someone. A stun slam breaks a raised shield first so the hit lands. Returns whether it connected.
    */
   /** Is there a clear line from his body to the victim (feet, middle or eyes)? A wall in between means the smash cannot hurt it. */
   private boolean smashReaches(ServerLevel level, LivingEntity victim) {
      net.minecraft.world.phys.Vec3 from = new net.minecraft.world.phys.Vec3(this.getX(), this.getY() + 0.9, this.getZ());
      double[] heights = {victim.getBbHeight() * 0.5, victim.getEyeHeight(), 0.2};
      for (double h : heights) {
         net.minecraft.world.phys.Vec3 to = new net.minecraft.world.phys.Vec3(victim.getX(), victim.getY() + h, victim.getZ());
         net.minecraft.world.phys.BlockHitResult hit = level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this));
         if (hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS) {
            return true;
         }
      }
      return false;
   }

   private boolean smash(ServerLevel level, float fall, boolean stun) {
      float damage = Mth.clamp(Tuning.SWEATY_SMASH_BASE + fall * Tuning.SWEATY_SMASH_PER_BLOCK, 0.0F, stun ? Tuning.SWEATY_STUN_MAX : Tuning.SWEATY_SMASH_MAX);
      boolean connected = false;
      for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(stun ? this.stunRadius() : Tuning.SWEATY_SMASH_RADIUS, 1.5, stun ? this.stunRadius() : Tuning.SWEATY_SMASH_RADIUS))) {
         if (e == this || e instanceof Stagnated || e instanceof Warden || !e.isAlive()) {
            continue;
         }
         if (e instanceof Player player && (player.isCreative() || player.isSpectator())) {
            continue;
         }
         // Walls stop the plain mace smash. Only the stun slam goes through them.
         if (!stun && !this.smashReaches(level, e)) {
            continue;
         }
         if (stun && e instanceof Player player && player.isBlocking()) {
            ItemStack shield = player.getUseItem().copy();
            if (!player.getCooldowns().isOnCooldown(shield)) {
               player.getCooldowns().addCooldown(shield, Tuning.STAGNATED_SHIELD_DISABLE_TICKS);
            }
            player.stopUsingItem();
            level.broadcastEntityEvent(player, (byte)30);
         }
         double d = this.distanceTo(e);
         float amount = (e == this.getTarget() || d < (stun ? this.stunRadius() : Tuning.SWEATY_SMASH_RADIUS)) ? damage : damage * 0.5F;
         amount *= breachFactor(e, amount);
         // A shield is the only thing that counts as a block: resistance, absorption and armor still mean the smash landed.
         boolean shielded = e instanceof Player guard && guard.isBlocking();
         float before = e.getHealth() + e.getAbsorptionAmount();
         this.inStunSmash = stun;
         boolean hurt = e.hurtServer(level, ModDamage.ethanMace(level, this), amount * this.hardMult());
         this.inStunSmash = false;
         boolean lostHealth = e.getHealth() + e.getAbsorptionAmount() < before - 0.01F || !e.isAlive();
         if (lostHealth || (hurt && !shielded)) {
            connected = true;
            double kx = e.getX() - this.getX();
            double kz = e.getZ() - this.getZ();
            double kl = Math.max(0.01, Math.sqrt(kx * kx + kz * kz));
            e.setDeltaMovement(e.getDeltaMovement().add(kx / kl * 1.1, 0.4, kz / kl * 1.1));
            e.hurtMarked = true;
         }
      }
      if (connected) {
         if (!stun) {
            this.say(ModSounds.ETHAN_SMASH);
         }
         this.playSound(fall > 5.0F ? SoundEvents.MACE_SMASH_GROUND_HEAVY : SoundEvents.MACE_SMASH_GROUND, 1.5F, 1.0F);
         level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, this.getX(), this.getY() + 0.1, this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
      }
      return connected;
   }

   @Override
   protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean killedByPlayer) {
      super.dropCustomDeathLoot(level, source, killedByPlayer);
      if (!this.sweaty && killedByPlayer && this.random.nextFloat() < Tuning.HEART_STAGNATED_DROP) {
         this.spawnAtLocation(level, new ItemStack(ModItems.ROTTING_HEART));
      }
      if (!this.sweaty || !this.geared || !killedByPlayer) {
         return;
      }
      this.dropHalf(level, this.ethansMace(), 1.0F);
      if (this.isEnraged()) {
         {
            ItemStack drop = new ItemStack(ModItems.ELI_SWORD);
            drop.set(net.minecraft.core.component.DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            this.spawnAtLocation(level, drop);
         }
      }
      if (this.isEnraged()) {
         // Only the netherite set drops; the diamond one is swapped out in the enrage.
         for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            this.dropHalf(level, this.getItemBySlot(slot), Tuning.SWEATY_ARMOR_DROP);
         }
      }
   }

   /** Drops a copy worn down to about half its durability. */
   private void dropHalf(ServerLevel level, ItemStack stack, float chance) {
      if (stack.isEmpty() || this.random.nextFloat() >= chance) {
         return;
      }
      ItemStack copy = stack.copy();
      int max = copy.getMaxDamage();
      if (max > 4) {
         copy.setDamageValue(Mth.clamp(max / 2 + this.random.nextInt(Math.max(1, max / 5)) - max / 10, 1, max - 1));
      }
      this.spawnAtLocation(level, copy);
   }

   /** For testing (/breathless role): 0 none, 1 soldier, 2 excavator. */
   public void setRole(int role) {
      this.role = role;
   }

   /** For testing (/breathless weapon): makes it a soldier and gives it 0 nothing, 1 iron sword or 2 stone axe right away. */
   public void setWeapon(int weapon) {
      this.role = 1;
      this.weapon = weapon;
      this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
      if (weapon == 0) {
         this.refreshStats();
      } else {
         this.equipWeapon();
      }
   }

   private static boolean solid(ServerLevel level, BlockPos pos) {
      return !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
   }

   /** Something it may break: a real solid block (not grass, flowers, veins or water), nothing with an inventory, nothing too hard. */
   private static boolean breakable(ServerLevel level, BlockPos pos) {
      var state = level.getBlockState(pos);
      if (state.isAir() || !state.getFluidState().isEmpty() || state.hasBlockEntity() || !solid(level, pos)) {
         return false;
      }
      float hardness = state.getDestroySpeed(level, pos);
      return hardness >= 0.0F && hardness <= Tuning.STAGNATED_MINE_MAX_HARDNESS;
   }

   private static boolean free(ServerLevel level, BlockPos pos) {
      return level.getBlockState(pos).isAir();
   }

   /** Holds this item in the left hand (it swaps between the pickaxe and the sculk block). */
   private void hold(net.minecraft.world.item.Item item) {
      if (!this.getItemBySlot(EquipmentSlot.OFFHAND).is(item)) {
         this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(item));
         this.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
      }
   }

   /**
    * The excavator. When its target cannot be walked to it, in this order:
    * 1) target above and the block it stands on is in reach: break that block (the target drops);
    * 2) target far below, straight under it: dig down;
    * 3) target above and close: pillar up with sculk, one block at a time;
    * 4) break the first solid block that is in the way on the straight line to the target (any direction);
    * 5) otherwise bridge a gap or lay a step toward it.
    * It only works when mob griefing is on.
    */
   private void considerAction(ServerLevel level) {
      LivingEntity target = this.getTarget();
      if (target == null || this.spotTicks > 0 || this.emergeTicks > 0 || this.armoringTicks > 0 || !this.onGround()) {
         return;
      }
      if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
         return;
      }
      double dist = this.distanceTo(target);
      if (dist < 1.5 || dist > Tuning.STAGNATED_ACT_RANGE) {
         return;
      }
      if (!this.unreachable && this.stuckTicks < 20) {
         return;
      }
      double dx = target.getX() - this.getX();
      double dz = target.getZ() - this.getZ();
      double dy = target.getY() - this.getY();
      double h = Math.sqrt(dx * dx + dz * dz);
      BlockPos feet = this.blockPosition();

      // 1) Take the floor out from under a target that stands above it.
      if (dy >= 1.5) {
         BlockPos under = target.blockPosition().below();
         if (breakable(level, under) && this.inReach(under)) {
            this.startMining(level, under);
            return;
         }
      }
      // 2) Straight above a target that is below.
      if (dy <= -1.5 && h < 1.5 && breakable(level, feet.below())) {
         this.startMining(level, feet.below());
         return;
      }
      // 3) Pillar up toward a target above it.
      if (dy >= 1.5 && h <= Tuning.STAGNATED_PILLAR_RANGE && this.placed < Tuning.STAGNATED_MAX_BLOCKS && free(level, feet.above(2)) && !free(level, feet.below())) {
         this.hold(Items.SCULK);
         this.beginAction(3, feet, 0, (byte)72);
         this.setDeltaMovement(this.getDeltaMovement().x, 0.42, this.getDeltaMovement().z);
         return;
      }
      // 4) Break what is in the way.
      BlockPos blocker = this.firstBlocker(level, target, dy);
      if (blocker != null) {
         if (this.inReach(blocker)) {
            this.startMining(level, blocker);
         }
         return; // out of reach: it walks closer first
      }
      // 5) Bridge / step with sculk.
      if (this.placed >= Tuning.STAGNATED_MAX_BLOCKS) {
         return;
      }
      Direction dir = this.pickDirection(dx, dz);
      BlockPos ahead = feet.relative(dir);
      BlockPos pos = null;
      if (Math.abs(dy) < 1.5 && free(level, ahead.below()) && free(level, ahead) && free(level, ahead.above())) {
         pos = ahead.below(); // bridge over a gap
      } else if (dy >= 1.5 && free(level, ahead) && free(level, ahead.above()) && free(level, ahead.above(2))) {
         pos = ahead; // a step up
      }
      if (pos != null) {
         this.hold(Items.SCULK);
         this.beginAction(2, pos, Tuning.STAGNATED_PLACE_TICKS, (byte)72);
      }
   }

   /** Reach measured the way the game measures a player's: from the eyes to the nearest point of the block. */
   private boolean inReach(BlockPos pos) {
      Vec3 eye = this.getEyePosition();
      double dx = Math.max(Math.max(pos.getX() - eye.x, 0.0), eye.x - (pos.getX() + 1));
      double dy = Math.max(Math.max(pos.getY() - eye.y, 0.0), eye.y - (pos.getY() + 1));
      double dz = Math.max(Math.max(pos.getZ() - eye.z, 0.0), eye.z - (pos.getZ() + 1));
      return dx * dx + dy * dy + dz * dz <= Tuning.STAGNATED_REACH * Tuning.STAGNATED_REACH;
   }

   private void startMining(ServerLevel level, BlockPos pos) {
      float hardness = level.getBlockState(pos).getDestroySpeed(level, pos);
      int rounds = hardness <= 1.0F ? 1 : (hardness <= 3.0F ? 2 : 3);
      this.hold(Items.IRON_PICKAXE);
      this.beginAction(1, pos, Tuning.STAGNATED_MINE_TICKS * rounds, (byte)71);
   }

   /** Which way to build. It keeps its heading while the two axes are close, so a diagonal bridge does not zigzag and stall. */
   private Direction pickDirection(double dx, double dz) {
      Direction best = Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? Direction.EAST : Direction.WEST) : (dz > 0 ? Direction.SOUTH : Direction.NORTH);
      if (this.heading != null && this.heading != best && Math.abs(Math.abs(dx) - Math.abs(dz)) < 1.5) {
         boolean stillToward = this.heading.getStepX() != 0 ? dx * this.heading.getStepX() > 0 : dz * this.heading.getStepZ() > 0;
         if (stillToward) {
            best = this.heading;
         }
      }
      this.heading = best;
      return best;
   }

   /**
    * Walks the straight line from this mob to its target and returns the first solid block that is in the way
    * (head height before foot height), in any direction. A foot-level block with room above it is a step it can climb,
    * so it is left alone. Returns null when nothing breakable is in the way (or something unbreakable is).
    */
   private BlockPos firstBlocker(ServerLevel level, LivingEntity target, double dy) {
      BlockPos feet = this.blockPosition();
      BlockPos targetFeet = target.blockPosition();
      Vec3 from = new Vec3(this.getX(), feet.getY() + 0.5, this.getZ());
      Vec3 to = new Vec3(target.getX(), target.getY() + 0.5, target.getZ());
      Vec3 line = to.subtract(from);
      double length = Math.min(line.length(), Tuning.STAGNATED_REACH + 1.5);
      if (length < 0.5) {
         return null;
      }
      Vec3 step = line.normalize().scale(0.4);
      BlockPos last = feet;
      for (int i = 1; i * 0.4 <= length; i++) {
         BlockPos v = BlockPos.containing(from.add(step.scale(i)));
         if (v.equals(last) || v.equals(feet) || v.equals(targetFeet) || v.equals(targetFeet.above())) {
            continue;
         }
         last = v;
         BlockPos[] candidates = {v.above(), v};
         for (BlockPos cand : candidates) {
            if (cand.getY() < feet.getY() && !(dy <= -1.5 && cand.getY() >= targetFeet.getY() - 1)) {
               continue; // never undermine itself unless it is going down after something
            }
            if (!solid(level, cand)) {
               continue;
            }
            boolean footLevel = cand.getY() == feet.getY() && cand.equals(v);
            if (footLevel && dy >= -0.5 && !solid(level, v.above()) && !solid(level, v.above(2))) {
               continue; // a one-block step it can simply climb
            }
            return breakable(level, cand) ? cand : null;
         }
      }
      return null;
   }

   /** It has a path and is not on a goal that moves it, yet it is standing still: re-path, then push straight at the target. */
   private void unstick() {
      LivingEntity target = this.getTarget();
      if (target == null || this.stuckTicks < 20 || this.unreachable || this.action != 0 || this.spotTicks > 0 || this.armoringTicks > 0 || this.emergeTicks > 0) {
         return;
      }
      this.getNavigation().moveTo(target, Tuning.STAGNATED_CHASE_MODIFIER);
      if (this.stuckTicks >= 40) {
         this.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), Tuning.STAGNATED_CHASE_MODIFIER);
         if (this.horizontalCollision && this.onGround()) {
            this.getJumpControl().jump();
         }
      }
   }

   private void beginAction(int kind, BlockPos pos, int ticks, byte event) {
      this.action = kind;
      this.actionPos = pos;
      this.actionTicks = ticks;
      this.getNavigation().stop();
      this.level().broadcastEntityEvent(this, event);
   }

   private void stopAction() {
      this.action = 0;
      this.actionPos = null;
      this.level().broadcastEntityEvent(this, (byte)73);
   }

   private void tickAction(ServerLevel level) {
      if (this.getTarget() == null || !this.isAlive() || this.actionPos == null) {
         this.stopAction();
         return;
      }
      double dx = this.actionPos.getX() + 0.5 - this.getX();
      double dz = this.actionPos.getZ() + 0.5 - this.getZ();
      float yaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
      this.setYRot(yaw);
      this.setYBodyRot(yaw);
      this.setYHeadRot(yaw);
      if (this.action == 3) {
         this.faceTarget();
         this.actionTicks++;
         boolean high = this.getY() >= this.actionPos.getY() + 1.05;
         if (high) {
            this.placeSculk(level);
            this.pillared++;
            if (this.pillared >= 2 && this.getTarget() instanceof ServerPlayer player && this.distanceTo(player) <= 4.5F) {
               Achievements.award(player, "determination");
            }
         }
         if (high || this.actionTicks > 20) {
            this.stopAction();
         }
         return;
      }
      if (--this.actionTicks > 0) {
         if (this.action == 1 && this.actionTicks % 9 == 0) {
            var sound = level.getBlockState(this.actionPos).getSoundType().getHitSound();
            level.playSound(null, this.actionPos, sound, SoundSource.BLOCKS, 1.0F, 0.8F);
         }
         return;
      }
      if (this.action == 1) {
         if (breakable(level, this.actionPos)) {
            level.destroyBlock(this.actionPos, Tuning.STAGNATED_MINE_DROPS, this, 512);
            if (this.getTarget() instanceof ServerPlayer player && this.distanceTo(player) <= 4.0F) {
               Achievements.award(player, "determination");
            }
         }
      } else {
         this.placeSculk(level);
      }
      this.stopAction();
   }

   private void placeSculk(ServerLevel level) {
      if (free(level, this.actionPos) && level.getEntitiesOfClass(LivingEntity.class, new AABB(this.actionPos)).isEmpty()) {
         var sculk = Blocks.SCULK.defaultBlockState();
         level.setBlock(this.actionPos, sculk, 3);
         level.playSound(null, this.actionPos, sculk.getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1.0F, 0.8F);
         this.placed++;
      }
   }

   /** Can it walk to its target, and is it standing still while chasing? Run every 5 ticks. */
   private void refreshReach() {
      LivingEntity target = this.getTarget();
      if (target == null || this.spotTicks > 0 || this.emergeTicks > 0 || this.armoringTicks > 0) {
         this.unreachable = false;
         this.stuckTicks = 0;
         this.lastPos = this.position();
         return;
      }
      Path path = this.getNavigation().createPath(target, 0);
      this.unreachable = path == null || !path.canReach();
      if (this.distanceTo(target) > 2.5 && this.position().distanceToSqr(this.lastPos) < 0.01) {
         this.stuckTicks += 5;
      } else {
         this.stuckTicks = 0;
      }
      this.lastPos = this.position();
   }

   /** When the target cannot be walked to, walk straight at it anyway (up to the wall, the ledge, the pillar) instead of standing around. */
   private class ApproachGoal extends Goal {
      ApproachGoal() {
         this.setFlags(EnumSet.of(Goal.Flag.MOVE));
      }

      @Override
      public boolean canUse() {
         LivingEntity target = Stagnated.this.getTarget();
         return target != null && Stagnated.this.unreachable && Stagnated.this.distanceTo(target) > 1.8;
      }

      @Override
      public boolean canContinueToUse() {
         return this.canUse();
      }

      @Override
      public void tick() {
         LivingEntity target = Stagnated.this.getTarget();
         if (target != null) {
            Stagnated.this.getLookControl().setLookAt(target, 30.0F, 30.0F);
            Stagnated.this.getMoveControl().setWantedPosition(target.getX(), target.getY(), target.getZ(), Tuning.STAGNATED_CHASE_MODIFIER);
         }
      }
   }

   /** The "spots" pose raises its head and arm, so it has to be looking at whatever it spotted. */
   private void faceTarget() {
      LivingEntity target = this.getTarget();
      if (target == null) {
         return;
      }
      float yaw = (float)(Mth.atan2(target.getZ() - this.getZ(), target.getX() - this.getX()) * 180.0F / (float)Math.PI) - 90.0F;
      this.setYRot(yaw);
      this.setYBodyRot(yaw);
      this.setYHeadRot(yaw);
   }

   /**
    * Echolocation: an active sculk sensor (its tendrils are moving) sends a vibration wave to the Stagnated,
    * and it walks over to see what made the noise.
    */
   private void listen(ServerLevel level) {
      BlockPos origin = this.blockPosition();
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
      BlockPos best = null;
      double bestDist = Double.MAX_VALUE;
      int r = Tuning.STAGNATED_LISTEN_RADIUS;
      int h = Tuning.STAGNATED_LISTEN_HEIGHT;
      for (int x = -r; x <= r; x++) {
         for (int z = -r; z <= r; z++) {
            for (int y = -h; y <= h; y++) {
               pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
               var state = level.getBlockState(pos);
               if (state.getBlock() instanceof SculkSensorBlock && state.getValue(SculkSensorBlock.PHASE) == SculkSensorPhase.ACTIVE) {
                  double d = pos.distSqr(origin);
                  if (d < bestDist) {
                     bestDist = d;
                     best = pos.immutable();
                  }
               }
            }
         }
      }
      if (best == null) {
         return;
      }
      int arrival = Math.max(4, (int)Math.sqrt(bestDist));
      level.sendParticles(new VibrationParticleOption(new EntityPositionSource(this, this.getEyeHeight()), arrival),
         best.getX() + 0.5, best.getY() + 0.5, best.getZ() + 0.5, 1, 0.0, 0.0, 0.0, 0.0);
      this.investigate = best;
      Achievements.awardNear(this, 24.0, "my_mind_of_many_ears");
      this.investigateAt = this.tickCount + arrival;
      this.heardCooldown = 40;
   }

   private class InvestigateGoal extends Goal {
      InvestigateGoal() {
         this.setFlags(EnumSet.of(Goal.Flag.MOVE));
      }

      @Override
      public boolean canUse() {
         return Stagnated.this.investigate != null && Stagnated.this.tickCount >= Stagnated.this.investigateAt && Stagnated.this.getTarget() == null;
      }

      @Override
      public void start() {
         BlockPos at = Stagnated.this.investigate;
         Stagnated.this.getNavigation().moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 1.0);
      }

      @Override
      public boolean canContinueToUse() {
         return Stagnated.this.getTarget() == null && !Stagnated.this.getNavigation().isDone();
      }

      @Override
      public void stop() {
         Stagnated.this.investigate = null;
      }
   }

   @Override
   public void handleEntityEvent(byte event) {
      if (event == 61) {
         this.spotClock = 0;
      } else if (event == 62) {
         this.emergeClock = 0;
      } else if (event == 70) {
         this.armoringClock = 0;
      } else if (event == 71) {
         this.mineClock = 0;
         this.placeClock = -1;
      } else if (event == 72) {
         this.placeClock = 0;
         this.mineClock = -1;
      } else if (event == 73) {
         this.mineClock = -1;
         this.placeClock = -1;
         this.unarmClock = -1;
      } else if (event == 74) {
         this.shieldClock = 0;
      } else if (event == 75) {
         this.spotArmedClock = 0;
      } else if (event == 76) {
         this.unarmClock = 0;
      } else if (event == 77) {
         this.windClock = 0;
         this.flying = true;
         this.flyTicks = 0;
      } else if (event == 78) {
         this.smashClock = 0;
      } else if (event == 79) {
         this.clutchClock = 0;
         this.flying = false;
      } else if (event >= 90 && event <= 93) {
         this.xbKind = event - 90;
         this.xbClock = 0;
      } else if (event == 94 || event == 95) {
         this.xbKind = event == 94 ? 5 : 6;
         this.xbClock = 0;
      } else if (event == 96) {
         this.xbKind = 4;
         this.xbClock = 0;
      } else if (event == 99 || event == 100) {
         this.xbKind = event == 99 ? 7 : 8;
         this.xbClock = 0;
      } else if (event >= 101 && event <= 105) {
         if (this.isElijah() && (event == 102 || event == 103) && this.xbKind == 9) {
            // Elijah's parry is one continuous 1.05 s clip (21 ticks): the hold and the knockback are inside it, so nothing restarts.
            return;
         }
         this.xbKind = event - 92;
         this.xbClock = 0;
      } else if (event == 117) {
         // The enraged axe swing: the 1.1 s clip, the hit lands at about 0.7 s (see RAGE_WIND).
         this.xbKind = 18;
         this.xbClock = 0;
      } else if (event == 118) {
         // The ordinary sword swing with its wind-up (EliAnims.ELISWORD).
         this.xbKind = 19;
         this.xbClock = 0;
      } else if (event == 116) {
         // The heavy swing: the 1.55 s clip, the hit lands at 0.9 s (see SWEATY_COMBO_WIND).
         this.xbKind = 17;
         this.xbClock = 0;
      } else if (event == 106) {
         this.pearlTicks = 14;
      } else if (event >= 107 && event <= 109) {
         // 107 the burst telegraph, 108 burnout (orange outline), 109 recovery.
         this.xbKind = event - 93;
         this.xbClock = 0;
         if (event == 107) {
            this.burstEyeTicks = 400;
         } else if (event == 108) {
            this.burstEyeTicks = 0;
         }
         this.exhausted = event == 108;
      } else if (event == 97) {
         this.xbKind = -1;
         this.xbClock = -1;
         this.exhausted = false;
      } else if (event == 98) {
         this.flying = true;
         this.flyTicks = 0;
      } else if (event == 85) {
         this.enrageClock = 0;
         this.flying = false;
         this.stunning = false;
      } else if (event == 82) {
         this.shieldUpClock = 0;
      } else if (event == 83) {
         this.shieldDisClock = 0;
      } else if (event == 84) {
         this.shieldHitClock = 0;
      } else if (event == 81) {
         this.stunning = true;
         if (warnHook != null && this.isElijah()) {
            warnHook.accept(this);
         }
      } else if (event == 80) {
         this.flying = false;
         this.stunning = false;
      } else if (event >= 110 && event <= 115) {
         this.stockShown = event - 110;
         this.spawnStars();
      } else {
         super.handleEntityEvent(event);
      }
   }

   /** Client side: the blood wings are on while Elijah is out of the ground on Hard difficulty. */
   public boolean wantsBloodWings() {
      return Tuning.BLOOD_WINGS_ON_HARD && this.isElijah() && this.isAlive() && this.emergeClock < 0 && this.level().getDifficulty() == net.minecraft.world.Difficulty.HARD
         && (!Tuning.HARD_WINGS_AT_TAKEOVER || this.hardStage() >= 3);
   }

   /** Client side: make a star for every stocked rocket that does not have one. Each star is a single particle that follows him by itself (see StockStarParticle). */
   private void spawnStars() {
      long now = this.level().getGameTime();
      for (int i = 0; i < this.stockShown && i < this.starSeen.length; i++) {
         if (now - this.starSeen[i] > 3) {
            this.starSeen[i] = now;
            this.level().addParticle(ModParticles.STOCK_STAR, this.getX(), this.getY() + this.getBbHeight() + 0.55, this.getZ(), this.getId(), i, 0.0);
         }
      }
   }

   /** Tell the clients how many rockets he has stocked (0 to 5). */
   private void syncStock(ServerLevel level) {
      level.broadcastEntityEvent(this, (byte)(110 + Mth.clamp(this.xbStock, 0, 5)));
   }

   /** Like a Warden climbing out: debris from the floor and sculk souls drifting up. */
   private void emergeParticles() {
      BlockState below = this.level().getBlockState(this.blockPosition().below());
      if (!below.isAir()) {
         for (int i = 0; i < 4; i++) {
            this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, below), this.getRandomX(0.9), this.getY() + 0.05, this.getRandomZ(0.9), 0.0, 0.15, 0.0);
         }
      }
      if (this.emergeClock % 3 == 0) {
         this.level().addParticle(ParticleTypes.SCULK_SOUL, this.getRandomX(0.7), this.getY() + this.random.nextDouble() * 1.2, this.getRandomZ(0.7), 0.0, 0.06, 0.0);
      }
   }

   @Override
   public boolean doHurtTarget(ServerLevel level, Entity target) {
      if (this.shieldTicks > 0 || this.maceParryTicks >= 0) {
         return false;
      }
      if (this.sweaty) {
         // The axe he swaps to against a shield that has been held up too long: the same clap as the other Stagnated's axe, then back to the sword.
         if (this.axeSwap && this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE) && this.swapTicks <= 0 && !this.diving) {
            if (target instanceof Player player && player.isBlocking() && !player.getCooldowns().isOnCooldown(player.getUseItem())) {
               this.shieldTicks = Tuning.STAGNATED_SHIELD_TICKS;
               this.getNavigation().stop();
               this.level().broadcastEntityEvent(this, (byte)74);
               if (this.isEnraged()) {
                  this.sloth(SlothLines.AXE);
               }
            }
            return false;
         }
         // The mace is only used for the smash; on the ground and in the swaps it never melees.
         if (!this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD) || this.swapTicks > 0 || this.diving || this.comboWind > 0) {
            return false;
         }
         if (this.guardUp) {
            this.setGuard(false);
            this.guardDown = Tuning.SWEATY_GUARD_DROP_TICKS;
         }
         // Not charged enough to swing again yet (right after another hit): no swing, so no bursts.
         if (this.swordSince < Tuning.SWORD_MIN_GAP_TICKS) {
            return false;
         }
         this.combo++;
         boolean swung = this.swordHit(level, target, false);
         if (swung && this.sweaty) {
            this.rhythmSwung();
         }
         return swung;
      }
      // With the axe in hand, a raised shield gets the clap: wind up, then break it (see shieldStrike).
      if (this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.STONE_AXE) && target instanceof Player player && player.isBlocking()
         && !player.getCooldowns().isOnCooldown(player.getUseItem())) {
         this.shieldTicks = Tuning.STAGNATED_SHIELD_TICKS;
         this.getNavigation().stop();
         this.level().broadcastEntityEvent(this, (byte)74);
         return false;
      }
      return this.strike(level, target);
   }

   /** One sword hit: his own death message, no spore exposure, Fire Aspect. A hit while falling is a crit; the heavy swing is the third of the combo. */
   private boolean swordHit(ServerLevel level, Entity target, boolean heavy) {
      float damage = (float)this.getAttributeValue(Attributes.ATTACK_DAMAGE);
      boolean raging = this.rageTicks > 0;
      // The sword charge, as a player's cooldown bar: a light hit before it is full is weaker and cannot crit. The heavy swing has its own wind-up, so it is always full.
      float charge = heavy ? 1.0F : Math.min(1.0F, (this.swordSince + 0.5F) / Tuning.SWORD_CHARGE_TICKS);
      this.swordSince = 0;
      if (!heavy) {
         damage *= 0.2F + charge * charge * 0.8F;
      }
      // In the rage every axe swing is a crit.
      boolean crit = raging || (!heavy && charge > Tuning.SWORD_CRIT_CHARGE && !this.onGround() && this.fallDistance > 0.0F && this.getDeltaMovement().y < 0.0);
      if (heavy) {
         damage *= raging ? Tuning.RAGE_DAMAGE : Tuning.SWEATY_COMBO_DAMAGE;
      }
      if (crit && (raging || !heavy)) {
         damage *= Tuning.SWEATY_CRIT_MULT;
      }
      // His light hits ignore part of the armor (Tuning.SWORD_ARMOR_IGNORE); the heavy swing does not.
      if (!heavy && target instanceof LivingEntity armored) {
         damage = ignoreArmor(level, armored, damage, Tuning.SWORD_ARMOR_IGNORE);
      }
      if (heavy && target instanceof LivingEntity armored) {
         damage = armorFloor(level, armored, damage, Tuning.HEAVY_ARMOR_FLOOR);
      }
      boolean hit = target.hurtServer(level, ModDamage.ethanSword(level, this), damage * this.hardMult());
      if (hit) {
         this.swordHits++;
         this.playSound(ModSounds.STAGNATED_HIT, 1.0F, 1.0F);
         if (crit) {
            this.playSound(SoundEvents.PLAYER_ATTACK_CRIT, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 14, 0.3, 0.3, 0.3, 0.2);
         }
         if (target instanceof LivingEntity victim) {
            double kx = victim.getX() - this.getX();
            double kz = victim.getZ() - this.getZ();
            double kl = Math.max(0.01, Math.sqrt(kx * kx + kz * kz));
            double kb = heavy ? Tuning.SWEATY_COMBO_KNOCKBACK : 0.45;
            victim.setDeltaMovement(victim.getDeltaMovement().add(kx / kl * kb, heavy ? 0.4 : 0.25, kz / kl * kb));
            victim.hurtMarked = true;
            victim.igniteForSeconds(Tuning.SWEATY_FIRE_SECONDS);
         }
      }
      return hit;
   }

   /** Tells the players within earshot which phase the fight is in (music, boss bar). Phase 0 = it is over. */
   public void pingBoss(ServerLevel level, int phase) {
      float health = Math.max(0.0F, Math.min(1.0F, this.getHealth() / this.getMaxHealth()));
      int timer = this.hardStage() >= 5 ? Math.max(0, this.hardTimer) : -1;
      for (ServerPlayer player : level.players()) {
         if (player.distanceToSqr(this) < 80.0 * 80.0) {
            ServerPlayNetworking.send(player, new EliPayload(phase, health, timer));
         }
      }
   }

   /** Parry rage: parries counted since the last 10 quiet seconds, ticks of rage left. */
   private int parryMelee;
   private int parryMace;
   private int parryClock;
   private int rageTicks;
   private boolean inStunSmash;

   public boolean isStunSmash() {
      return this.inStunSmash;
   }

   /** A player parried (or perfectly blocked) one of his hits. Enough of them and he flies into a rage for a while. */
   public void onParried(boolean mace) {
      if (this.rageTicks > 0 || !(this.level() instanceof ServerLevel level)) {
         return;
      }
      this.parryClock = Tuning.RAGE_RESET_TICKS;
      if (mace) {
         this.parryMace++;
      } else {
         this.parryMelee++;
      }
      if (this.parryMelee >= Tuning.RAGE_MELEE_PARRIES || this.parryMace >= Tuning.RAGE_MACE_PARRIES) {
         this.parryMelee = 0;
         this.parryMace = 0;
         this.abortCrossbow(level);
         this.rageTicks = Tuning.RAGE_TICKS;
         this.entityData.set(RAGING, true);
         this.parryWin = 0;
         this.parryStagger = 0;
         this.parryGap = 40;
         Achievements.awardNear(this, 32.0, "u_mad_bro");
         this.setGuard(false);
         this.engaged = false;
         this.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SPEED, Tuning.RAGE_TICKS, 0));
         level.broadcastEntityEvent(this, (byte)81);
         if (this.isEnraged()) {
            this.slothCooldown = 0;
            this.sloth(new int[] {6});
         } else {
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.FRUSTRATED, net.minecraft.sounds.SoundSource.HOSTILE, 3.0F, 1.0F);
         }
      }
   }

   private int parryWin;
   private int parryGap;
   private int parryStagger;

   // ---- the firework crossbow ----
   private static final int XB_NONE = 0;
   private static final int XB_HOP = 1;
   private static final int XB_RISE = 2;
   private static final int XB_LOAD = 3;
   private static final int XB_AIM = 4;
   private static final int XB_FIRE = 5;
   private static final int XB_BARRAGE = 6;
   private int xbState;
   private int xbTicks;
   private int xbCool = 200;
   private int xbClose;
   /** Ticks the target has stayed far away (running off), and whether his first crossbow shot of the fight has been taken. */
   private int xbAway;
   private boolean xbFirstDone;
   private int xbHold;
   private double xbRiseTo;
   private boolean xbAir;
   /** Stocking reload (a reload with no shot), the rockets stocked so far, the pause before the next one, the barrage in progress, and the rockets still falling: {x, y, z, ticks left}. */
   private boolean xbStocking;
   private int xbStock;
   private int xbStockCool;
   private boolean xbBarrage;
   /** One barrage rocket: its mark (it follows / wanders around the target until it locks), and once the rocket has left, when it lands and where it left from. */
   private static final class Strike {
      double x;
      double y;
      double z;
      double mx;
      double my;
      double mz;
      int index;
      int age;
      int landAt;
      int launchAge;
      boolean launched;
      LivingEntity target;
      boolean onTarget;
      boolean locked;
      double ang;
      double rad;
      double dAng;
      double dRad;
   }

   private final java.util.List<Strike> strikes = new java.util.ArrayList<>();
   private boolean xbFast;
   private boolean xbFeinted;
   private boolean forceClutch;
   private ItemStack xbPrev = ItemStack.EMPTY;
   private final java.util.List<EliRockets.Rocket> rockets = new java.util.ArrayList<>();
   private final java.util.Map<LivingEntity, Integer> foes = new java.util.WeakHashMap<>();
   /** Client side: which crossbow clip is playing (-1 none) and its clock. 0/1 reload (ground normal/fast), 2/3 the same in the air, 4 aim pose, 5/6 shot (ground/air). */
   public int xbKind = -1;
   public int xbClock = -1;
   /** Client: ticks left that he holds an ender pearl (set by entity event 106). */
   public int pearlTicks;
   /** Client side: how many stocked rockets the stars above his head show, and the last tick each star (one per rocket) was alive, so a missing one gets made again. */
   public int stockShown;
   /** Client side: the last tick the enrage ring's particle was alive (it is one particle that follows him; a new one is made only if it is gone). */
   public long ringSeen;
   /** Client side: the last tick the blood wings' particles were alive (two particles, see WingsParticle). */
   public long wingsSeen;
   /** Ticks spent close to his target with room in the stock: every MELEE_STOCK_TICKS of it he stocks a rocket without a reload (so a player who never lets go of him cannot stop it). */
   private int xbMeleeStock;
   public final long[] starSeen = new long[5];
   /** What the stock is for, decided each time he stocks one at 3 or more: nothing yet (keep stocking), the barrage, or a chain of normal shots. */
   private static final int PLAN_KEEP = 0;
   private static final int PLAN_BARRAGE = 1;
   private static final int PLAN_CHAIN = 2;
   private int xbPlan;
   /** A chain in progress: rockets still to fire, the gap before the next, and how many it has in all (the damage of each depends on that). */
   private int xbChain;
   private int xbChainGap;
   private int xbChainTotal;

   /** Foes close to him: players (not creative / spectator) and anything that hit him lately. Nearest first. */
   private java.util.List<LivingEntity> foeList(ServerLevel level) {
      java.util.List<LivingEntity> list = new java.util.ArrayList<>();
      for (Player p : level.players()) {
         if (p.isAlive() && !p.isCreative() && !p.isSpectator() && p.distanceToSqr(this) < 12.0 * 12.0) {
            list.add(p);
         }
      }
      for (java.util.Map.Entry<LivingEntity, Integer> e : this.foes.entrySet()) {
         LivingEntity f = e.getKey();
         if (f != null && f.isAlive() && this.tickCount - e.getValue() < 200 && f.distanceToSqr(this) < 12.0 * 12.0 && !list.contains(f)) {
            list.add(f);
         }
      }
      list.sort(java.util.Comparator.comparingDouble(f -> f.distanceToSqr(this)));
      return list;
   }

   private void aimAt(LivingEntity t) {
      double dx = t.getX() - this.getX();
      double dz = t.getZ() - this.getZ();
      double dy = t.getEyeY() - (this.getY() + 1.4);
      float yaw = (float)(Mth.atan2(dz, dx) * 180.0F / (float)Math.PI) - 90.0F;
      float pitch = (float)(-(Mth.atan2(dy, Math.sqrt(dx * dx + dz * dz)) * 180.0F / (float)Math.PI));
      this.setYRot(yaw);
      this.setYBodyRot(yaw);
      this.setYHeadRot(yaw);
      this.setXRot(pitch);
   }

   private boolean canBackOff(ServerLevel level, LivingEntity target) {
      double dx = this.getX() - target.getX();
      double dz = this.getZ() - target.getZ();
      double l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
      for (double h : new double[] {0.5, 1.6}) {
         net.minecraft.world.phys.Vec3 from = new net.minecraft.world.phys.Vec3(this.getX(), this.getY() + h, this.getZ());
         net.minecraft.world.phys.Vec3 to = from.add(dx / l * 7.0, 0.0, dz / l * 7.0);
         if (level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() != net.minecraft.world.phys.HitResult.Type.MISS) {
            return false;
         }
      }
      return true;
   }

   private ItemStack loadedCrossbow(boolean loaded) {
      ItemStack bow = new ItemStack(Items.CROSSBOW);
      if (loaded) {
         bow.set(net.minecraft.core.component.DataComponents.CHARGED_PROJECTILES,
            net.minecraft.world.item.component.ChargedProjectiles.of(new net.minecraft.world.item.ItemStackTemplate(Items.FIREWORK_ROCKET)));
      }
      return bow;
   }

   /**
    * The firework crossbow sequence. Returns true while he is busy with it (the rest of his behavior waits).
    * Ground: (back off) - load - aim, tracking you the whole time - shoot. Air: rise - load - aim - shoot - dive with a guaranteed water clutch.
    */
   private boolean tickCrossbow(ServerLevel level, LivingEntity target) {
      if (this.maceParryTicks >= 0) {
         return false;
      }
      if (this.xbCool > 0) {
         this.xbCool--;
      }
      if (this.xbStockCool > 0) {
         this.xbStockCool--;
      }
      if (this.xbState == XB_NONE) {
         if (this.isNoGravity() && !this.diving) {
            this.setNoGravity(false);
         }
         if (target == null || this.diving || this.windTicks > 0 || this.swapTicks > 0 || this.eatTicks > 0 || this.action != 0 || this.comboWind > 0 || this.rageTicks > 0
            || this.axeSwap || this.spotTicks > 0 || this.armoringTicks > 0 || this.emergeTicks > 0 || this.enrageTicks > 0 || this.hardTicks >= 0 || this.fleeing || !this.onGround()
            || !this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD)) {
            return false;
         }
         double dist = this.distanceTo(target);
         if (dist < 2.5) {
            this.xbClose++;
         } else {
            this.xbClose = Math.max(0, this.xbClose - 2);
         }
         if (dist >= Tuning.XB_FAR_DIST) {
            this.xbAway++;
         } else {
            this.xbAway = Math.max(0, this.xbAway - 2);
         }
         // Close to him for long enough and he stocks a rocket without any reload: a player who never lets go of him still cannot stop him stocking.
         if ((this.isEnraged() || Tuning.BARRAGE_IN_PHASE_ONE) && dist < 7.0 && this.xbStock < Tuning.BARRAGE_STOCK && this.xbPlan == PLAN_KEEP) {
            if (++this.xbMeleeStock >= Tuning.MELEE_STOCK_TICKS) {
               this.xbMeleeStock = 0;
               this.meleeStock(level);
            }
         }
         if (this.xbCool > 0 || dist > 22.0 || !this.hasLineOfSight(target)) {
            return false;
         }
         int crowd = this.foeList(level).size();
         float hp = this.getHealth() / this.getMaxHealth();
         boolean low = hp < 0.35F;
         boolean far = this.xbAway >= Tuning.XB_FAR_TICKS;
         boolean allowStock = this.isEnraged() || Tuning.BARRAGE_IN_PHASE_ONE;
         // A chain plan wants a normal shot now; any normal shot also fires whatever he has stocked.
         boolean want = this.xbClose >= 30 || crowd >= 3 || low || far || this.random.nextFloat() < (this.isEnraged() ? 0.02F : 0.01F)
            || (allowStock && this.xbPlan == PLAN_CHAIN && this.xbStock >= 1);
         // With the barrage planned (3 or more stocked) his next ranged attack is the barrage; now and then, when nothing else is wanted, he stocks one. A stocking reload looks exactly like a shot reload.
         boolean barrageReady = allowStock && this.xbPlan == PLAN_BARRAGE && this.xbStock >= Tuning.BARRAGE_MIN_STOCK && dist >= Tuning.BARRAGE_MIN_DIST;
         boolean stockNow = !want && !barrageReady && allowStock && this.xbPlan == PLAN_KEEP && this.xbStock < Tuning.BARRAGE_STOCK && this.xbStockCool <= 0 && dist >= 4.0 && this.random.nextFloat() < Tuning.STOCK_CHANCE;
         if (!want && !barrageReady && !stockNow) {
            return false;
         }
         boolean airOk = dist >= 6.0 && this.roomAbove((int)Math.ceil(Tuning.XB_AIR_HEIGHT) + 2) && !this.isInWater() && this.xbClose < 30 && crowd < 3;
         this.xbBarrage = barrageReady;
         this.xbStocking = stockNow;
         if (barrageReady || stockNow) {
            this.xbAir = barrageReady && airOk && this.random.nextFloat() < Tuning.BARRAGE_AIR_CHANCE;
            if (barrageReady) {
               // The warnings go down first, before he even moves.
               this.placeStrikes(level, target);
            }
         } else {
            this.xbAir = airOk && (!this.xbFirstDone || this.random.nextFloat() < (this.isEnraged() ? Tuning.XB_AIR_CHANCE_P2 : Tuning.XB_AIR_CHANCE_P1));
            this.xbFirstDone = true;
         }
         this.xbAway = 0;
         // Same speeds as a real shot, so a stocking reload cannot be told apart by its animation.
         this.xbFast = low || (this.isEnraged() && this.random.nextFloat() < 0.4F);
         this.xbFeinted = false;
         this.xbHold = 0;
         this.xbTicks = 0;
         this.xbPrev = this.getItemBySlot(EquipmentSlot.MAINHAND).copy();
         this.setGuard(false);
         this.engaged = false;
         this.getNavigation().stop();
         this.setItemSlot(EquipmentSlot.MAINHAND, this.loadedCrossbow(false));
         this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
         this.refreshStats();
         if (this.xbAir) {
            this.xbState = XB_RISE;
            this.xbRiseTo = this.getY() + Tuning.XB_AIR_HEIGHT;
            level.broadcastEntityEvent(this, (byte)77);
            this.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.5F, 1.0F);
            level.sendParticles(ParticleTypes.GUST_EMITTER_SMALL, this.getX(), this.getY(), this.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
         } else if (dist < 7.0 && this.canBackOff(level, target)) {
            this.xbState = XB_HOP;
            double dx = this.getX() - target.getX();
            double dz = this.getZ() - target.getZ();
            double l = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
            this.setDeltaMovement(dx / l * 1.2, 0.42, dz / l * 1.2);
            level.broadcastEntityEvent(this, (byte)77);
            this.playSound(SoundEvents.WIND_CHARGE_BURST.value(), 1.3F, 1.1F);
         } else {
            this.startLoad(level);
         }
         return true;
      }
      // Lost or lost sight of the target in the middle of it.
      if (target == null || !target.isAlive()) {
         if (this.xbAir && this.xbState != XB_FIRE) {
            this.finishCrossbow(level);
         } else {
            this.abortCrossbow(level);
         }
         return this.xbState != XB_NONE;
      }
      this.xbTicks++;
      // Catching up to him in the middle of a stocking reload cancels it: nothing is stocked and he is in melee.
      if (this.xbStocking && this.distanceTo(target) < Tuning.STOCK_CANCEL_DIST) {
         this.abortCrossbow(level);
         this.xbCool = 20;
         this.xbStockCool = Tuning.STOCK_COOLDOWN;
         this.slothCooldown = 0;
         this.sloth(this.isEnraged() ? SlothLines.CANCEL_P2 : SlothLines.CANCEL_P1);
         return false;
      }
      switch (this.xbState) {
         case XB_HOP -> {
            this.aimAt(target);
            if ((this.xbTicks >= 6 && this.onGround()) || this.xbTicks >= 24) {
               this.startLoad(level);
            }
         }
         case XB_RISE -> {
            this.aimAt(target);
            this.setNoGravity(true);
            if (this.getY() >= this.xbRiseTo || this.xbTicks > 40 || !this.roomAbove(2)) {
               this.setDeltaMovement(0.0, 0.0, 0.0);
               this.startLoad(level);
            } else {
               this.setDeltaMovement(0.0, 0.85, 0.0);
            }
         }
         case XB_LOAD -> {
            this.aimAt(target);
            if (this.xbAir) {
               this.setNoGravity(true);
               this.setDeltaMovement(0.0, 0.0, 0.0);
            }
            int len = this.xbFast ? Tuning.XB_FAST_LOAD_TICKS : Tuning.XB_LOAD_TICKS;
            if (this.xbTicks == 2) {
               this.playSound(SoundEvents.CROSSBOW_LOADING_START.value(), 1.5F, 1.0F);
            } else if (this.xbTicks == len / 2) {
               this.playSound(SoundEvents.CROSSBOW_LOADING_MIDDLE.value(), 1.5F, 1.0F);
            } else if (this.xbTicks == len - 1) {
               this.playSound(SoundEvents.CROSSBOW_LOADING_END.value(), 1.5F, 1.0F);
            }
            if (this.xbTicks >= len / 2) {
               this.glint(level);
            }
            if (this.xbTicks >= len && this.xbStocking) {
               this.finishStock(level, target);
            } else if (this.xbTicks >= len) {
               this.setItemSlot(EquipmentSlot.MAINHAND, this.loadedCrossbow(true));
               this.xbState = XB_AIM;
               this.xbTicks = 0;
               level.broadcastEntityEvent(this, (byte)96);
            }
         }
         case XB_AIM -> {
            this.aimAt(target);
            this.glint(level);
            if (this.xbAir) {
               this.setNoGravity(true);
               this.setDeltaMovement(0.0, 0.0, 0.0);
            }
            if (this.xbTicks >= 5) {
               // The feint: you raise your shield, he keeps aiming for a moment as if waiting, then fires anyway (at once if you lower it).
               if (!this.xbAir && !this.xbFeinted && target instanceof Player blocker && blocker.isBlocking() && this.random.nextFloat() < Tuning.XB_STALL_CHANCE) {
                  this.xbFeinted = true;
                  this.xbHold = Tuning.XB_STALL_MIN + this.random.nextInt(Tuning.XB_STALL_RANGE);
               }
               if (this.xbHold > 0) {
                  this.xbHold--;
                  if (target instanceof Player waiting && !waiting.isBlocking()) {
                     this.xbHold = 0;
                  }
               }
               if (this.xbHold <= 0) {
                  this.shootCrossbow(level, target);
               }
            }
         }
         case XB_FIRE -> {
            if (this.xbAir) {
               this.setNoGravity(true);
               this.setDeltaMovement(0.0, 0.0, 0.0);
            }
            if (this.xbChain > 0) {
               // The stocked rockets follow the first one, one after another.
               this.aimAt(target);
               if (--this.xbChainGap <= 0) {
                  this.fireChain(level, target);
               }
            } else if (this.xbTicks >= Tuning.XB_SHOT_TICKS) {
               this.finishCrossbow(level);
            }
         }
         case XB_BARRAGE -> {
            this.aimAt(target);
            if (this.xbAir) {
               this.setNoGravity(true);
               this.setDeltaMovement(0.0, 0.0, 0.0);
            }
            int[] at = this.xbAir ? Tuning.BARRAGE_AIR_TICKS : Tuning.BARRAGE_GROUND_TICKS;
            for (int i = 0; i < at.length; i++) {
               if (this.xbTicks == at[i]) {
                  this.launchStrike(level, i);
               }
            }
            if (this.xbTicks >= (this.xbAir ? Tuning.BARRAGE_AIR_LEN : Tuning.BARRAGE_GROUND_LEN)) {
               this.finishCrossbow(level);
            }
         }
         default -> {
         }
      }
      return this.xbState != XB_NONE;
   }

   private void startLoad(ServerLevel level) {
      if (this.xbBarrage) {
         this.startBarrage(level);
         return;
      }
      this.xbState = XB_LOAD;
      this.xbTicks = 0;
      int kind = (this.xbAir ? 2 : 0) + (this.xbFast ? 1 : 0);
      level.broadcastEntityEvent(this, (byte)(90 + kind));
      // The warning: red outline and the alert sound, the whole time he loads. A stocking reload has them too, so you cannot tell it from a real shot (the feint).
      level.broadcastEntityEvent(this, (byte)81);
      this.playSound(ModSounds.COMBO_WARNING, 2.5F, 1.0F);
   }

   /** A player swung a mace at him: no damage. When he is free he does the whole parry; when busy it is only the clang. */
   private void maceParry(ServerLevel level, Player attacker, float amount) {
      if (this.maceParryTicks >= 0) {
         return;
      }
      float back = Math.min(amount * Tuning.PARRY_REFLECT_MULT, Tuning.PARRY_REFLECT_CAP);
      boolean busy = this.xbState != XB_NONE || this.action != 0 || this.windTicks > 0 || this.diving || this.swapTicks > 0 || this.eatTicks > 0 || this.comboWind > 0
         || this.parryStagger > 0 || this.spotTicks > 0 || this.armoringTicks > 0 || this.unarmTicks > 0 || this.shieldTicks > 0 || this.enrageTicks > 0 || this.hardTicks >= 0
         || this.getMainHandItem().is(net.minecraft.world.item.Items.MACE);
      if (busy) {
         this.playSound(ModSounds.ELI_PARRY, 1.4F, 1.0F);
         if (attacker instanceof net.minecraft.server.level.ServerPlayer hit) {
            EliSummon.hitstop(hit, Tuning.MACE_PARRY_FREEZE_TICKS);
         }
         if (back > 0.0F && attacker.isAlive()) {
            attacker.hurtServer(level, ModDamage.parryReflect(level, this), back);
         }
         return;
      }
      this.maceParryBack = back;
      this.maceParryTicks = 0;
      this.maceParryFoe = attacker;
      this.getNavigation().stop();
      level.broadcastEntityEvent(this, (byte)101);
      if (this.maceParryTalk <= 0) {
         this.maceParryTalk = Tuning.MACE_PARRY_TALK_COOLDOWN;
         this.slothCooldown = 0;
         this.sloth(this.isEnraged() ? SlothLines.PARRY_P2 : SlothLines.PARRY_P1);
      }
   }

   private void tickMaceParry(ServerLevel level) {
      Player foe = this.maceParryFoe;
      if (foe != null && foe.isAlive()) {
         this.getLookControl().setLookAt(foe, 60.0F, 60.0F);
      }
      int t = ++this.maceParryTicks;
      int knock = Tuning.MACE_PARRY_ANIM_TICKS + Tuning.MACE_PARRY_HOLD_TICKS;
      if (t == Tuning.MACE_PARRY_CONTACT_TICK) {
         // The blades meet.
         double yaw = Math.toRadians(this.getYHeadRot());
         level.sendParticles(ParticleTypes.CRIT, this.getX() - Math.sin(yaw) * 1.0, this.getY() + 1.3, this.getZ() + Math.cos(yaw) * 1.0, 14, 0.25, 0.25, 0.25, 0.25);
         this.playSound(ModSounds.ELI_PARRY, 1.6F, 1.0F);
         if (foe instanceof net.minecraft.server.level.ServerPlayer hit) {
            EliSummon.hitstop(hit, Tuning.MACE_PARRY_FREEZE_TICKS);
         }
         if (foe != null && foe.isAlive() && this.maceParryBack > 0.0F) {
            foe.hurtServer(level, ModDamage.parryReflect(level, this), this.maceParryBack);
         }
         this.maceParryBack = 0.0F;
      } else if (t == Tuning.MACE_PARRY_ANIM_TICKS) {
         level.broadcastEntityEvent(this, (byte)103);
      } else if (t == knock) {
         level.broadcastEntityEvent(this, (byte)102);
         if (foe != null && foe.isAlive() && this.distanceTo(foe) < 8.0F) {
            // Thrown away from him (knockback resistance still counts, like the vanilla knockback).
            double kx = foe.getX() - this.getX();
            double kz = foe.getZ() - this.getZ();
            double kl = Math.max(0.01, Math.sqrt(kx * kx + kz * kz));
            double kb = Tuning.MACE_PARRY_KNOCKBACK * (1.0 - Math.min(1.0, foe.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE)));
            foe.setDeltaMovement(foe.getDeltaMovement().add(kx / kl * kb, Tuning.MACE_PARRY_LIFT, kz / kl * kb));
            foe.hurtMarked = true;
         }
      } else if (t >= knock + Tuning.MACE_PARRY_ANIM_TICKS) {
         level.broadcastEntityEvent(this, (byte)97);
         this.maceParryTicks = -1;
         this.maceParryFoe = null;
      }
   }

   private void startBarrage(ServerLevel level) {
      this.xbState = XB_BARRAGE;
      this.xbTicks = 0;
      // The barrage spends the whole stock.
      this.xbStock = 0;
      this.xbPlan = PLAN_KEEP;
      this.syncStock(level);
      this.setItemSlot(EquipmentSlot.MAINHAND, this.loadedCrossbow(true));
      level.broadcastEntityEvent(this, (byte)(this.xbAir ? 100 : 99));
      level.broadcastEntityEvent(this, (byte)81);
      this.playSound(ModSounds.COMBO_WARNING, 2.5F, 1.0F);
   }

   /** At 3 or more stocked he decides what the stock is for: the barrage, a chain of normal shots, or keep stocking (always the barrage at the maximum). */
   private void rollPlan() {
      if (this.xbStock >= Tuning.BARRAGE_STOCK) {
         this.xbPlan = PLAN_BARRAGE;
      } else if (this.xbStock >= Tuning.BARRAGE_MIN_STOCK) {
         float roll = this.random.nextFloat();
         this.xbPlan = roll < Tuning.PLAN_BARRAGE_CHANCE ? PLAN_BARRAGE : (roll < Tuning.PLAN_BARRAGE_CHANCE + Tuning.PLAN_CHAIN_CHANCE ? PLAN_CHAIN : PLAN_KEEP);
      }
   }

   /** Stocked without a reload, because the fight never gave him room for one: a spark and a twinkle, a new star, and the plan is rolled as usual. */
   private void meleeStock(ServerLevel level) {
      this.xbStock++;
      this.syncStock(level);
      level.sendParticles(ParticleTypes.FIREWORK, this.getX(), this.getY() + 1.3, this.getZ(), 8, 0.25, 0.3, 0.25, 0.06);
      level.playSound(null, this.getX(), this.getY() + 1.3, this.getZ(), SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.HOSTILE, 1.2F, 1.6F);
      this.rollPlan();
      if (this.xbStock >= Tuning.BARRAGE_STOCK) {
         this.slothCooldown = 0;
         this.sloth(this.isEnraged() ? SlothLines.FIVE_P2 : SlothLines.FIVE_P1);
      }
   }

   /** The stocking reload is done: one more rocket stocked, a spark to count by, and sometimes straight into a stun slam while you are still bracing for a shot. */
   private void finishStock(ServerLevel level, LivingEntity target) {
      this.xbStock++;
      this.xbStocking = false;
      level.broadcastEntityEvent(this, (byte)97);
      level.broadcastEntityEvent(this, (byte)80);
      this.syncStock(level);
      this.rollPlan();
      this.xbState = XB_NONE;
      this.xbTicks = 0;
      this.xbCool = Tuning.STOCK_AFTER_COOLDOWN;
      this.xbStockCool = Tuning.STOCK_COOLDOWN;
      this.restoreWeapon();
      double yaw = Math.toRadians(this.getYHeadRot());
      level.sendParticles(ParticleTypes.FIREWORK, this.getX() - Math.sin(yaw) * 0.8 + Math.cos(yaw) * 0.3, this.getY() + 1.35, this.getZ() + Math.cos(yaw) * 0.8 + Math.sin(yaw) * 0.3, 8, 0.1, 0.1, 0.1, 0.06);
      this.playSound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 0.8F, 1.6F);
      // Voice: the fifth one gets its line; the others sometimes taunt (phase one only).
      this.slothCooldown = 0;
      if (this.xbStock >= Tuning.BARRAGE_STOCK) {
         this.sloth(this.isEnraged() ? SlothLines.FIVE_P2 : SlothLines.FIVE_P1);
      } else if (!this.isEnraged() && this.random.nextFloat() < Tuning.FEINT_LINE_CHANCE) {
         this.sloth(SlothLines.FEINT_P1);
      }
      if (target != null && this.distanceTo(target) <= Tuning.STOCK_SLAM_DIST && this.random.nextFloat() < Tuning.STOCK_SLAM_CHANCE) {
         this.openerSlam = true;
      }
   }

   /** The ground height under a mark (looks a few blocks down from the target's height); keeps the old height over a gap. */
   private double strikeGround(ServerLevel level, double x, double py, double z, double fallback) {
      BlockPos bp = BlockPos.containing(x, py + 1.0, z);
      for (int dy = 0; dy < 10; dy++) {
         BlockPos b = new BlockPos(bp.getX(), bp.getY() - dy, bp.getZ());
         if (!level.getBlockState(b).isAir() && level.getBlockState(b.above()).isAir()) {
            return b.getY() + 1.0;
         }
      }
      return fallback;
   }

   /**
    * The barrage is decided: every mark appears on the ground right away (the first on you, the rest around you), before he even moves, and they follow / wander
    * around you. A mark only starts its countdown when its rocket leaves his crossbow (see launchStrike), so a ground barrage is: warnings, wind-up, long wait.
    * An aerial one has the whole rise as the wait.
    */
   private void placeStrikes(ServerLevel level, LivingEntity target) {
      Vec3 p = target.position();
      for (int index = 0; index < Tuning.BARRAGE_GROUND_TICKS.length; index++) {
         Strike st = new Strike();
         st.index = index;
         st.target = target;
         st.onTarget = index == 0;
         double x = p.x;
         double z = p.z;
         if (!st.onTarget) {
            // Start somewhere around you, not too close to the marks already placed (a few tries, then the last one stands).
            for (int attempt = 0; attempt < 16; attempt++) {
               double a = this.random.nextDouble() * Math.PI * 2.0;
               double r = Tuning.STRIKE_SCATTER_MIN + this.random.nextDouble() * (Tuning.STRIKE_SCATTER_MAX - Tuning.STRIKE_SCATTER_MIN);
               x = p.x + Math.cos(a) * r;
               z = p.z + Math.sin(a) * r;
               boolean clear = true;
               for (Strike o : this.strikes) {
                  if (o.launched) {
                     continue;
                  }
                  double ddx = o.x - x;
                  double ddz = o.z - z;
                  if (ddx * ddx + ddz * ddz < Tuning.STRIKE_MIN_GAP * Tuning.STRIKE_MIN_GAP) {
                     clear = false;
                     break;
                  }
               }
               if (clear) {
                  break;
               }
            }
            st.ang = Math.atan2(z - p.z, x - p.x);
            st.rad = Math.sqrt((x - p.x) * (x - p.x) + (z - p.z) * (z - p.z));
            // Each one circles you at its own slow pace and drifts in and out.
            st.dAng = (0.5 + this.random.nextDouble() * 0.5) * Tuning.STRIKE_WANDER_ANGLE * (this.random.nextBoolean() ? 1.0 : -1.0);
            st.dRad = (0.5 + this.random.nextDouble() * 0.5) * Tuning.STRIKE_WANDER_RADIAL * (this.random.nextBoolean() ? 1.0 : -1.0);
         }
         st.x = x;
         st.z = z;
         st.y = this.strikeGround(level, x, p.y, z, p.y);
         this.strikes.add(st);
      }
      this.playSound(SoundEvents.FIREWORK_ROCKET_TWINKLE, 2.0F, 0.5F);
   }

   /** Rocket number `index` leaves his crossbow now: its mark starts the countdown, sparks and the launch sound, and (for the first) his voice. */
   private void launchStrike(ServerLevel level, int index) {
      Strike st = null;
      for (Strike o : this.strikes) {
         if (!o.launched && o.index == index) {
            st = o;
            break;
         }
      }
      if (st == null) {
         return;
      }
      st.launched = true;
      st.launchAge = st.age;
      st.landAt = st.age + (this.xbAir ? Tuning.STRIKE_WARN_TICKS_AIR : Tuning.STRIKE_WARN_TICKS_GROUND);
      double yaw = Math.toRadians(this.getYHeadRot());
      st.mx = this.getX() - Math.sin(yaw) * 0.8 + Math.cos(yaw) * 0.3;
      st.mz = this.getZ() + Math.cos(yaw) * 0.8 + Math.sin(yaw) * 0.3;
      st.my = this.getY() + 1.35;
      if (index == 0) {
         // Voice: said as the first rocket leaves. "Try parrying these" only when the player actually holds Eli's Sword.
         this.slothCooldown = 0;
         boolean p2 = this.isEnraged();
         boolean sword = st.target instanceof Player held && (held.getMainHandItem().is(ModItems.ELI_SWORD) || held.getOffhandItem().is(ModItems.ELI_SWORD));
         this.sloth(this.xbAir ? (p2 ? (sword ? SlothLines.AERIAL_VOLLEY_P2 : SlothLines.AERIAL_VOLLEY_P2_NO_SWORD) : SlothLines.AERIAL_VOLLEY_P1) : (p2 ? SlothLines.VOLLEY_P2 : SlothLines.VOLLEY_P1));
      }
      level.sendParticles(ParticleTypes.FIREWORK, st.mx, st.my, st.mz, 10, 0.05, 0.3, 0.05, 0.25);
      level.playSound(null, st.mx, st.my, st.mz, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 2.0F, 1.0F);
   }

   /** A streak of his rocket trail (same particles as the crossbow shot) between two heights. */
   private static void rocketTrail(ServerLevel level, double x, double z, double yFrom, double yTo) {
      for (int k = 0; k < 8; k++) {
         double y = yFrom + (yTo - yFrom) * (k / 7.0);
         level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x, y, z, 1, 0.03, 0.03, 0.03, 0.0);
      }
      level.sendParticles(ParticleTypes.END_ROD, x, yTo, z, 1, 0.0, 0.0, 0.0, 0.0);
   }

   /**
    * Every tick: move the marks that are still free and draw them, count down the ones whose rocket has left, lock them (a click and a white ring) when the rocket
    * starts its fall, bring each rocket down onto its mark, and land the ones that are due. They land in the order they left, one by one.
    */
   private void tickStrikes(ServerLevel level) {
      for (int i = this.strikes.size() - 1; i >= 0; i--) {
         Strike s = this.strikes.get(i);
         s.age++;
         if (!s.launched && s.age > 200) {
            // A barrage that never got to fire: its warnings do not stay.
            this.strikes.remove(i);
            continue;
         }
         if (s.launched && s.age >= s.landAt) {
            this.strikes.remove(i);
            this.landStrike(level, s.x, s.y, s.z);
            continue;
         }
         int left = s.launched ? s.landAt - s.age : Integer.MAX_VALUE;
         if (!s.locked) {
            if (left <= Tuning.STRIKE_LOCK_TICKS || s.target == null || !s.target.isAlive() || s.target.isRemoved()) {
               // Locked: it stays where it is now, and the rocket starts coming down. Two sounds tell you it has committed (no extra particles: they hid the markers).
               s.locked = true;
               level.playSound(null, s.x, s.y, s.z, SoundEvents.FIREWORK_ROCKET_TWINKLE, SoundSource.HOSTILE, 1.4F, 1.9F);
               level.playSound(null, s.x, s.y, s.z, SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.HOSTILE, 1.8F, 1.6F);
            } else {
               Vec3 tp = s.target.position();
               if (s.onTarget) {
                  s.x = tp.x;
                  s.z = tp.z;
               } else {
                  s.ang += s.dAng;
                  s.rad += s.dRad;
                  if (s.rad < Tuning.STRIKE_SCATTER_MIN) {
                     s.rad = Tuning.STRIKE_SCATTER_MIN;
                     s.dRad = Math.abs(s.dRad);
                  } else if (s.rad > Tuning.STRIKE_SCATTER_MAX) {
                     s.rad = Tuning.STRIKE_SCATTER_MAX;
                     s.dRad = -Math.abs(s.dRad);
                  }
                  s.x = tp.x + Math.cos(s.ang) * s.rad;
                  s.z = tp.z + Math.sin(s.ang) * s.rad;
               }
               s.y = this.strikeGround(level, s.x, tp.y, s.z, s.y);
            }
         }
         // The warning: the stun slam's own marker (rotating target and red ring, no haze), at the strike's size.
         if (s.age % 2 == 0 || s.age <= 2) {
            this.stunRing(level, s.x, s.y + 0.1, s.z, Tuning.STRIKE_RADIUS, false);
         }
         if (!s.launched) {
            continue;
         }
         int since = s.age - s.launchAge;
         if (since >= 1 && since <= Tuning.STRIKE_RISE_TICKS) {
            // Up out of his crossbow, fast, and gone before he lowers it.
            double step = Tuning.STRIKE_RISE_HEIGHT / Tuning.STRIKE_RISE_TICKS;
            rocketTrail(level, s.mx, s.mz, s.my + (since - 1) * step, s.my + since * step);
         }
         if (left <= Tuning.STRIKE_FALL_TICKS) {
            // Down onto the mark, slowly enough to see it coming.
            double step = Tuning.STRIKE_FALL_HEIGHT / Tuning.STRIKE_FALL_TICKS;
            rocketTrail(level, s.x, s.z, s.y + (left + 1) * step, s.y + left * step);
         }
      }
   }

   private void landStrike(ServerLevel level, double x, double y, double z) {
      Vec3 at = new Vec3(x, y, z);
      // The same blast as his crossbow rockets: cyan / teal ball, flash, sculk souls, and the firework sounds.
      EliRockets.burst(level, this, new Vec3(x, y + 0.4, z));
      for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(x - Tuning.STRIKE_RADIUS, y - 1.0, z - Tuning.STRIKE_RADIUS, x + Tuning.STRIKE_RADIUS, y + 3.0, z + Tuning.STRIKE_RADIUS),
            e -> e != this && !(e instanceof Stagnated) && e.isAlive() && !e.isSpectator() && !(e instanceof Player p && p.isCreative()))) {
         double dx = e.getX() - x;
         double dz = e.getZ() - z;
         if (dx * dx + dz * dz > Tuning.STRIKE_RADIUS * Tuning.STRIKE_RADIUS) {
            continue;
         }
         // Not blockable and not parryable (the damage type bypasses shields), so there is no shield check here.
         if (e.hurtServer(level, ModDamage.eliBarrage(level, this), Tuning.BARRAGE_DAMAGE * this.hardMult())) {
            // Getting caught should cost you more than health: a short slowdown makes the next blasts hard to leave.
            e.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS, Tuning.BARRAGE_SLOW_TICKS, 1));
            Vec3 push = e.position().subtract(at).multiply(1.0, 0.0, 1.0);
            if (push.lengthSqr() > 1.0E-4) {
               push = push.normalize().scale(0.5);
               e.setDeltaMovement(e.getDeltaMovement().add(push.x, 0.25, push.z));
               e.hurtMarked = true;
            }
         }
      }
   }

   private void glint(ServerLevel level) {
      double yaw = Math.toRadians(this.getYHeadRot());
      double ex = this.getX() - Math.sin(yaw) * Tuning.XB_GLINT_FORWARD + Math.cos(yaw) * 0.3;
      double ez = this.getZ() + Math.cos(yaw) * Tuning.XB_GLINT_FORWARD + Math.sin(yaw) * 0.3;
      level.sendParticles(ModParticles.XB_GLINT, ex, this.getY() + 1.4, ez, 1, 0.0, 0.0, 0.0, 0.0);
   }

   private void shootCrossbow(ServerLevel level, LivingEntity target) {
      java.util.List<LivingEntity> foeList = this.foeList(level);
      java.util.List<LivingEntity> targets = new java.util.ArrayList<>();
      if (!this.xbAir && foeList.size() >= 3) {
         // Several foes around him: one rocket at each of the nearest, each weaker so one player is not hit three times over.
         for (LivingEntity f : foeList) {
            if (targets.size() < 3) {
               targets.add(f);
            }
         }
      } else {
         targets.add(target);
      }
      boolean multi = targets.size() > 1;
      // Voice (see SlothLines): said the moment he fires. Aerial snipe, several foes (multishot), fast reload, then the normal shot of his phase. Cuts in over the voice cooldown.
      this.slothCooldown = 0;
      if (this.xbAir) {
         this.sloth(this.isEnraged() ? SlothLines.AIR : SlothLines.P1_FAST);
      } else if (multi) {
         this.sloth(SlothLines.MULTI);
      } else if (this.xbFast) {
         this.sloth(this.isEnraged() ? SlothLines.RELOAD : SlothLines.P1_FAST);
      } else {
         this.sloth(this.isEnraged() ? SlothLines.P2_SHOT : SlothLines.P1_SHOT);
      }
      // Whatever he has stocked goes after the first rocket, one by one at the same target (not against several foes).
      int extra = !multi && (this.isEnraged() || Tuning.BARRAGE_IN_PHASE_ONE) ? Math.min(this.xbStock, Tuning.CHAIN_MAX_EXTRA) : 0;
      this.xbChain = extra;
      this.xbChainTotal = 1 + extra;
      this.xbChainGap = Tuning.CHAIN_GAP_TICKS;
      if (extra > 0) {
         this.xbPlan = PLAN_KEEP;
      }
      for (LivingEntity t : targets) {
         double dist = this.distanceTo(t);
         float dmg = this.xbAir ? Tuning.XB_AIR_DAMAGE : EliRockets.damageAt(dist);
         boolean burn = !this.xbAir && dist < 3.0;
         EliRockets.fire(level, this, t, multi ? dmg * 0.6F : dmg * chainFactor(this.xbChainTotal), burn && !multi, this.xbAir, this.rockets);
      }
      this.playSound(ModSounds.XB_FIRE, 3.0F, 1.0F);
      this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 1.0F);
      level.broadcastEntityEvent(this, (byte)(this.xbAir ? 95 : 94));
      this.setItemSlot(EquipmentSlot.MAINHAND, this.loadedCrossbow(false));
      this.xbState = XB_FIRE;
      this.xbTicks = 0;
      if (!this.xbAir) {
         // The recoil.
         net.minecraft.world.phys.Vec3 look = this.getViewVector(1.0F);
         this.setDeltaMovement(this.getDeltaMovement().add(-look.x * 0.22, 0.05, -look.z * 0.22));
      }
   }

   /** Damage of each rocket in a chain of that many (a lone shot is full damage). */
   private static float chainFactor(int count) {
      return count <= 1 ? 1.0F : (count <= 3 ? 0.7F : 0.55F);
   }

   /** The next rocket of a chain: same shot, same sounds, and one star goes out above his head. */
   private void fireChain(ServerLevel level, LivingEntity target) {
      double dist = this.distanceTo(target);
      float dmg = this.xbAir ? Tuning.XB_AIR_DAMAGE : EliRockets.damageAt(dist);
      EliRockets.fire(level, this, target, dmg * chainFactor(this.xbChainTotal), false, this.xbAir, this.rockets);
      this.playSound(ModSounds.XB_FIRE, 3.0F, 1.0F);
      this.playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.0F, 1.0F);
      level.broadcastEntityEvent(this, (byte)(this.xbAir ? 95 : 94));
      this.xbChain--;
      this.xbStock = Math.max(0, this.xbStock - 1);
      this.syncStock(level);
      this.xbChainGap = Tuning.CHAIN_GAP_TICKS;
      this.xbTicks = 0;
   }

   /** The sequence ended normally: the sword comes back (ground), or he dives with the clutch (air). */
   private void finishCrossbow(ServerLevel level) {
      this.xbChain = 0;
      this.strikes.removeIf(st -> !st.launched);
      boolean air = this.xbAir;
      this.xbBarrage = false;
      this.xbStocking = false;
      level.broadcastEntityEvent(this, (byte)97);
      level.broadcastEntityEvent(this, (byte)80);
      this.xbState = XB_NONE;
      this.xbTicks = 0;
      float hp = this.getHealth() / this.getMaxHealth();
      this.xbCool = hp < 0.35F ? Tuning.XB_COOLDOWN_LOW : (this.isEnraged() ? Tuning.XB_COOLDOWN_P2 : Tuning.XB_COOLDOWN_P1);
      if (air) {
         // Down again, always into the water: no smash, no landing spot to aim at, so there is nothing to miss.
         this.xbAir = false;
         this.setNoGravity(false);
         this.diving = true;
         this.forceClutch = true;
         this.smashing = false;
         this.locked = false;
         this.decided = false;
         this.smashAnim = false;
         this.landed = false;
         this.landedFall = 0.0F;
         this.airTicks = 0;
         this.clutchTicks = 0;
         this.clutchPlaced = false;
         this.clutchPos = null;
         this.fallDistance = 0.0;
         this.setDeltaMovement(0.0, -0.3, 0.0);
         level.broadcastEntityEvent(this, (byte)98);
      } else {
         this.restoreWeapon();
      }
   }

   private void restoreWeapon() {
      if (!this.xbPrev.isEmpty()) {
         this.setItemSlot(EquipmentSlot.MAINHAND, this.xbPrev.copy());
      } else {
         this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansSword());
      }
      this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
      this.xbPrev = ItemStack.EMPTY;
      this.refreshStats();
   }

   /** Anything else takes over (phase two, the rage, no target): put everything back. */
   private void abortCrossbow(ServerLevel level) {
      // A barrage cut short: the rockets that never left his crossbow do not land.
      this.strikes.removeIf(st -> !st.launched);
      this.xbChain = 0;
      if (this.xbState != XB_NONE) {
         this.xbState = XB_NONE;
         this.xbTicks = 0;
         this.xbAir = false;
         this.xbBarrage = false;
         this.xbStocking = false;
         this.setNoGravity(false);
         level.broadcastEntityEvent(this, (byte)97);
         level.broadcastEntityEvent(this, (byte)80);
         if (this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.CROSSBOW)) {
            this.restoreWeapon();
         }
      }
   }

   /** A hit on him while the rage parry is up: it bounces off, the attacker is thrown back and he is left open for a moment. */
   private void rageParry(ServerLevel level, DamageSource source) {
      this.playSound(ModSounds.PARRY, 1.6F, 1.0F);
      level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.2, this.getZ(), 20, 0.4, 0.3, 0.4, 0.3);
      level.broadcastEntityEvent(this, (byte)84);
      if (source.getEntity() instanceof LivingEntity attacker) {
         double dx = attacker.getX() - this.getX();
         double dz = attacker.getZ() - this.getZ();
         double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
         attacker.setDeltaMovement(attacker.getDeltaMovement().add(dx / dl * 0.7, 0.25, dz / dl * 0.7));
         attacker.hurtMarked = true;
      }
      this.parryWin = 0;
      this.parryStagger = Tuning.RAGE_PARRY_STAGGER;
      this.parryGap = Tuning.RAGE_PARRY_GAP + this.random.nextInt(Tuning.RAGE_PARRY_GAP_RANGE);
      this.setGuard(false);
   }

   private void endRage(ServerLevel level) {
      this.rageTicks = 0;
      this.entityData.set(RAGING, false);
      this.parryWin = 0;
      this.parryStagger = 0;
      this.setGuard(false);
      this.combo = 0;
      if (this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE) && !this.axeSwap) {
         this.setItemSlot(EquipmentSlot.MAINHAND, this.ethansSword());
         this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
      }
      level.broadcastEntityEvent(this, (byte)80);
   }

   private int slothCooldown;
   private int lastSloth = -1;
   private int tauntTimer = 200;

   /** Phase two: one of 5L0TH's lines from this group, with its on-screen caption. */
   private void sloth(int[] group) {
      if (this.slothCooldown > 0 || !(this.level() instanceof ServerLevel level)) {
         return;
      }
      int pick = group[this.random.nextInt(group.length)];
      if (pick == this.lastSloth) {
         pick = group[(java.util.Arrays.binarySearch(group, pick) + 1) % group.length];
      }
      this.lastSloth = pick;
      this.slothCooldown = 60;
      this.playSound(ModSounds.SLOTH[pick], 2.0F, 1.0F);
      String text = SlothLines.text(pick);
      if (text != null) {
         for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(this) < 48.0 * 48.0) {
               ServerPlayNetworking.send(player, new CaptionPayload(text, SlothLines.ticks(pick)));
            }
         }
      }
   }

   /** Sword-fight behavior each tick: the heavy third swing and its tell, crit hops, strafing behind the shield, the axe against a held-up shield. */
   private void tickMelee(ServerLevel level, LivingEntity target) {
      // Parry rage: too many parries and he picks up the axe for a while, swinging only its heavy wind-up strike.
      if (this.parryClock > 0 && --this.parryClock == 0) {
         this.parryMelee = 0;
         this.parryMace = 0;
      }
      boolean raging = this.rageTicks > 0;
      if (raging) {
         this.combo = Math.max(this.combo, Tuning.SWEATY_COMBO_HITS);
         if (this.swapTicks <= 0 && !this.diving && this.windTicks <= 0 && !this.axeSwap && this.parryWin <= 0 && !this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE)) {
            this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_AXE));
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
         }
         // The left eye burns red.
         double hr = Math.toRadians(this.getYHeadRot());
         double ex = this.getX() + Math.cos(hr) * 0.125 - Math.sin(hr) * 0.28;
         double ez = this.getZ() + Math.sin(hr) * 0.125 + Math.cos(hr) * 0.28;
         level.sendParticles(new net.minecraft.core.particles.DustParticleOptions(0xFF1010, 0.7F), ex, this.getY() + 1.73, ez, 2, 0.02, 0.02, 0.02, 0.0);
         // The sword parry: now and then he raises his guard for a moment. A hit into it bounces off and leaves him open.
         if (this.parryStagger > 0) {
            this.parryStagger--;
         } else if (this.parryWin > 0) {
            if (--this.parryWin == 0) {
               this.endSwordGuard();
            }
         } else if (this.comboWind <= 0 && target != null && this.distanceTo(target) < 6.0F && this.onGround() && --this.parryGap <= 0) {
            this.parryWin = Tuning.RAGE_PARRY_WINDOW;
            this.parryGap = Tuning.RAGE_PARRY_GAP + this.random.nextInt(Tuning.RAGE_PARRY_GAP_RANGE);
            this.getNavigation().stop();
            this.startSwordGuard();
         }
         if (--this.rageTicks <= 0) {
            this.endRage(level);
            raging = false;
         }
      }
      boolean sword = (this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.NETHERITE_SWORD) || (raging && this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE)))
         && this.swapTicks <= 0 && !this.diving && this.windTicks <= 0 && this.eatTicks <= 0;
      if (this.critCool > 0) {
         this.critCool--;
      }
      if (this.slothCooldown > 0) {
         this.slothCooldown--;
      }
      if (this.isEnraged() && sword && target != null && this.distanceTo(target) < 10.0F && --this.tauntTimer <= 0) {
         this.tauntTimer = 240 + this.random.nextInt(240);
         this.sloth(SlothLines.TAUNT);
      }
      if (this.axeCool > 0) {
         this.axeCool--;
      }
      // The heavy swing: the tell is a red outline, a ringing hit sound and sparks at his sword, then the swing lands (a bigger knockback).
      if (this.lightWind > 0) {
         this.faceTarget();
         boolean stopped = !sword || target == null || !target.isAlive() || this.swapTicks > 0 || this.diving || this.shieldTicks > 0 || this.maceParryTicks >= 0 || this.comboWind > 0 || this.exhaustTicks > 0 || this.hardTicks >= 0;
         if (stopped) {
            this.lightWind = 0;
            level.broadcastEntityEvent(this, (byte)97);
         } else if (--this.lightWind == 0) {
            if (this.distanceTo(target) <= Tuning.SWEATY_COMBO_REACH) {
               if (this.guardUp) {
                  this.setGuard(false);
                  this.guardDown = Tuning.SWEATY_GUARD_DROP_TICKS;
               }
               this.combo++;
               if (this.swordHit(level, target, false)) {
                  this.rhythmSwung();
               }
            }
         }
      }
      if (this.comboWind > 0) {
         this.faceTarget();
         if (this.comboWind % 2 == 0) {
            level.sendParticles(ParticleTypes.CRIT, this.getX(), this.getY() + 1.6, this.getZ(), 4, 0.4, 0.3, 0.4, 0.1);
         }
         if (--this.comboWind == 0) {
            level.broadcastEntityEvent(this, (byte)80);
            this.combo = 0;
            if (this.relicPlan) {
               this.relicPlan = false;
               if (target != null && target.isAlive() && this.distanceTo(target) <= Tuning.SWEATY_COMBO_REACH) {
                  this.relicHit(level, target);
               }
            } else if (target != null && target.isAlive() && this.distanceTo(target) <= Tuning.SWEATY_COMBO_REACH) {
               this.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
               this.swordHit(level, target, true);
               if (target instanceof Player blocker && blocker.isBlocking()) {
                  // The axe breaks a shield that is still up, for a shorter time than a vanilla axe.
                  blocker.getCooldowns().addCooldown(blocker.getUseItem().copy(), Tuning.ELI_HEAVY_SHIELD_TICKS);
                  blocker.stopUsingItem();
                  this.playSound(SoundEvents.SHIELD_BREAK.value(), 1.0F, 1.0F);
               }
               this.playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2F, 0.8F);
            }
            this.guardDown = Tuning.SWEATY_GUARD_DROP_TICKS;
            if (this.sweaty && this.rageTicks <= 0) {
               this.heavyDue = false;
               this.startStandoff(level);
            }
         }
         return;
      }
      if (sword && target != null && (this.sweaty && !raging ? this.heavyDue : this.combo >= Tuning.SWEATY_COMBO_HITS) && this.standoff <= 0 && this.lightWind <= 0 && this.distanceTo(target) < 3.0F && (!this.guardUp || this.guardHold <= 0)) {
         if (this.guardUp) {
            this.setGuard(false);
         }
         this.relicPlan = this.sweaty && !raging && this.isEnraged() && this.random.nextFloat() < Tuning.ELI_RELIC_CHANCE;
         int wind = this.relicPlan ? Tuning.ELI_RELIC_WIND : (raging ? Tuning.RAGE_WIND : Tuning.SWEATY_COMBO_WIND);
         this.guardDown = wind + Tuning.SWEATY_GUARD_DROP_TICKS;
         this.comboWind = wind;
         this.getNavigation().stop();
         this.playSound(ModSounds.COMBO_WARNING, 2.5F, 1.0F);
         level.broadcastEntityEvent(this, (byte)(this.relicPlan ? 118 : (raging ? 117 : 116)));
         level.broadcastEntityEvent(this, (byte)81);
         return;
      }
      // Crit hop: a jump toward the target, so the swing on the way down is a crit.
      if (sword && !raging && this.standoff <= 0 && !this.guardUp && target != null && this.onGround() && this.critCool <= 0 && this.distanceTo(target) > 2.0F && this.distanceTo(target) < 4.0F
         && this.random.nextFloat() < Tuning.SWEATY_CRIT_CHANCE) {
         double dx = target.getX() - this.getX();
         double dz = target.getZ() - this.getZ();
         double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
         this.setDeltaMovement(dx / dl * 0.2, 0.46, dz / dl * 0.2);
         this.critCool = Tuning.SWEATY_CRIT_COOLDOWN;
      }
      if (this.sweaty && sword && !raging) {
         this.tickRhythm(target);
      }
      // Strafing: circling the target while the shield is up.
      if (this.guardUp && target != null && this.onGround() && this.distanceTo(target) < 6.0F) {
         if (--this.strafeTicks <= 0) {
            this.strafeDir = -this.strafeDir;
            this.strafeTicks = 30 + this.random.nextInt(30);
         }
         double dx = target.getX() - this.getX();
         double dz = target.getZ() - this.getZ();
         double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
         Vec3 m = this.getDeltaMovement();
         this.setDeltaMovement(m.x - dz / dl * this.strafeDir * Tuning.SWEATY_STRAFE, m.y, m.z + dx / dl * this.strafeDir * Tuning.SWEATY_STRAFE);
      }
      // A player who keeps the shield up for a few seconds gets the axe.
      if (sword && !raging && this.axeCool <= 0 && target instanceof Player p && this.distanceTo(p) < 5.0F) {
         if (p.isBlocking() && !p.getCooldowns().isOnCooldown(p.getUseItem())) {
            if (++this.blockTicks >= Tuning.SWEATY_AXE_AFTER) {
               this.blockTicks = 0;
               this.axeSwap = true;
               this.axeIdle = 0;
               this.setGuard(false);
               this.startSwap(false);
            }
         } else if (this.blockTicks > 0) {
            this.blockTicks--;
         }
      }
      // With the axe out: back to the sword once the shield is down or the player stopped blocking.
      if (this.axeSwap && this.swapTicks <= 0 && this.shieldTicks <= 0 && this.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.DIAMOND_AXE)) {
         if (target instanceof Player p && p.isBlocking() && !p.getCooldowns().isOnCooldown(p.getUseItem()) && this.distanceTo(p) < 6.0F) {
            this.axeIdle = 0;
         } else if (++this.axeIdle >= 24) {
            this.axeSwap = false;
            this.axeCool = Tuning.SWEATY_AXE_COOLDOWN;
            this.startSwap(false);
         }
      }
   }

   // ---- rhythm, food and fire ----

   private static final int[][] RHYTHMS = {{1, 1, 0}, {0, 1, 0}, {1, 0, 1, 0}, {1, 1, 0, 1, 0}, {0, 1, 1, 0}};

   /** A sword swing landed: the pattern moves on, and a strafe step starts the next time it is one. */
   private void rhythmSwung() {
      this.rhythmStep++;
      this.rhythmNext();
   }

   private void rhythmNext() {
      if (this.rhythmStep >= this.rhythm.length) {
         // Every pattern ends in the heavy swing, so it is never a surprise.
         this.heavyDue = true;
         return;
      }
      if (this.rhythm[this.rhythmStep] == 0) {
         int base = this.isEnraged() || this.hardStage() > 0 ? Tuning.ELI_STRAFE_MIN / 2 : Tuning.ELI_STRAFE_MIN;
         this.rhythmStrafe = base + this.random.nextInt(Tuning.ELI_STRAFE_RANGE);
         this.strafeDir = this.random.nextBoolean() ? 1 : -1;
      }
   }

   /** The strafe step: he circles the target facing it, and no swing happens until it is over. */
   private void tickRhythm(LivingEntity target) {
      if (this.voiceCool > 0) {
         this.voiceCool--;
      }
      if (this.standoff > 0) {
         this.tickStandoff(target);
         return;
      }
      if (this.rhythmStrafe <= 0) {
         if (this.rhythmStep < this.rhythm.length && this.rhythm[this.rhythmStep] == 0) {
            this.rhythmNext();
         }
         return;
      }
      this.rhythmStrafe--;
      if (target == null || !this.onGround()) {
         return;
      }
      this.faceTarget();
      double dx = target.getX() - this.getX();
      double dz = target.getZ() - this.getZ();
      double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
      // Hold a spacing of about 3 blocks: a step back when close, a step in when far.
      double radial = dl < 2.4 ? -0.05 : (dl > 3.6 ? 0.05 : 0.0);
      Vec3 m = this.getDeltaMovement();
      this.setDeltaMovement(m.x - dz / dl * this.strafeDir * Tuning.ELI_STRAFE_SPEED + dx / dl * radial, m.y, m.z + dx / dl * this.strafeDir * Tuning.ELI_STRAFE_SPEED + dz / dl * radial);
      if (this.rhythmStrafe == 0) {
         this.rhythmStep++;
         this.rhythmNext();
      }
   }

   /** After a heavy swing: he stops attacking and circles for a few seconds. Shorter in phase two. */
   private void startStandoff(ServerLevel level) {
      boolean two = this.phaseTwoVoice();
      this.standoff = (two ? Tuning.ELI_STANDOFF_P2_MIN : Tuning.ELI_STANDOFF_P1_MIN) + this.random.nextInt(two ? Tuning.ELI_STANDOFF_P2_RANGE : Tuning.ELI_STANDOFF_P1_RANGE);
      this.standoffAge = 0;
      this.standoffDir = this.random.nextBoolean() ? 1 : -1;
      this.rhythmStrafe = 0;
      if (this.voiceCool <= 0 && this.random.nextFloat() < 0.6F) {
         this.voiceCool = Tuning.ELI_STANDOFF_VOICE_GAP;
         if (two) {
            this.hardVoice(level, ModSounds.STANDOFF_P2, STANDOFF_TEXT_P2);
         } else {
            this.hardVoice(level, ModSounds.STANDOFF_P1, null);
         }
      }
   }

   private void endStandoff() {
      this.standoff = 0;
      this.rhythm = RHYTHMS[this.random.nextInt(RHYTHMS.length)];
      this.rhythmStep = 0;
      this.heavyDue = false;
      this.rhythmNext();
   }

   /** The standoff: he keeps his eyes on the target and walks around it at a steady distance, no swings. A hit or a rush at him after the first moments ends it. */
   private void tickStandoff(LivingEntity target) {
      this.standoffAge++;
      if (target == null || !target.isAlive()) {
         this.endStandoff();
         return;
      }
      // Rushing him ends it, but only after he has had time to back off to his circling distance.
      if (this.standoffAge >= 40 && this.distanceTo(target) < 1.8F) {
         this.endStandoff();
         return;
      }
      if (--this.standoff <= 0) {
         this.endStandoff();
         return;
      }
      if (!this.onGround()) {
         return;
      }
      this.faceTarget();
      double dx = target.getX() - this.getX();
      double dz = target.getZ() - this.getZ();
      double dl = Math.max(0.01, Math.sqrt(dx * dx + dz * dz));
      double radial = dl < Tuning.ELI_STANDOFF_DIST - 0.8 ? -0.09 : (dl > Tuning.ELI_STANDOFF_DIST + 0.8 ? 0.06 : 0.0);
      double side = Tuning.ELI_STRAFE_SPEED * 0.7 * this.standoffDir;
      Vec3 m = this.getDeltaMovement();
      this.setDeltaMovement(m.x - dz / dl * side + dx / dl * radial, m.y, m.z + dx / dl * side + dz / dl * radial);
   }

   private static final net.minecraft.world.item.Item[] FOODS = {Items.COOKED_BEEF, Items.BREAD, Items.COOKED_PORKCHOP, Items.BAKED_POTATO, Items.COOKED_MUTTON, Items.COOKED_CHICKEN};

   /** Putting himself out and eating. Returns true while he is busy with either. */
   private boolean tickDailyLife(ServerLevel level, LivingEntity target) {
      if (this.foodCool > 0) {
         this.foodCool--;
      }
      if (this.outCool > 0) {
         this.outCool--;
      }
      if (this.hardTicks >= 0 || this.enrageTicks > 0) {
         return false;
      }
      // On fire for too long: he stops, takes out a water bucket and puts himself out.
      if (this.outTicks > 0) {
         this.faceTarget();
         this.getNavigation().stop();
         if (--this.outTicks == 12) {
            this.clearFire();
            this.playSound(SoundEvents.BUCKET_EMPTY, 1.0F, 1.0F);
            this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.0F);
            level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0, this.getZ(), 12, 0.3, 0.5, 0.3, 0.02);
         }
         if (this.outTicks == 0) {
            this.holdTemp(null);
            this.outCool = Tuning.ELI_OUT_COOLDOWN;
            this.playSound(SoundEvents.BUCKET_FILL, 0.8F, 1.0F);
         }
         return true;
      }
      if (this.isOnFire() && !this.isInWater()) {
         this.burnTicks++;
      } else {
         this.burnTicks = 0;
      }
      if (this.burnTicks >= Tuning.ELI_BURN_LIMIT && this.outCool <= 0 && this.onGround() && !this.diving && this.windTicks <= 0 && this.swapTicks <= 0 && this.comboWind <= 0
         && this.foodWind < 0 && this.foodEat <= 0 && this.xbState == XB_NONE && this.action == 0) {
         this.burnTicks = 0;
         this.outTicks = 22;
         this.setGuard(false);
         this.holdTemp(Items.WATER_BUCKET);
         return true;
      }
      // Food: the pearl first.
      if (this.foodWind >= 0) {
         this.faceTarget();
         if (--this.foodWind < 0) {
            net.minecraft.world.phys.Vec3 spot = this.foodSpot;
            this.foodSpot = null;
            if (spot != null && this.spotIsFree(level, spot.x, spot.y, spot.z, true)) {
               level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 50, 0.4, 0.9, 0.4, 0.7);
               this.playSound(SoundEvents.PLAYER_TELEPORT, 1.2F, 1.0F);
               if (!this.randomTeleport(spot.x, spot.y, spot.z, false)) {
                  this.setPos(spot.x, spot.y, spot.z);
               }
               this.getNavigation().stop();
               level.sendParticles(ParticleTypes.PORTAL, this.getX(), this.getY() + 1.0, this.getZ(), 50, 0.4, 0.9, 0.4, 0.7);
               this.foodLeft--;
               this.foodEat = Tuning.ELI_FOOD_TICKS;
               this.holdTemp(FOODS[this.random.nextInt(FOODS.length)]);
            } else {
               this.playSound(SoundEvents.FIRE_EXTINGUISH, 1.0F, 1.0F);
               this.foodCool = 100;
            }
         }
         return true;
      }
      if (this.foodEat > 0) {
         this.faceTarget();
         this.getNavigation().stop();
         if (--this.foodEat % 4 == 0) {
            this.playSound(SoundEvents.GENERIC_EAT.value(), 0.8F, 1.0F);
         }
         if (this.foodEat == 0) {
            this.holdTemp(null);
            this.ownHealingUntil = this.tickCount + 100;
            this.heal(Tuning.ELI_FOOD_HEAL);
            this.foodCool = Tuning.ELI_FOOD_COOLDOWN;
            this.playSound(SoundEvents.PLAYER_BURP, 0.8F, 1.0F);
         }
         return true;
      }
      if (this.foodLeft > 0 && this.foodCool <= 0 && target != null && this.getHealth() <= this.getMaxHealth() * Tuning.ELI_FOOD_BELOW && this.onGround() && !this.diving && this.windTicks <= 0
         && this.swapTicks <= 0 && this.spotTicks <= 0 && this.armoringTicks <= 0 && this.comboWind <= 0 && this.xbState == XB_NONE && this.action == 0 && this.exhaustTicks <= 0) {
         net.minecraft.world.phys.Vec3 spot = this.pickFoodSpot(level, target);
         if (spot == null) {
            this.foodCool = 100;
            return false;
         }
         this.foodSpot = spot;
         this.foodWind = 12;
         this.setGuard(false);
         this.getNavigation().stop();
         this.playSound(SoundEvents.ENDER_PEARL_THROW, 1.2F, 1.0F);
         level.broadcastEntityEvent(this, (byte)106);
         return true;
      }
      if (target == null && ++this.foodReset > 200) {
         this.foodLeft = this.hardStage() > 0 ? Tuning.ELI_FOOD_HARD : Tuning.ELI_FOOD;
      } else if (target != null) {
         this.foodReset = 0;
      }
      return false;
   }

   private int foodReset;

   /** Ground 10 to 16 blocks from the target: out of reach for a moment, but not so far he is lost. */
   private net.minecraft.world.phys.Vec3 pickFoodSpot(ServerLevel level, LivingEntity target) {
      for (int i = 0; i < 14; i++) {
         double ang = this.random.nextDouble() * Math.PI * 2.0;
         double r = Tuning.ELI_FOOD_MIN + this.random.nextDouble() * (Tuning.ELI_FOOD_MAX - Tuning.ELI_FOOD_MIN);
         double x = target.getX() + Math.cos(ang) * r;
         double z = target.getZ() + Math.sin(ang) * r;
         for (int dy = 4; dy >= -5; dy--) {
            double y = Math.floor(target.getY()) + dy;
            if (this.spotIsFree(level, x, y, z, true)) {
               return new net.minecraft.world.phys.Vec3(x, y, z);
            }
         }
      }
      return null;
   }

   /** The clap lands: the hit goes in, and a shield that is still up is knocked down for a few seconds. */
   private void shieldStrike() {
      if (!(this.getTarget() instanceof Player player) || !this.isAlive() || this.distanceTo(player) > 3.5F || !(this.level() instanceof ServerLevel level)) {
         return;
      }
      ItemStack shield = player.isBlocking() ? player.getUseItem().copy() : ItemStack.EMPTY;
      if (this.sweaty) {
         // Elijah is not infected: his axe hit carries no spore exposure.
         if (player.hurtServer(level, ModDamage.ethanSword(level, this), (float)this.getAttributeValue(Attributes.ATTACK_DAMAGE) * this.hardMult())) {
            this.playSound(ModSounds.STAGNATED_HIT, 1.0F, 1.0F);
         }
      } else {
         this.strike(level, player);
      }
      if (!shield.isEmpty() && !player.getCooldowns().isOnCooldown(shield)) {
         player.getCooldowns().addCooldown(shield, Tuning.STAGNATED_SHIELD_DISABLE_TICKS);
         player.stopUsingItem();
         level.broadcastEntityEvent(player, (byte)30);
         this.playSound(SoundEvents.SHIELD_BREAK.value(), 1.0F, 1.0F);
      }
   }

   /** Eli's Sword, swung down from overhead: a diamond sword's damage, stops neither for a shield nor a sword block, and leaves the victim bleeding until healed. */
   private void relicHit(ServerLevel level, LivingEntity target) {
      if (target instanceof Player blocker && blocker.isBlocking()) {
         blocker.getCooldowns().addCooldown(blocker.getUseItem().copy(), Tuning.ELI_RELIC_SHIELD_TICKS);
         blocker.stopUsingItem();
         level.broadcastEntityEvent(blocker, (byte)30);
         this.playSound(SoundEvents.SHIELD_BREAK.value(), 1.0F, 1.0F);
      }
      this.inRelic = true;
      // The ordinary hurt sound is replaced by the bleeding one (played when the effect lands).
      boolean wasSilent = target.isSilent();
      target.setSilent(true);
      boolean hurt = target.hurtServer(level, ModDamage.ethanSword(level, this), Tuning.ELI_RELIC_DAMAGE * this.hardMult());
      target.setSilent(wasSilent);
      this.inRelic = false;
      this.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
      this.playSound(ModSounds.STAGNATED_HIT, 1.2F, 0.8F);
      if (hurt) {
         target.addEffect(new net.minecraft.world.effect.MobEffectInstance(ModEffects.HEMORRHAGE, net.minecraft.world.effect.MobEffectInstance.INFINITE_DURATION, 0, false, false, true));
      }
   }

   private boolean strike(ServerLevel level, Entity target) {
      boolean hit = super.doHurtTarget(level, target);
      if (hit) {
         this.playSound(ModSounds.STAGNATED_HIT, 1.0F, 1.0F);
         if (target instanceof ServerPlayer player && !player.isCreative() && !player.isSpectator()) {
            Hazard.addHit(player, Tuning.STAGNATED_HIT_EXPOSURE);
         }
      }
      return hit;
   }

   @Override
   public int getAmbientSoundInterval() {
      return 200;
   }

   @Override
   protected SoundEvent getAmbientSound() {
      return ModSounds.STAGNATED_IDLE;
   }

   @Override
   protected SoundEvent getHurtSound(DamageSource source) {
      return ModSounds.STAGNATED_HURT;
   }

   @Override
   protected SoundEvent getDeathSound() {
      // His voice at the real death only: nothing when the first lethal hit just starts phase two.
      return this.sweaty ? (this.isEnraged() ? ModSounds.ETHAN_DEATH : null) : ModSounds.STAGNATED_DEATH;
   }

   @Override
   public boolean removeWhenFarAway(double distance) {
      // Elijah is a boss: he stays when the player runs far away.
      return !this.isElijah();
   }
}
