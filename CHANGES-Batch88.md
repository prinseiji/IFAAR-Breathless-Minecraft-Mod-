# Batch 88: Stage 1, the sculk organs

**Not compiled here.** Paste any build error.

- **White Matter, Grey Matter** (a bursting Carrion leaves each with a 40% chance, rolled separately, so they land in the gas cloud): eat for 3 hunger, adds exposure (20 and 15).
- **Seething Flesh** (an Ire drops 1 to 2, a Warden drops 8 to 12, whenever they die): eat for 3 hunger, adds 45 exposure.
- **Engram**: right click stores your experience (up to the experience of level 30; what does not fit stays with you). Sneak + right click takes it all back out and the Engram is used up. Nothing to store, no room, or nothing inside: refuse sound. The tooltip shows the stored amount.
- **Recipes** (shapeless): Engram = 2 White Matter + 2 Grey Matter + 1 echo shard. **Aberration = sniffer egg + 2 echo shards + 1 Rotting Heart + 4 Seething Flesh** (I took one echo shard out and put the heart in, as you asked).
- Descriptions show on Shift like the Aberration's. Wording fixes: "on your hands" became "in your hands"; the Flesh text became "Revolting. Just holding it irritates you. / Somehow rotting and fresh at the same time."; the Engram's became "To forget the experiences you wish to remember, / at the time it suits you most." (it was "at a time it conveniences you", which is not grammatical). Edit `breathless.lore.*` in the lang file to change them.
- Tuning block: top of `OrganInit.java` (exposure per item, drop chances and counts, Engram cap).

## Notes
- No Looting on the drops (kept simple). Say so if you want it.
- Flesh adds its exposure at once; I did not build a "drains slowly" mechanic for it. Tell me what you meant and I will add it.
- Files that REPLACE yours: `fabric.mod.json` (one more entrypoint), `sounds.json`, `en_us.json`, `Carrion.java` (one line added in `burst()`), `MistakeClient.java`.
- Guesses to watch: `FoodProperties(int, float, boolean)`, `Consumable.builder().consumeSeconds(..).build()`, `Player.giveExperiencePoints` with a negative number, `Entity.spawnAtLocation(ServerLevel, ItemStack)` (same as used elsewhere), `Entity.getRandom()`, and the recipe JSON format.
