# Performance and async

Rules for anything hot: movement listeners, stopwatches, real-time displays, persistence.

## Movement monitoring (start/finish/checkpoint crossing)

`PlayerMoveEvent` fires per-tick per moving player. Omega-racing's lesson: guard first, work last.

1. **Early guard, cheap fields.** From the event, compare `from`/`to` block coordinates directly — never construct objects. If the player is not in an active race (a `Set<UUID>` / `Map<UUID, RaceRun>` lookup), return immediately.
2. **Block-change only.** Ignore rotations and micro-steps: `from.blockX == to.blockX && blockY == blockY && blockZ == blockZ && same world` → return. For boat/vehicle racing (omega-racing uses boats), listen to `VehicleMoveEvent` too, keyed by the vehicle's passengers.
3. **Event-driven triggers, not polling.** Crossing detection = point-in-region test against precomputed `World`-agnostic AABBs or cylindrical sectors created when the race is configured. Store them as primitive min/max fields in the race definition — no `Location` allocation per check beyond the event's own.
4. **Order-sensitive checkpoints.** A racer must pass checkpoints in sequence; keep the next expected index per racer, so most events fail an O(1) index/region check and only genuine crossings do work (record timestamp, advance state, update displays).
5. **No chunk loads or ray casts** in move handlers. Everything a crossing needs must be precomputed at race-config time.
6. If per-tick timing granularity is needed (sub-tick interpolation), prefer a bounded repeating task over per-event work, and only while a race is actually running — tasks self-cancel when the stage ends.

## Timing

- Stopwatch timestamps use `System.nanoTime()` for duration math (monotonic); display formatting converts to ms/s. Never `Date`/`currentTimeMillis` for elapsed time.
- One authoritative countdown/timing loop per stage (single repeating task with task-id stored), not one task per player. Format: the countdown service holds state per race and broadcasts updates; tasks cancel themselves when the stage transitions.

## Real-time displays (stopwatch + checkpoint progress for all players)

- **Per-player views** (scoreboard) are updated by the authoritative task at a bounded rate (e.g. 2–4 Hz), not on every crossing event. Build the scoreboard once per stage and mutate scores.
- **Global visibility** (rally = race for everyone to watch): broadcasts of start/finish and checkpoint progress go to chat/action bar/title; keep messages gathered in one place (messages.json) and send through one helper so formatting isn't duplicated.
- Passing a checkpoint updates the racer's scoreboard line and, if enabled, broadcasts a compact progress summary — one display path, driven by state, not scattered per-listener.
- Leaderboard is toggleable (settings.json + command); when off, the display service unsubscribes from updates (no wasted work).

## Scheduling discipline

- Every repeating/one-shot task keeps its `BukkitTask` (or task id) so it can be cancelled; all tasks are cancelled on race end, player quit (per-player state cleanup), and `onDisable`.
- Prefer one authoritative loop per concern; multiple loosely coordinated tasks for the same gameplay state are a bug source (omega-racing keeps `runningTaskIdsByRace`).
- Don't touch Bukkit world/entity/inventory/scoreboard state from async threads — async work computes, then hands a small payload back to a `runTask` body.

## Async persistence and I/O

- JSON race definitions are small → synchronous save at mutation + disable is acceptable (omega-racing pattern).
- Anything bigger (results history, leaderboard archives) follows: snapshot mutable data on the main thread into an immutable record, `runTaskAsynchronously` to serialize+write, log failures, retry/merge on next flush. Queue writes, coalesce rapid mutations, flush on disable (with a bounded await), never write from two threads to one file.
- Never load files on the hot path; parse once at enable/config-reload into immutable in-memory structures.

## Feature toggles and config-driven tuning

- Task periods, broadcast rates, display toggles, leaderboard enable — all come from `settings.json` with defaults in constants. No hardcoded gameplay tunables in listeners or tasks.
- Changing config reloads cleanly: rebuild in-memory structures, reschedule affected tasks with stored handles, keep live race state intact or explicitly reset it — never half-reload.
