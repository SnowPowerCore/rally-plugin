# Rally Plugin — Architecture Blueprint

Rally racing for Purpur (Paper API), MC 26.3, Java 25. Conventions: see the `rally-plugin-conventions` skill.

## Feature → design mapping

| Requirement | Design |
|---|---|
| Mark start/finish in world | **Marker blocks with chunk-PDC metadata** (omega-racing `RaceBlocksPlacedStore` pattern, improved): marker block items are taken from the race setup inventory after the race exists; placing one tags the block's chunk PDC with `rally:marker.<lx>_<y>_<lz>` = base64url `<raceId>:<kind>:<index>`. Multiple blocks sharing `kind+index` form one line. `BlockPlaceEvent`/`BlockBreakEvent` listeners keep tags and the race definition in sync; break is protected unless in edit mode. |
| Stopwatch on start-line cross, stop at finish | `RaceRunService`: per-racer run state (`RaceRun` with `startEpochMillis` for persistence + `startNanos` for in-session precision). Crossing = entering any marker block's column; guards: block-change comparison, then O(1) membership in the race's precomputed trigger set, then ordered index check. |
| Stopwatch visible to all | `RaceTimingService` — one authoritative repeating task per active stage (2 Hz) updates per-player scoreboard sidebars (elapsed time, next checkpoint); started/stopped announced to chat. Resumes correctly after restart (epoch-based persisted run state). |
| Checkpoints add/edit | Checkpoint = ordered list of marker lines (`kind=checkpoint, index=n`). Managed from the editor inventory (`CheckpointEditorUi`: list, add, reorder, delete) and `/rally` subcommands. |
| Checkpoint progress visible to all | Scoreboard sidebar lines per racer: `✔`/`▸`/`○` per checkpoint (passed/current/pending); chat announcement on each pass ("3/7 CP — 00:41.2"). |
| Finish time to chat | On finish crossing: record result, broadcast formatted time, persist to the race's results store async. |
| Toggleable leaderboard | `RaceLeaderboardService`: `/rally leaderboard <race> on|off` + `settings.json` default; per-race toggle persisted in the race JSON; renders best times (top N, configurable) on the sidebar while enabled; results history kept per race. |
| Race config via inventories + commands | Editor inventory tree (JSON-driven layout, inv-holder schema) + `/rally <create|delete|rename|edit|setstart|setfinish|addcp|delcp|leaderboard|info|list|reload>` with tab completion. |
| Preserve state + completed races | Per-race JSON files under `races/<id>.json` (definition + marker blocks + leaderboard toggle), `races/<id>/results.json` (completed runs), `races/<id>/active.json` (runs in progress, flushed periodically and on quit/disable). |
| Optimized constant monitoring | Movement/VehicleMove listeners: early UUID-guard → block-change guard → hash-set trigger lookup → ordered index check. No chunk loads, no ray casts, no allocations in the hot path. Polling tasks exist only while a stage is active and self-cancel. |
| Mounts (pig w/ carrot stick, horse, camel, strider, boats, ...) | `VehicleMoveEvent` catches every mount; per-race `vehicles` list (EntityType names, empty = on foot + any mount) filters which mounts may trigger crossings; on-foot crossings only count when the race's list is empty; optional `cancelOnDismount` cancels an active run on `EntityDismountEvent`. Configure via `/rally vehicle <race> <add|remove|clear|list|dismount> [type]`. |

## Modules

```
com.rally
├── core          (pure domain)
│   ├── RallyConstants              namespace, file names, keys
│   ├── model/  BlockRef, MarkerKind, RaceDefinition, Checkpoint, RaceRun, RunResult
│   └── api/    RallyApi (interop surface, optional)
├── infrastructure
│   ├── storage/ RallyRepository (per-race JSON), ResultsRepository, ActiveRunsRepository
│   ├── item/    ItemLoader (item-loader schema parser + ItemStack factory + registry by referenceId)
│   ├── inv/     InventoryLoader (inv-holder schema parser)
│   └── parse/   Materials, ColorCodes, BlockRefCodec
└── plugin
    ├── RallyPlugin (thin shell) / bootstrap/RallyBootstrap (all registration)
    ├── di/RallyModule
    ├── command/ RallyCommand + subcommands
    ├── listener/ MarkerBlockPlaceListener, MarkerBlockProtectListener,
    │             RaceCrossingListener (Player+Vehicle move, guarded), EditorInventoryListener,
    │             ToolInteractionListener, PlayerQuitListener
    ├── runtime/ RaceManager, RaceRunService, RaceTimingService, RaceScoreboardService,
    │             RaceProgressService, RaceLeaderboardService, RacePlacementStore (chunk PDC)
    └── ui/      editor inventory renderers (Multibinder), UiComponents, holders
```

## Improvements over omega-plugins (per decisions)

1. Stable race **id** (slug, immutable) separate from display name — omega normalized race name everywhere; rename in omega required key juggling.
2. Per-race files instead of one monolithic JSON (smaller writes, isolated corruption).
3. No silent `catch (Exception ignored)` — repositories log warnings with context.
4. Coalesced async flush with dirty flags for bulky stores; definition mutations still save immediately (small).
5. Restart-safe timing: runs persist epoch-millis timestamps so a server restart resumes ongoing runs.
6. Unit tests from day one (omega has none): model round-trip through Gson, codec, timing math, crossing math (pure geometry, no Bukkit).

## Data folder

```
plugins/Rally/
├── items.json        # marker blocks, editor tools, UI icons (item-loader schema)
├── invs.json         # editor inventory layouts (inv-holder schema)
├── settings.json     # timers, display rates, leaderboard defaults
├── messages.json     # player-facing strings
└── races/<id>.json + races/<id>/{results.json, active.json}
```

## Tooling (portable)

- Committed Gradle wrapper; JDK 25 via Gradle toolchain + foojay resolver (user-local cache).
- Local Purpur test server in `run/` via a Gradle task (server jar downloaded into workspace, `eula` pre-accepted for dev), only for validation.
