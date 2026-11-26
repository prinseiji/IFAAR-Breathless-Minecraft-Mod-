# Batch 81: ambience fades, Ire jaw, grander redstone pillars

Paste this at the top of CHANGES.md.

## Ambience (the sound that plays below Y=0)
- The server plays one of six 8.2 s chunks every 7.7 s (`Tuning.AMBIENCE_TICKS` 154), so each chunk overlaps the next by 0.5 s. The chunks started and ended sharply (one started at 5x the volume of the others, and `amb_open_5` and `amb_muffled_5` end at full volume after only 7.58 s, which is also shorter than the gap), which is the clipping you heard.
- All twelve `amb_*` chunks now fade in and out over exactly 0.5 s with a quarter-sine curve, so they crossfade into each other through the overlap. Nothing else about the ambience changed.

## Ire jaw
- The jaw cube's UVs are laid out for a box 9 deep (the texture offset is 0, 5) but the cube is 7 deep, which Minecraft's box-UV models cannot express. The model now builds that cube 9 deep with the right texture offset and squeezes it to 7/9 along z at run time (`JAW_DEPTH_SCALE` in `IreModel`), so your stretched UV and your resized jaw both stay exactly as you made them. No change needed in Blockbench.

## Redstone pillars
- Each cluster is now one of three kinds: **monolith** (30%): a 3 by 3 pillar 14 to 25 blocks tall with 5 to 8 satellites that get shorter with distance, like stairs; **crowd** (35%): 8 to 14 pillars within 7 blocks, 4 to 12 tall, mostly 1 by 1; **ordinary cluster** (35%): as before.
- A pillar grows until it reaches its height or the cave ceiling, so in a low cave a monolith becomes a column.
- Redstone amount is kept in check by thinning the bands: monolith bands every 4 layers at 35% of the blocks, satellites every 3 at 50%, crowd every 4 at 45%. Rough yield: a monolith with satellites about 260 redstone, a crowd about 140, an ordinary cluster about 90 (a vanilla vein is about 20 to 40). `MONOLITH_CHANCE`, `FOREST_CHANCE` and the three `*_BAND_CHANCE` numbers at the top of `DenseVeinFeature.java` tune it.
