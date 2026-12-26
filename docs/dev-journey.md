# Rally Plugin — Review Route

An ordered path through the codebase: read the files in this sequence and you will
understand the plugin bottom-up, in dependency order. Each stop says what the file does,
what to focus on, and the invariant to check.

Run everything with `.\build.cmd` (workspace-scoped Gradle + JDK 25).
Full build + tests: `.\build.cmd :plugin:build :infrastructure:test --rerun`.

---

## Stop 1 — The contract (read first, ~10 min)

| File | Why | What to check |
|---|---|---|
| [AGENTS.md](../AGENTS.md) | the 8 hard rules everything was built against | rule 1 (JSON-only), rule 3 (DI), rule 7 (thread discipline) — later stops are these rules made concrete |
| [architecture-and-di.md](../.agents/skills/rally-plugin-conventions/references/architecture-and-di.md) | module layout & DI rationale | dependency arrows between the three modules |
| [performance-and-async.md](../.agents/skills/rally-plugin-conventions/references/performance-and-async.md) | hot-path rules | guard-first ordering the listener implements in Stop 6 |

## Stop 2 — Build & toolchain (~5 min)

| File | What to check |
|---|---|
| [settings.gradle.kts](../settings.gradle.kts) | foojay resolver (portable JDK provisioning), 3 modules |
| [build.cmd](../build.cmd) | `GRADLE_USER_HOME` redirected into `.gradle-home/` — no user/system installs |
| [plugin/build.gradle.kts](../plugin/build.gradle.kts) | shadow 9.6.1, `jar` disabled, gson+guice relocated to `com.rally.libs.*`, purpur-api `26.3.build.2662-stable` |
| [plugin/src/main/resources/plugin.yml](../plugin/src/main/resources/plugin.yml) | command + permission declared exactly once; usage lists all subcommands |

## Stop 3 — Core model (~15 min, pure domain, no Bukkit behavior)

| File | Focus |
|---|---|
| [RaceDefinition.java](../core/src/main/java/com/rally/core/model/RaceDefinition.java) | the heart: stage, checkpointCount, captureAreaY, vehicles, markerMaterials, racers. Check `isReadyToRun()` (start+finish+racers) and `activeCheckpointLines()` (index < count) — these two gate all gameplay |
| [MarkerLine.java](../core/src/main/java/com/rally/core/model/MarkerLine.java) · [MarkerKind.java](../core/src/main/java/com/rally/core/model/MarkerKind.java) | same kind+index = one crossing line; checkpoints order-sensitive |
| [RaceRun.java](../core/src/main/java/com/rally/core/model/RaceRun.java) | epoch-millis timing (restart-safe); ordered `checkpointEpochMillis` list, index = checkpoint index |
| [RaceStage.java](../core/src/main/java/com/rally/core/model/RaceStage.java) · [RacerEntry.java](../core/src/main/java/com/rally/core/model/RacerEntry.java) | tiny, but the stage enum drives everything downstream; `PAUSED` sits between RUNNING and ENDED (crash pause) |
| [TimeFormat.java](../core/src/main/java/com/rally/core/TimeFormat.java) | `m:ss.SS` used by chat/scoreboard/stats |

## Stop 4 — Infrastructure (~20 min)

| File | Focus |
|---|---|
| [JsonStore.java](../infrastructure/src/main/java/com/rally/infrastructure/storage/JsonStore.java) | THE file I/O path. Failures logged with context (no silent swallow), `loadOrDefault` fallback, parent-dir creation |
| [JsonRaceRepository.java](../infrastructure/src/main/java/com/rally/infrastructure/storage/JsonRaceRepository.java) | per-race dirs, `validId` slug guard (traversal), corrupt-file resilience |
| [ResultsRepository.java](../infrastructure/src/main/java/com/rally/infrastructure/storage/ResultsRepository.java) · [ActiveRunsRepository.java](../infrastructure/src/main/java/com/rally/infrastructure/storage/ActiveRunsRepository.java) | `results.json` (permanent) vs `active.json` (restart-safe resume) |
| [ItemRegistry.java](../infrastructure/src/main/java/com/rally/infrastructure/item/ItemRegistry.java) | JSON → ItemStack; self-identification via item PDC (`item_reference`); unknown material/enchant/meta-type → warning, not crash |
| [InventoryLoader.java](../infrastructure/src/main/java/com/rally/infrastructure/inv/InventoryLoader.java) | layouts = furniture only; data rows rendered at runtime (Stop 9) |
| Tests: [JsonRaceRepositoryTest](../infrastructure/src/test/java/com/rally/infrastructure/storage/JsonRaceRepositoryTest.java) · [RunStoresTest](../infrastructure/src/test/java/com/rally/infrastructure/storage/RunStoresTest.java) · [RaceStagesTest](../infrastructure/src/test/java/com/rally/core/model/RaceStagesTest.java) · [RaceVehicleRulesTest](../infrastructure/src/test/java/com/rally/core/model/RaceVehicleRulesTest.java) | 20 tests; read alongside the classes they cover |

## Stop 5 — Guice wiring (~10 min)

| File | Focus |
|---|---|
| [RallyModule.java](../plugin/src/main/java/com/rally/plugin/di/RallyModule.java) | singleton scope for stateful services, JIT for listeners/commands; `dataFolder` `@Named` binding |
| [RallyPlugin.java](../plugin/src/main/java/com/rally/plugin/RallyPlugin.java) | thin shell: injector in `onLoad`, delegation only |
| [RallyBootstrap.java](../plugin/src/main/java/com/rally/plugin/bootstrap/RallyBootstrap.java) | ALL registration lives here. Ordering: seed configs → load races → stage compensation (RUNNING→READY) → `loadPersisted()` → change-listener (index rebuild) → command/listener registration → timing task start. Symmetric save+stop in `onDisable` |

## Stop 6 — Hot path (~15 min — the perf-critical files)

| File | Focus |
|---|---|
| [CrossingIndex.java](../plugin/src/main/java/com/rally/plugin/runtime/place/CrossingIndex.java) | two indexes: exact packed-position map (O(1)) + world-column map (for capture area). Check `pack`/`packColumn` bit math |
| [RaceCrossingListener.java](../plugin/src/main/java/com/rally/plugin/listener/RaceCrossingListener.java) | guard chain order: `crossingIndex.isEmpty()` → block-change compare → exact feet lookup → **below-feet lookup** (markers are solid; you stand on them) → capture-area column scan only on miss → stage gate → racer-membership gate → mount gate. Confirm no allocation before the hash lookup |
| [MarkerCodec.java](../plugin/src/main/java/com/rally/plugin/runtime/place/MarkerCodec.java) | chunk-PDC tagging, base64url `<raceId>:<kind>:<index>`; item stamp vs block tag |
| [MarkerBlockListener.java](../plugin/src/main/java/com/rally/plugin/listener/MarkerBlockListener.java) | place = tag + register in race definition; break = admin-only, removes everywhere (PDC + definition), protected otherwise |

## Stop 7 — Runtime state (~20 min)

| File | Focus |
|---|---|
| [RaceRunService.java](../plugin/src/main/java/com/rally/plugin/runtime/run/RaceRunService.java) | the state machine: `handleStart` (ignores re-cross), `handleCheckpoint` (ordered index check → `LastPass` record for deltas), `handleFinish` (requires all checkpoints, else `finish_missing_checkpoints`). Check `previousCheckpointOffset` (excludes own pass) and `clearRace` (removes runs AND pass history) |
| [RaceStageService.java](../plugin/src/main/java/com/rally/plugin/runtime/stage/RaceStageService.java) | stage transitions with compensations: every exit from RUNNING/PAUSED → `compensateStop` (cancel countdown + pause, clear boards incl. spectators, drop runs, flush). READY validation via `validateForReady`; `resumeFromPause` arms the resume countdown |
| [RacePauseService.java](../plugin/src/main/java/com/rally/plugin/runtime/pause/RacePauseService.java) · [RacePauseListener.java](../plugin/src/main/java/com/rally/plugin/runtime/pause/RacePauseListener.java) | crash-only pause (`TIMED_OUT`/`ERRONEOUS_STATE` quits, never `DISCONNECTED`/`KICKED`); freeze pins positions (camera free); pause clock = remembered instant shifted out of all runs at GO; resume via owner `/rally continue` or auto when all racers are back (load grace delay) |
| [RaceManager.java](../plugin/src/main/java/com/rally/plugin/runtime/RaceManager.java) | id normalization (`normalize`), change-listener fan-out (`fireChange` → index rebuild); `activate` = atomic single-RUNNING-slot claim (check + stage write under the manager lock) — every path into RUNNING (start, resume GO) must go through it |
| [Settings.java](../plugin/src/main/java/com/rally/plugin/runtime/Settings.java) · [Messages.java](../plugin/src/main/java/com/rally/plugin/runtime/Messages.java) | typed getters with defaults; `has/text/format` used by help + scoreboards |

## Stop 8 — Display (~15 min)

| File | Focus |
|---|---|
| [RaceScoreboardService.java](../plugin/src/main/java/com/rally/plugin/runtime/display/RaceScoreboardService.java) | four sections (info / racer one-liners / personal: live+best+delta / best-overall). Check `freshObjective` (unregister-before-register — the crash-loop fix), 40-char score truncation, delta color keys |
| [RaceTimingService.java](../plugin/src/main/java/com/rally/plugin/runtime/display/RaceTimingService.java) | single loop, RUNNING races only; computes `bestOverall` (gated by leaderboard toggle), `bestByRacer`, viewer delta map; periodic flush piggybacked |
| [StartCountdownService.java](../plugin/src/main/java/com/rally/plugin/runtime/display/StartCountdownService.java) | titles-only countdown: no movement blocking; racers who jumped the start stop seeing the countdown titles; per-race tasks cancelled on GO or stage-change compensation; `isCountingDown` — early starts get a 5s finish-time penalty (see RaceRunService) |

## Stop 9 — UI layer (~20 min)

| File | Focus |
|---|---|
| [InventoryRenderer.java](../plugin/src/main/java/com/rally/plugin/ui/InventoryRenderer.java) | the dispatch contract (omega pattern): renderer registers by layout id; service holds no switch |
| [RaceUiService.java](../plugin/src/main/java/com/rally/plugin/ui/RaceUiService.java) | thin now: open from JSON layout, decorate layout items (PDC), dispatch to the renderer map; adding a screen = new class + one Multibinder line |
| [UiComponents.java](../plugin/src/main/java/com/rally/plugin/ui/UiComponents.java) | shared blocks written once: `firstByAction`, `rename`, `markerLabel`, `buildMarkerItem` (single source for shown + handed items), `prettyMaterial` |
| `ui/render/*Renderer.java` (8 classes) | one class per screen: [Setup](../plugin/src/main/java/com/rally/plugin/ui/render/SetupRenderer.java), [CheckpointAdjust](../plugin/src/main/java/com/rally/plugin/ui/render/CheckpointAdjustRenderer.java), [CaptureAdjust](../plugin/src/main/java/com/rally/plugin/ui/render/CaptureAdjustRenderer.java), [Racers](../plugin/src/main/java/com/rally/plugin/ui/render/RacersRenderer.java) (also owns shared `paginate`), [RacersAdded](../plugin/src/main/java/com/rally/plugin/ui/render/RacersAddedRenderer.java), [Stats](../plugin/src/main/java/com/rally/plugin/ui/render/StatsRenderer.java), [Blocks](../plugin/src/main/java/com/rally/plugin/ui/render/BlocksRenderer.java) (holder arg = target kind), [Misc](../plugin/src/main/java/com/rally/plugin/ui/render/MiscRenderer.java) |
| [RallyModule.java](../plugin/src/main/java/com/rally/plugin/di/RallyModule.java) | `Multibinder<InventoryRenderer>` — the registration point for new screens |
| [RaceEditorHolder.java](../plugin/src/main/java/com/rally/plugin/ui/RaceEditorHolder.java) | carries layoutId + raceId + page + arg (arg loss was the block-picker bug) |
| [EditorInventoryListener.java](../plugin/src/main/java/com/rally/plugin/listener/EditorInventoryListener.java) | now fully generic (omega-interactable pattern): reads the PDC action name, resolves an [EditorAction](../plugin/src/main/java/com/rally/plugin/ui/action/EditorAction.java) via [EditorActionFactory](../plugin/src/main/java/com/rally/plugin/ui/action/EditorActionFactory.java) (snake_case → `PascalCaseAction` in `ui/action/`, FQCN escape hatch, injector-instantiated), executes with an [EditorActionContext](../plugin/src/main/java/com/rally/plugin/ui/action/EditorActionContext.java). Adding a click behavior = one action class; JSON name → class mapping is convention |
| `ui/action/*Action.java` (19 classes) | one class per click behavior: [OpenInventoryAction](../plugin/src/main/java/com/rally/plugin/ui/action/OpenInventoryAction.java) (generic JSON navigation), [GiveMarkerAction](../plugin/src/main/java/com/rally/plugin/ui/action/GiveMarkerAction.java), [ToggleLeaderboardAction](../plugin/src/main/java/com/rally/plugin/ui/action/ToggleLeaderboardAction.java), [OpenBlocksAction](../plugin/src/main/java/com/rally/plugin/ui/action/OpenBlocksAction.java), [PickBlockAction](../plugin/src/main/java/com/rally/plugin/ui/action/PickBlockAction.java), [StageSwitchAction](../plugin/src/main/java/com/rally/plugin/ui/action/StageSwitchAction.java), [AbstractNumberAdjustAction](../plugin/src/main/java/com/rally/plugin/ui/action/AbstractNumberAdjustAction.java) + 4 deltas, [AbstractPageAction](../plugin/src/main/java/com/rally/plugin/ui/action/AbstractPageAction.java) + prev/next, [ToggleRacerAction](../plugin/src/main/java/com/rally/plugin/ui/action/ToggleRacerAction.java), [ClearRacersAction](../plugin/src/main/java/com/rally/plugin/ui/action/ClearRacersAction.java), [PromptRenameAction](../plugin/src/main/java/com/rally/plugin/ui/action/PromptRenameAction.java), [CloseAction](../plugin/src/main/java/com/rally/plugin/ui/action/CloseAction.java), [NoopAction](../plugin/src/main/java/com/rally/plugin/ui/action/NoopAction.java). Renderer rename targets now identified by `item_reference` (`UiComponents.firstByReference`), not by action name |
| [ChatPromptManager.java](../plugin/src/main/java/com/rally/plugin/runtime/prompt/ChatPromptManager.java) | omega pattern: token-guarded capture, action-bar countdown runnable, timeout auto-cancel that reopens the prompt's return inventory; `cancel` keyword; expired chat passes through; quit cleanup |

## Stop 10 — Commands (~15 min)

| File | Focus |
|---|---|
| [RallyCommand.java](../plugin/src/main/java/com/rally/plugin/command/RallyCommand.java) | routing + tab completion; registers into `SubCommandRegistry` |
| [SubCommandRegistry.java](../plugin/src/main/java/com/rally/plugin/command/SubCommandRegistry.java) | exists to break the help↔root circular dependency |
| [StageRaceSubCommand.java](../plugin/src/main/java/com/rally/plugin/command/StageRaceSubCommand.java) · [VehicleRaceSubCommand.java](../plugin/src/main/java/com/rally/plugin/command/VehicleRaceSubCommand.java) · [StatsRaceSubCommand.java](../plugin/src/main/java/com/rally/plugin/command/StatsRaceSubCommand.java) · [HelpSubCommand.java](../plugin/src/main/java/com/rally/plugin/command/HelpSubCommand.java) | thin units: parse → validate → delegate; the leaderboard command is toggle-only now |

## Stop 11 — JSON configs (~10 min)

| File | Focus |
|---|---|
| [defaults/items.json](../plugin/src/main/resources/defaults/items.json) | every display item + `additionalInfo.editorAction/blockKind/markerKind` — the data→logic bridge |
| [defaults/invs.json](../plugin/src/main/resources/defaults/invs.json) | 8 layouts; slots are furniture, dynamic rows filled by code |
| [defaults/messages.json](../plugin/src/main/resources/defaults/messages.json) | 131 keys incl. scoreboard (`sb_*`), help (`help_*`), stage messages |
| [defaults/settings.json](../plugin/src/main/resources/defaults/settings.json) | only the remaining tunables (update period, flush interval) |

## Stop 12 — Runtime artifacts (~5 min)

| File | Focus |
|---|---|
| [run-server.cmd](../run-server.cmd) | test server launcher; the `--sun-misc-unsafe-memory-access=allow` note |
| [run/plugins/Rally/](../run/plugins/Rally) | live data folder shape: seeded configs + `races/<id>/{race,results,active}.json` |
| [architecture.md](architecture.md) · [usage.md](usage.md) | design mapping; operator manual |

---

## Behavioral checklist (in-game pass after the code read)

1. `/rally create Race One` → setup inventory opens (36 slots, grouped rows).
2. Rename via chat prompt; checkpoints → 3; capture area → 3; add 2 racers via the picker.
3. Race Misc: pick a block type per part; hand out markers; place start/finish/checkpoint blocks.
4. `/rally stage Race One ready` then `start` → countdown titles run (never blocks movement). Crossing the start line before "GO!" starts the run with a +5s penalty added to the finish time.
5. Cross start → scoreboard shows personal section + all-racers one-liners; pass checkpoints in order; skip one and cross finish → `finish_missing_checkpoints` broadcast.
6. Finish properly → time broadcast; `/rally stats Race One` shows the medal card; sidebar shows `Best overall:` (gold-ingot toggle or `/rally leaderboard Race One on`).
7. Stop mid-run (`/rally stage Race One stop`) → runs cancelled, boards cleared (compensation).
8. Kill the server mid-run → restart → stage reverted to READY with a `Stage compensation` log line.
