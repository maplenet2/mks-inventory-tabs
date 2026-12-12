# Inventory Tabs - notes for Claude

Read this before working on the mod. Update it at the end of every session (newest log entry first).
Design detail lives in [DESIGN.md](DESIGN.md); per-mod research and the "add a new mod" checklist in [TARGETS.md](TARGETS.md).

| | |
| --- | --- |
| Status | planning done, no feature code yet (skeleton from `_template` only) |
| Mod id / jar | `invtabs` / `build\libs\invtabs-neoforge-1.21.1-<version>.jar` |
| Package | `maplenet2.invtabs` |
| Side | client only (`@Mod(dist = Dist.CLIENT)`); the server never loads it |
| Installed in | nowhere yet |
| Targets | Minecraft/NeoForge only (required). Optional, detected at runtime: antique_atlas 2.1.1+1.21-neoforge, confluence 1.2.13, justlevelingfork 1.2.9 (exact version gate for its mixin) |

## Problem
Many mods open their menu with their own keybind or a stray button: Antique Atlas uses M, Confluence puts a small
tree button left of the inventory, and Just Leveling Fork draws an Inventory/Aptitudes tab pair above the
inventory. Players have to learn and remember each one, and the buttons are scattered around the inventory.
Just Leveling's tabs are hard-coded to its own two screens, and its source shows no API or library that other mods
can hook into.

## Fix
A client-only mod that draws one row of tabs above the player inventory (vanilla creative-tab look). Each tab opens
one mod's menu. Tabs are JSON definitions (`assets/<namespace>/invtabs/tabs/*.json`). A tab is shown only when its mod is loaded,
and the config can turn any tab off. A tab opens its menu in one of three generic ways, none of which compile
against the target mod:
- press the mod's KeyMapping (`keybind`)
- press, and hide, the button the mod adds to the inventory (`widget`)
- construct the mod's no-arg Screen class (`screen`)
Just Leveling's own tabs are hidden through a version-gated optional mixin, and its Aptitudes screen becomes one of
our tabs. The row scrolls when it is full. Closing a menu that a tab opened returns to the inventory.

## Key files
- `InventoryTabs.java` - entry point (template skeleton so far)
- Planned layout: see DESIGN.md "Code layout"

## How to verify
- `latest.log` contains `[Inventory Tabs] active: N tabs [...]; JL tabs absorbed: yes|no|n/a`.
- In game: press E. The tab row shows Inventory, Aptitudes, Antique Atlas and Confluence. Confluence's tree button
  is gone. Each tab opens its menu, and Esc goes back to the inventory.
- Full checklist: DESIGN.md "Test checklist".

## Decisions
- 2026-12-12 (user): **absorb** Just Leveling's Inventory/Aptitudes tabs into our bar rather than coexist next to them.
- 2026-12-12 (user): name "Inventory Tabs". The mod id is `invtabs`, because `inventorytabs` is taken by a public mod.
- 2026-12-12 (user): closing a menu opened **from a tab** returns to the inventory (per-tab and global config).
  A menu opened with the mod's own key still closes to the game.
- 2026-12-12 (user): hide Confluence's tree button once it has a tab (`hideReplacedButtons`, default true).
- No tab library: Just Leveling has none to reuse. Use NeoForge `ScreenEvent`s for rendering and input, plus only two
  vanilla accessor mixins and one optional mixin into Just Leveling.
- Use vanilla creative-tab sprites so the pack's dark GUI resource pack themes the tabs automatically.
- Tab definitions are data (JSON via ResourceManager), so adding a mod usually needs no Java.
- The pack runs Antique Atlas with `fullscreen = true` (`config\antique-atlas.toml`). That leaves no room above the
  book, so the bar is not drawn on the atlas, and Esc returns to the inventory instead. Revisit if the user wants an
  overlay bar on full-screen menus.

## Open issues / next steps
Phases (one or more sessions each; build and test after each):
1. **Core + Antique Atlas:** config, JSON loader, tab registry, Inventory tab, rendering and clicks on
   `InventoryScreen`, `keybind` action, return-to-inventory, the startup log line.
2. **Confluence:** `widget` action, hiding the original button, `ExtraInventoryScreen` marked active.
3. **Just Leveling:** `screen` action, version-gated `DrawTabs` mixin + plugin, Aptitudes tab.
4. **Polish:** scrolling (arrows + wheel), `tabOrder`, creative handling, tooltips, README.
5. **More mods:** through the TARGETS.md checklist.

Open questions:
- Does the Inventory tab's player-head icon need the skin loaded (like JL's `Utils.playerHead()`)? Check JL's helper
  in phase 1.
- Dev testing: Confluence has many dependencies, so test it in the real instance (only when the user OKs copying
  the jar).

Template notes (not this mod's problem): the `_template` folder contains a stale `bin\` (VS Code Java output with
unreplaced `__MODID__` placeholders), which `new-mod.ps1` copied into the first commit. It was removed here and
`bin/` was added to `.gitignore`. Also, `new-mod.ps1` failed with an empty `$PSScriptRoot` when called from Git Bash,
and worked with `-Root D:\Claude\MKS4`. The template's `neoforge.mods.toml` ended with a comment containing
`mods\AD-CompPatch\...`, which broke `processResources`: Groovy template expansion read the backslashes as escapes.
It was changed here to forward slashes and the real `_archive` path. The skeleton now builds.

## Log
- 2026-12-12: created from `_template` (`new-mod.ps1 -ModId invtabs -Name "Inventory Tabs"`). Fixed the template's
  mods.toml comment so the skeleton builds. Researched Just
  Leveling 1.2.9, Antique Atlas 2.1.1 and Confluence 1.2.13 (installed jar checked with javap). Wrote NOTES.md,
  DESIGN.md, TARGETS.md and README.md. Untracked the stale `bin\`. No feature code yet.
