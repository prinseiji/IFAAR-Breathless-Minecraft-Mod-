package com.kodari.breathless;

/**
 * Every number you might want to tweak lives here. Shared by client and server.
 * Times are in seconds unless the name says TICKS (20 ticks = 1 second).
 */
public final class Tuning {
   private Tuning() {
   }

   // ---- Exposure meter (0..100) ----
   /** Seconds to go from 0 to 100 while standing still below Y=0 with no working mask. */
   public static final float FILL_SECONDS = 90.0F;
   /** Fill speed multiplier while sprinting or in the air (jumping). */
   public static final float ACTIVE_MULTIPLIER = 2.0F;
   /** Below this Y (overworld only) the spores are in the air. */
   public static final double HAZARD_Y = 0.0D;

   // ---- Slowness that scales with exposure (meter value -> Slowness level) ----
   public static final float SLOW_TIER_1 = 25.0F;   // Slowness I
   public static final float SLOW_TIER_2 = 50.0F;   // Slowness II
   public static final float SLOW_TIER_3 = 75.0F;   // Slowness III
   public static final float SLOW_TIER_CRIT = 100.0F; // Slowness IV

   // ---- Critical state (meter at 100) ----
   /** Seconds for the screen to fade fully to black once critical. */
   public static final int FADE_SECONDS = 20;
   /** Suffocation damage (half-hearts) when the critical state starts, and how often (ticks). */
   public static final float DAMAGE_START = 1.0F;
   public static final int DAMAGE_INTERVAL_TICKS = 25;
   /** The damage climbs to this value the longer you stay critical, reaching it after DAMAGE_RAMP_SECONDS. */
   public static final float DAMAGE_MAX = 3.0F;
   public static final int DAMAGE_RAMP_SECONDS = 30;
   /** How long the wheeze sound sample is, in ticks. The sound is replayed this often while critical. */
   public static final int WHEEZE_TICKS = 70;

   // ---- Blur / haze pulses (client) ----
   /** The vision-haze pulses start at this exposure and get stronger toward 100. */
   public static final float BLUR_START = 40.0F;
   /** Ticks between pulses at 100% (longer at lower exposure). */
   public static final int BLUR_PERIOD_TICKS = 140;

   // ---- Cure ----
   /** How much an Instant Health potion lowers the meter (needs a working mask), by potion level: I, II, III or more. */
   public static final float PURGE_LEVEL_1 = 30.0F;
   public static final float PURGE_LEVEL_2 = 60.0F;
   public static final float PURGE_LEVEL_3 = 100.0F;
   /** If you heal first and put the mask on later, the cure is remembered this long. */
   public static final int ANTIDOTE_TICKS = 2400;

   // ---- Adrenaline trade-off (F13ND clears the spores) ----
   /** 8.0 = four hearts. */
   public static final float ADRENALINE_DAMAGE = 8.0F;
   /** Cooldown put on the Adrenaline Shot item after it is used as a cure. */
   public static final int ADRENALINE_COOLDOWN_TICKS = 100;

   // ---- F13ND pop-up sequence (all in ticks, counted from the injection; 20 ticks = 1 second) ----
   /** Master switch. false = no pop-ups, the cure still works. */
   public static final boolean POPUPS_ENABLED = true;
   /** Red flash on screen at the moment of the injection. */
   public static final int FLASH_TICKS = 9;
   /** The build-up sound and the loading pop-up start this many ticks after the injection. */
   public static final int BUILDUP_START_TICK = 10;
   /** Length of the build-up sound (6.3 s). The bar drains and the pop-ups pile on during exactly this time. */
   public static final int BUILDUP_TICKS = 126;
   /** How many cover pop-ups pile onto the bar. They start slow and speed up toward the end of the build-up. */
   public static final int POPUP_COUNT = 12;
   public static final int POPUP_FIRST_TICK = BUILDUP_START_TICK + 6;
   /** Tick when the last cover pop-up lands (the bar is completely covered). */
   public static final int POPUP_LAST_TICK = BUILDUP_START_TICK + BUILDUP_TICKS - 14;
   /** How strongly the pop-ups bunch up toward the end (1 = evenly spaced, higher = slower start, faster finish). */
   public static final float POPUP_SPEEDUP = 1.6F;
   /** Tick when the bar is empty: all cover pop-ups and the loading pop-up vanish at once. */
   public static final int POPUP_CLEAR_TICK = BUILDUP_START_TICK + BUILDUP_TICKS;
   /** The red vignette fades out over this many ticks, starting when the cover pop-ups vanish. */
   public static final int VIGNETTE_FADEOUT_TICKS = 12;
   /** The short pause (ticks) before the final pop-up. */
   public static final int POPUP_PAUSE_TICKS = 16;
   /** Tick when the final "event run unsuccessful" pop-up appears (with a red flash). */
   public static final int POPUP_FINAL_TICK = POPUP_CLEAR_TICK + POPUP_PAUSE_TICKS;
   /** Tick when the final pop-up (and the flash) is gone. The whole sequence ends here. */
   public static final int POPUP_END_TICK = POPUP_FINAL_TICK + 55;
   /** How far (in percent points) the % number warbles up and down while the bar drains. */
   public static final int WARBLE_PERCENT = 10;
   public static final float BUILDUP_VOLUME = 0.9F;
   public static final float INJECT_VOLUME = 1.0F;
   public static final float POPUP_SPAM_VOLUME = 0.6F;

   /** The tick cover pop-up number i (0-based) lands on. Shared by the sounds (server) and the drawing (client). */
   public static int popupBornTick(int i) {
      float u = POPUP_COUNT <= 1 ? 0.0F : i / (float)(POPUP_COUNT - 1);
      float eased = 1.0F - (float)Math.pow(1.0F - u, POPUP_SPEEDUP);
      return POPUP_FIRST_TICK + Math.round((POPUP_LAST_TICK - POPUP_FIRST_TICK) * eased);
   }

   // ---- Gas mask / filter ----
   /** Filter life units. One unit is used every DRAIN_INTERVAL_TICKS * 2 ticks (the two filters take turns). */
   public static final int FILTER_MAX = 1200;
   public static final int DRAIN_INTERVAL_TICKS = 10;
   /** How many filters the mask needs to work (the mask holds 2). */
   public static final int FILTERS_REQUIRED = 2;
   /** Filter drains this many times faster while sprinting. */
   public static final int SPRINT_DRAIN = 2;
   /** Visor overlay cracks appear when remaining filter life drops below these fractions. */
   public static final float CRACK_STAGE_1 = 0.50F;
   public static final float CRACK_STAGE_2 = 0.25F;

   // ---- Zombies ----
   /** 90%: remaining filter life is rolled in 3%..25%. 10%: rolled in 25%..50%. */
   public static final float ZOMBIE_MASK_LOW_CHANCE = 0.90F;
   /** Chance a masked zombie drops its mask (with its filters inside). */
   public static final float ZOMBIE_DROP_MASK = 0.12F;
   /** Extra chance (after the mask roll) that only one loose filter drops. */
   public static final float ZOMBIE_DROP_FILTER = 0.12F;
   /** Filter life lost per point of damage when a zombie is hit by an attacker. */
   public static final float ZOMBIE_MASK_WEAR_PER_DAMAGE = 6.0F;
   /** Spore damage to an unmasked zombie, every 20 ticks. */
   public static final float ZOMBIE_SPORE_DAMAGE = 1.0F;

   // ---- Skeletons ----
   /** Detection range multiplier inside the spores (0.6 = 40% shorter). */
   public static final double SKELETON_RANGE_FACTOR = 0.6D;
   /** Extra arrow spread. Vanilla skeleton spread is about 6 to 14, so 7 is roughly 40% worse on Normal. */
   public static final double SKELETON_EXTRA_INACCURACY = 7.0D;

   // ---- Ambience (server plays an 8 second chunk this often while below Y=0) ----
   public static final int AMBIENCE_TICKS = 154;
   /** Open-air (no mask) is loud, behind a working mask it is muffled and quieter. */
   public static final float AMBIENCE_VOLUME_OPEN = 1.0F;
   public static final float AMBIENCE_VOLUME_MASKED = 0.55F;

   // ---- Sound volumes ----
   public static final float SIGH_VOLUME = 0.35F;
   public static final float DAMAGE_SOUND_VOLUME = 0.6F;

   /** How many ticks the unmasked spore streams take to reach your head (lower = faster, tighter following). */
   public static final int SPORE_STREAM_TICKS = 14;

   // ---- 5-L0 (SLOTH) text: silent, stacked letters that only appear while there is exposure in your head ----
   /** Ticks a line takes to fade in, stay, and fade out. */
   public static final int SLOTH_FADE_IN = 30;
   public static final int SLOTH_HOLD = 55;
   public static final int SLOTH_FADE_OUT = 40;
   /** Minimum ticks between any two (non-purge) lines, so it never gets annoying. */
   public static final int SLOTH_COOLDOWN_TICKS = 20 * 25;
   /** Chance (0..1) that a trigger actually speaks. */
   public static final float SLOTH_CHANCE_FIRST_CONTACT = 0.70F;
   public static final float SLOTH_CHANCE_STAGE = 0.65F;
   public static final float SLOTH_CHANCE_CRITICAL = 0.90F;
   public static final float SLOTH_CHANCE_MASK_ON = 0.60F;
   /** Per second, while sprinting with exposure. */
   public static final float SLOTH_CHANCE_SPRINT = 0.06F;
   /** Per second, while wearing a working mask with exposure. */
   public static final float SLOTH_CHANCE_MASKED_IDLE = 0.015F;
   /** Chance for a second line during a purge. The first one always comes. */
   public static final float SLOTH_CHANCE_PURGE_SECOND = 0.40F;

   // ---- Nearby sculk (counted only where the spores can actually reach: through open air, never through walls) ----
   /** How far (blocks) from your head the scan reaches. */
   public static final int SCULK_RADIUS = 6;
   /** Most open-air cells the scan visits (keeps it cheap). */
   public static final int SCULK_MAX_CELLS = 4000;
   /** Sculk score needed for each tier. A sculk block or vein counts 1; a catalyst, shrieker or sensor counts 4. */
   public static final int SCULK_TIER_1 = 8;
   public static final int SCULK_TIER_2 = 30;
   /** Tier 3 is the "Moribund" tier. */
   public static final int SCULK_TIER_3 = 80;
   /** Exposure fill multiplier per tier (0 = no sculk nearby). */
   public static final float[] SCULK_FILL = {1.0F, 1.5F, 2.0F, 3.0F};
   /** Filter wear multiplier per tier. */
   public static final int[] SCULK_DRAIN = {1, 1, 2, 3};

   // ---- Reinforced filters ----
   /** A reinforced filter only wears down on 1 of every this-many wear ticks. */
   public static final int REINFORCED_WEAR_DIVISOR = 2;

   // ---- Spore tonics (purge amounts, meter points) ----
   public static final float TONIC_LESSER_PURGE = 10.0F;
   public static final float TONIC_STRONG_PURGE = 25.0F;

   // ---- Stagnated (5-L0's puppet) ----
   public static final float STAGNATED_HEALTH = 20.0F;
   /** About sprint speed: agile but fragile (a husk). */
   public static final double STAGNATED_SPEED = 0.35;
   public static final double STAGNATED_CHASE_MODIFIER = 1.2;
   public static final double STAGNATED_DAMAGE = 3.0;
   public static final float STAGNATED_HIT_EXPOSURE = 15.0F;
   public static final int STAGNATED_SPOT_TICKS = 17;
   /** Elijah's own spot pose (1.42 s). */
   public static final int SWEATY_SPOT_TICKS = 29;
   public static final double STAGNATED_MAX_SIGHT = 128.0;
   public static final double STAGNATED_UNDEAD_SIGHT = 6.0;
   public static final double STAGNATED_OTHER_SIGHT = 12.0;
   public static final int STAGNATED_MIN_TIER = 3;
   public static final int STAGNATED_SPAWN_ODDS = 45;
   public static final int STAGNATED_COOLDOWN_SECONDS = 90;
   public static final int STAGNATED_MAX_NEAR = 2;
   /** Sculk Nidus: it wakes Stagnateds for players within this many blocks. */
   public static final double NIDUS_RANGE = 48.0;
   /** Chance per heartbeat (every 0.75 s) of a wake-up roll is 1 in this (60 is about one try every 45 seconds). It ignores the sculk tier and the usual cooldown. */
   public static final int NIDUS_SPAWN_ODDS = 60;
   /** How many Stagnateds one Nidus can wake before it goes quiet (it still holds its hearts). */
   public static final int NIDUS_WAKES = 8;
   /** Experience when it is broken (like the other sculk blocks). */
   public static final int NIDUS_XP = 5;
   /** The cave pocket that holds a Nidus: size of the sculk floor patch (blocks, either side of the middle), and how many catalysts and sensors it gets. */
   public static final int NIDUS_POCKET_RX = 9;
   public static final int NIDUS_POCKET_RZ = 6;
   public static final int NIDUS_POCKET_CATALYSTS = 2;
   public static final int NIDUS_POCKET_SENSORS = 4;
   /** Length of the emerge animation (7.92 s). */
   public static final int STAGNATED_EMERGE_TICKS = 159;
   /** Sideways reach beyond the sight radius for a sprinting player (it hears the noise). */
   public static final double STAGNATED_NOISE_FACTOR = 2.0;
   /** It looks this far up and down, ignoring height otherwise (it is oblivious, not precise). */
   /** Echolocation: how far it hears an active sculk sensor (blocks sideways / up and down). */
   public static final int STAGNATED_LISTEN_RADIUS = 20;
   public static final int STAGNATED_LISTEN_HEIGHT = 10;
   /** Armoring animation: 1.04 s long, the armor goes on at 0.67 s. */
   public static final int STAGNATED_ARMOR_TICKS = 21;
   public static final int STAGNATED_ARMOR_EQUIP_AT = 13;
   /** Soldier weapons: 50% iron sword, 25% stone axe, 25% bare-handed. */
   public static final float STAGNATED_SWORD_CHANCE = 0.50F;
   public static final float STAGNATED_AXE_CHANCE = 0.25F;
   /** A held weapon adds its own damage (iron sword +5, stone axe +8), so the base drops: sword hit = 6, axe hit = 9, bare hands = STAGNATED_DAMAGE. */
   public static final double STAGNATED_ARMED_BASE_DAMAGE = 1.0;
   /** How much slower it gets once the iron is on, and again while it holds the axe (they multiply). */
   public static final double STAGNATED_ARMOR_SLOW = 0.20;
   public static final double STAGNATED_AXE_SLOW = 0.15;
   /** The axe's shield-break move: whole animation in ticks (0.71 s), the clap lands at tick 10 (0.5 s), and how long the shield stays disabled. */
   public static final int STAGNATED_SHIELD_TICKS = 15;
   public static final int STAGNATED_SHIELD_STRIKE_AT = 10;
   public static final int STAGNATED_SHIELD_DISABLE_TICKS = 100;
   /** Soldier with a weapon: the longer "spots" pose (1.83 s) where it draws the weapon at 1.04 s (tick 21), and the unarm (0.875 s) where it stashes it at 0.33 s (tick 7). */
   public static final int STAGNATED_SPOT_ARMED_TICKS = 37;
   public static final int STAGNATED_DRAW_AT = 21;
   public static final int STAGNATED_UNARM_TICKS = 18;
   public static final int STAGNATED_UNARM_AT = 7;
   /** How far sideways a target may be before an excavator starts to pillar up toward it. */
   public static final double STAGNATED_PILLAR_RANGE = 3.0;
   // Pickaxe and builder roles
   /** One round of three swings (1.29 s). Harder blocks take more rounds. */
   public static final int STAGNATED_MINE_TICKS = 26;
   /** The "place" animation is 0.63 s. */
   public static final int STAGNATED_PLACE_TICKS = 13;
   /** A builder gives up after this many blocks. */
   public static final int STAGNATED_MAX_BLOCKS = 32;
   public static final boolean STAGNATED_MINE_DROPS = false;
   /** It won't mine anything tougher than this (stone is 1.5, deepslate 3, obsidian 50). */
   public static final float STAGNATED_MINE_MAX_HARDNESS = 8.0F;
   /** It only digs or builds when the target is this close but cannot be reached. */
   public static final double STAGNATED_ACT_RANGE = 14.0;
   /** How far its arm reaches when it breaks a block (the floor under a target above it, or a blocker on the line). */
   public static final double STAGNATED_REACH = 4.5;
   public static final double STAGNATED_VERTICAL = 40.0;
   /** It gives up on a player it can no longer sense after this many ticks (so you can outrun it). */
   public static final int STAGNATED_GIVE_UP_TICKS = 100;

   // Advancements: "A Quiet Place" (5 minutes below Y=0 without sprinting) and "Breathless" (10 minutes below Y=0 with a clean meter).
   public static final int ACH_QUIET_TICKS = 5 * 60 * 20;
   public static final int ACH_CLEAN_TICKS = 10 * 60 * 20;

   /** How far it notices a player: about 16 blocks clean, up to 48 at full exposure; a masked player with a clean meter is nearly invisible. */
   public static double stagnatedSight(float exposure, boolean maskOk) {
      if (exposure <= 0.0F) {
         return maskOk ? 10.0 : 24.0;
      }
      return Math.min(STAGNATED_MAX_SIGHT, 24.0 + 48.0 * Math.min(1.0F, exposure / 100.0F));
   }

   // ---- The sweaty Stagnated (rare diamond mace variant)
   /** Chance that a new soldier is the sweaty one. */
   public static final float SWEATY_CHANCE = 1.0F / 150.0F;
   /** Wind-up (windburst, 0.54 s) with the burst at tick 6 (0.29 s), the smash swing (0.33 s), the clutch (0.63 s) with water placed at tick 4 and picked up at tick 8. */
   public static final int SWEATY_WIND_TICKS = 11;
   public static final int SWEATY_LAUNCH_AT = 6;
   public static final int SWEATY_SMASH_TICKS = 7;
   public static final int SWEATY_CLUTCH_TICKS = 13;
   public static final int SWEATY_CLUTCH_PLACE_AT = 4;
   public static final int SWEATY_CLUTCH_PICKUP_AT = 8;
   /** Upward speed of the wind-charge launch, and how far away the target may be (blocks) for it to launch. */
   public static final double SWEATY_LAUNCH_UP = 1.1;
   public static final double SWEATY_RANGE_MAX = 14.0;
   /** Smash damage = base + fall * per block, capped (12 = 6 hearts). */
   public static final float SWEATY_SMASH_BASE = 4.0F;
   public static final float SWEATY_SMASH_PER_BLOCK = 1.6F;
   public static final float SWEATY_SMASH_MAX = 7.0F;
   /** The cycle: fights with the diamond sword for this many ticks or hits (whichever first), then swaps to the mace for a launch + smash, then swaps back. */
   public static final int SWEATY_SWORD_TICKS = 220;
   public static final int SWEATY_SWORD_HITS = 4;
   /** At the end of the fall he smashes only if the target is within this many blocks (horizontally), otherwise he does the water clutch. */
   public static final double SWEATY_SMASH_REACH = 3.5;
   /** Chance each armor piece drops (the mace always does). Everything drops at about half durability. */
   public static final float SWEATY_ARMOR_DROP = 0.85F;
   /** Chance that a launch is a stun slam (axe down, mace on landing, breaks a shield): normally, and when the target is holding its shield up. */
   public static final float SWEATY_STUN_CHANCE = 0.35F;
   public static final float SWEATY_STUN_CHANCE_SHIELD = 0.7F;
   /** Elijah eats a golden apple (standing still) when his health drops to this fraction, at most this many times per fight, taking this many ticks. */
   public static final float SWEATY_EAT_BELOW = 0.4F;
   public static final int SWEATY_APPLES = 3;
   public static final int SWEATY_EAT_TICKS = 32;
   /** Every Stagnated except the sweaty one withers away above the spore layer: grace period before it starts, then damage once a second. */
   public static final int STAGNATED_SURFACE_GRACE_TICKS = 60;
   public static final float STAGNATED_SURFACE_DAMAGE = 2.0F;
   /** The sweaty one also turns up on the surface: each second a player is above ground the odds are 1 in this, then a long cooldown (seconds). */
   public static final int SWEATY_SURFACE_ODDS = 2700;
   public static final int SWEATY_SURFACE_COOLDOWN_SECONDS = 600;
   /** Breach II on his mace: the smash counts the victim's armor as this much weaker (0.3 = 30%). */
   public static final double SWEATY_BREACH = 0.38;
   /** Boss balance: Elijah's own max health (the other Stagnated stay at STAGNATED_HEALTH). */
   public static final double SWEATY_HEALTH = 100.0;
   /** Stun slam: launches higher (more time to get out of the way) and may hit harder (cap 16 = 8 hearts). */
   public static final double SWEATY_STUN_LAUNCH_UP = 1.5;
   public static final float SWEATY_STUN_MAX = 9.0F;
   /** Steering toward the target in the air: acceleration per tick and top speed (lower = easier to dodge). */
   public static final double SWEATY_STEER = 0.045;
   public static final double SWEATY_STEER_CAP = 0.7;
   /** Before eating he hops away (wind charge) if you are closer than this many blocks; the hop's horizontal speed. */
   public static final double SWEATY_EAT_SAFE = 8.0;
   public static final double SWEATY_FLEE_SPEED = 0.8;
   /** The smash hits things within about this many blocks of him (smaller = a near miss is a miss). */
   public static final double SWEATY_SMASH_RADIUS = 2.2;
   /** Shield: hits within the window that make him raise it, the window (ticks), how long it stays down for a swing, how long an axe disables it. */
   public static final int SWEATY_GUARD_HITS = 2;
   public static final int SWEATY_GUARD_WINDOW = 60;
   public static final int SWEATY_GUARD_DROP_TICKS = 12;
   public static final int SWEATY_GUARD_DISABLE_TICKS = 200;
   /** The stun slam hits a wider area than the plain smash. */
   public static final double SWEATY_STUN_RADIUS = 3.0;
   /** Phase two (the "enrage", after the first lethal hit): intro length in ticks (the 5.5 s animation), the health he comes back with (fraction), when the apple is finished and when the netherite goes on. */
   public static final int SWEATY_ENRAGE_TICKS = 110;
   public static final float SWEATY_ENRAGE_HEALTH = 0.7F;
   public static final int SWEATY_ENRAGE_EAT_DONE = 45;
   public static final int SWEATY_ENRAGE_ARMOR_AT = 70;
   /** Phase two attack rhythm: shorter sword phases and more stun slams. */
   public static final int SWEATY_ENRAGED_SWORD_TICKS = 110;
   public static final int SWEATY_ENRAGED_SWORD_HITS = 2;
   public static final float SWEATY_ENRAGED_STUN_CHANCE = 0.6F;
   /** Gear: Protection level on his armor (diamond and netherite), seconds a player burns after his Fire Aspect sword hit. */
   public static final int SWEATY_PROTECTION = 2;
   public static final float SWEATY_FIRE_SECONDS = 4.0F;
   /** Phase two effect levels (0 = I, 1 = II). */
   public static final int SWEATY_STRENGTH = 0;
   public static final int SWEATY_SPEED = 0;
   /** Ticks his raised shield stays up before he lowers it to swing again. */
   public static final int SWEATY_GUARD_HOLD_TICKS = 50;
   /** Sword fight: hits before the heavy swing, its wind-up ticks, damage multiplier, knockback, reach. */
   public static final int SWEATY_COMBO_HITS = 2;
   public static final int SWEATY_COMBO_WIND = 18;
   public static final float SWEATY_COMBO_DAMAGE = 1.9F;
   /**
    * Sword cooldown, like a vanilla sword (attack speed 1.6 takes 12.5 ticks to recharge). A light hit does 0.2 + 0.8 x charge squared of its damage (vanilla's formula),
    * can only crit above SWORD_CRIT_CHARGE, and he cannot swing again sooner than SWORD_MIN_GAP_TICKS after any sword hit (light or heavy), which stops the bursts after a heavy swing or a weapon swap.
    */
   public static final float SWORD_CHARGE_TICKS = 12.5F;
   public static final float SWORD_CRIT_CHARGE = 0.9F;
   public static final int SWORD_MIN_GAP_TICKS = 10;
   /** His light sword hits ignore this fraction of the victim's armor (the heavy swing does not: on Hard it already takes most of a full diamond player's health). 0 turns it off. */
   public static final double SWORD_ARMOR_IGNORE = 0.20;
   public static final double SWEATY_COMBO_KNOCKBACK = 1.1;
   public static final double SWEATY_COMBO_REACH = 3.6;
   /** Crit hop: chance per tick when in range, cooldown, damage multiplier. */
   public static final float SWEATY_CRIT_CHANCE = 0.03F;
   public static final int SWEATY_CRIT_COOLDOWN = 60;
   public static final float SWEATY_CRIT_MULT = 1.5F;
   /** Strafe speed while shielded. */
   public static final double SWEATY_STRAFE = 0.04;
   /** Axe: ticks a target must keep blocking before he swaps to it, and the cooldown after. */
   public static final int SWEATY_AXE_AFTER = 60;
   public static final int SWEATY_AXE_COOLDOWN = 300;
   /** Eli's Sword: bleed length, how often it hurts, damage per hit of it. */
   public static final int HEMORRHAGE_TICKS = 120;
   public static final int HEMORRHAGE_INTERVAL = 20;
   /** Healing this much at once (not natural regeneration) stops the bleeding. */
   public static final float HEMORRHAGE_CURE_HEAL = 2.0F;
   /** Drip chance per tick while bleeding: standing still, plus up to this much more at a full run. */
   public static final float HEMORRHAGE_DRIP_IDLE = 0.18F;
   /** Drops thrown when the bleeding lands (a splat) and at each bleed tick (a spew, smaller). */
   public static final int HEMORRHAGE_SPLAT_COUNT = 22;
   public static final int HEMORRHAGE_SPEW_COUNT = 7;
   public static final float HEMORRHAGE_DRIP_RUN = 0.75F;
   public static final float HEMORRHAGE_DAMAGE = 1.0F;
   /** Rotting Heart: chance to drop from a Stagnated killed by a player, chance per ancient city chest. */
   public static final float HEART_STAGNATED_DROP = 0.06F;
   public static final float HEART_CHEST_CHANCE = 0.15F;
   /** Chance per chest of the trial chambers, which always sit down in the spore layer. */
   public static final float HEART_LAYER_CHEST_CHANCE = 0.08F;
   /** Summon: radius of the sculk splotch. */
   public static final int HEART_SPLOTCH_RADIUS = 4;
   /** The mound Elijah climbs out of when a Rotting Heart summons him: radius and height (blocks) at the middle. It sits on top of whatever ground is there, nothing under it is replaced. */
   public static final int MOUND_RADIUS = 3;
   public static final int MOUND_HEIGHT = 3;
   /** His first attack after a heart summon is a stun slam (the usual wind-up and warning, then he leaps). */
   public static final boolean SUMMON_OPENER_SLAM = true;
   /**
    * The rocket barrage. Now and then he reloads without shooting (it looks exactly like a shot reload): each one stocks a rocket, shown as a star above his head (up to 5).
    * From 3 stocked he decides what the stock is for: the barrage (five rockets fired up, landing one by one on marked spots, cannot be blocked or parried), a chain
    * (his next normal shot also fires the stock, one rocket after another), or to keep stocking (at 5 it is always the barrage). Catching up to him (closer than STOCK_CANCEL_DIST) cancels a stocking reload.
    */
   /** Most rockets he can hold (the stars above his head, one each). */
   public static final int BARRAGE_STOCK = 5;
   /** At this many stocked or more, each stock he adds decides what the stock is for: the barrage (always at the maximum), a chain of normal shots, or keep stocking. */
   public static final int BARRAGE_MIN_STOCK = 3;
   public static final float PLAN_BARRAGE_CHANCE = 0.35F;
   public static final float PLAN_CHAIN_CHANCE = 0.30F;
   /** A chain: a normal shot also fires what he has stocked (at most this many extra), this many ticks apart. Each rocket of a chain does less damage than a lone shot. */
   public static final int CHAIN_MAX_EXTRA = 4;
   public static final int CHAIN_GAP_TICKS = 5;
   /** Ticks spent within 7 blocks of his target for him to stock one rocket with no reload (he cannot be kept from stocking by being rushed). */
   public static final int MELEE_STOCK_TICKS = 100;
   /** The blood wings behind Elijah on Hard difficulty. */
   public static final boolean BLOOD_WINGS_ON_HARD = true;
   /** The stocking reloads and the barrage happen in phase one too (with the phase one voicelines, which have no captions). False: phase two only. */
   public static final boolean BARRAGE_IN_PHASE_ONE = true;
   /**
    * The mace parry: any melee hit from a player holding a mace is parried with his sword and does nothing. The block animation is 0.42 s (9 ticks) and the contact (sound and sparks) is at 0.17 s (tick 3);
    * he holds the pose for MACE_PARRY_HOLD_TICKS, then swings the sword back (another 9 ticks) and knocks the attacker away with MACE_PARRY_KNOCKBACK. He speaks at most once per MACE_PARRY_TALK_COOLDOWN ticks.
    */
   public static final int MACE_PARRY_ANIM_TICKS = 9;
   public static final int MACE_PARRY_CONTACT_TICK = 3;
   public static final int MACE_PARRY_HOLD_TICKS = 3;
   public static final float MACE_PARRY_KNOCKBACK = 3.2F;
   /** The upward kick that goes with it (blocks per tick of launch speed). */
   public static final double MACE_PARRY_LIFT = 0.5;
   /** Hit-stop: when the blades meet the world freezes for this many ticks and the screen flashes white (the same freeze and flash as the player's parry, only shorter). 0 turns it off. */
   public static final int MACE_PARRY_FREEZE_TICKS = 6;
   public static final int MACE_PARRY_TALK_COOLDOWN = 100;
   /** A parried hit is sent back: this share of the damage returns to the attacker, at most PARRY_REFLECT_CAP (before armor), so a mace smash from a great height cannot one-shot its own user. */
   public static final float PARRY_REFLECT_MULT = 1.0F;
   public static final float PARRY_REFLECT_CAP = 30.0F;
   /** Chance that a stocking reload that is not the fifth gets a feint line (phase one only; phase two has none). */
   public static final float FEINT_LINE_CHANCE = 0.6F;
   public static final double BARRAGE_MIN_DIST = 0.0;
   public static final float BARRAGE_AIR_CHANCE = 0.5F;
   /** Ticks into the animation at which each rocket leaves (0.29 0.5 0.67 0.96 1.21 s on the ground, 0.17 0.33 0.58 0.79 1.0 s in the air), and how long each animation lasts. */
   public static final int[] BARRAGE_GROUND_TICKS = {6, 10, 13, 19, 24};
   public static final int[] BARRAGE_AIR_TICKS = {3, 7, 12, 16, 20};
   public static final int BARRAGE_GROUND_LEN = 27;
   public static final int BARRAGE_AIR_LEN = 24;
   /** From each rocket leaving to it landing (ticks); every mark is already on the ground from the start of the barrage, the blast radius and damage before armor (each rocket). */
   public static final int STRIKE_WARN_TICKS_GROUND = 44;
   /** Aerial: shorter, because the rise before the volley is already a wait (the marks are down from the moment he decides). */
   public static final int STRIKE_WARN_TICKS_AIR = 30;
   public static final double STRIKE_RADIUS = 3.5;
   public static final float BARRAGE_DAMAGE = 14.0F;
   /** Slowness II after being caught by a blast (ticks). */
   public static final int BARRAGE_SLOW_TICKS = 30;
   /** A stocking reload: chance per tick (when nothing else is wanted), the pause after one, his short cooldown afterwards, and how close you must get to cancel it. */
   public static final float STOCK_CHANCE = 0.04F;
   public static final int STOCK_COOLDOWN = 20;
   /** After he teleports, the crossbow stays down this long (2 s) so a point-blank shot cannot come straight out of the pearl. */
   public static final int TP_SHOT_GRACE_TICKS = 40;
   public static final int STOCK_AFTER_COOLDOWN = 20;
   /** A stun slam that connects with nobody (you dodged it) no longer costs him fall damage. True brings the old behavior back. Plain smashes are unchanged. */
   public static final boolean STUN_WHIFF_FALL_DAMAGE = false;
   /** Barrage marks: scatter ring around you (min / max blocks), the least gap between two marks, and how the rockets fly (up from his crossbow, then straight down onto the mark). */
   public static final double STRIKE_SCATTER_MIN = 4.0;
   public static final double STRIKE_SCATTER_MAX = 10.0;
   public static final double STRIKE_MIN_GAP = 5.5;
   /** Marks stay free (the first follows you, the others wander around you) until STRIKE_LOCK_TICKS before landing, then lock. Wander speed: radians per tick around you, blocks per tick in / out. */
   public static final int STRIKE_LOCK_TICKS = 14;
   public static final double STRIKE_WANDER_ANGLE = 0.045;
   public static final double STRIKE_WANDER_RADIAL = 0.06;
   public static final int STRIKE_RISE_TICKS = 3;
   public static final double STRIKE_RISE_HEIGHT = 24.0;
   public static final int STRIKE_FALL_TICKS = 14;
   public static final double STRIKE_FALL_HEIGHT = 28.0;
   public static final double STOCK_CANCEL_DIST = 3.5;
   /** After a stocking reload he may go straight into a stun slam (the feint): chance, and the most distance. */
   public static final float STOCK_SLAM_CHANCE = 0.4F;
   public static final double STOCK_SLAM_DIST = 10.0;
   /** Eli's Sword: a block in its first PARRY_TICKS ticks is a full parry; the world then freezes for FREEZE_TICKS (0.5 s). Blocking later takes half the damage. */
   public static final int PARRY_TICKS = 5;
   public static final int PARRY_FREEZE_TICKS = 10;
   public static final double PARRY_KNOCKBACK = 1.2;
   /** Golden apples cleanse the meter gradually: how much and over how many seconds (only while safe: working mask, or above Y=0). */
   public static final float GAP_PURGE = 65.0F;
   public static final float GAP_SECONDS = 14.0F;
   public static final float EGAP_PURGE = 100.0F;
   public static final float EGAP_SECONDS = 20.0F;
   /** Parry rage: melee parries (his sword hits) and mace parries that enrage him, quiet ticks that reset the count, how long the rage lasts, and its axe damage multiplier. */
   public static final int RAGE_MELEE_PARRIES = 4;
   public static final int RAGE_MACE_PARRIES = 2;
   public static final int RAGE_RESET_TICKS = 200;
   public static final int RAGE_TICKS = 300;
   public static final float RAGE_DAMAGE = 1.6F;
   /** Rage parry: how long his guard is up, the pause between, and how long he is open after a bounced hit. */
   public static final int RAGE_PARRY_WINDOW = 14;
   public static final int RAGE_PARRY_GAP = 45;
   public static final int RAGE_PARRY_GAP_RANGE = 30;
   public static final int RAGE_PARRY_STAGGER = 18;

   // ---- the firework crossbow ----
   public static final double XB_SPEED = 2.2;
   public static final double XB_AIR_SPEED = 3.4;
   public static final double XB_BLAST_RADIUS = 2.2;
   public static final float XB_BURN_SECONDS = 4.0F;
   /** Aerial snipe: fixed damage, how high he goes, and the cooldown (in ticks) after each sequence by situation. */
   public static final float XB_AIR_DAMAGE = 16.0F;
   public static final double XB_AIR_HEIGHT = 22.0;
   public static final int XB_COOLDOWN_P1 = 130;
   public static final int XB_COOLDOWN_P2 = 90;
   public static final int XB_COOLDOWN_LOW = 90;
   /** Chance that a shot is an aerial snipe when there is room. The first shot of a fight is always one if there is room. */
   public static final float XB_AIR_CHANCE_P1 = 0.35F;
   public static final float XB_AIR_CHANCE_P2 = 0.55F;
   /** He shoots when you stay this far (blocks) away for this many ticks (running away, getting further). */
   public static final double XB_FAR_DIST = 9.0;
   public static final int XB_FAR_TICKS = 40;
   /** How far in front of the crossbow the glint shows (blocks) and its size. */
   /** Shield stall: when your shield is up as he finishes aiming he keeps aiming (the glint stays) for this many ticks, then fires anyway. Lowering the shield makes him fire at once. */
   public static final float XB_STALL_CHANCE = 0.5F;
   public static final int XB_STALL_MIN = 24;
   public static final int XB_STALL_RANGE = 17;
   public static final double XB_GLINT_FORWARD = 1.9;
   /** Normal / fast reload and the shot, in ticks (the clips are 1.04 s, 0.63 s and 0.63 s). */
   public static final int XB_LOAD_TICKS = 14;
   public static final int XB_FAST_LOAD_TICKS = 9;
   public static final int XB_SHOT_TICKS = 13;

   // ---- Potion of Silence (Awkward Potion + Rotting Heart; Redstone lengthens it, Glowstone does nothing) ----
   /** 3:00 and 8:00, like Invisibility. */
   public static final int SILENCE_TICKS = 3600;
   public static final int SILENCE_LONG_TICKS = 9600;
   /** Silence + Invisibility: a Stagnated cannot sense you at all unless your bodies touch (his hitbox grown by this many blocks). Not used on Elijah. */
   public static final double SILENCE_BUMP_MARGIN = 0.2;
   /** While Silence is on, the vanilla "silent" flag is set on the drinker so footsteps and the like stop making sound. */
   public static final boolean SILENCE_MUTES_SOUNDS = true;

   // ---- Hard difficulty: Elijah, then SLOTH after the self-stab, then the adrenaline timer and the blast ----
   /** Damage multipliers for Elijah (before the stab), SLOTH (after it) and SLOTH on adrenaline. Applied to his sword, mace, rockets and barrage. */
   public static final float HARD_P1_DAMAGE = 1.05F;
   public static final float HARD_P2_DAMAGE = 1.15F;
   public static final float HARD_P3_DAMAGE = 1.25F;
   /** Phase one ends early: at this share of his health Elijah plunges the sword into himself. */
   public static final float HARD_STAB_AT = 0.45F;
   /** The stabtransform animation (5.67 s): ticks in total, the first stab (hurts him) and the second stab (totem pop, Elijah is gone). */
   public static final int HARD_STAB_TICKS = 114;
   public static final int HARD_STAB_FIRST = 64;
   public static final int HARD_STAB_SECOND = 78;
   /** Share of his max health the first stab takes. */
   public static final float HARD_STAB_DAMAGE = 0.05F;
   /** SLOTH starts with this share of a full health bar, and injects the adrenaline when he is down to HARD_ADRENALINE_AT. */
   public static final float HARD_SLOTH_HEALTH = 1.0F;
   public static final float HARD_ADRENALINE_AT = 0.3F;
   /** The adrenaline animation (2.79 s): ticks in total, the needle goes in, the glitch starts, the netherite goes on. */
   public static final int HARD_ADRENALINE_TICKS = 56;
   public static final int HARD_INJECT_AT = 8;
   public static final int HARD_GLITCH_AT = 20;
   public static final int HARD_ARMOR_AT = 53;
   /** Phase three: how long you have (90 s) before the mass of SLOTH goes off, and how long the final charge takes. */
   public static final int HARD_TIMER_TICKS = 1800;
   public static final int HARD_CHARGE_TICKS = 40;
   /** The blast kills everything within this many blocks (shields, armor, totems and effects do not help). The danger marker is a particle, drawn up to 32 blocks away, so this stays under that. */
   public static final double HARD_NUKE_RADIUS = 30.0;
   /** The sculk patch it leaves: radius and how many columns are turned per tick. */
   public static final double HARD_SCULK_RADIUS = 22.0;
   public static final int HARD_SCULK_PER_TICK = 250;
   /** Blood wings appear when SLOTH takes over (false: from the start of a Hard fight). */
   public static final boolean HARD_WINGS_AT_TAKEOVER = true;

   // Stun slam burst: three slams in a row (a 2 s telegraph, then a short crouch before each next one), then he is burnt out and takes extra damage.
   public static final float BURST_CHANCE = 0.3F;
   public static final float BURST_CHANCE_HARD = 0.4F;
   public static final int BURST_SLAMS = 3;
   public static final int BURST_WIND_TICKS = 40;
   public static final int BURST_LAUNCH_AT = 38;
   /** The follow-up slams start this far into the 2 s clip (0.85 s: the crouch). */
   public static final int BURST_FOLLOW_CLOCK = 17;
   public static final int EXHAUST_TICKS = 100;
   public static final int EXHAUST_TICKS_HARD = 80;
   // Elijah's damage taken: 0.8 = 20% less than normal. Burnt out, it is multiplied by ELI_EXHAUST_TAKEN.
   public static final float ELI_TAKEN_NORMAL = 0.8F;
   public static final float ELI_TAKEN_HARD = 0.65F;
   public static final float ELI_EXHAUST_TAKEN = 1.75F;

   // Sculk Anathema (the entity that replaced the Nidus block).
   public static final float ANATHEMA_HEALTH = 30.0F;
   /** Death clip 3 s plus a held pose of 1 s, then it bursts. */
   public static final int ANATHEMA_DEATH_TICKS = 80;
   /** How much bigger than the model it is drawn and how big its hitbox is (1.0 = as modelled). */
   public static final double ANATHEMA_SCALE = 1.75;
   // Where the burst star sits on his head: forward from the middle of the head, to his left, and the height above his feet. Flip the sign of FORWARD if it shows up behind him.
   public static final double EYE_MARK_FORWARD = 0.28;
   public static final double EYE_MARK_SIDE = 0.125;
   public static final double EYE_MARK_UP = 1.73;

   // Elijah: fire hurts him a third as much as it used to; he puts himself out after 3 s of burning.
   /** Phase two: in place of a heavy swing he sometimes swings Eli's Sword down from overhead (the 'elisword' clip). ELI_RELIC_CHANCE = how often; WIND = ticks to the hit; the 1.3 s clip is sped up so the blade lands right then (0.93 s into it). */
   public static final float ELI_RELIC_CHANCE = 0.5F;
   /** Diamond sword damage; shields and sword blocks do not stop it (the shield is disabled for ELI_RELIC_SHIELD_TICKS, 1 s, against 3 s for the axe heavy) and it leaves the victim bleeding (Hemorrhage) until healed. */
   public static final float ELI_RELIC_DAMAGE = 7.0F;
   public static final int ELI_RELIC_SHIELD_TICKS = 20;
   public static final int ELI_RELIC_WIND = 16;
   public static final float ELI_RELIC_CLIP_SPEED = 0.93F / (ELI_RELIC_WIND / 20.0F);
   public static final int ELI_RELIC_TOTAL = Math.round(1.3F / ELI_RELIC_CLIP_SPEED * 20.0F);
   public static final float ELI_FIRE_TAKEN = 0.35F;
   /** The standard fight is tuned down so it can be won with ordinary gear and golden apples; Legacy (see Stagnated.legacy) is the old, unnerfed damage (1.0). */
   public static final float ELI_STANDARD_DAMAGE = 0.75F;
   public static final int ELI_BURN_LIMIT = 60;
   public static final int ELI_OUT_COOLDOWN = 240;
   // Rhythm: swing, swing, strafe and so on. A strafe lasts about a second.
   public static final int ELI_STRAFE_MIN = 24;
   public static final double ELI_STRAFE_SPEED = 0.09;
   public static final int ELI_STRAFE_RANGE = 16;
   // Food: pearl 10 to 16 blocks away, then eat. A fixed number per fight.
   public static final int ELI_FOOD = 4;
   public static final int ELI_FOOD_HARD = 3;
   public static final float ELI_FOOD_BELOW = 0.7F;
   public static final int ELI_FOOD_TICKS = 40;
   public static final int ELI_FOOD_COOLDOWN = 400;
   public static final float ELI_FOOD_HEAL = 8.0F;
   public static final double ELI_FOOD_MIN = 10.0;
   public static final double ELI_FOOD_MAX = 16.0;

   // The heavy swing never takes less than this share of its raw damage, however good the armor (light armor is unaffected).
   public static final double HEAVY_ARMOR_FLOOR = 0.55;
   // Wind-charge hops: gravity is 60% stronger while he is up, and the launch is sped up by the square root of that so the height stays the same.
   public static final double DIVE_GRAVITY_EXTRA = 0.6;
   public static final double DIVE_SPEED_K = 1.265;

   // The standoff after a heavy swing: he circles you without swinging (a rest, a moment to eat) before the next pattern.
   public static final int ELI_STANDOFF_DELAY = 16;
   public static final int ELI_STANDOFF_P1_MIN = 80;
   public static final int ELI_STANDOFF_P1_RANGE = 50;
   public static final int ELI_STANDOFF_P2_MIN = 50;
   public static final int ELI_STANDOFF_P2_RANGE = 30;
   public static final double ELI_STANDOFF_DIST = 4.5;
   public static final int ELI_STANDOFF_VOICE_GAP = 400;
   // A heavy swing breaks a raised shield for this long (vanilla axes: 100).
   public static final int ELI_HEAVY_SHIELD_TICKS = 60;

   // Parry rework: after a parry the sword needs time to recover (its texture flickers while it does). A late block is still a normal block.
   public static final int PARRY_COOLDOWN_TICKS = 50;
   // The parried foe is dragged along the ground (no launch), the parrier slides back a little. Distance is about speed * ticks / 2.
   public static final double PARRY_SLIDE_SPEED = 0.55;
   public static final int PARRY_SLIDE_TICKS = 18;
   public static final double PARRY_RECOIL_SPEED = 0.22;
   public static final int PARRY_RECOIL_TICKS = 8;

   // The enraged axe swing: wind-up in ticks; the enragehit clip strikes at about 0.7 s.
   public static final int RAGE_WIND = 14;
}
