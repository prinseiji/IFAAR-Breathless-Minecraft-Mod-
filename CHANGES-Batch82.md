# Batch 82: shared sculk weaknesses, Warden, water, pillars

Paste this at the top of CHANGES.md.

## Sculk creatures: fire, soul fire and healing (`SculkCreatures`, `SculkHealMixin`)
- Applies to the Stagnated (and Elijah), Anathema, Carrion, Odium, Ire (and the fakes) and the Warden.
- **Fire and lava:** every 0.5 s a creature that is burning, standing in fire or in lava takes an extra bite of 2.5% of its maximum health (at least 2), on top of the normal burning, ignoring the short invulnerability. (`FIRE_SHARE`, `FIRE_MINIMUM`.)
- **Soul fire:** standing in soul fire or a lit soul campfire puts them out, cancels fire damage and heals 3% of their maximum health every 0.5 s (with soul particles). (`SOUL_HEAL_SHARE`.)
- **Healing turns on them:** anything that heals them (Instant Health from drinking or splashing, Regeneration, golden apples) damages them 1.5 times as much instead (magic damage). A splash potion of healing is a weapon, Regeneration works like poison. The soul fire healing goes through on purpose. Healing from `heal()` inside this mod's own code (if Elijah or anything else heals itself that way) would backfire too: tell me if you see that.
- Instant Harming is unchanged (it does not heal them).

## Warden (`WardenTargetMixin`)
- It no longer attacks other sculk creatures until it has been around for 4 minutes (`WARDEN_SCULK_DELAY` 4800 ticks), and never while a player is within 32 blocks: the player's sound comes first. After that it still kills them as before.
- Not done: "it stays a little shorter". I need to know what you mean by that.

## Water (`WaterTintMixin`, client)
- Water below Y=6 blends toward a dark murky teal, fully by Y=-14, like the fog and the lava. This is an optional injection into `BiomeColors.getAverageWaterColor`; if the method moved in this version it just does nothing and never crashes.

## Smaller things
- **Redstone pillars:** the rows around each ore band are now bituminous deepslate next to the band, then weathered deepslate, then plain deepslate (as in your drawing), not only the floor.
- **Carrions** are half as common in the deep dark (`carrion_deep` 1 chunk in 2).
- **Ire, the fakes and the Carrion** can no longer be moved sideways by parries or any other knockback (`setDeltaMovement`).
