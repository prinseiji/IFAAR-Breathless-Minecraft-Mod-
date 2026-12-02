package com.kodari.breathless;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Which items get a tag row (RELIC, INGREDIENT, ABOMINATION), and their colours. Tonics and the potion of silence get none. */
public final class TagSpecs {
   private TagSpecs() {
   }

   /** {name colour (lighter), tag colour A (darker), tag colour B}. */
   public static final int[] INGREDIENT = {0x9AD9BC, 0x4E8F75, 0x6BB89A};
   public static final int[] ABOMINATION = {0xC3A9DA, 0x76609A, 0x9D7EB8};
   public static final int[] RELIC = {0xFFE9A0, 0xE0A030, 0xFFE9A0};

   private static boolean is(Item item, Item other) {
      return other != null && item == other;
   }

   /** Every item that has a tag. */
   public static Item[] items() {
      return new Item[] {ModItems.ELI_SWORD, ModItems.ROTTING_HEART, OrganInit.WHITE_MATTER, OrganInit.GREY_MATTER, OrganInit.SEETHING_FLESH,
         SarcophagusInit.RIB, OrganInit.ENGRAM, MistakeInit.ABERRATION, SarcophagusInit.SARCOPHAGUS, EverflameInit.EVERFLAME};
   }

   /** The colours of this item's tag, or null when it has none. */
   public static int[] colours(Item i) {
      if (is(i, ModItems.ELI_SWORD) || is(i, EverflameInit.EVERFLAME)) {
         return RELIC;
      }
      if (is(i, ModItems.ROTTING_HEART) || is(i, OrganInit.WHITE_MATTER) || is(i, OrganInit.GREY_MATTER) || is(i, OrganInit.SEETHING_FLESH) || is(i, SarcophagusInit.RIB)) {
         return INGREDIENT;
      }
      if (is(i, OrganInit.ENGRAM) || is(i, MistakeInit.ABERRATION) || is(i, SarcophagusInit.SARCOPHAGUS)) {
         return ABOMINATION;
      }
      return null;
   }

   /** The tooltip background style (sprites under textures/gui/sprites/tooltip). */
   public static String style(Item i) {
      int[] c = colours(i);
      return c == RELIC ? "relic" : c == ABOMINATION ? "abomination" : "sculk";
   }

   public static TagTooltipData of(ItemStack stack) {
      Item i = stack.getItem();
      int[] c = colours(i);
      if (c == null) {
         return null;
      }
      String text = c == RELIC ? "RELIC" : c == ABOMINATION ? "ABOMINATION" : is(i, ModItems.ROTTING_HEART) ? "INGREDIENT / SUSPICIOUS" : "INGREDIENT";
      return new TagTooltipData(text, c[1], c[2], c == RELIC, c == RELIC ? stack.getHoverName().getString() : "");
   }
}
