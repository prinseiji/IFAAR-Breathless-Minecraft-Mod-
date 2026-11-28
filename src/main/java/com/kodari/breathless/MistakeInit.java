package com.kodari.breathless;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.ChatFormatting;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

/**
 * Registers the Mistake (the corrupted sniffer corpse), the Aberration (the item that makes it) and the death hook.
 * Listed as its own entrypoint in fabric.mod.json so the older registration files stay untouched.
 * Dying with an Aberration on you (anywhere in your inventory, hands or armour slots) uses it up: everything you carry goes into a Mistake that climbs out of where you died.
 * With keepInventory on nothing happens (you keep your things anyway, and the Aberration stays).
 */
public class MistakeInit implements ModInitializer {
   public static EntityType<Mistake> MISTAKE;
   public static Item ABERRATION;
   public static Item MISTAKE_EGG;

   @Override
   public void onInitialize() {
      MistakeSounds.register();

      ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Breathless.id("mistake"));
      MISTAKE = Registry.register(BuiltInRegistries.ENTITY_TYPE, key,
         EntityType.Builder.of(Mistake::new, MobCategory.MONSTER).sized(1.4F, 0.9F).eyeHeight(0.6F).clientTrackingRange(10).fireImmune().build(key));
      FabricDefaultAttributeRegistry.register(MISTAKE, Mistake.createAttributes());

      ResourceKey<Item> aberrationKey = ResourceKey.create(Registries.ITEM, Breathless.id("aberration"));
      ABERRATION = Registry.register(BuiltInRegistries.ITEM, aberrationKey, new Item(new Item.Properties().setId(aberrationKey).stacksTo(1).rarity(Rarity.UNCOMMON)
         .component(DataComponents.LORE, new ItemLore(List.of(
            Component.translatable("breathless.lore.aberration_1").withStyle(ChatFormatting.DARK_AQUA),
            Component.translatable("breathless.lore.aberration_2").withStyle(ChatFormatting.DARK_AQUA))))));
      ResourceKey<Item> eggKey = ResourceKey.create(Registries.ITEM, Breathless.id("mistake_spawn_egg"));
      MISTAKE_EGG = Registry.register(BuiltInRegistries.ITEM, eggKey, new SpawnEggItem(new Item.Properties().setId(eggKey).spawnEgg(MISTAKE)));

      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> entries.accept(ABERRATION));
      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.SPAWN_EGGS).register(entries -> entries.accept(MISTAKE_EGG));

      ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
         if (entity instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
            onPlayerDeath(level, player);
         }
         return true;
      });
   }

   /** Called just before a player dies, while their inventory is still full. */
   private static void onPlayerDeath(ServerLevel level, ServerPlayer player) {
      if (level.getGameRules().get(GameRules.KEEP_INVENTORY) || player.isSpectator()) {
         return;
      }
      Container inventory = player.getInventory();
      int found = -1;
      for (int i = 0; i < inventory.getContainerSize(); i++) {
         if (inventory.getItem(i).is(ABERRATION)) {
            found = i;
            break;
         }
      }
      if (found < 0) {
         return;
      }
      // Nowhere solid to come up (death in the void, say): nothing happens, and the Aberration is not used.
      Vec3 spot = safeSpot(level, player.position());
      Mistake mistake = spot == null ? null : MISTAKE.create(level, EntitySpawnReason.TRIGGERED);
      if (mistake == null) {
         return;
      }
      // The Aberration is used up; everything else goes into the Mistake.
      List<ItemStack> things = new ArrayList<>();
      for (int i = 0; i < inventory.getContainerSize(); i++) {
         ItemStack stack = inventory.getItem(i).copy();
         if (i == found) {
            stack.shrink(1);
         }
         if (!stack.isEmpty()) {
            things.add(stack);
         }
         inventory.setItem(i, ItemStack.EMPTY);
      }
      mistake.setPos(spot.x, spot.y, spot.z);
      mistake.setYRot(player.getYRot());
      mistake.setOwner(player.getUUID());
      mistake.fill(things);
      level.addFreshEntity(mistake);
      mistake.beginEmerging();
      level.playSound(null, spot.x, spot.y, spot.z, MistakeSounds.EMERGE, SoundSource.HOSTILE, 1.6F, 1.0F);
   }

   /** Where it comes up: where you died if that is solid ground, else the nearest solid ground. Null when there is none. */
   private static Vec3 safeSpot(ServerLevel level, Vec3 death) {
      Vec3 here = Mistake.findGround(level, death.x, (int) Math.floor(death.y) + 1, death.z, 3, true);
      if (here != null) {
         return here;
      }
      for (int radius = 1; radius <= 6; radius++) {
         for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
               if (Math.abs(dx) != radius && Math.abs(dz) != radius) {
                  continue;
               }
               Vec3 spot = Mistake.findGround(level, death.x + dx, (int) Math.floor(death.y) + 3, death.z + dz, 8, true);
               if (spot != null) {
                  return spot;
               }
            }
         }
      }
      return null;
   }
}
