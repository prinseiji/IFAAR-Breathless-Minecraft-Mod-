package com.kodari.breathless.client;

import com.kodari.breathless.Breathless;
import com.kodari.breathless.Mistake;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.Identifier;

public class MistakeRenderer extends MobRenderer<Mistake, MistakeRenderState, MistakeModel> {
   private static final Identifier TEXTURE = Breathless.id("textures/entity/mistake.png");

   public MistakeRenderer(EntityRendererProvider.Context context) {
      super(context, new MistakeModel(context.bakeLayer(MistakeModel.LAYER)), 0.7F);
   }

   @Override
   public MistakeRenderState createRenderState() {
      return new MistakeRenderState();
   }

   @Override
   public void extractRenderState(Mistake entity, MistakeRenderState state, float partialTick) {
      super.extractRenderState(entity, state, partialTick);
      state.state = entity.getState();
      state.stateSeconds = entity.stateSeconds(partialTick);
      state.hitSeconds = entity.hitSeconds(partialTick);
      state.deathSeconds = entity.deathTime > 0 ? (entity.deathTime + partialTick) / 20.0F : -1.0F;
      // It never topples over: the death clip does the falling.
      state.deathTime = 0.0F;
   }

   @Override
   public Identifier getTextureLocation(MistakeRenderState state) {
      return TEXTURE;
   }
}
