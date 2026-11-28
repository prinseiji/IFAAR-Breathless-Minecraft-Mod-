package com.kodari.breathless;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;

/**
 * The Sarcophagus holds mobs (capturing is done in SarcophagusInit). Right click a block: lets the last mob out beside it.
 */
public class SarcophagusItem extends Item {
   public SarcophagusItem(Item.Properties properties) {
      super(properties);
   }

   /** How far through its time the held mobs are: 1 = calm shadow, 2 = shaking, 3 = about to be consumed. 0 when empty. */
   static int stageOf(int mobs, long start, long now) {
      if (mobs <= 0) {
         return 0;
      }
      long total = SarcophagusInit.totalTicks(mobs);
      long elapsed = now - start;
      if (elapsed * 100L >= total * SarcophagusInit.STAGE_3_PERCENT) {
         return 3;
      }
      return elapsed * 100L >= total * SarcophagusInit.STAGE_2_PERCENT ? 2 : 1;
   }

   @Override
   public InteractionResult useOn(UseOnContext context) {
      if (!(context.getLevel() instanceof ServerLevel level)) {
         return InteractionResult.SUCCESS;
      }
      Player player = context.getPlayer();
      ItemStack stack = context.getItemInHand();
      List<String> held = new ArrayList<>(stack.getOrDefault(SarcophagusInit.SARC_MOBS, List.<String>of()));
      if (player == null || held.isEmpty()) {
         return InteractionResult.PASS;
      }
      String id = held.remove(held.size() - 1);
      EntityType<?> type = EntityType.byString(id).orElse(null);
      Entity mob = type == null ? null : type.create(level, EntitySpawnReason.TRIGGERED);
      if (mob != null) {
         BlockPos at = context.getClickedPos().relative(context.getClickedFace());
         Vec3 spot = Vec3.atBottomCenterOf(at);
         mob.setPos(spot.x, spot.y, spot.z);
         mob.setYRot(player.getYRot() + 180.0F);
         level.addFreshEntity(mob);
      }
      SarcophagusInit.setHeld(stack, held, level.getServer().overworld().getGameTime());
      level.playSound(null, player.getX(), player.getY(), player.getZ(), SarcophagusInit.RELEASE, SoundSource.PLAYERS, 1.0F, 1.0F);
      return InteractionResult.SUCCESS;
   }
}
