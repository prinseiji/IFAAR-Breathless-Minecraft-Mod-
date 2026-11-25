package com.kodari.breathless;

import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

/**
 * The dense ores: tougher variants of the vanilla ores for the deepslate layer. They drop double (see the loot tables in data/breathless/loot_table/blocks).
 * They are found in the veins made by DenseVeinFeature. Registered from ModWorldgen.register().
 */
public final class DenseOres {
   public static Block COAL;
   public static Block IRON;
   public static Block COPPER;
   public static Block GOLD;
   public static Block LAPIS;
   public static Block REDSTONE;
   public static Block DIAMOND;
   public static Block EMERALD;
   /** The deepslate that wraps the veins, and the transitional deepslate between that and plain deepslate. Both keep the axis of the deepslate they replace. */
   public static Block BITUMINOUS;
   public static Block WEATHERED;

   /** How hard and how blast resistant they are (a deepslate ore is 4.5 and 3.0). */
   static final float HARDNESS = 9.0F;
   static final float RESISTANCE = 9.0F;

   private DenseOres() {
   }

   private static BlockBehaviour.Properties props(ResourceKey<Block> key) {
      return BlockBehaviour.Properties.of().setId(key).mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(HARDNESS, RESISTANCE).sound(SoundType.DEEPSLATE);
   }

   private static Block register(String name, java.util.function.Function<ResourceKey<Block>, Block> factory) {
      ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, Breathless.id(name));
      Block block = Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(key));
      ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, Breathless.id(name));
      Registry.register(BuiltInRegistries.ITEM, itemKey, new BlockItem(block, new Item.Properties().setId(itemKey).useBlockDescriptionPrefix()));
      return block;
   }

   public static void register() {
      COAL = register("dense_coal_ore", k -> new DropExperienceBlock(UniformInt.of(0, 2), props(k)));
      IRON = register("dense_iron_ore", k -> new DropExperienceBlock(UniformInt.of(0, 1), props(k)));
      COPPER = register("dense_copper_ore", k -> new DropExperienceBlock(UniformInt.of(0, 1), props(k)));
      GOLD = register("dense_gold_ore", k -> new DropExperienceBlock(UniformInt.of(0, 1), props(k)));
      LAPIS = register("dense_lapis_ore", k -> new DropExperienceBlock(UniformInt.of(2, 5), props(k)));
      DIAMOND = register("dense_diamond_ore", k -> new DropExperienceBlock(UniformInt.of(3, 7), props(k)));
      EMERALD = register("dense_emerald_ore", k -> new DropExperienceBlock(UniformInt.of(3, 7), props(k)));
      // Redstone lights up like the vanilla one (the lit state uses the glowing texture and gives off light 9).
      REDSTONE = register("dense_redstone_ore", k -> new RedStoneOreBlock(props(k).lightLevel(state -> state.getValue(RedStoneOreBlock.LIT) ? 9 : 0)));
      BITUMINOUS = register("bituminous_deepslate", k -> new RotatedPillarBlock(BlockBehaviour.Properties.of().setId(k).mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.DEEPSLATE)));
      WEATHERED = register("weathered_deepslate", k -> new RotatedPillarBlock(BlockBehaviour.Properties.of().setId(k).mapColor(MapColor.DEEPSLATE).requiresCorrectToolForDrops().strength(3.0F, 6.0F).sound(SoundType.DEEPSLATE)));
      CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.NATURAL_BLOCKS).register(entries -> {
         entries.accept(COAL);
         entries.accept(IRON);
         entries.accept(COPPER);
         entries.accept(GOLD);
         entries.accept(LAPIS);
         entries.accept(REDSTONE);
         entries.accept(DIAMOND);
         entries.accept(EMERALD);
         entries.accept(BITUMINOUS);
         entries.accept(WEATHERED);
      });
   }
}
