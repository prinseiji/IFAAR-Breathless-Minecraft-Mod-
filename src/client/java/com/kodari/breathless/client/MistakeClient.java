package com.kodari.breathless.client;

import com.kodari.breathless.MistakeInit;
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
