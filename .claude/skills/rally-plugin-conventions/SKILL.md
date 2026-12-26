---
name: rally-plugin-conventions
description: Architecture and coding conventions for the rally-plugin workspace, distilled from the omega-plugins suite (omega-racing, omega-item-loader, omega-interactable, omega-shared). Use for every code change in this repo: module layout, Guice DI, bootstrap registration, JSON-only configuration, item definitions, inventory UIs, persistence, and async/performance rules.
---

# Rally Plugin Conventions

Derived from omega-plugins (Dec 2025). Where examples are cited, they come from `E:\Repos\Java Development\omega-plugins` — treat those modules as the reference implementation.

## When to load which reference

- [`references/architecture-and-di.md`](references/architecture-and-di.md) — module layout, build files, Guice module, bootstrap, command/subcommand structure, cross-plugin interop. Load before creating or wiring any new class, module, or command.
- [`references/json-config-and-items.md`](references/json-config-and-items.md) — the JSON-only config rule, item schema, inventory schema, referenceId scheme, dynamic action classes, state persistence files. Load before touching config, items, inventories, or storage.
- [`references/performance-and-async.md`](references/performance-and-async.md) — hot-path movement monitoring, scheduling, async persistence, rendering strategy for stopwatches/leaderboards. Load before writing any event listener, scheduled task, or real-time display.

## Non-negotiables (summary)

1. **JSON only** for all configuration and persistent state. No YAML anywhere in the plugin data folder.
2. **Items via JSON + referenceId**; code never builds display ItemStacks inline.
3. **Guice constructor injection**; one module per plugin; bootstrap owns all registration.
4. **Unit-of-logic classes**: one concern per class; parse into infrastructure, store behind interfaces.
5. **No code duplication**: reuse UI components and helpers; shared code goes to a shared module or common base.
6. **core / infrastructure / plugin** Gradle modules; shadowJar relocations for gson + guice.
7. **Main-thread discipline**: async for I/O and heavy work, hand back before touching game state.
8. **Portable toolchain**: gradlew committed, toolchains auto-provisioned, no system-wide installs.
