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

   private static final net.minecraft.network.chat.FontDescription VCR_BIG = new net.minecraft.network.chat.FontDescription.Resource(com.kodari.breathless.Breathless.id("vcr_big"));
   /** The tooltip background colour the letters fade in from. */
   private static final int BACK = 0x0A1620;
   private static long lastCall;
   private static long startedAt;
   private static String lastKey = "";

   /** Restarts the fade-in whenever a different item (or a fresh hover) is shown. Returns 0..1. */
   private static double fade(String key) {
      long now = System.currentTimeMillis();
      if (now - lastCall > 250 || !key.equals(lastKey)) {
         startedAt = now;
      }
      lastCall = now;
      lastKey = key;
      return Math.min(1.0, (now - startedAt) / 1000.0);
   }

   static MutableComponent banner(String text, int a, int b, double fade, net.minecraft.network.chat.FontDescription font) {
      MutableComponent out = Component.empty();
      double time = System.currentTimeMillis() / 700.0;
      for (int i = 0; i < text.length(); i++) {
         double t = 0.5 + 0.5 * Math.sin(time - i * 0.45);
         // Letters appear one after another, each fading up out of the background.
         double alpha = Math.max(0.0, Math.min(1.0, fade * (text.length() + 5) - i));
         out.append(Component.literal(String.valueOf(text.charAt(i))).withStyle(Style.EMPTY.withColor(mix(BACK, mix(a, b, t), alpha)).withFont(font)));
      }
      return out;
   }

   private static Component inFont(Component line) {
      return Component.empty().withStyle(Style.EMPTY.withFont(VCR)).append(line);
   }

   private static boolean is(ItemStack stack, net.minecraft.world.item.Item item) {
      return item != null && stack.is(item);
   }

   @Override
   public void onInitializeClient() {
      ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
         MutableComponent tag = null;
         double f = fade(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
         boolean sword = is(stack, ModItems.ELI_SWORD);
         if (sword) {
            tag = banner("RELIC", RELIC_A, RELIC_B, f, VCR);
         } else if (is(stack, ModItems.ROTTING_HEART)) {
            tag = banner("INGREDIENT / SUSPICIOUS", INGREDIENT_A, INGREDIENT_B, f, VCR);
         } else if (is(stack, OrganInit.WHITE_MATTER) || is(stack, OrganInit.GREY_MATTER) || is(stack, OrganInit.SEETHING_FLESH) || is(stack, SarcophagusInit.RIB)) {
            tag = banner("INGREDIENT", INGREDIENT_A, INGREDIENT_B, f, VCR);
         } else if (is(stack, OrganInit.ENGRAM) || is(stack, MistakeInit.ABERRATION) || is(stack, SarcophagusInit.SARCOPHAGUS)) {
            tag = banner("ABOMINATION", ABOMINATION_A, ABOMINATION_B, f, VCR);
         }
         if (tag != null) {
            lines.add(Math.min(1, lines.size()), tag);
            for (int i = 0; i < lines.size(); i++) {
               lines.set(i, inFont(lines.get(i)));
            }
            if (sword && !lines.isEmpty()) {
               // Elijah's sword: the name is bigger and glows in a slow gold wave.
               lines.set(0, banner(stack.getHoverName().getString(), RELIC_A, RELIC_B, f, VCR_BIG));
            }
         }
      });
   }
}
