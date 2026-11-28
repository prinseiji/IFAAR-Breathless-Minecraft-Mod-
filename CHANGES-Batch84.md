# Batch 84: the Warden sinks sooner

- Vanilla keeps a Warden out for 60 s after the last thing that disturbed it (its dig cooldown). Now, once nothing has angered it for 30 s (`WARDEN_QUIET_LIMIT` 600 ticks), the dig cooldown is lifted and it sinks by its own behaviour. Anything that angers it, a player or a sculk creature it is fighting, restarts the count, so it never leaves mid-fight. This part is a guess about vanilla's Warden brain: if the Warden does not sink any sooner, tell me.
- The delay before it will attack other sculk creatures is now 25 s (`WARDEN_SCULK_DELAY` 500 ticks, was 4800), so it is shorter than the 30 s it stays: it has time to act on them before it sinks. A player within 32 blocks still comes first.
- Replaces `WardenTargetMixin.java` from Batch 82.
- `HANDOFF.md` is rewritten for the next conversation (see its last section for what to do next).
