# Batch 83: Elijah's golden apples

- Healing backfiring on the sculk creatures (Batch 82) would have turned the Regeneration from Elijah's golden apples (400 ticks for the enchanted one, 100 for the plain one) into damage. Now when he eats, `Stagnated.ownHealingUntil` is set to the length of the effect, and `SculkHealMixin` lets healing through for that long. A player splashing healing at him while that window is open also gets through (400 ticks at most); outside it everything backfires as before.
- His absorption hearts are unchanged.
