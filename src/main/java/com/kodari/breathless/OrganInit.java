package com.kodari.breathless;

import com.mojang.serialization.Codec;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;

/**
 * Stage 1 of the sculk organs: White Matter and Grey Matter (from Carrions), Seething Flesh (from Ires and Wardens) and the Engram (stores experience).
 * Listed as its own entrypoint in fabric.mod.json. All the numbers are here.
 */
public class OrganInit implements ModInitializer {
   // ---- Numbers to tune ----
   /** Exposure added by eating one (the spore meter is 0 to 100). */
   public static final float WHITE_MATTER_EXPOSURE = 20.0F;
   public static final float GREY_MATTER_EXPOSURE = 15.0F;
   public static final float FLESH_EXPOSURE = 45.0F;
   /** Chance that a bursting Carrion leaves each of White Matter and Grey Matter (rolled separately). */
   public static final float CARRION_MATTER_CHANCE = 0.4F;
   /** Seething Flesh dropped by an Ire (min to max) and by a Warden. */
   public static final int IRE_FLESH_MIN = 1;
   public static final int IRE_FLESH_MAX = 2;
   public static final int WARDEN_FLESH_MIN = 8;
   public static final int WARDEN_FLESH_MAX = 12;
   /** The Engram holds up to the experience of this level. */
   public static final int ENGRAM_MAX_LEVEL = 30;

   public static DataComponentType<Integer> ENGRAM_XP;
   public static Item WHITE_MATTER;
   public static Item GREY_MATTER;
   public static Item SEETHING_FLESH;
   public static Item ENGRAM;

   private static Item organ(String name, float exposure) {
      ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Breathless.id(name));
      return Registry.register(BuiltInRegistries.ITEM, key, new OrganItem(new Item.Properties().setId(key)
         .component(DataComponents.FOOD, new FoodProperties(3, 1.2F, true))
         .component(DataComponents.CONSUMABLE, Consumable.builder().consumeSeconds(1.6F).build()), exposure));
   }

   @Override
   public void onInitialize() {
      OrganSounds.register();
      ENGRAM_XP = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Breathless.id("engram_xp"),
         DataComponentType.<Integer>builder().persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT).build());
      WHITE_MATTER = organ("white_matter", WHITE_MATTER_EXPOSURE);
      GREY_MATTER = organ("grey_matter", GREY_MATTER_EXPOSURE);
      SEETHING_FLESH = organ("seething_flesh", FLESH_EXPOSURE);
      ResourceKey<Item> engramKey = ResourceKey.create(Registries.ITEM, Breathless.id("engram"));
      ENGRAM = Registry.register(BuiltInRegistries.ITEM, engramKey, new EngramItem(new Item.Properties().setId(engramKey).stacksTo(1).rarity(Rarity.UNCOMMON)));

      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.INGREDIENTS).register(entries -> {
         entries.accept(WHITE_MATTER);
         entries.accept(GREY_MATTER);
         entries.accept(SEETHING_FLESH);
         entries.accept(ENGRAM);
      });

      // Ires and Wardens drop Seething Flesh whenever they die (fire kills too).
      ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
         if (!(entity.level() instanceof ServerLevel level)) {
            return;
         }
         if (entity instanceof Ire) {
            drop(level, entity, SEETHING_FLESH, IRE_FLESH_MIN + entity.getRandom().nextInt(IRE_FLESH_MAX - IRE_FLESH_MIN + 1));
         } else if (entity instanceof Warden) {
            drop(level, entity, SEETHING_FLESH, WARDEN_FLESH_MIN + entity.getRandom().nextInt(WARDEN_FLESH_MAX - WARDEN_FLESH_MIN + 1));
         }
      });
   }

   /** Called when a Carrion bursts (it never "dies", it removes itself). */
   public static void carrionBurst(ServerLevel level, Entity carrion) {
      if (carrion.getRandom().nextFloat() < CARRION_MATTER_CHANCE) {
         drop(level, carrion, WHITE_MATTER, 1);
      }
      if (carrion.getRandom().nextFloat() < CARRION_MATTER_CHANCE) {
         drop(level, carrion, GREY_MATTER, 1);
      }
   }

   private static void drop(ServerLevel level, Entity at, Item item, int count) {
      if (count > 0) {
         at.spawnAtLocation(level, new ItemStack(item, count));
      }
   }
}
