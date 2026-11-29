package com.kodari.breathless.mixin;

import java.util.Optional;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.kodari.breathless.TagSpecs;
import com.kodari.breathless.TagTooltipData;

import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Gives the special items a tooltip "image" (the tag row), which the game draws right under the name.
 * Optional: if this ever fails to apply, the items just have no tag row.
 */
@Mixin(Item.class)
public abstract class ItemTagMixin {
   @Inject(method = "getTooltipImage", at = @At("HEAD"), cancellable = true, require = 0)
   private void breathless$tag(ItemStack stack, CallbackInfoReturnable<Optional<TooltipComponent>> cir) {
      TagTooltipData data = TagSpecs.of(stack);
      if (data != null) {
         cir.setReturnValue(Optional.of(data));
      }
   }
}
