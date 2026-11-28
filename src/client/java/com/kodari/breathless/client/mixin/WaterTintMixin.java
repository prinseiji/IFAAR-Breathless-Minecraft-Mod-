package com.kodari.breathless.client.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;

/**
 * Water darkens and goes murky below the surface layer, the way the fog and the lava already change: from Y=6 it blends toward a dark murky teal, fully by Y=-14.
 * If this does nothing in game, the water colour method has moved in this Minecraft version (the injection is optional, so it never crashes).
 */
@Mixin(targets = "net.minecraft.client.renderer.BiomeColors")
public abstract class WaterTintMixin {
   @Inject(method = "getAverageWaterColor", at = @At("RETURN"), cancellable = true)
   private static void breathless$murkyWater(BlockAndTintGetter level, BlockPos pos, CallbackInfoReturnable<Integer> cir) {
      int y = pos.getY();
      if (y >= 6) {
         return;
      }
      float f = Math.min(1.0F, (6 - y) / 20.0F) * 0.8F;
      int c = cir.getReturnValueI();
      int r = (int)(((c >> 16) & 255) * (1.0F - f) + 0x14 * f);
      int g = (int)(((c >> 8) & 255) * (1.0F - f) + 0x2A * f);
      int b = (int)((c & 255) * (1.0F - f) + 0x33 * f);
      cir.setReturnValue((r << 16) | (g << 8) | b);
   }
}
