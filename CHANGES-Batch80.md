# Batch 80: playtest fixes, bituminous veins

Paste this at the top of CHANGES.md.

## Fixes
- **Screen-edge darkening with exposure** is much stronger: `min(1, 1.25 * e^0.8)` instead of about `0.85 e^2` (barely there until the top), still a smooth edge vignette.
- **Carrion gas filter wear** halved: `CLOUD_DRAIN` 8 to 4 per tick.
- **Ire facing:** the cause was the body rotation, not the aim. A mob that never moves only turns its body after its head has turned a long way, so the body kept its old direction. Ire now has its own body control that keeps the body facing the same way as the head.
- **Ire pull speed** 0.045 to 0.065 blocks per tick.
- **Dense ores** take longer to break: hardness and blast resistance 6 to 9.
- **Sounds:** all the Carrion, Odium and Ire sounds were re-encoded from your originals with a 12 ms fade in and an 80 ms fade out, so none start or stop with a click.

## Bituminous (the dense ores are now called Bituminous X Ore; the block ids stay `dense_*` so no old files are left pointing at missing things)
- New blocks: **Bituminous Deepslate** (`bituminous_deepslate`) and **Weathered Deepslate** (`weathered_deepslate`), both pillar blocks like deepslate (side and top textures from your files), hardness 3 and the same sound, in Natural Blocks.
- **Every vein is now wrapped:** two layers of bituminous deepslate around it (replacing deepslate only, 85% of the reachable blocks), then a ring of weathered deepslate (70%) where that meets plain deepslate. The replaced block's axis is kept. `HALO_LAYERS`, `HALO_CHANCE`, `WEATHERED_CHANCE`.
- **Copper and lapis** are now a straight trunk (with small up and down steps and a thicker block now and then) and a side branch every four blocks, alternating sides, that droops and forks once.
- **Diamond** is now a solid cone (no gaps): tuff all through with 5% ore (7% for the small one), radius 4.5 and 26 deep (small: 2.5 and 10). The bituminous wrap makes the cone shape stand out.
- **Redstone pillars:** each column now finds its own ground (up to 4 blocks down, on solid deepslate or tuff) and skips if there is none, so no corner hangs in the air.
- **Rarity roughly halved:** coal 1 patch per chunk (was 2), iron 1 in 4 (was 2), gold 1 in 10 (was 5), copper 1 in 6 (was 3), lapis 1 in 12 (was 6), redstone 1 in 8 (was 4), diamond pipe 1 in 50 (was 28), small diamond 1 in 20 (was 10).
