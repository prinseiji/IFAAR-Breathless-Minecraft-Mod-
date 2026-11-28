package com.kodari.breathless.client;

import com.kodari.breathless.MistakeInit;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.ModelLayerRegistry;

/** Client side of the Mistake (its own entrypoint, so BreathlessClient stays untouched). */
public class MistakeClient implements ClientModInitializer {
   @Override
   public void onInitializeClient() {
      ModelLayerRegistry.registerModelLayer(MistakeModel.LAYER, MistakeModel::createBodyLayer);
      EntityRendererRegistry.register(MistakeInit.MISTAKE, MistakeRenderer::new);
   }
}
