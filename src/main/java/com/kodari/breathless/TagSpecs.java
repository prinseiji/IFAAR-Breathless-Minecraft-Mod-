package com.kodari.breathless;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Which items get a tag row (RELIC, INGREDIENT, ABOMINATION). Tonics and the potion of silence get none. */
public final class TagSpecs {
   private TagSpecs() {
   }

   private static boolean is(Item item, Item other) {
      return other != null && item == other;
   }

   public static TagTooltipData of(ItemStack stack) {
      Item i = stack.getItem();
      if (is(i, ModItems.ELI_SWORD)) {
         return new TagTooltipData("RELIC", 0xE0A030, 0xFFE9A0, true, stack.getHoverName().getString());
      }
      if (is(i, ModItems.ROTTING_HEART)) {
         return new TagTooltipData("INGREDIENT / SUSPICIOUS", 0x4FA86A, 0xA8E6B8, false, "");
      }
      if (is(i, OrganInit.WHITE_MATTER) || is(i, OrganInit.GREY_MATTER) || is(i, OrganInit.SEETHING_FLESH) || is(i, SarcophagusInit.RIB)) {
         return new TagTooltipData("INGREDIENT", 0x4FA86A, 0xA8E6B8, false, "");
      }
      if (is(i, OrganInit.ENGRAM) || is(i, MistakeInit.ABERRATION) || is(i, SarcophagusInit.SARCOPHAGUS)) {
         return new TagTooltipData("ABOMINATION", 0x0F7F9F, 0x3CCBFF, false, "");
      }
      return null;
   }
}
