package com.kodari.breathless;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

/**
 * The Everflame: the reward for beating Elijah on Hard. While it is anywhere in your inventory:
 * - the exposure that comes just from the air (the layer) stops, and so does the mask's slow wear;
 * - existing exposure ticks down a little, now and then (not constantly);
 * - exposure from hits and holds (Stagnated, Ire) goes into the mask's filters instead of your meter.
 * Eating organs still adds exposure directly. Listed as its own entrypoint in fabric.mod.json. All the numbers are here.
 */
public class EverflameInit implements ModInitializer {
   // ---- Numbers to tune ----
   /** Exposure removed each time it ticks down, and how long between ticks (20 ticks = 1 second). */
   public static final float REDUCE_AMOUNT = 2.0F;
   public static final int REDUCE_INTERVAL_TICKS = 300;
   /** Filter life used per point of exposure that a hit would have added (needs a working mask, else it hits you directly). */
   public static final float FILTER_PER_EXPOSURE = 0.6F;
   /** The flame's quiet sound plays now and then while it is working: a random wait of this many seconds (min to max). */
   public static final int AMBIENT_MIN_SECONDS = 25;
   public static final int AMBIENT_MAX_SECONDS = 50;

   public static Item EVERFLAME;
   public static SoundEvent FLAME;
   public static SoundEvent REDUCE;

   private static final Map<UUID, Long> NEXT_AMBIENT = new HashMap<>();

   /** True when the player carries an Everflame anywhere in their inventory. */
   public static boolean has(ServerPlayer player) {
      for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
         if (player.getInventory().getItem(i).is(EVERFLAME)) {
            return true;
         }
      }
      return false;
   }

   /** Called by Hazard each time the flame lowers the exposure. */
   public static void reduced(ServerPlayer player) {
      player.level().playSound(null, player.getX(), player.getY(), player.getZ(), REDUCE, SoundSource.PLAYERS, 0.7F, 1.0F);
   }

   private static SoundEvent sound(String name) {
      return Registry.register(BuiltInRegistries.SOUND_EVENT, Breathless.id(name), SoundEvent.createVariableRangeEvent(Breathless.id(name)));
   }

   @Override
   public void onInitialize() {
      FLAME = sound("everflame_flame");
      REDUCE = sound("everflame_reduce");
      ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Breathless.id("everflame"));
      EVERFLAME = Registry.register(BuiltInRegistries.ITEM, key, new Item(new Item.Properties().setId(key).stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(entries -> entries.accept(EVERFLAME));

      // Beat Elijah on Hard and he leaves it behind.
      ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
         if (entity instanceof Stagnated eli && eli.isElijah() && eli.hardStage() > 0 && source.getEntity() instanceof ServerPlayer && eli.level() instanceof ServerLevel level) {
            eli.spawnAtLocation(level, new ItemStack(EVERFLAME, 1));
         }
      });

      // The quiet flame sound, now and then, while it is doing its work (underground).
      ServerTickEvents.END_SERVER_TICK.register(server -> {
         if (server.getTickCount() % 20 != 0) {
            return;
         }
         long now = server.getTickCount();
         for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!player.isAlive() || player.isSpectator() || !Masks.isUnderground(player) || !has(player)) {
               continue;
            }
            Long next = NEXT_AMBIENT.get(player.getUUID());
            if (next == null || now >= next) {
               if (next != null) {
                  player.level().playSound(null, player.getX(), player.getY(), player.getZ(), FLAME, SoundSource.PLAYERS, 0.6F, 1.0F);
               }
               NEXT_AMBIENT.put(player.getUUID(), now + 20L * (AMBIENT_MIN_SECONDS + player.getRandom().nextInt(AMBIENT_MAX_SECONDS - AMBIENT_MIN_SECONDS + 1)));
            }
         }
      });
   }
}
