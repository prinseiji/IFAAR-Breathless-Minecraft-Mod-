# Batch 89

Unzip over the repo root (the `src` folder merges in).

## Files that REPLACE yours
fabric.mod.json, en_us.json, sounds.json, EngramItem.java, OrganInit.java, MistakeInit.java (one line added),
EliBoss.java (a new caption style, 3 small edits), MistakeClient.java, items/engram.json, items/aberration.json

## New
SarcophagusItem.java, SarcophagusInit.java, the Rib + Sarcophagus items/models/textures, shadow textures
(engram_shadow, aberration_shadow, sarcophagus_1..3), 5 sarcophagus sounds, sarcophagus recipe,
3 recipe-unlock advancements (data/breathless/advancement/recipes/).

## What changed
- Recipes: engram, aberration and sarcophagus now unlock when you pick up any ingredient.
- Engram: holds up to level 50 (5345 points). Tooltip shows points and "about level N". Storing/withdrawing now sets your XP exactly instead of using vanilla's add/remove.
- Shadow effect: Engram while it holds XP, Aberration always. Slow, soft, low contrast, no flashing.
- "Fix your Mistake at (x, y, z)." shows (sculk blue, shaking) after you respawn.
- Sarcophagus: right click a mob to capture (max 3), right click a block to release the last one.
  Time until consumed: 10 min / 6 min / 3 min for 1 / 2 / 3 mobs. Shaking starts at 50%, gets worse at 80% (with the warning sound).
  Cannot hold: iron golem, warden, ender dragon, wither, Mistake. Ribs drop from Odium (10%) and Ire (15%).
- Recipe: 1 rib + 4 stone bricks + 1 echo shard.

## Notes
- Captured mobs come back as fresh mobs of the same type (health, gear, villager trades are not kept).
- The timer runs on world time, so a Sarcophagus in a chest is consumed the next time it is in your inventory.
- Rib and Sarcophagus descriptions are my DRAFTS (en_us.json, breathless.lore.rib_* / sarcophagus_*). Send yours and I'll swap them.
