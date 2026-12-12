# Inventory Tabs - notes for Claude

Read this before working on the mod. Update it at the end of every session (newest log entry first).
Design detail lives in [DESIGN.md](DESIGN.md); per-mod research and the "add a new mod" checklist in [TARGETS.md](TARGETS.md).

| | |
| --- | --- |
| Status | phases 1-2 done (core, Antique Atlas, Confluence); phase 3 (Just Leveling Aptitudes) next |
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
- `InventoryTabs.java` - entry point: config, reload listener, event registration
- `tab/TabRegistry.java` - JSON loading (`Loader`), filtering, ordering, screen class -> tab cache, startup log line
- `tab/TabDefinition.java`, `TabIcon.java`, `OpenAction.java`, `Frame.java` - the tab data model
- `client/TabBar.java` - layout, drawing, hit testing; `client/TabEvents.java` - all game-bus listeners
- `client/ReturnToInventory.java` - return-on-close and the "nothing opened" fallback; `client/Screens.java` - open/close helpers
- `mixin/KeyMappingAccessor.java` - `clickCount` accessor; `mixin/ImageButtonAccessor.java` - `sprites` accessor
- `client/WidgetCapture.java` - finds (and hides) the buttons `widget` tabs press, at screen init
- `src/main/resources/assets/invtabs/invtabs/tabs/*.json` - built-in tabs (inventory, antique_atlas, confluence)
- Dev test: `run\mods` holds copies from the instance (gitignored): antique-atlas + surveyor 2.1.1, Confluence 1.2.13 + curios 9.6.1 + geckolib 4.9.6

## How to verify
- `latest.log` contains `[Inventory Tabs] active: N tabs [...]` (plus `; skipped: {...}` with reasons). Phase 3 adds the JL part.
- In game: press E. The tab row shows Inventory, Aptitudes, Antique Atlas and Confluence. Confluence's tree button
  is gone. Each tab opens its menu, and Esc goes back to the inventory.
- Full checklist: DESIGN.md "Test checklist".

## Decisions
- 2026-12-12 (user): **absorb** Just Leveling's Inventory/Aptitudes tabs into our bar rather than coexist next to them.
- 2026-12-12 (user): name "Inventory Tabs". The mod id is `invtabs`, because `inventorytabs` is taken by a public mod.
- 2026-12-12 (user): closing a **full-screen** menu opened **from a tab** (Antique Atlas) returns to the inventory.
  A menu opened with the mod's own key still closes to the game.
- 2026-12-12 (user, after phase 2 test): a menu that looks like the inventory (Confluence's extra inventory) closes
  to the **game** with Esc, as the inventory does. Implemented as the per-tab `close_to` rule: `auto` = game for
  container screens, inventory for full-screen menus (`CloseTo.java`, Esc handler in `TabEvents.onKeyPressed`).
- 2026-12-12 (user): hide Confluence's tree button once it has a tab.
- 2026-12-12 (user): settings are **per mod**, not global. Each built-in tab has a `[tabs.<id>]` config section
  (`showTab`, plus `hideOriginalButton` for tabs that replace a button). This replaced `disabledTabs` and
  `hideReplacedButtons`. Each new built-in tab needs one `tab(...)` line in `TabsConfig`.
- 2026-12-12 (user): the mod is for survival. Creative mode is out of scope: no bar there, and Confluence's tree stays.
- No tab library: Just Leveling has none to reuse. Use NeoForge `ScreenEvent`s for rendering and input, plus only two
  vanilla accessor mixins and one optional mixin into Just Leveling.
- Use vanilla creative-tab sprites so the pack's dark GUI resource pack themes the tabs automatically.
- Tab definitions are data (JSON via ResourceManager), so adding a mod usually needs no Java.
- The pack runs Antique Atlas with `fullscreen = true` (`config\antique-atlas.toml`). The atlas frame reads the book's
  real bounds (`getGuiX/getGuiY/getWidth/getHeight`, by name), and the bar is drawn only if 28 px fit above the book.
  Full-screen leaves about 5% of the window plus 5 px, so the bar appears at GUI scale 2 on 1080p and not at scale 3+.
  Esc returns to the inventory either way. Revisit if the user wants an overlay bar on full-screen menus.
- Phase 1, interim: while Just Leveling is loaded, its own two tabs still draw, so on `InventoryScreen` our row
  starts at slot 2 (`TabBar.reservedSlots`). Phase 3 removes this when JL's tabs are absorbed.
- Phase 1: the row is hidden when only the inventory tab is active (nothing to switch to).
- 2026-12-12 (user): the Antique Atlas tab shows the atlas item (`textures/item/atlas.png`), not the mod logo.
- Phase 2: widget buttons are captured and hidden only on screens that show our bar. The creative inventory has no
  bar, so Confluence's tree stays there (the only way in from creative; fine, creative is out of scope).
- Phase 2: the widget tab from a screen without the button (Atlas) opens the inventory first and presses the button
  there. The tab icon is Confluence's own tree sprite; the tooltip is "Confluence".

## Open issues / next steps
Phases (one or more sessions each; build and test after each):
1. **Core + Antique Atlas:** config, JSON loader, tab registry, Inventory tab, rendering and clicks on
   `InventoryScreen`, `keybind` action, return-to-inventory, the startup log line. **Built 2026-12-12; the dev client
   loads with `active: 2 tabs [inventory, antique_atlas]`; user-tested in game.**
2. **Confluence:** `widget` action, hiding the original button, `ExtraInventoryScreen` marked active. **Done
   2026-12-12; user-tested in the dev client (Confluence 1.2.13 + Curios + GeckoLib in `run\mods`). The follow-up
   changes (Esc → game, per-tab config) are build- and load-checked only, at the user's OK.**
3. **Just Leveling:** `screen` action, version-gated `DrawTabs` mixin + plugin, Aptitudes tab with its own
   `[tabs.aptitudes]` section (show + hide JL's own tabs). Remove `TabBar.reservedSlots` when absorbed.
4. **Polish:** scrolling (arrows + wheel), `tabOrder` check, tooltips, README. (No creative handling: out of scope.)
5. **More mods:** through the TARGETS.md checklist.

Open questions:
- Player-head icon: uses `ResolvableProfile(player.getGameProfile())` on a player head stack. Check in game that the
  skin shows; dev accounts have no skin, so check it in the real instance.
- Dev testing: Confluence needs only Curios and GeckoLib (it bundles the rest), so it runs in the dev client.
  The real instance is still needed for the full-pack check (other mods' buttons, Just Leveling, the dark GUI pack).

Template notes (not this mod's problem): the `_template` folder contains a stale `bin\` (VS Code Java output with
unreplaced `__MODID__` placeholders), which `new-mod.ps1` copied into the first commit. It was removed here and
`bin/` was added to `.gitignore`. Also, `new-mod.ps1` failed with an empty `$PSScriptRoot` when called from Git Bash,
and worked with `-Root D:\Claude\MKS4`. The template's `neoforge.mods.toml` ended with a comment containing
`mods\AD-CompPatch\...`, which broke `processResources`: Groovy template expansion read the backslashes as escapes.
It was changed here to forward slashes and the real `_archive` path. The skeleton now builds.

## Log
- 2026-12-12: phase 2. `widget` action + `ImageButtonAccessor` + `WidgetCapture` (Init.Post at LOWEST, removes the
  original button), Confluence tab. The user tested in the dev client: the tab opens Confluence, the tree is hidden,
  Esc/Inventory go back, no item lost, the recipe-book toggle keeps the tree hidden. Then, per user feedback: the
  `close_to` rule (Esc on Confluence → game, Atlas → inventory) and per-tab config sections replacing
  `disabledTabs`/`hideReplacedButtons`. Those follow-ups were build-checked and load-checked (3 tabs active, config
  written with `[tabs.antique_atlas]`/`[tabs.confluence]`), not played.
- 2026-12-12: phase 1. Extracted the NeoForge 21.1.267 sources and checked every API against them. Built the config,
  JSON tab loader, registry, tab bar (vanilla creative-tab sprites, drawn in `ContainerScreenEvent.Render.Background`),
  click handling, the `inventory` and `keybind` actions, return-to-inventory with the "nothing opened" fallback, and the
  `KeyMappingAccessor` mixin. Built-in tabs: inventory, antique_atlas (frame read from the Atlas book's methods).
  `runClient` with Atlas + Surveyor: clean load, `[Inventory Tabs] active: 2 tabs [inventory, antique_atlas]`, no mixin
  errors. User tested in game: tabs show, Atlas tab opens the map, Esc returns to the inventory, recipe-book toggle
  keeps alignment. Then switched the Atlas icon to the atlas item texture (not re-tested, graphic only).
- 2026-12-12: created from `_template` (`new-mod.ps1 -ModId invtabs -Name "Inventory Tabs"`). Fixed the template's
  mods.toml comment so the skeleton builds. Researched Just
  Leveling 1.2.9, Antique Atlas 2.1.1 and Confluence 1.2.13 (installed jar checked with javap). Wrote NOTES.md,
  DESIGN.md, TARGETS.md and README.md. Untracked the stale `bin\`. No feature code yet.
