# AGENTS.md — rally-plugin

Rally racing plugin for **Purpur** (Paper-based), targeting **Minecraft 26.3**.
Stack: Java 25 toolchain, Gradle (Kotlin DSL, wrapper), Guice 7 + `jakarta.inject`, Gson, Paper/Purpur API (`org.purpurmc.purpur:purpur-api:26.3.build.+`, verify the exact artifact at scaffold time — Paper switched to `{version}.build.{n}` versioning from 26.1 on, replacing `-R0.1-SNAPSHOT`).

Conventions in this workspace are derived from a scan of `E:\Repos\Java Development\omega-plugins` (omega-item-loader, omega-inv-holder, omega-interactable, omega-racing, omega-shared). Detailed patterns live in the **rally-plugin-conventions** skill — read it before implementing.

## Skills available in this workspace

| Skill | Use when |
|---|---|
| `minecraft-plugin-development` | Any Bukkit/Paper/Purpur plugin work: listeners, schedulers, commands, state, validation |
| `rally-plugin-conventions` | All rally-plugin code: module layout, DI, JSON config, items, async/perf rules |
| `gradle-best-practices` | Any change to build files, dependency wiring, or task definitions |
| `java-junit` | Writing or reviewing tests (JUnit Jupiter, AssertJ, Mockito) |

## Hard rules

### 1. JSON is the only configuration format
- Every file under the plugin's data folder is `.json`. **Never** use YAML (`config.yml`, `messages.yml`, …) — not for settings, items, inventories, messages, races, or permissions defaults.
- Human-editable sample configs live at repo root (e.g. `sample-items.json`), following the omega-item-loader schema.

### 2. Items are defined in JSON, never hardcoded
- All display items (UI icons, editor tools, flags, marker items) are declared in an items JSON with the omega-item-loader structure: `id`, `referenceId`, `material`, `amount`, `name`, `lore`, `enchants`, `flags`, `additionalInfo`, `meta` (per-MetaType blocks: damageable, potion, skull, …), and optional `interaction` triggers.
- Code references items only by `referenceId` (`rally:kind/name` scheme). Resolution goes through an internal ItemRegistry (loader) or a reflection-based interop resolver against OmegaItemLoader's `ItemRegistry` via `Bukkit.getServicesManager()` — never against compile-time dependencies of other plugins.
- `additionalInfo` is the bridge between data-driven config and plugin logic (arbitrary JSON payload read by code).

### 3. Dependency injection via Guice
- `com.google.inject:guice` + `jakarta.inject:jakarta.inject-api`, relocated by shadowJar into the plugin's own namespace (`com.rally.libs.guice`).
- One `AbstractModule` per plugin in `plugin/di/`. Bind `JavaPlugin`/`Plugin` to instance, `Path` `@Named("dataFolder")` to `plugin.getDataFolder()`.
- Use constructor injection with `@Inject` everywhere; JIT bindings are acceptable for concrete classes, `Singleton` scope for stateful services, `Multibinder` for open extension sets (renderers, prompts), `MapBinder` for keyed delegates.
- Cross-plugin APIs are exposed through `Bukkit.getServicesManager().register(...)` in bootstrap and unregistered in disable.

### 4. Bootstrap pattern
- `JavaPlugin` subclass is a thin shell: create the injector in `onLoad()`, delegate `onEnable()`/`onDisable()` to a `*Bootstrap` class.
- The bootstrap owns ALL registration: command executors + tab completers, listener registration, services registration, task lifecycle start/stop, and load/save of persistent state. Nothing registers itself.

### 5. Unit-of-logic classes, not god services
- Each class does one job (e.g. `RaceFreezeService`, `RaceScoreboardService` in omega-racing). Avoid services that bundle parsing + UI + storage + gameplay.
- Parse/normalize logic lives in dedicated infrastructure classes (`parse/`, `match/`), storage in `infrastructure/storage/` behind interfaces.
- No duplicated logic: shared helpers live in `omega-shared`-style shared code, UI building blocks (`UiComponents`, `PlayerUiDecorator`) are reused by all inventory UIs.

### 6. Three-module Gradle layout per plugin
- `:core` — models, constants, API interfaces, `compileOnly` server API.
- `:infrastructure` — storage (JSON repositories), interop resolvers, parsers; depends on `:core`.
- `:plugin` — bootstrap, DI module, commands, listeners, runtime services, UI; depends on both; produces the shadowed jar (`jar` task disabled, `shadowJar` classifier empty, gson/guice relocated).
- `plugin.yml` with `api-version`, `softdepend`, commands + permissions, kept in sync with registration code in the same change.

### 7. Main-thread boundaries and async offloading
- World/entity/inventory/scoreboard mutation only on the main thread. File I/O, parsing of large JSON, and result ranking go to async tasks with a main-thread handoff (`runTask` after `runTaskAsynchronously`).
- Scheduled tasks store their `BukkitTask` handles, self-cancel on state transition, and are all cancelled in `onDisable`.
- Movement monitoring (hot path) follows the perf rules in the conventions skill — guard early with block-change comparison, use event-driven triggers over polling, never ray-cast or query chunks per move event.

### 8. Portability
- Everything needed builds inside the workspace: Gradle wrapper (`gradlew`) is committed; JDK is provisioned by the Gradle toolchain with the foojay resolver plugin (downloads to the user-local Gradle directory, no system-wide installs).
- No global tools, PATH mutations, or user-level installs as part of this project.

## Build & validate

```
.\gradlew.bat :plugin:build      # compiles all modules, runs tests, produces shadowed jar
.\gradlew.bat :plugin:shadowJar  # deployable jar in plugin/build/libs/
```

- Run the smallest build/test that covers a change (`:core:test` before the full build).
- After adding a command/listener/permission, verify `plugin.yml`, bootstrap registration, and config keys in the same change.
