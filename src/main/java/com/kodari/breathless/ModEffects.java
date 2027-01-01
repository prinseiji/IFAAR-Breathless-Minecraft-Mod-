package com.kodari.breathless;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.resources.ResourceKey;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.Items;
import net.fabricmc.fabric.api.registry.FabricPotionBrewingBuilder;

/**
 * "Stagnation": a marker effect shown in the effect list whenever the exposure meter is above 0,
 * even after you leave the spores. "Moribund" is the same marker, shown instead while heavy sculk is around you.
 * They do nothing by themselves; Hazard keeps them in sync with the meter.
 * Icons: textures/mob_effect/spore_exposure.png and moribund.png (and the same files under textures/gui/sprites/mob_effect/).
 * (The effect id stays "spore_exposure" so saved games keep working; only the name changed.)
 */
public final class ModEffects {
   private ModEffects() {
   }

   public static Holder<MobEffect> SPORE_EXPOSURE;
   public static Holder<MobEffect> MORIBUND;
   public static Holder<MobEffect> HEMORRHAGE;
   /** Silence: nothing you do makes a noise (see Silence.java). Brewed from a Rotting Heart. */
   public static Holder<MobEffect> SILENCE;
   public static Holder<Potion> SILENCE_POTION;
   public static Holder<Potion> LONG_SILENCE_POTION;

   private static final class Marker extends MobEffect {
      Marker(int color) {
         super(MobEffectCategory.HARMFUL, color);
      }
   }

   /** Bleeding from Eli's Sword: a little damage now and then that ignores armor. */
   private static final java.util.Map<net.minecraft.world.entity.LivingEntity, Float> LAST_HEALTH = new java.util.WeakHashMap<>();

   /** Blood flung out of the body: count drops thrown outward at a speed between lo and hi. */
   private static void spray(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity entity, int count, float lo, float hi) {
      net.minecraft.util.RandomSource r = entity.getRandom();
      for (int i = 0; i < count; i++) {
         double a = r.nextDouble() * Math.PI * 2.0;
         double sp = lo + r.nextFloat() * (hi - lo);
         double y = entity.getY() + entity.getBbHeight() * (0.35 + r.nextDouble() * 0.5);
         level.sendParticles(ModParticles.BLOOD_DRIP, entity.getX(), y, entity.getZ(), 0, Math.cos(a) * sp, 0.05 + r.nextDouble() * sp, Math.sin(a) * sp, 1.0);
      }
   }

   private static final class Bleed extends MobEffect {
      Bleed() {
         super(MobEffectCategory.HARMFUL, 0x8E0F18);
      }

      // Ticks every tick now: the drips need it. The damage itself still comes once per HEMORRHAGE_INTERVAL.
      @Override
      public boolean shouldApplyEffectTickThisTick(int duration, int amplifier) {
         return true;
      }

      @Override
      public boolean applyEffectTick(net.minecraft.server.level.ServerLevel level, net.minecraft.world.entity.LivingEntity entity, int amplifier) {
         // Like IFAAR's Hemorrhage: it bleeds 1 HP every second standing still, every half second when moving; natural regeneration does nothing, and healing of 2 HP or
         // more at once (a potion, a golden apple's Regeneration, any healing item, but not food or natural regen) stops it.
         double dx = entity.getX() - entity.xo;
         double dz = entity.getZ() - entity.zo;
         double speed = Math.sqrt(dx * dx + dz * dz);
         boolean moving = speed > 0.01 || entity.isSprinting();
         float health = entity.getHealth();
         Float before = LAST_HEALTH.put(entity, health);
         if (before == null) {
            // Just inflicted: a splat of blood and the infliction sound.
            entity.playSound(ModSounds.HEMORRHAGE_INFLICT, 1.0F, 1.0F);
            spray(level, entity, Tuning.HEMORRHAGE_SPLAT_COUNT, 0.16F, 0.26F);
         }
         if (entity.hasEffect(net.minecraft.world.effect.MobEffects.REGENERATION) || (before != null && health - before >= Tuning.HEMORRHAGE_CURE_HEAL)) {
            entity.removeEffect(ModEffects.HEMORRHAGE);
            LAST_HEALTH.remove(entity);
            return false;
         }
         if (before != null && health > before) {
            entity.setHealth(before);
            health = before;
            LAST_HEALTH.put(entity, health);
         }
         // Blood drips from the body; the faster it moves, the more it drips.
         float chance = Tuning.HEMORRHAGE_DRIP_IDLE + (float)Math.min(1.0, speed / 0.25) * Tuning.HEMORRHAGE_DRIP_RUN;
         if (entity.getRandom().nextFloat() < chance) {
            double w = entity.getBbWidth() * 0.4;
            level.sendParticles(ModParticles.BLOOD_DRIP, entity.getX(), entity.getY() + entity.getBbHeight() * (0.2 + entity.getRandom().nextDouble() * 0.6), entity.getZ(), 1, w, 0.0, w, 0.0);
         }
         // The quiet bleeding sound under it all (it is 25 s long, so it comes round again just as it ends).
         if ((level.getGameTime() + entity.getId()) % 506 == 0) {
            entity.playSound(ModSounds.HEMORRHAGE_IDLE, 0.35F, 1.0F);
         }
         if (level.getGameTime() % (moving ? Tuning.HEMORRHAGE_INTERVAL / 2 : Tuning.HEMORRHAGE_INTERVAL) == 0 && !entity.isSleeping()) {
            // The hurt sound is swapped for the bleeding one, and the wound spews.
            boolean wasSilent = entity.isSilent();
            entity.setSilent(true);
            entity.hurtServer(level, level.damageSources().magic(), Tuning.HEMORRHAGE_DAMAGE * (amplifier + 1));
            entity.setSilent(wasSilent);
            entity.playSound(ModSounds.HEMORRHAGE_HURT, 1.0F, 0.95F + entity.getRandom().nextFloat() * 0.1F);
            spray(level, entity, Tuning.HEMORRHAGE_SPEW_COUNT, 0.05F, 0.13F);
            LAST_HEALTH.put(entity, entity.getHealth());
         }
         return true;
      }
   }

   private static final class Hush extends MobEffect {
      Hush() {
         super(MobEffectCategory.BENEFICIAL, 0x2C8F94);
      }
   }

   public static void register() {
      SILENCE = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(Registry.register(BuiltInRegistries.MOB_EFFECT, Breathless.id("silence"), new Hush()));
      // Both potions share the name "silence" (that is what the lang keys use). There is no strong version on purpose.
      ResourceKey<Potion> silenceKey = ResourceKey.create(Registries.POTION, Breathless.id("silence"));
      ResourceKey<Potion> longKey = ResourceKey.create(Registries.POTION, Breathless.id("long_silence"));
      SILENCE_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, silenceKey, new Potion("silence", new MobEffectInstance(SILENCE, Tuning.SILENCE_TICKS, 0)));
      LONG_SILENCE_POTION = Registry.registerForHolder(BuiltInRegistries.POTION, longKey, new Potion("silence", new MobEffectInstance(SILENCE, Tuning.SILENCE_LONG_TICKS, 0)));
      FabricPotionBrewingBuilder.BUILD.register(builder -> {
         builder.addMix(Potions.AWKWARD, ModItems.ROTTING_HEART, SILENCE_POTION);
         builder.addMix(SILENCE_POTION, Items.REDSTONE, LONG_SILENCE_POTION);
      });
      HEMORRHAGE = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(Registry.register(BuiltInRegistries.MOB_EFFECT, Breathless.id("hemorrhage"), new Bleed()));
      MobEffect effect = Registry.register(BuiltInRegistries.MOB_EFFECT, Breathless.id("spore_exposure"), new Marker(0x2FB4D8));
      SPORE_EXPOSURE = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(effect);
      MobEffect moribund = Registry.register(BuiltInRegistries.MOB_EFFECT, Breathless.id("moribund"), new Marker(0x1B4F63));
      MORIBUND = BuiltInRegistries.MOB_EFFECT.wrapAsHolder(moribund);
   }
}
