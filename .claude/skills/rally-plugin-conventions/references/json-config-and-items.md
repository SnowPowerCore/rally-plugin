# JSON configuration, items, and persistence

The rule: **only `.json` files** for anything the plugin reads or writes at runtime — settings, items, inventories, messages, races, checkpoints, leaderboards, saved state. No YAML, ever.

## Item definitions (omega-item-loader schema)

Sample: `omega-item-loader-plugin/sample-items.json` (a root-level array of item definitions). Structure per item:

| Field | Meaning |
|---|---|
| `id` | internal unique key |
| `referenceId` | public lookup key used by other configs/code (`rally:kind/name` scheme) |
| `material` | Material name, legacy enum form (`DIAMOND_SWORD`) or namespaced (`minecraft:diamond_sword`) |
| `amount` | optional stack size |
| `name` / `lore` | display name / lore with legacy `&` color codes |
| `enchants` | map of enchant name (namespaced or enum) → level |
| `unbreakable`, `flags` | item flags like `HIDE_ENCHANTS` |
| `additionalInfo` | free-form JSON object consumed by plugin code (e.g. `{"glow": true, "category": ...}`) |
| `meta` | typed block: `type` selects the ItemMeta parser (`damageable`, `repairable`, `book`, `potion`, `skull`, `leatherarmor`, `compass`, `firework`, `banner`, `blockdata`, …) with type-specific fields |
| `interaction` | optional trigger list: `{"type": ["RIGHT", "AIR", "MAIN_HAND"], "actions": ["SomeAction", "CancelEventAction"]}` |

- `interaction` actions are **dynamic class references**: bare simple name resolves against the plugin's default actions package; fully-qualified names are allowed for extension. The class is loaded with the plugin's classloader, type-checked against the action interface, and instantiated through the Guice injector.
- `additionalInfo.glow: true` means fake enchant glint — when ProtocolLib is present, applied in packets so the server-side item stays clean.
- Rules for the rally plugin:
  - ship `sample-items.json` at repo root as documentation/sample;
  - at first run, copy needed defaults into `plugins/Rally/items.json` (or load samples directly from resources) — never auto-edit the user's file;
  - every UI icon, tool, flag, or marker item gets a `referenceId`; code resolves via the internal ItemRegistry, with optional fallback to OmegaItemLoader through a reflection-based resolver.

## Inventory layouts (omega-inv-holder schema)

Sample: `omega-inv-holder-plugin/sample-invs.json`. Structure: array of menus, each with `id`, `type` (e.g. `CHEST`, `ANVIL`), `size` (multiple of 9), `name`, optional `command` (`{"name": ..., "permission": ...}` to open it), and `items` array of `{"slot": n, "referenceId": ...}` or `{"slot": n, "material": ..., "amount": ...}`.

- Rally race-editor inventories follow this schema (`racing-invs.json` in omega-racing is the worked example: main editor menu, sub-editors, number/time adjusters, player pickers, confirm dialogs).
- Dynamic rows (lists of racers, checkpoints, results) are rendered by runtime code into the fixed furniture slots defined in JSON; the JSON defines layout, not data.
- Click handling: inventory click listeners check the `InventoryHolder` type (custom holder per menu carrying context, e.g. `RaceBlocksInventoryHolder`) and route to the action/delegate registered for that item.

## Settings, messages, and race data

- Settings file(s): `settings.json` (or one JSON per feature) with typed values; unknown keys ignored, missing keys fall back to defaults defined in code constants — never hardcode a tunable in a listener.
- Messages: `messages.json` — keys → strings with `&` codes and placeholders; code fetches through a small accessor, no inline literals in gameplay code.
- Race definitions and live state are persisted as pretty-printed JSON via Gson repositories (`JsonRaceRepository` pattern): interface in `:infrastructure/storage`, `load(Path)` / `save(Path, Map<...>)`, create parent dirs, UTF-8, tolerate missing/corrupt file by returning an empty map (log a warning), LinkedHashMap to preserve order.
- Plugin data folder layout (planned):

```
plugins/Rally/
├── items.json          # item definitions (item-loader schema)
├── invs.json           # inventory layouts (inv-holder schema)
├── settings.json       # plugin settings (timers, display toggles defaults, leaderboard)
├── messages.json       # player-facing strings
└── races/<race>.json   # one file per race: start/finish, checkpoints, live state, results
```

- Saving: small data (race definitions, results) saves synchronously on the main thread at mutation points (create/edit/delete) and on disable; bulky or append-only data (leaderboard history) batches and flushes asynchronously (see performance-and-async.md).
