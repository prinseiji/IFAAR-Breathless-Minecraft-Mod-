package com.kodari.breathless;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Engram stores experience. Right click: puts your experience into it (up to the level set by OrganInit.ENGRAM_MAX_LEVEL; what does not fit stays with you).
 * Sneak and right click: takes all of it back out, and the Engram is used up. Nothing to store, no room, or nothing inside to take out: it refuses (the reject sound).
 */
public class EngramItem extends Item {
   public EngramItem(Item.Properties properties) {
      super(properties);
   }

   /** Experience points from level 0 to the start of this level (the vanilla curve). */
   static int pointsAtLevel(int level) {
      if (level <= 16) {
         return level * level + 6 * level;
      }
      if (level <= 31) {
         return (int) (2.5 * level * level - 40.5 * level + 360);
      }
      return (int) (4.5 * level * level - 162.5 * level + 2220);
   }

   static int needed(int level) {
      return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
   }

   /** The level that this many points amounts to. */
   public static int levelOf(int points) {
      int level = 0;
      while (pointsAtLevel(level + 1) <= points) {
         level++;
      }
      return level;
   }

   /** Sets the player's experience to exactly this many points (level, bar and total all agree). */
   static void setTotalPoints(Player player, int points) {
      points = Math.max(0, points);
      int level = levelOf(points);
      player.experienceLevel = level;
      player.experienceProgress = (points - pointsAtLevel(level)) / (float) needed(level);
      player.totalExperience = points;
   }

   static int totalPoints(Player player) {
      return pointsAtLevel(player.experienceLevel) + Math.round(player.experienceProgress * needed(player.experienceLevel));
   }

   @Override
   public InteractionResult use(Level level, Player player, InteractionHand hand) {
      if (level.isClientSide()) {
         return InteractionResult.SUCCESS;
      }
      ItemStack stack = player.getItemInHand(hand);
      int stored = stack.getOrDefault(OrganInit.ENGRAM_XP, 0);
      if (player.isShiftKeyDown()) {
         if (stored <= 0) {
            this.sound(level, player, OrganSounds.ENGRAM_REJECT);
            return InteractionResult.FAIL;
         }
         setTotalPoints(player, totalPoints(player) + stored);
         if (player instanceof ServerPlayer withdrawer) {
            Achievements.award(withdrawer, "recall");
         }
         this.sound(level, player, OrganSounds.ENGRAM_WITHDRAW);
         if (!player.isCreative()) {
            stack.shrink(1);
         }
         return InteractionResult.SUCCESS;
      }
      int room = pointsAtLevel(OrganInit.ENGRAM_MAX_LEVEL) - stored;
      int amount = Math.min(totalPoints(player), room);
      if (amount <= 0) {
         this.sound(level, player, OrganSounds.ENGRAM_REJECT);
         return InteractionResult.FAIL;
      }
      setTotalPoints(player, totalPoints(player) - amount);
      stack.set(OrganInit.ENGRAM_XP, stored + amount);
      if (stored + amount >= pointsAtLevel(OrganInit.ENGRAM_MAX_LEVEL) && player instanceof ServerPlayer filler) {
         Achievements.award(filler, "my_mind_full_of_memories");
      }
      this.sound(level, player, OrganSounds.ENGRAM_STORE);
      return InteractionResult.SUCCESS;
   }

   private void sound(Level level, Player player, SoundEvent sound) {
      if (player instanceof ServerPlayer) {
         level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, 1.0F, 1.0F);
      }
   }
}
