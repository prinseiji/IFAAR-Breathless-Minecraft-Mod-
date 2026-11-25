# Batch 78: playtest fixes

Paste this at the top of CHANGES.md.

## Exposure
- The screen edges now darken steadily as exposure climbs (a smooth dark vignette, strongest near 100%, no flicker). `SporeHud.renderFogAndMask`.
- The three "The spores loosen their grip" messages are gone (`Hazard.java`).

## Sensors
- Carrions and Odiums that hear a sensor now get the vanilla travelling vibration particle (the one a sensor sends a Warden), from the sensor to the creature, instead of the beam. If the build fails on `VibrationParticleOption`, send me the log.

## Carrion gas
- No longer a sphere: it is flatter (70% as tall) and the outline is lumpy, different for every cloud. The filter wear uses the same outline.
- The edge dots are fewer, smaller and fainter (every 4 ticks, 28 dots), and the body is a little thinner.
- Filter wear is smooth: 8 per tick (was 80 every 10 ticks), same overall speed, no more chunks.
- A burning Carrion now makes a smaller cloud AND a smaller sculk spread (`BURNT_SIZE` 0.45 of both).
- The fire sound and flames you saw were a burning arrow lying on the ground counting as "a burning thing in the gas" every half second. Still, non-living burning things no longer count, and the extinguish sound plays at most every 2 s per cloud. The fake Odium and Ire puffs use the same outline.

## Odium
- Standing still no longer lets it run through you: it now catches you the moment it reaches you during the lunge, not only at the very end. Dodging still works.
- Pearling away from its grip now stops the held sound.
- The pulsing vignette is stronger and also washes the middle of the screen a little, so the mask's edge no longer hides it.

## Ire
- It turns to face you at once when it springs, so it no longer leaps the way it was facing.
- The pull was far too fast (I had multiplied the speed by 3 by mistake): 0.045 blocks per tick, so about 2 s to pull you in. Each tap is worth 0.15 and the bar drains 0.004 per tick.
- Exposure while trapped is 0.25 per tick (full in about 20 s, was 5.5 s).
- Pearling out of the trap makes it let go and go back to reaching.
- The double attack now lands both swings (the second one was being swallowed by the short invulnerability after the first).

## Items and spawning
- Ire spawn egg added (your icon).
- The Stagnated Head is no longer in the Spawn Eggs tab (it is still an item, and still given by the achievement).
- Nidus caves: `REGION_CHANCE` 0.4 to 0.6. Odium and Ire markers: 10 tries per chunk (was 6) and 1 in 3 chunks (was 1 in 4).
