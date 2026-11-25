# Batch 79: dense ores

Paste this at the top of CHANGES.md.

## Dense ores (new blocks)
- Eight tougher ores for the deepslate layer: dense coal, iron, copper, gold, lapis, redstone, diamond and emerald. Hardness 6.0 and blast resistance 6.0 (deepslate ores are 4.5 and 3.0), deepslate sound, the same pickaxe tier as the normal ore (coal any pickaxe; iron, copper, lapis stone; gold, redstone, diamond, emerald iron).
- They drop **double** the vanilla amount, with Fortune on top (and Silk Touch gives the block): coal 2, raw iron 2, raw gold 2, raw copper 4 to 10, lapis 8 to 18, redstone 8 to 10, diamond 2, emerald 2. Experience is the vanilla amount.
- Dense redstone lights up like the vanilla one: the unlit texture is your desaturated one, the lit state uses your glowing one (`dense_redstone_ore_on.png`) and gives off light 9.
- They are in the Natural Blocks creative tab. Registered from `ModWorldgen.register()` through `DenseOres`.

## Veins (`DenseVeinFeature`, one shape per ore)
- They only ever replace **deepslate and tuff**, between Y=-58 and -6, and never water, lava, air or anything built.
- **Coal:** a patch of dense coal, then a gap of deepslate, then a smaller layer of coal under it (2 patches per chunk).
- **Iron:** one or two lumpy blobs of dense iron with 30% tuff, no raw blocks (1 chunk in 2).
- **Gold:** the same, with 25% tuff and 15% calcite (1 in 5).
- **Copper:** branching veins that fork (up to 90 blocks, 1 in 3). **Lapis:** the same shape, up to 50 blocks (1 in 6).
- **Diamond:** a pipe 4 blocks wide at the top, stepping in to a point 30 blocks down, leaning a little, mostly tuff with 8% dense diamond ore (`DIAMOND_DENSITY`), 1 chunk in 28. A smaller pipe (2 wide, 11 deep, 10% ore) 1 in 10. Each pipe has about 3 dense ores in the small one and about 20 in the big one, each dropping 2 diamonds.
- **Redstone:** clusters of deepslate pillars standing on cave floors: one main pillar 5 to 10 blocks tall plus 2 to 5 neighbours of different heights (some 1 by 1, some 2 by 2), with a band of dense redstone every third layer (1 chunk in 4, up to 8 tries to find a floor).
- Emerald has no veins (you did not draw one), only the block and its creative tab entry.
- Numbers to tune are at the top of `DenseVeinFeature.java` and in the `placed_feature` json files.
