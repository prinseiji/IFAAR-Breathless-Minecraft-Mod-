package com.kodari.breathless;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

/**
 * The veins of bituminous ores, one shape per kind. They only ever replace deepslate and tuff (never air, water, lava or anything built), and only inside the chunk being generated and its neighbours.
 * COAL: patches in layers (coal, a gap, more coal). IRON and GOLD: small lumpy blobs mixed with tuff (gold also with calcite), no raw blocks.
 * COPPER and LAPIS: a trunk with side branches that turn down and fork. DIAMOND and DIAMOND_SMALL: a solid cone, wide at the top and tapering to a point, tuff with a few ores in it.
 * REDSTONE: clusters of deepslate pillars standing on cave floors (each column finds its own ground), with bands of redstone ore.
 * Every vein is then wrapped in bituminous deepslate (2 blocks thick, replacing deepslate only), and a ring of weathered deepslate where that meets the plain deepslate.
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
   /** Share of a diamond cone that is diamond ore (the rest is tuff). Keep this small: every one drops two diamonds. */
   static final double DIAMOND_DENSITY = 0.05;
   static final double DIAMOND_SMALL_DENSITY = 0.07;
   /** Most blocks a branching vein may place. */
   static final int COPPER_BLOCKS = 80;
   static final int LAPIS_BLOCKS = 45;
   /** Redstone pillars: tries per chunk to find a cave floor, the chance a cluster is a monolith with satellites or a crowd of pillars (otherwise an ordinary cluster), and how much of each band turns to ore. Lower the band chances for less redstone. */
   static final int REDSTONE_TRIES = 8;
   static final float MONOLITH_CHANCE = 0.30F;
   static final float FOREST_CHANCE = 0.35F;
   static final float MONOLITH_BAND_CHANCE = 0.35F;
   static final float SATELLITE_BAND_CHANCE = 0.5F;
   static final float FOREST_BAND_CHANCE = 0.45F;
   /** The wrap: layers of bituminous deepslate around a vein, the chance each reachable block turns, and the chance for the weathered ring. */
   static final int HALO_LAYERS = 2;
   static final float HALO_CHANCE = 0.85F;
   static final float WEATHERED_CHANCE = 0.7F;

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
      Set<BlockPos> core = new HashSet<>();
      boolean placed = switch (this.kind) {
         case COAL -> this.coal(core, level, origin, random);
         case IRON -> this.blob(core, level, origin, random, DenseOres.IRON.defaultBlockState(), 0.30, 0.0);
         case GOLD -> this.blob(core, level, origin, random, DenseOres.GOLD.defaultBlockState(), 0.25, 0.15);
         case COPPER -> this.tree(core, level, origin, random, DenseOres.COPPER.defaultBlockState(), COPPER_BLOCKS, 15 + random.nextInt(6));
         case LAPIS -> this.tree(core, level, origin, random, DenseOres.LAPIS.defaultBlockState(), LAPIS_BLOCKS, 10 + random.nextInt(4));
         case DIAMOND -> this.cone(core, level, origin, random, 4.5, 26, DIAMOND_DENSITY);
         case DIAMOND_SMALL -> this.cone(core, level, origin, random, 2.5, 10, DIAMOND_SMALL_DENSITY);
         case REDSTONE -> this.redstone(core, level, origin, random);
      };
      if (placed) {
         halo(core, level, origin, random);
      }
      return placed;
   }

   /** Deepslate and tuff are the only things a vein may replace. */
   private static boolean replaceable(BlockState st) {
      return st.is(Blocks.DEEPSLATE) || st.is(Blocks.TUFF);
   }

   private static boolean inRegion(BlockPos origin, int x, int z) {
      return Math.abs((x >> 4) - (origin.getX() >> 4)) <= 1 && Math.abs((z >> 4) - (origin.getZ() >> 4)) <= 1;
   }

   /** Sets the block only if the spot holds deepslate or tuff and is inside the allowed chunks, and remembers it as part of the vein. */
   private static boolean put(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, BlockPos pos, BlockState state) {
      if (pos.getY() < -62 || !inRegion(origin, pos.getX(), pos.getZ()) || !replaceable(level.getBlockState(pos))) {
         return false;
      }
      level.setBlock(pos, state, 2);
      core.add(pos.immutable());
      return true;
   }

   // ---------------------------------------------------------------- the wrap

   /** Bituminous deepslate around the vein (deepslate only), then a thinner ring of weathered deepslate around that. Keeps the axis of the deepslate it replaces. */
   private static void halo(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random) {
      Set<BlockPos> bituminous = new HashSet<>();
      Set<BlockPos> frontier = core;
      for (int layer = 0; layer < HALO_LAYERS; layer++) {
         Set<BlockPos> next = new HashSet<>();
         for (BlockPos p : frontier) {
            for (Direction d : Direction.values()) {
               BlockPos n = p.relative(d);
               if (core.contains(n) || bituminous.contains(n) || next.contains(n) || !inRegion(origin, n.getX(), n.getZ()) || n.getY() < -62) {
                  continue;
               }
               if (level.getBlockState(n).is(Blocks.DEEPSLATE) && random.nextFloat() < HALO_CHANCE) {
                  next.add(n.immutable());
               }
            }
         }
         bituminous.addAll(next);
         frontier = next;
      }
      Set<BlockPos> weathered = new HashSet<>();
      for (BlockPos p : bituminous) {
         for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            if (core.contains(n) || bituminous.contains(n) || weathered.contains(n) || !inRegion(origin, n.getX(), n.getZ()) || n.getY() < -62) {
               continue;
            }
            if (level.getBlockState(n).is(Blocks.DEEPSLATE) && random.nextFloat() < WEATHERED_CHANCE) {
               weathered.add(n.immutable());
            }
         }
      }
      swap(level, bituminous, DenseOres.BITUMINOUS);
      swap(level, weathered, DenseOres.WEATHERED);
   }

   private static void swap(WorldGenLevel level, Set<BlockPos> spots, net.minecraft.world.level.block.Block block) {
      for (BlockPos p : spots) {
         BlockState old = level.getBlockState(p);
         if (old.is(Blocks.DEEPSLATE)) {
            level.setBlock(p, block.defaultBlockState().setValue(RotatedPillarBlock.AXIS, old.getValue(BlockStateProperties.AXIS)), 2);
         }
      }
   }

   // ---------------------------------------------------------------- coal

   private boolean coal(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random) {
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
               any |= put(core, level, origin, origin.offset(dx, i, dz), coal);
            }
            if (d <= limit * 0.85) {
               for (int i = 0; i < bottom; i++) {
                  any |= put(core, level, origin, origin.offset(dx, -gap - 1 - i, dz), coal);
               }
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- iron and gold

   private boolean blob(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, double tuffShare, double calciteShare) {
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
                  any |= put(core, level, origin, centre.offset(dx, dy, dz), state);
               }
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- copper and lapis

   /** A straight trunk with a little up-and-down wobble, and side branches every few blocks that turn downward and fork, so it reads clearly as a branching vein. */
   private boolean tree(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, int maxBlocks, int trunkLength) {
      int[] budget = {maxBlocks};
      Direction along = random.nextBoolean() ? Direction.EAST : Direction.SOUTH;
      if (random.nextBoolean()) {
         along = along.getOpposite();
      }
      Direction side = along.getClockWise();
      boolean any = false;
      BlockPos pos = origin;
      int sign = 1;
      for (int i = 0; i < trunkLength && budget[0] > 0; i++) {
         pos = pos.relative(along);
         if (random.nextFloat() < 0.25F) {
            pos = pos.above(random.nextBoolean() ? 1 : -1);
         }
         any |= this.mark(core, level, origin, pos, ore, budget);
         // The trunk is two blocks thick in places.
         if (random.nextFloat() < 0.4F) {
            this.mark(core, level, origin, pos.above(), ore, budget);
         }
         if (i >= 2 && i % 4 == 2) {
            Direction dir = sign > 0 ? side : side.getOpposite();
            sign = -sign;
            this.branch(core, level, origin, random, ore, pos, dir, 4 + random.nextInt(4), 1, budget);
         }
      }
      return any;
   }

   private void branch(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockState ore, BlockPos start, Direction dir, int length, int depth, int[] budget) {
      BlockPos pos = start;
      for (int i = 0; i < length && budget[0] > 0; i++) {
         // Mostly outward, and every so often a step down, so the branches droop like the drawing.
         pos = random.nextFloat() < 0.35F ? pos.below() : pos.relative(dir);
         this.mark(core, level, origin, pos, ore, budget);
         if (depth < 2 && i >= 2 && random.nextFloat() < 0.4F) {
            Direction fork = random.nextBoolean() ? dir.getClockWise() : dir.getCounterClockWise();
            this.branch(core, level, origin, random, ore, pos, fork, Math.max(2, (length - i)), depth + 1, budget);
         }
      }
   }

   private boolean mark(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, BlockPos pos, BlockState ore, int[] budget) {
      if (put(core, level, origin, pos, ore)) {
         budget[0]--;
         return true;
      }
      return false;
   }

   // ---------------------------------------------------------------- diamond

   /** A solid cone from the origin down: radius r0 at the top shrinking to a point after length blocks (stepped in half blocks), tuff all through with a few diamond ores in it. */
   private boolean cone(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, double r0, int length, double density) {
      BlockState ore = DenseOres.DIAMOND.defaultBlockState();
      BlockState tuff = Blocks.TUFF.defaultBlockState();
      double driftX = (random.nextDouble() - 0.5) * 0.2;
      double driftZ = (random.nextDouble() - 0.5) * 0.2;
      boolean any = false;
      for (int dy = 0; dy < length; dy++) {
         double t = dy / (double)length;
         double r = Math.round(r0 * Math.pow(1.0 - t, 0.8) * 2.0) / 2.0;
         int cx = (int)Math.round(driftX * dy);
         int cz = (int)Math.round(driftZ * dy);
         int reach = (int)Math.ceil(r) + 1;
         for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
               if (Math.sqrt(dx * dx + dz * dz) > r + 0.2) {
                  continue;
               }
               BlockState state = random.nextDouble() < density ? ore : tuff;
               any |= put(core, level, origin, origin.offset(cx + dx, -dy, cz + dz), state);
            }
         }
      }
      return any;
   }

   // ---------------------------------------------------------------- redstone

   /** Clusters of pillars on a cave floor: a monolith with satellites, a crowd of pillars, or an ordinary cluster. */
   private boolean redstone(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random) {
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
         float roll = random.nextFloat();
         boolean placed;
         if (roll < MONOLITH_CHANCE) {
            placed = this.monolith(core, level, origin, random, floor);
         } else if (roll < MONOLITH_CHANCE + FOREST_CHANCE) {
            placed = this.forest(core, level, origin, random, floor);
         } else {
            placed = this.cluster(core, level, origin, random, floor);
         }
         if (placed) {
            return true;
         }
      }
      return false;
   }

   /** One tall monolith (3 by 3, 14 to 25 blocks) with satellite pillars around it that get shorter the further they are, like stairs down from it. */
   private boolean monolith(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos floor) {
      int mainHeight = 14 + random.nextInt(12);
      boolean placed = this.pillar(core, level, origin, random, floor, mainHeight, 3, 4, MONOLITH_BAND_CHANCE);
      int satellites = 5 + random.nextInt(4);
      for (int n = 0; n < satellites; n++) {
         int ox = (random.nextBoolean() ? 1 : -1) * (3 + random.nextInt(5));
         int oz = (random.nextBoolean() ? 1 : -1) * (3 + random.nextInt(5));
         double dist = Math.sqrt(ox * ox + oz * oz);
         int height = (int)Math.max(2, mainHeight * (0.75 - 0.06 * dist) * (0.6 + random.nextDouble() * 0.4));
         BlockPos nf = findFloor(level, floor.getX() + ox, floor.getY() + 4, floor.getZ() + oz);
         if (nf != null && Math.abs(nf.getY() - floor.getY()) <= 4) {
            placed |= this.pillar(core, level, origin, random, nf, height, 1 + random.nextInt(3), 3, SATELLITE_BAND_CHANCE);
         }
      }
      return placed;
   }

   /** A crowd of 8 to 14 pillars close together, 4 to 12 blocks tall, mostly 1 by 1. */
   private boolean forest(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos floor) {
      boolean placed = false;
      int count = 8 + random.nextInt(7);
      for (int n = 0; n < count; n++) {
         int ox = random.nextInt(15) - 7;
         int oz = random.nextInt(15) - 7;
         BlockPos nf = n == 0 ? floor : findFloor(level, floor.getX() + ox, floor.getY() + 4, floor.getZ() + oz);
         if (nf != null && Math.abs(nf.getY() - floor.getY()) <= 4) {
            placed |= this.pillar(core, level, origin, random, nf, 4 + random.nextInt(9), random.nextFloat() < 0.3F ? 2 : 1, 4, FOREST_BAND_CHANCE);
         }
      }
      return placed;
   }

   /** The ordinary cluster: one main pillar (2 by 2) and a few neighbours of different heights and sizes. */
   private boolean cluster(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos floor) {
      int mainHeight = 5 + random.nextInt(6);
      boolean placed = this.pillar(core, level, origin, random, floor, mainHeight, 2, 3, 0.75F);
      int neighbours = 2 + random.nextInt(4);
      for (int n = 0; n < neighbours; n++) {
         int ox = (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(3));
         int oz = (random.nextBoolean() ? 1 : -1) * (2 + random.nextInt(3));
         BlockPos nf = findFloor(level, floor.getX() + ox, floor.getY() + 3, floor.getZ() + oz);
         if (nf != null && Math.abs(nf.getY() - floor.getY()) <= 3) {
            placed |= this.pillar(core, level, origin, random, nf, 2 + random.nextInt(mainHeight), 1 + random.nextInt(2), 3, 0.75F);
         }
      }
      return placed;
   }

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

   /**
    * One pillar of deepslate, size by size, with a band of redstone ore every bandEvery layers (each block of the band turning to ore with the given chance).
    * Every column finds its own ground: it only stands where there is solid, dry rock directly under it (up to 4 blocks below the start), so no corner hangs in the air.
    */
   private boolean pillar(Set<BlockPos> core, WorldGenLevel level, BlockPos origin, RandomSource random, BlockPos base, int height, int size, int bandEvery, float bandChance) {
      BlockState deepslate = Blocks.DEEPSLATE.defaultBlockState();
      BlockState redstone = DenseOres.REDSTONE.defaultBlockState();
      boolean any = false;
      int top = base.getY() + height;
      for (int dx = 0; dx < size; dx++) {
         for (int dz = 0; dz < size; dz++) {
            int x = base.getX() + dx;
            int z = base.getZ() + dz;
            if (!inRegion(origin, x, z)) {
               continue;
            }
            int y = base.getY();
            int dropped = 0;
            while (level.getBlockState(new BlockPos(x, y - 1, z)).isAir() && dropped < 4) {
               y--;
               dropped++;
            }
            BlockState ground = level.getBlockState(new BlockPos(x, y - 1, z));
            if (ground.isAir() || !ground.getFluidState().isEmpty() || !replaceable(ground)) {
               continue;
            }
            int raised = 0;
            while (!level.getBlockState(new BlockPos(x, y, z)).isAir() && raised < 2) {
               y++;
               raised++;
            }
            for (int yy = y; yy < top; yy++) {
               BlockPos pos = new BlockPos(x, yy, z);
               if (!level.getBlockState(pos).isAir()) {
                  break;
               }
               // The rows around the ore band are wrapped too: bituminous deepslate next to it, then weathered, then plain deepslate.
               int dist = Math.abs(Math.floorMod(yy - base.getY(), bandEvery) - bandEvery / 2);
               BlockState state = dist == 0 ? (random.nextFloat() < bandChance ? redstone : DenseOres.BITUMINOUS.defaultBlockState())
                  : (dist == 1 ? DenseOres.BITUMINOUS.defaultBlockState() : (dist == 2 ? DenseOres.WEATHERED.defaultBlockState() : deepslate));
               level.setBlock(pos, state, 2);
               core.add(pos.immutable());
               any = true;
            }
         }
      }
      return any;
   }
}
