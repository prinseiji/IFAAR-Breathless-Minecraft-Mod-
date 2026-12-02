package com.kodari.breathless.client;

import com.kodari.breathless.MistakeInit;
import com.kodari.breathless.EngramItem;
import com.kodari.breathless.EverflameInit;
import com.kodari.breathless.OrganInit;
import com.kodari.breathless.SarcophagusInit;
import net.minecraft.world.entity.EntityType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Client side of the Mistake (its own entrypoint, so BreathlessClient stays untouched). */
public class MistakeClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      ModelLayerRegistry.registerModelLayer(MistakeModel.LAYER, MistakeModel::createBodyLayer);
      EntityRendererRegistry.register(MistakeInit.MISTAKE, MistakeRenderer::new);
      // The Aberration's description only shows while Shift is held.
      ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
         if (stack.is(EverflameInit.EVERFLAME)) {
            int at = Math.min(1, lines.size());
            net.minecraft.network.chat.Style warm = net.minecraft.network.chat.Style.EMPTY.withColor(0xC9B27A).withItalic(true);
            lines.add(at++, Component.translatable("breathless.lore.everflame_tagline").withStyle(warm));
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
               for (int i = 1; i <= 5; i++) {
                  lines.add(at++, Component.translatable("breathless.lore.everflame_" + i).withStyle(warm));
               }
            } else {
               lines.add(at++, Component.translatable("breathless.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
            lines.add(at, Component.translatable("breathless.tooltip.everflame_usage").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x9AD9BC)));
            return;
         }
         String organ = stack.is(OrganInit.WHITE_MATTER) ? "white_matter" : stack.is(OrganInit.GREY_MATTER) ? "grey_matter"
            : stack.is(OrganInit.SEETHING_FLESH) ? "seething_flesh" : stack.is(OrganInit.ENGRAM) ? "engram"
            : stack.is(SarcophagusInit.RIB) ? "rib" : stack.is(SarcophagusInit.SARCOPHAGUS) ? "sarcophagus" : null;
         if (organ != null) {
            int at = Math.min(1, lines.size());
            if (stack.is(OrganInit.ENGRAM)) {
               int stored = stack.getOrDefault(OrganInit.ENGRAM_XP, 0);
               lines.add(at++, Component.translatable("breathless.tooltip.engram_stored", stored, EngramItem.levelOf(stored)).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(stored > 0 ? 0x6BB89A : 0x8A9A98)));
            }
            if (stack.is(SarcophagusInit.SARCOPHAGUS)) {
               java.util.List<String> held = stack.getOrDefault(SarcophagusInit.SARC_MOBS, java.util.List.<String>of());
               if (held.isEmpty()) {
                  lines.add(at++, Component.translatable("breathless.tooltip.sarcophagus_empty").withStyle(ChatFormatting.GRAY));
               } else {
                  lines.add(at++, Component.translatable("breathless.tooltip.sarcophagus_holds", held.size(), SarcophagusInit.MAX_MOBS).withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x6BB89A)));
                  for (String id : held) {
                     EntityType<?> mob = SarcophagusInit.typeOf(id);
                     lines.add(at++, Component.literal("  ").append(mob == null ? Component.literal(id) : mob.getDescription()).withStyle(ChatFormatting.GRAY));
                  }
               }
            }
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
               lines.add(at++, Component.translatable("breathless.lore." + organ + "_1").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x7FA9A4).withItalic(true)));
               lines.add(at, Component.translatable("breathless.lore." + organ + "_2").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x7FA9A4).withItalic(true)));
            } else {
               lines.add(at, Component.translatable("breathless.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
         }
         if (stack.is(MistakeInit.ABERRATION)) {
            int at = Math.min(1, lines.size());
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
               lines.add(at++, Component.translatable("breathless.lore.aberration_1").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x7FA9A4).withItalic(true)));
               lines.add(at, Component.translatable("breathless.lore.aberration_2").withStyle(net.minecraft.network.chat.Style.EMPTY.withColor(0x7FA9A4).withItalic(true)));
            } else {
               lines.add(at, Component.translatable("breathless.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
         }
      });
   }
}
