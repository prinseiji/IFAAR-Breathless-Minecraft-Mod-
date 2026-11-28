package com.kodari.breathless.client;

import com.kodari.breathless.MistakeInit;
import com.kodari.breathless.OrganInit;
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
         String organ = stack.is(OrganInit.WHITE_MATTER) ? "white_matter" : stack.is(OrganInit.GREY_MATTER) ? "grey_matter"
            : stack.is(OrganInit.SEETHING_FLESH) ? "seething_flesh" : stack.is(OrganInit.ENGRAM) ? "engram" : null;
         if (organ != null) {
            int at = Math.min(1, lines.size());
            if (stack.is(OrganInit.ENGRAM)) {
               int stored = stack.getOrDefault(OrganInit.ENGRAM_XP, 0);
               lines.add(at++, Component.translatable("breathless.tooltip.engram_stored", stored).withStyle(stored > 0 ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
               lines.add(at++, Component.translatable("breathless.lore." + organ + "_1").withStyle(ChatFormatting.DARK_AQUA));
               lines.add(at, Component.translatable("breathless.lore." + organ + "_2").withStyle(ChatFormatting.DARK_AQUA));
            } else {
               lines.add(at, Component.translatable("breathless.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
            return;
         }
         if (stack.is(MistakeInit.ABERRATION)) {
            int at = Math.min(1, lines.size());
            if (net.minecraft.client.Minecraft.getInstance().hasShiftDown()) {
               lines.add(at++, Component.translatable("breathless.lore.aberration_1").withStyle(ChatFormatting.DARK_AQUA));
               lines.add(at, Component.translatable("breathless.lore.aberration_2").withStyle(ChatFormatting.DARK_AQUA));
            } else {
               lines.add(at, Component.translatable("breathless.tooltip.hold_shift").withStyle(ChatFormatting.DARK_GRAY));
            }
         }
      });
   }
}
