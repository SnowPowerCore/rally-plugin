# Architecture and DI

Reference implementation: `omega-racing-plugin` (races), `omega-item-loader-plugin` (items), `omega-interactable-plugin` (config-driven interactions).

## Gradle module layout

Each plugin is a standalone Gradle multi-project:

```
rally-plugin/
├── settings.gradle.kts
├── gradle/wrapper/…, gradlew, gradlew.bat   (committed, portable)
├── core/          build.gradle.kts + src/main/java/...
├── infrastructure/…
├── plugin/…       (resources/plugin.yml lives here)
├── sample-items.json   (human-readable item config samples)
└── rally-*.json        (sample configs for the plugin's own files)
```

`settings.gradle.kts`:

```kotlin
rootProject.name = "rally-plugin"
include(":core")
include(":infrastructure")
include(":plugin")
```

If shared code across the omega family is needed, use a composite build (`includeBuild("../omega-shared")`) instead of copying code.

### Dependency rules

- `:core` — `compileOnly("io.papermc.paper:paper-api:26.3.build.+")` (or Purpur API when Purpur-specific features are used). Models + API interfaces + constants only. No behavior that needs runtime services.
- `:infrastructure` — depends on `:core`; holds Gson storage, parsers, interop resolvers. Server API stays `compileOnly`.
- `:plugin` — depends on `:core` and `:infrastructure`; holds bootstrap, DI, commands, listeners, runtime, UI. This is the only module with the shadow plugin:

```kotlin
plugins {
    java
    id("com.github.johnrengelman.shadow") version "8.1.1"   // pick the version matching the Gradle wrapper in use
}
dependencies {
    implementation(project(":core"))
    implementation(project(":infrastructure"))
    compileOnly("io.papermc.paper:paper-api:26.3.build.+")
    implementation("com.google.inject:guice:7.0.0")
    implementation("jakarta.inject:jakarta.inject-api:2.0.1")
}
tasks {
    jar { enabled = false }
    shadowJar {
        archiveClassifier.set("")
        relocate("com.google.gson", "com.rally.libs.gson")
        relocate("com.google.inject", "com.rally.libs.guice")
    }
    build { dependsOn(shadowJar) }
}
```

- Target version note: Paper/Purpur moved to `{version}.build.{n}` version strings from MC 26.1 on (before that: `-R0.1-SNAPSHOT`). Pin a concrete build or use `26.3.build.+` with a lock; verify the Purpur artifact name on first scaffold.
- Java toolchain 25 for MC 26.3, provisioned via the `org.gradle.toolchains.foojay-resolver-convention` settings plugin — never a system JDK install.

## Guice module

One `AbstractModule` per plugin, in `plugin/src/main/java/.../plugin/di/`. Shape (from `OmegaRacingModule`):

- Constructor takes `JavaPlugin` (or `Plugin`) so the module can bind the plugin instance.
- In `configure()`:
  - `bind(JavaPlugin.class).toInstance(plugin);`
  - `bind(Path.class).annotatedWith(Names.named("dataFolder")).toInstance(plugin.getDataFolder().toPath());`
  - interface → implementation bindings (`bind(RaceRepository.class).to(JsonRaceRepository.class);`)
  - `bind(X.class).in(Singleton.class)` for stateful services; plain JIT bindings for stateless listeners/commands
  - `Multibinder.newSetBinder` for open sets (inventory renderers, chat prompts, actions)
  - `MapBinder.newMapBinder` for key → delegate tables (e.g. confirm kinds → delegates)
- `@Provides @Singleton` methods for infra types: `Gson` (pretty printing for data files), derived `Path`s (e.g. `@Named("dataFolder")` → `racesFile`), and API adapter bindings (`provideUiApi(RaceUiService ui) -> ui`).
- Actions resolved dynamically from config are instantiated through `injector.getInstance(actionClass)` so their constructor dependencies are injected (see `ActionFactory` in omega-interactable — class name from JSON, resolved via `Class.forName(fqcn, true, pluginClassLoader)`, default package prefix + bare name convention, must implement the action interface).

## Bootstrap and lifecycle

- `JavaPlugin` subclass is minimal: `onLoad()` creates the injector and fetches the bootstrap; `onEnable()`/`onDisable()` delegate. Example: `OmegaRacingPlugin` + `OmegaRacingBootstrap`.
- The bootstrap constructor takes every collaborator it registers (commands, listeners, services, API facades) via injection, then in `onEnable()`:
  - loads persistent state (`raceManager.load()`),
  - wires `PluginCommand` executor + tab completer for each command,
  - registers all listeners,
  - registers cross-plugin APIs in `Bukkit.getServicesManager()` with `ServicePriority.Normal`.
- `onDisable()`: save persistent state synchronously (small data) or flush async queue, cancel tasks, unregister services. Registration and unregistration stay symmetric.

## Commands

- One root command class per plugin implementing both `CommandExecutor` and `TabCompleter`; subcommands extend a small `SubCommand` base (see `omega-shared` `com.omega.shared.base.SubCommand`) and are bound in the DI module (JIT or a MapBinder keyed by subcommand name).
- Subcommands handle arg parsing; they may open editor inventories or delegate to runtime services. Permission checks live in `plugin.yml` + a guard in code.
- `plugin.yml`: name, main, `version`, `api-version: "26.3"` (verify against Paper 26.3 docs), `softdepend` (e.g. `[OmegaItemLoader, OmegaInvHolder, OmegaInteractable, ProtocolLib]`), commands with usage + permission, and a permissions block defaulting to `op` for admin commands.

## Cross-plugin interop

- Never compile against another plugin. Resolve through `Bukkit.getServicesManager()` with reflection over that plugin's classloader, wrapped in a small resolver unit (`ItemRegistryResolver`, `InventoryRegistryResolver` in omega-racing/infrastructure/interop). Return `Optional`, log at `FINE` on failure, degrade gracefully when the provider is absent.
- Expose the rally plugin's own APIs the same way: API interfaces in `:core`, registered in bootstrap, softdepend on consumers.

## Unit-of-logic style

- One class per concern: storage manager (`RaceManager`), UI service (`RaceUiService`), per-feature runtime services (`RaceFreezeService`, `RaceScoreboardService`, `RaceStageService`), state stores (`RacingSessionStore`, `RaceStageStateRepository`).
- Constructors take only what they need; state kept in private final maps keyed by stable IDs (`String raceKey`, `UUID playerId`) — never `Player` as a long-lived key.
- Parse/normalize helpers (`Locale.ROOT` lowercase keys, name normalization) are private static finals or tiny utility classes — never re-implemented per service.
