# Batch 85: the Aberration and the Mistake

**Not compiled here** (no Minecraft in the sandbox). Everything is written against the repo's own patterns; the guesses are listed at the bottom. Paste any build error.

## What it does
- **Aberration** (item, stacks to 1, Ingredients tab): does nothing alone. If you die with one anywhere on you (inventory, hotbar, hands, armour slots) it is used up and **everything you carry** goes into a **Mistake** that climbs out of where you died. Nothing happens with keepInventory on, in spectator, or if there is no solid ground within 6 blocks (void death): then the Aberration is kept and you die normally.
- **Mistake** (mob): holds your items and hunts **you only** (other players only if they hit it). Killing it drops every item. 40 HP, bites for 5.
  - **Cannot be hurt by** fire, lava, falls, drowning, suffocation, cramming, and the spores. If it ever falls out of the world it goes back to the last solid spot it stood on. Only a player (or `/kill`) can end it, so your things cannot be lost to the place you died.
  - **Neglect:** if nothing hurts it and it hurts nothing for 45 s, it burrows (clip + ground/sculk particles). Burrowed it is invisible, cannot be hit, and **digs towards you** while you are within 80 blocks (you hear the three digging sounds by distance: far over 24 blocks, closer over 16, closest). After at least 20 s it comes up 6 to 11 blocks from you on solid ground (emerge clip + particles + sound), invulnerable until the clip ends, then hunts again.
  - It is saved with its items, owner and state: survives unloading and restarts. It only moves while its chunk is loaded, so if you are far away (over 80 blocks) it waits burrowed until you come back.
  - Other mobs do not target it (`canBeSeenAsEnemy` false, so Stagnateds leave it alone without editing `Stagnated.java`).
- **Mistake Spawn Egg** for testing (no owner: it hunts the nearest player).
- Sounds: idle, hurt, death and attack each pick one of your two takes; emerge, burrow, three dig sounds. The Sarcophagus, Engram and matter sounds are not in this batch.
- The Aberration has **no recipe yet** (it needs Seething Flesh, which comes in a later batch). Get it from the creative Ingredients tab or `/give @s breathless:aberration`.

## Files (new)
`Mistake.java`, `MistakeInit.java`, `MistakeSounds.java`, client `MistakeModel.java`, `MistakeAnims.java` (both generated from Mistake.bbmodel), `MistakeRenderer.java`, `MistakeRenderState.java`, `MistakeClient.java`, textures (`entity/mistake.png` is the texture inside your .bbmodel, composited; replace it with your final one if different. `item/aberration.png` is yours. `item/mistake_spawn_egg.png` is the Ire egg recoloured, a placeholder), item/model JSONs, 13 `.ogg` files.

## Files that REPLACE yours (small edits)
- `fabric.mod.json`: two extra entrypoints (`MistakeInit`, `MistakeClient`), so no other registration file is touched.
- `assets/breathless/sounds.json`: 9 new events at the end.
- `assets/breathless/lang/en_us.json`: 5 new lines at the end (JSON validated).
If Batch 82 to 84 changed any of these three, tell me and I will merge instead of replacing.

## Tuning (top of `Mistake.java`)
`HEALTH`, `SPEED`, `ATTACK_DAMAGE`, `NEGLECT_TICKS` (900), `RETURN_DELAY_TICKS` (400), `RETURN_RANGE` (80), `DIG_SPEED`, `EMERGE_MIN/MAX`, `LOOT_SLOTS` (64).

## Guesses to watch for in the build
- `ContainerHelper.saveAllItems/loadAllItems(ValueOutput/ValueInput, NonNullList)`, `getStringOr/getIntOr`, `putString/putInt`.
- `level.getGameRules().get(GameRules.KEEP_INVENTORY)` (same style as the `MOB_GRIEFING` calls already in `Stagnated`).
- `LivingEntity.knockback(double, double, double)`, `Entity.resetFallDistance()`, `DamageTypes.CRAMMING`, `EntityType.Builder.fireImmune()`.
- The model's rotation and position signs (x and z rotation and y position are flipped, as Minecraft's y axis points down). If a limb or the burrow/emerge motion looks mirrored in game, tell me which.
- Items from a Mistake killed by `/kill` still drop (die runs). Items of a Mistake removed by `/kill @e` with discard-style removal would not: use `/kill`.
