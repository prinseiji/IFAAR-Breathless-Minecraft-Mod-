package com.kodari.breathless;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.phys.Vec3;

/**
 * The veins of dense ores, one shape per kind. They only ever replace deepslate and tuff (never air, water, lava or anything built), and only inside the chunk being generated and its neighbours.
 * COAL: patches in layers (coal, a gap of deepslate, more coal). IRON and GOLD: small lumpy blobs mixed with tuff (gold also with calcite), no raw blocks.
 * COPPER and LAPIS: branching veins. DIAMOND and DIAMOND_SMALL: a pipe wide at the top and tapering to a point, mostly tuff with a few dense ores in it.
 * REDSTONE: clusters of deepslate pillars standing on cave floors, with bands of dense redstone ore, the neighbours varying in height and number.
 */
public class DenseVeinFeature extends Feature<NoneFeatureConfiguration> {
   public enum Kind {
      COAL,
      IRON,
      GOLD,
      COPPER,
      LAPIS,
      DIAMOND,
      DIAMOND_SMALL,
      REDSTONE
   }

   // Numbers to tune.
   /** Share of a diamond pipe that is dense diamond ore (the rest is mostly tuff). Keep this small: every one drops two diamonds. */
   static final double DIAMOND_DENSITY = 0.08;
   static final double DIAMOND_SMALL_DENSITY = 0.10;
   static final double DIAMOND_TUFF = 0.50;
   /** Most blocks a branching vein may place. */
   static final int COPPER_BLOCKS = 90;
   static final int LAPIS_BLOCKS = 50;
   /** Redstone pillars: tries per chunk to find a cave floor, and the neighbour pillars around the main one. */
   static final int REDSTONE_TRIES = 8;

   private final Kind kind;

   public DenseVeinFeature(Kind kind) {
      super(NoneFeatureConfiguration.CODEC);
      this.kind = kind;
   }

   @Override
   public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
      WorldGenLevel level = context.level();
      RandomSource random = context.random();
      BlockPos origin = context.origin();
      return switch (this.kind) {
         case COAL -> this.coal(level, origin, random);
         case IRON -> this.blob(level, origin, random, DenseOres.IRON.defaultBlockState(), 0.30, 0.0);
         case GOLD -> this.blob(level, origin, random, DenseOres.GOLD.defaultBlockState(), 0.25, 0.15);
         case COPPER -> this.branching(level, origin, random, DenseOres.COPPER.defaultBlockState(), COPPER_BLOCKS);
         case LAPIS -> this.branching(level, origin, random, DenseOres.LAPIS.defaultBlockState(), LAPIS_BLOCKS);
         case DIAMOND -> this.pipe(level, origin, random, 4.0, 30, DIAMOND_DENSITY);
         case DIAMOND_SMALL -> this.pipe(level, origin, random, 2.2, 11, DIAMOND_SMALL_DENSITY);
         case REDSTONE -> this.redstone(level, origin, random);
      };
   }

   /** Deepslate and tuff are the only things a vein may replace. */
   private static boolean replaceable(BlockState st) {
      return st.is(Blocks.DEEPSLATE) || st.is(Blocks.TUFF);
   }

   private static boolean inRegion(BlockPos origin, int x, int z) {
      return Math.abs((x >> 4) - (origin.getX() >> 4)) <= 1 && Math.abs((z >> 4) - (origin.getZ() >> 4)) <= 1;
   }

   /** Sets the block only if the spot holds deepslate or tuff and is inside the allowed chunks. Returns whether it did. */
   private static boolean put(WorldGenLevel level, BlockPos origin, BlockPos pos, BlockState state) {
      if (pos.getY() < -62 || !inRegion(origin, pos.getX(), pos.getZ()) || !replaceable(level.getBlockState(pos))) {
         return false;
      }
      level.setBlock(pos, state, 2);
      return true;
   }

   // ---------------------------------------------------------------- coal

   private boolean coal(WorldGenLevel level, BlockPos origin, RandomSource random) {
      BlockState coal = DenseOres.COAL.defaultBlockState();
      double radius = 3.5 + random.nextDouble() * 3.0;
      int top = 1 + random.nextInt(2);
      int gap = 1 + random.nextInt(2);
      int bottom = 1 + random.nextInt(2);
      double ph1 = random.nextDouble() * 6.28;
      double ph2 = random.nextDouble() * 6.28;
      int reach = (int)Math.ceil(radius) + 1;
      boolean any = false;
      for (int dx = -reach; dx <= reach; dx++) {
         for (int dz = -reach; dz <= reach; dz++) {
            double d = Math.sqrt(dx * dx + dz * dz);
            double limit = radius * (0.75 + 0.25 * Math.sin(dx * 0.9 + ph1) * Math.cos(dz * 0.8 + ph2));
            if (d > limit) {
               continue;
            }
            for (int i = 0; i < top; i++) {
               any |= put(level, origin, origin.offset(dx, i, dz), coal);
            }
            // The lower layer is a little smaller, with deepslate between the two.
            if (d <= limit * 0.85) {
               for (int i = 0; i < bottom; i++) {
                  any |= put(level, origin, origin.offset(dx, -gap - 1 - i, dz), coal);
               }
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- iron and gold

   private boolean blob(WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, double tuffShare, double calciteShare) {
      boolean any = false;
      int blobs = 1 + random.nextInt(2);
      for (int b = 0; b < blobs; b++) {
         BlockPos centre = origin.offset(b == 0 ? 0 : random.nextInt(7) - 3, b == 0 ? 0 : random.nextInt(5) - 2, b == 0 ? 0 : random.nextInt(7) - 3);
         double rx = 2.0 + random.nextDouble() * 1.6;
         double ry = 1.6 + random.nextDouble() * 1.4;
         double rz = 2.0 + random.nextDouble() * 1.6;
         double ph = random.nextDouble() * 6.28;
         int reach = (int)Math.ceil(Math.max(rx, rz)) + 1;
         for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
               for (int dz = -reach; dz <= reach; dz++) {
                  double v = (dx * dx) / (rx * rx) + (dy * dy) / (ry * ry) + (dz * dz) / (rz * rz);
                  if (v > 1.0 + 0.25 * Math.sin(dx * 1.3 + dz * 0.9 + ph)) {
                     continue;
                  }
                  double roll = random.nextDouble();
                  BlockState state = roll < tuffShare ? Blocks.TUFF.defaultBlockState() : (roll < tuffShare + calciteShare ? Blocks.CALCITE.defaultBlockState() : ore);
                  any |= put(level, origin, centre.offset(dx, dy, dz), state);
               }
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- copper and lapis

   private boolean branching(WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, int maxBlocks) {
      int[] budget = {maxBlocks};
      double yaw = random.nextDouble() * Math.PI * 2.0;
      Vec3 dir = new Vec3(Math.cos(yaw), (random.nextDouble() - 0.5) * 0.5, Math.sin(yaw));
      boolean any = this.grow(level, origin, random, ore, Vec3.atCenterOf(origin), dir, 12 + random.nextInt(5), 0, budget);
      // A second trunk the other way, so the vein is not one-sided.
      any |= this.grow(level, origin, random, ore, Vec3.atCenterOf(origin), dir.scale(-1.0), 8 + random.nextInt(4), 0, budget);
      return any;
   }

   private boolean grow(WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, Vec3 start, Vec3 startDir, int steps, int depth, int[] budget) {
      boolean any = false;
      Vec3 pos = start;
      Vec3 dir = startDir;
      for (int i = 0; i < steps && budget[0] > 0; i++) {
         pos = pos.add(dir);
         BlockPos p = BlockPos.containing(pos);
         if (put(level, origin, p, ore)) {
            budget[0]--;
            any = true;
         }
         // A little thickness.
         if (random.nextFloat() < 0.35F) {
            Direction side = Direction.getRandom(random);
            if (put(level, origin, p.relative(side), ore)) {
               budget[0]--;
            }
         }
         dir = dir.add((random.nextDouble() - 0.5) * 0.5, (random.nextDouble() - 0.5) * 0.35, (random.nextDouble() - 0.5) * 0.5).normalize();
         // Forks.
         if (depth < 3 && i > 2 && random.nextFloat() < 0.14F) {
            Vec3 forkDir = dir.add((random.nextDouble() - 0.5) * 1.4, (random.nextDouble() - 0.5) * 0.8, (random.nextDouble() - 0.5) * 1.4).normalize();
            any |= this.grow(level, origin, random, ore, pos, forkDir, Math.max(3, (steps - i) * 2 / 3), depth + 1, budget);
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- diamond

   /** A pipe from the origin down: radius r0 at the top shrinking to a point after length blocks, stepped, lumpy, mostly tuff with a few dense diamond ores. */
   private boolean pipe(WorldGenLevel level, BlockPos origin, RandomSource random, double r0, int length, double density) {
      BlockState ore = DenseOres.DIAMOND.defaultBlockState();
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      double ph1 = random.nextDouble() * 6.28;
      double ph2 = random.nextDouble() * 6.28;
      // The pipe leans a little as it goes down.
      double driftX = (random.nextDouble() - 0.5) * 0.25;
      double driftZ = (random.nextDouble() - 0.5) * 0.25;
      boolean any = false;
      for (int dy = 0; dy < length; dy++) {
         double t = dy / (double)length;
         // Stepped: the radius changes in half-block jumps, like the drawing.
         double r = Math.round(r0 * Math.pow(1.0 - t, 0.8) * 2.0) / 2.0;
         int cx = (int)Math.round(driftX * dy);
         int cz = (int)Math.round(driftZ * dy);
         int reach = (int)Math.ceil(r) + 1;
         for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
               double d = Math.sqrt(dx * dx + dz * dz);
               double limit = r * (0.82 + 0.18 * Math.sin(dx * 1.1 + ph1 + dy * 0.3) * Math.cos(dz * 0.9 + ph2));
               if (d > limit + 0.3) {
                  continue;
               }
               double roll = random.nextDouble();
               if (roll < density) {
                  any |= put(level, origin, origin.offset(cx + dx, -dy, cz + dz), ore);
               } else if (roll < density + DIAMOND_TUFF) {
                  any |= put(level, origin, origin.offset(cx + dx, -dy, cz + dz), tuff);
               }
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- redstone

   private boolean redstone(WorldGenLevel level, BlockPos origin, RandomSource random) {
      int minX = (origin.getX() >> 4) << 4;
      int minZ = (origin.getZ() >> 4) << 4;
      for (int i = 0; i < REDSTONE_TRIES; i++) {
         int x = minX + 4 + random.nextInt(8);
         int z = minZ + 4 + random.nextInt(8);
         int y = -58 + random.nextInt(50);
         BlockPos floor = findFloor(level, x, y, z);
         if (floor == null) {
            continue;
         }
         int mainHeight = 5 + random.nextInt(6);
         boolean placed = this.pillar(level, origin, random, floor, mainHeight, true);
         // Neighbours: a few, each a different height (and some a different size), close enough to touch the main one.
         int neighbours = 2 + random.nextInt(4);
         for (int n = 0; n < neighbours; n++) {
            int ox = (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(3));
            int oz = (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(3));
            BlockPos nf = findFloor(level, x + ox, floor.getY() + 3, z + oz);
            if (nf != null && Math.abs(nf.getY() - floor.getY()) <= 3) {
               placed |= this.pillar(level, origin, random, nf, 2 + random.nextInt(mainHeight), random.nextBoolean());
            }
         }
         if (placed) {
            return true;
         }
      }
      return false;
   }

   /** Air with room above it on solid deepslate, searching down from startY (up to 20 blocks). */
   private static BlockPos findFloor(WorldGenLevel level, int x, int startY, int z) {
      for (int y = startY; y > startY - 20 && y > -60; y--) {
         BlockPos p = new BlockPos(x, y, z);
         if (level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir() && level.getBlockState(p.above(2)).isAir()
            && level.getBlockState(p.below()).is(Blocks.DEEPSLATE) && level.getFluidState(p).isEmpty()) {
            return p;
         }
      }
      return null;
   }

   /** One pillar of deepslate (1 by 1 or 2 by 2) rising from the floor until it is the right height or hits the ceiling, with bands of dense redstone ore across it. */
   private boolean pillar(WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos base, int height, boolean wide) {
      BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
      BlockState redstone = DenseOres.REDSTONE.defaultBlockState();
      boolean any = false;
      int size = wide ? 2 : 1;
      for (int dx = 0; dx < size; dx++) {
         for (int dz = 0; dz < size; dz++) {
            for (int h = 0; h < height; h++) {
               BlockPos pos = base.offset(dx, h, dz);
               if (!inRegion(origin, pos.getX(), pos.getZ()) || !level.getBlockState(pos).isAir()) {
                  break;
               }
               // Bands: every third layer, most of the blocks in it.
               boolean band = h % 3 == 1 && random.nextFloat() < 0.75F;
               level.setBlock(pos, band ? redstone : deepslate, 2);
               any = true;
            }
         }
      }
      return any;
   }
}
