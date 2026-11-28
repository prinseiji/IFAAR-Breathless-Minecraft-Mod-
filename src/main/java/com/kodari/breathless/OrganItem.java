package com.kodari.breathless;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** Something grown by the sculk that can be eaten (White Matter, Grey Matter, Seething Flesh): eating it fills the spore meter by a set amount. */
public class OrganItem extends Item {
   private final float exposure;

   public OrganItem(Item.Properties properties, float exposure) {
      super(properties);
      this.exposure = exposure;
   }

   @Override
   public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
      ItemStack result = super.finishUsingItem(stack, level, entity);
      if (!level.isClientSide() && entity instanceof ServerPlayer player) {
         Hazard.addExposure(player, this.exposure);
      }
      return result;
   }
}
