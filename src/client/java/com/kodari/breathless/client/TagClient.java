package com.kodari.breathless.client;

import com.kodari.breathless.ModItems;
import com.kodari.breathless.MistakeInit;
import com.kodari.breathless.OrganInit;
import com.kodari.breathless.SarcophagusInit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

/**
 * The tag line under an item's name (RELIC, INGREDIENT, ABOMINATION): letters slowly wave between two colours.
 * The change is soft and slow on purpose (a few seconds per wave, no flashing).
 */
public class TagClient implements ClientModInitializer {
   private static final int RELIC_A = 0xE0A030;
   private static final int RELIC_B = 0xFFE9A0;
   private static final int INGREDIENT_A = 0x4FA86A;
   private static final int INGREDIENT_B = 0xA8E6B8;
   private static final int ABOMINATION_A = 0x0F7F9F;
   private static final int ABOMINATION_B = 0x3CCBFF;

   private static final net.minecraft.network.chat.FontDescription VCR = new net.minecraft.network.chat.FontDescription.Resource(com.kodari.breathless.Breathless.id("vcr"));

   private static int mix(int a, int b, double t) {
      int r = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
      int g = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
      int bl = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
      return (r << 16) | (g << 8) | bl;
   }

   static MutableComponent banner(String text, int a, int b) {
      MutableComponent out = Component.empty();
      double time = System.currentTimeMillis() / 700.0;
      for (int i = 0; i < text.length(); i++) {
         double t = 0.5 + 0.5 * Math.sin(time - i * 0.45);
         out.append(Component.literal(String.valueOf(text.charAt(i))).withStyle(Style.EMPTY.withColor(mix(a, b, t)).withFont(VCR)));
      }
      return out;
   }

   private static boolean is(ItemStack stack, net.minecraft.world.item.Item item) {
      return item != null && stack.is(item);
   }

   @Override
   public void onInitializeClient() {
      ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
         MutableComponent tag = null;
         if (is(stack, ModItems.ELI_SWORD)) {
            tag = banner("RELIC", RELIC_A, RELIC_B);
         } else if (is(stack, ModItems.ROTTING_HEART)) {
            tag = banner("INGREDIENT / SUSPICIOUS", INGREDIENT_A, INGREDIENT_B);
         } else if (is(stack, OrganInit.WHITE_MATTER) || is(stack, OrganInit.GREY_MATTER) || is(stack, OrganInit.SEETHING_FLESH) || is(stack, SarcophagusInit.RIB)) {
            tag = banner("INGREDIENT", INGREDIENT_A, INGREDIENT_B);
         } else if (is(stack, OrganInit.ENGRAM) || is(stack, MistakeInit.ABERRATION) || is(stack, SarcophagusInit.SARCOPHAGUS)) {
            tag = banner("ABOMINATION", ABOMINATION_A, ABOMINATION_B);
         }
         if (tag != null) {
            lines.add(Math.min(1, lines.size()), tag);
         }
      });
   }
}
