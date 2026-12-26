# Using Rally

## Start the server

- One-click: `run-server.cmd` (uses the workspace-provisioned JDK and `run/purpur.jar`).
- The deployable plugin jar is `plugin/build/libs/Rally.jar` (already copied to `run/plugins/` after a build).

> **Note:** on JDK 24+ the server prints a `sun.misc.Unsafe::staticFieldBase` warning from
> `com.rally.libs.guice.internal.aop.HiddenClassDefiner`. That is Guice 7.0.0's internal class
> definer — benign and not fixed upstream yet. `run-server.cmd` already passes
> `--sun-misc-unsafe-memory-access=allow` (the JDK's supported suppression switch); on production
> servers where you cannot control JVM flags, the warning can be safely ignored.

## Quickstart — first race in 5 minutes

```
/rally create My Race              # creates race "my-race"
/rally edit my-race                # opens the race editor inventory
```

In the editor inventory click a marker item (start/finish/checkpoint) — you get a stamped
block item in your hand. Place those blocks in the world:

- **Lime wool** = start line
- **Red wool** = finish line
- **Light blue wool** = checkpoints (one index per line; click again to hand out the next index)

Placing a block registers it in the race definition immediately (`races/<id>/race.json`).
A race is **ready** once it has at least one start block and one finish block.

## Running a race

There is no separate "start" command — the race is live as soon as it's ready:

1. A player walks (or rides, if allowed) into the **start line** blocks →
   stopwatch starts, chat announces it, the player's scoreboard shows the running timer.
2. Each **checkpoint** must be crossed in order; the sidebar progress line shows
   `✔` passed / `▸` current / `○` pending and chat announces each pass.
3. The **finish line** stops the timer, posts the final time to chat, and records the result
   in `races/<id>/results.json` for the leaderboard.
4. The sidebar leaderboard renders the best times while the race has
   `leaderboardEnabled` toggled on (`/rally leaderboard <race> on|off` or the gold-ingot
   toggle in the editor).

Timing survives restarts: active runs are flushed to `races/<id>/active.json` periodically
and on disable.

## Useful commands

| Command | Effect |
|---|---|
| `/rally list` | All races with readiness state |
| `/rally info <race>` | Start/finish/checkpoint positions, mounts, active runs |
| `/rally rename <race> <name>` | Rename (id stays stable) |
| `/rally delete <race>` | Remove race and its data |
| `/rally leaderboard <race> [on\|off]` | Toggle + view best times |
| `/rally reset <race>` | Clear results (fresh leaderboard) |
| `/rally vehicle <race> <add\|remove\|clear\|list\|dismount> [type]` | Mount rules (pig, horse, ...) |
| `/rally reload` | Re-seed/reload all JSON config |

## Mounts

By default a race allows **on foot and any mount**. Restrict it:

```
/rally vehicle my-race add PIG          # pig with carrot stick only
/rally vehicle my-race add HORSE        # + horses
/rally vehicle my-race dismount         # dismounting cancels the run
```

Note: boats are per-wood-type entities in MC 26.x (`ACACIA_BOAT`, `BIRCH_BOAT`, ...).

## Editing JSON by hand

Everything under `run/plugins/Rally/` is plain JSON (`items.json`, `invs.json`,
`settings.json`, `messages.json`, `races/<id>/race.json`). Edit freely, then
`/rally reload`. Marker blocks placed in the world also carry their race/kind/index in the
chunk's persistent data, so a hand-edited race with marker coordinates still lines up with
the physical blocks.
