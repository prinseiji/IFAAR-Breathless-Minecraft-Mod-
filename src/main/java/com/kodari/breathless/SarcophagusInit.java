package com.kodari.breathless;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.mojang.serialization.Codec;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.phys.Vec3;

/**
 * Stage 2 of the sculk organs: the Rib (rare drop from Odiums and Ires) and the Sarcophagus (holds mobs, then consumes them).
 * Also sends the "Fix your Mistake at ..." caption when a player who died with an Aberration respawns.
 * Listed as its own entrypoint in fabric.mod.json. All the numbers are here.
 */
public class SarcophagusInit implements ModInitializer {
   // ---- Numbers to tune ----
   /** Most mobs one Sarcophagus holds. */
   public static final int MAX_MOBS = 3;
   /** Seconds until the held mobs are consumed, by how many are inside (1 mob, 2 mobs, 3 mobs). Each extra mob shortens it. */
   public static final int[] SECONDS_BY_COUNT = {600, 360, 180};
   /** How far through the time (percent) the shaking starts, and the last, most unstable stage. */
   public static final int STAGE_2_PERCENT = 50;
   public static final int STAGE_3_PERCENT = 80;
   /** Chance that a dying Odium / Ire leaves a Rib. */
   public static final float ODIUM_RIB_CHANCE = 0.10F;
   public static final float IRE_RIB_CHANCE = 0.15F;
   /** How long the "Fix your Mistake" caption stays on screen (ticks). */
   public static final int MISTAKE_CAPTION_TICKS = 400;

   public static DataComponentType<java.util.List<String>> SARC_MOBS;
   public static DataComponentType<Long> SARC_START;
   public static DataComponentType<Integer> SARC_STAGE;
   public static Item RIB;
   public static Item SARCOPHAGUS;
   public static SoundEvent CAPTURE;
   public static SoundEvent RELEASE;
   public static SoundEvent REJECT;
   public static SoundEvent WARNING;
   public static SoundEvent CONSUME;

   /** Where each player's Mistake came up (waiting for them to respawn so the caption can show). */
   private static final Map<UUID, int[]> PENDING_CAPTION = new HashMap<>();

   static long totalTicks(int mobs) {
      return SECONDS_BY_COUNT[Math.max(0, Math.min(SECONDS_BY_COUNT.length, mobs) - 1)] * 20L;
   }

   /** The entity type for a saved id, or null if it no longer exists. */
   public static EntityType<?> typeOf(String id) {
      net.minecraft.resources.Identifier key = net.minecraft.resources.Identifier.tryParse(id);
      return key == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElse(null);
   }

   private static SoundEvent sound(String name) {
      return Registry.register(BuiltInRegistries.SOUND_EVENT, Breathless.id(name), SoundEvent.createVariableRangeEvent(Breathless.id(name)));
   }

   /** Called by MistakeInit when a Mistake comes up. */
   public static void markMistake(UUID player, Vec3 at) {
      PENDING_CAPTION.put(player, new int[] {(int) Math.floor(at.x), (int) Math.floor(at.y), (int) Math.floor(at.z)});
   }

   /** Sets the mobs held (empty = a plain empty Sarcophagus) and refreshes the stage. */
   static void setHeld(ItemStack stack, List<String> mobs, long now) {
      if (mobs.isEmpty()) {
         stack.remove(SARC_MOBS);
         stack.remove(SARC_START);
         stack.remove(SARC_STAGE);
         return;
      }
      stack.set(SARC_MOBS, List.copyOf(mobs));
      long start = stack.getOrDefault(SARC_START, now);
      stack.set(SARC_START, start);
      stack.set(SARC_STAGE, SarcophagusItem.stageOf(mobs.size(), start, now));
   }

   /** What it cannot hold: the big ones, and everything that belongs to this mod. */
   private static boolean banned(Entity e) {
      EntityType<?> t = e.getType();
      String id = EntityType.getKey(t).toString();
      // Every creature of this mod (the Stagnated, Elijah, Carrions, Odiums, Ires, the Mistake...) stays out too.
      if (EntityType.getKey(t).getNamespace().equals(Breathless.MOD_ID)) {
         return true;
      }
      return id.equals("minecraft:iron_golem") || id.equals("minecraft:warden") || id.equals("minecraft:ender_dragon") || id.equals("minecraft:wither") || t == MistakeInit.MISTAKE;
   }

   private static void play(ServerLevel level, Entity at, SoundEvent sound) {
      level.playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
   }

   private static InteractionResult capture(net.minecraft.world.entity.player.Player player, net.minecraft.world.level.Level world, net.minecraft.world.InteractionHand hand, Entity target) {
      ItemStack stack = player.getItemInHand(hand);
      if (!stack.is(SARCOPHAGUS) || player.isSpectator() || !(target instanceof Mob)) {
         return InteractionResult.PASS;
      }
      if (!(world instanceof ServerLevel level)) {
         return InteractionResult.SUCCESS;
      }
      List<String> held = new ArrayList<>(stack.getOrDefault(SARC_MOBS, List.<String>of()));
      long now = level.getServer().overworld().getGameTime();
      long start = stack.getOrDefault(SARC_START, now);
      // Rejected: a mob it cannot hold, no room, or it is too far gone for one more.
      boolean late = !held.isEmpty() && (now - start) * 100L >= totalTicks(held.size() + 1) * STAGE_3_PERCENT;
      if (banned(target) || held.size() >= MAX_MOBS || late) {
         if (banned(target) && player instanceof ServerPlayer rejected) {
            Achievements.award(rejected, "hard_pill_to_swallow");
         }
         play(level, player, REJECT);
         return InteractionResult.SUCCESS;
      }
      held.add(EntityType.getKey(target.getType()).toString());
      setHeld(stack, held, now);
      level.sendParticles(ParticleTypes.SCULK_SOUL, target.getX(), target.getY() + target.getBbHeight() / 2.0, target.getZ(), 12, 0.3, 0.4, 0.3, 0.02);
      target.discard();
      play(level, player, CAPTURE);
      if (player instanceof ServerPlayer catcher) {
         Achievements.award(catcher, "fetch_me_their_souls");
         if (held.size() >= MAX_MOBS) {
            Achievements.award(catcher, "full_house");
         }
      }
      return InteractionResult.SUCCESS;
   }

   /** Once a second for every Sarcophagus a player carries: moves the stage along, warns, and consumes the mobs when the time is up. */
   private static void tickPlayer(ServerPlayer player, long now) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (!stack.is(SARCOPHAGUS)) {
            continue;
         }
         List<String> held = stack.getOrDefault(SARC_MOBS, List.<String>of());
         if (held.isEmpty()) {
            continue;
         }
         long start = stack.getOrDefault(SARC_START, now);
         if (now - start >= totalTicks(held.size())) {
            setHeld(stack, List.of(), now);
            ((ServerLevel) player.level()).sendParticles(ParticleTypes.SCULK_SOUL, player.getX(), player.getY() + 1.0, player.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
            play((ServerLevel) player.level(), player, CONSUME);
            Achievements.award(player, "feed_me_seymour");
            continue;
         }
         int stage = SarcophagusItem.stageOf(held.size(), start, now);
         if (stage != stack.getOrDefault(SARC_STAGE, 0)) {
            stack.set(SARC_STAGE, stage);
            if (stage == 3) {
               play((ServerLevel) player.level(), player, WARNING);
            }
         }
      }
   }

   private static void dropRib(ServerLevel level, Entity at, float chance) {
      if (at.getRandom().nextFloat() < chance) {
         at.spawnAtLocation(level, new ItemStack(RIB, 1));
      }
   }

   @Override
   public void onInitialize() {
      CAPTURE = sound("sarcophagus_capture");
      RELEASE = sound("sarcophagus_release");
      REJECT = sound("sarcophagus_reject");
      WARNING = sound("sarcophagus_warning");
      CONSUME = sound("sarcophagus_consume");
      SARC_MOBS = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Breathless.id("sarc_mobs"),
         DataComponentType.<java.util.List<String>>builder().persistent(Codec.STRING.listOf()).networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list())).build());
      SARC_START = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Breathless.id("sarc_start"),
         DataComponentType.<Long>builder().persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG).build());
      SARC_STAGE = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Breathless.id("sarc_stage"),
         DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());

      ResourceKey<Item> ribKey = ResourceKey.create(Registries.ITEM, Breathless.id("rib"));
      RIB = Registry.register(BuiltInRegistries.ITEM, ribKey, new Item(new Item.Properties().setId(ribKey)));
      ResourceKey<Item> sarcKey = ResourceKey.create(Registries.ITEM, Breathless.id("sarcophagus"));
      SARCOPHAGUS = Registry.register(BuiltInRegistries.ITEM, sarcKey, new SarcophagusItem(new Item.Properties().setId(sarcKey).stacksTo(1).rarity(Rarity.EPIC)));

      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(RIB));
      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(SARCOPHAGUS));

      // Bordered tooltip background and a coloured name (the same colour in the tooltip and in the hotbar) for the special items.
      net.fabricmc.fabric.api.item.v1.DefaultItemComponentEvents.MODIFY.register(context -> {
         for (Item item : TagSpecs.items()) {
            int[] colours = TagSpecs.colours(item);
            if (item != null && colours != null) {
               context.modify(item, builder -> {
                  builder.set(net.minecraft.core.component.DataComponents.TOOLTIP_STYLE, Breathless.id(TagSpecs.style(item)));
                  builder.set(net.minecraft.core.component.DataComponents.ITEM_NAME,
                     net.minecraft.network.chat.Component.translatable(item.getDescriptionId()).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(colours[0])));
               });
            }
         }
      });

      UseEntityCallback.EVENT.register((player, world, hand, entity, hit) -> capture(player, world, hand, entity));

      ServerTickEvents.END_SERVER_TICK.register(server -> {
         if (server.getTickCount() % 20 != 0) {
            return;
         }
         long now = server.overworld().getGameTime();
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player, now);
         }
      });

      ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
         if (!(entity.level() instanceof ServerLevel level)) {
            return;
         }
         if (entity instanceof Odium) {
            dropRib(level, entity, ODIUM_RIB_CHANCE);
         } else if (entity instanceof Ire) {
            dropRib(level, entity, IRE_RIB_CHANCE);
         }
      });

      // A player who died with an Aberration gets told where the Mistake is once they are back.
      ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
         int[] at = PENDING_CAPTION.remove(newPlayer.getUUID());
         if (at != null) {
            ServerPlayNetworking.send(newPlayer, new CaptionPayload("\u0002Fix your Mistake at (" + at[0] + ", " + at[1] + ", " + at[2] + ").", MISTAKE_CAPTION_TICKS));
         }
      });
   }
}
