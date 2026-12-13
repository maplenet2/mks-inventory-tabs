# MKS Inventory Tabs - notes for Claude

Read this before working on the mod. Update it at the end of every session (newest log entry first).
Design detail lives in [DESIGN.md](DESIGN.md); per-mod research and the "add a new mod" checklist in [TARGETS.md](TARGETS.md).

| | |
| --- | --- |
| Status | phases 1-7 done and user-tested (7 tabs: Inventory, Traveler's Backpack, Confluence, Antique Atlas, Aptitudes, ParCool Skill Tree, Soulcerer Overview; Curios screen on the Inventory tab; Smooth GUI compat; dark theme for other mods' menus). Phase 7 jar installed and tested in the instance; public repo github.com/maplenet2/mks-inventory-tabs (`origin`; the user pushes) |
| Mod id / jar | `invtabs` / `build\libs\invtabs-neoforge-1.21.1-<version>.jar` |
| Package | `maplenet2.invtabs` |
| Side | client only (`@Mod(dist = Dist.CLIENT)`); the server never loads it |
| Installed in | the user copied the phase 7 jar into the MKS4 instance (2026-12-12; works, dark pack on and off both correct) |
| Targets | Minecraft/NeoForge only (required). Optional, detected at runtime: travelersbackpack 10.1.42, parcool 4.0.2.0, antique_atlas 2.1.1+1.21-neoforge, confluence 1.2.13, justlevelingfork 1.2.9 (exact version gate for its mixin), curios 9.6.1 (screen class only), smoothgui 2.1.0 (public field by reflection) |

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
our tabs. The row scrolls when it is full. Closing a full-screen menu that a tab opened returns to the tab it was
opened from.

## Key files
- `InventoryTabs.java` - entry point: config, reload listener, event registration
- `tab/TabRegistry.java` - JSON loading (`Loader`), filtering, ordering, screen class -> tab cache, startup log line
- `tab/TabDefinition.java`, `TabIcon.java`, `OpenAction.java`, `Frame.java` - the tab data model
- `client/TabBar.java` - layout, drawing, hit testing; `client/TabEvents.java` - all game-bus listeners
- `client/ReturnToTab.java` - runs tab actions, return-to-previous-tab on close, the "nothing opened" fallback;
  `client/Screens.java` - open/close helpers
- `client/CursorKeeper.java` + `mixin/MouseHandlerMixin.java` - keep the cursor still during tab switches
- `mixin/KeyMappingAccessor.java` - `clickCount` accessor; `mixin/ImageButtonAccessor.java` - `sprites` accessor
- `compat/JustLevelingGate.java` - exact JL 1.2.9 version gate; `compat/JustLevelingCompat.java` - hide JL tabs?
- `mixin/InvTabsMixinPlugin.java` + `mixin/compat/JustLevelingDrawTabsMixin.java` - the gated JL mixin
- `client/WidgetCapture.java` - finds (and hides) the buttons `widget` tabs press, at screen init
- `client/DarkTheme.java` - hidden `dark_menus` pack, on/off per resource load (`darkTheme`), JL font colour;
  `tools/DarkTextures.java` + `tools/dark-textures.txt` - generate `src/main/resources/resourcepacks/dark_menus`
  from the instance's jars (rerun after updating any of those mods)
- `compat/SmoothGuiCompat.java` - Smooth GUI's slide-in offset for rows drawn in `Render.Post`
- `tab/StaticCall.java` - public static method by name (`static_method` action, `available_when`); `tab/TabCondition.java` - `available_when`
- `src/main/resources/assets/invtabs/invtabs/tabs/*.json` - built-in tabs (inventory, travelersbackpack, confluence, antique_atlas, aptitudes, parcool, confluence_soulcerer)
- Dev test: `run\mods` holds copies from the instance (gitignored): antique-atlas + surveyor 2.1.1, Confluence 1.2.13 + curios 9.6.1 + geckolib 4.9.6,
  justlevelingfork 1.2.9 + architectury 13.0.12 + YACL 3.8.2 + cloth-config 15.0.140

## How to verify
- `latest.log` contains `[MKS Inventory Tabs] active: N tabs [...]` (plus `; skipped: {...}` with reasons, and
  `; JL tabs absorbed: yes|no (reason)` when Just Leveling is installed), and `Just Leveling mixin enabled`.
- In game: press E. The tab row shows Inventory, Aptitudes, Antique Atlas and Confluence. Confluence's tree button
  is gone. Each tab opens its menu without moving the cursor. Esc on the Atlas goes back to the tab it was opened
  from; Esc on Confluence and Aptitudes closes to the game.
- Full checklist: DESIGN.md "Test checklist".

## Decisions
- 2026-12-12 (user): public GitHub repo https://github.com/maplenet2/mks-inventory-tabs, licence stays MIT for now.
  The repo includes the darkened copies of other mods' textures (`resourcepacks/dark_menus`); the user chose public.
- 2026-12-12 (user): renamed to **"MKS Inventory Tabs"**, an exclusive, unlisted mod for the MKS modpacks by maplenet2.
  Only the display name changed (`mod_name`, log prefix `[MKS Inventory Tabs]`, config title, dark pack name). The mod id
  stays `invtabs` (config file, asset paths and the jar name unchanged), and so do the package and class names.
- 2026-12-12 (user, after the full-pack test): (1) modded menus that stay light under the dark GUI pack (Traveler's
  Backpack, Confluence's extra inventory, Aptitudes, Curios' slot panel) get dark textures from this mod, switched on
  automatically when the dark pack is active (phase 7 plan: hidden built-in pack, recoloured by a script, config
  `darkTheme = AUTO|ON|OFF`, JL's `Utils.FONT_COLOR` swapped). (2) Curios gets no tab: its screen is part of the
  Inventory tab; Curios → other tab → Esc returning to the plain inventory is fine. Inventory Profiles Next's "≡"
  button above the panel's top-left corner overlaps the first tab; leave it for later. (3) the row must follow Smooth
  GUI's slide-in on Aptitudes (done via `SmoothGuiCompat`).
- 2026-12-12 (user): phase 5 tabs are Traveler's Backpack, ParCool Skill Tree (Climb Up icon) and Confluence's
  Soulcerer Overview (Soulcerer Emblem icon). Suggested but not wanted for now: Advancements, Curios, Accessories,
  Immersive World Map, Emotecraft (TARGETS.md "Candidates").
- 2026-12-12 (user): tabs that are only sometimes usable (Traveler's Backpack without a worn backpack) are **greyed out
  by default** with a hint tooltip; per tab `whenUnavailable = HIDDEN` hides them instead.
- 2026-12-12 (user): default order Inventory, Traveler's Backpack, Confluence, Antique Atlas, Aptitudes, ParCool,
  Soulcerer Overview (set in the tab files' `order`, not in `tabOrder`).
- 2026-12-12 (user): the ParCool tab icon is the ParCool Guide item (the Climb Up skill icon was tried and rejected).
- 2026-12-12 (user): switching to and from Traveler's Backpack must not flash the world: `close_screen: false` on its
  keybind; Confluence gets `press_anywhere` so other tabs → Confluence skip the inventory. Tab tooltips must draw over
  the tab icons (z+500).
- Phase 5: ParCool reads its key with its own input tracker, so it gets the new `static_method` action
  (`GuiHelper.openSkillTreeGui`). The Soulcerer Overview fills the window, so `frame: none` (no bar on it).
- 2026-12-12 (user, after phase 3 test): switching tabs must **keep the cursor where it is**. Vanilla recentres it
  whenever the game passes through "no screen" (grabMouse/releaseMouse); `MouseHandlerMixin` skips the grab only
  while `CursorKeeper` holds (one tab switch, at most 10 ticks, then the grab is done if no screen opened).
- 2026-12-12 (user): closing a full-screen menu returns to **the tab it was opened from** (Aptitudes → Atlas → Esc →
  Aptitudes), with the inventory as the fallback when that tab can't reopen (action throws, or nothing opens in 3
  ticks). Config `fullScreenMenusCloseTo` = PREVIOUS_TAB | INVENTORY | GAME replaced the boolean `returnToInventory`.
- 2026-12-12 (user): Aptitudes' panel must join its tab like the inventory's. JL draws a vanilla-style 176x166
  panel at the inventory's position, so the frame got `joins_tab: true` (selected tab drawn full 32 px over the edge).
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
- Phase 3: Just Leveling's own tabs are hidden only when the gate is active, `[tabs.aptitudes] hideOriginalButton`
  is on, and our Aptitudes tab is active (turning our tab off brings JL's back, so there is always a way in). When
  JL's tabs still draw, our row starts 2 slots right on the inventory and JL's screen (`TabBar.reservedSlots`).
- Phase 3: Aptitudes uses `close_to: mod`: JL's inventory-sized screen already closes to the game on Esc, after
  resetting its own state.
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
   `[tabs.aptitudes]` section (show + hide JL's own tabs). **Built 2026-12-12; the dev client logs "Just Leveling
   mixin enabled" and `active: 4 tabs [...]; JL tabs absorbed: yes`. User-tested: works. Follow-ups (cursor, tab
   join, return to previous tab) user-tested: all work. Committed.**
4. **Polish:** scrolling (arrows + wheel), `tabOrder` check, tooltips, README. (No creative handling: out of scope.)
   **Built 2026-12-12: recipe-book arrows at the bar ends when tabs don't fit (5 visible on the inventory), wheel
   scrolling, selected tab scrolled into view per screen, sprite columns by position, unknown `tabOrder` ids logged.
   Dev test pack `run\resourcepacks\invtabs-test` (Advancements + 5 fillers = 10 tabs). User-tested: arrows, wheel,
   scroll-into-view work; placement OK. Not tried: carried item on bar clicks, tabOrder typo line.**
5. **More mods:** through the TARGETS.md checklist. **Built 2026-12-12: Traveler's Backpack (`keybind` + `available_when`),
   ParCool (`static_method`), Soulcerer Overview (`keybind`, `frame: none`). Dev client: 7 tabs active, no errors.
   User checked the first run ("looks good") and the new order; then asked for the ParCool Guide icon, no flash on the
   Traveler's Backpack tab, and tooltips over icons: done and user-tested.**
6. **Full-pack follow-ups:** Smooth GUI slide-in on full-screen tabs, Curios screen on the Inventory tab, quiet
   early-load log line. **Done 2026-12-12, user-tested in the dev client (Curios 9.6.1 + Smooth GUI 2.1.0 in `run\mods`).**
7. **Dark theme for modded menus:** hidden built-in resource pack with dark copies of Traveler's Backpack
   (`background_9/11`, `slots`, `tabs`, `tabs_2`, `tanks`, `icons`), Confluence (`container/extra_inventory.png`), JL
   (`container/skill_page_1..3.png`) and Curios (`gui/curios/inventory.png`) textures; made by a repo script mapping
   vanilla greys to the dark pack's (learned from its `container/inventory.png` vs vanilla); detection by selected pack
   name (`Default-Dark-Mode`), re-checked on every reload; JL header text via `Utils.FONT_COLOR` (public static int,
   default `Color(62,62,62)`). The dark pack's text shader only lightens vanilla's label grey. Licence check needed
   before any public release (derived art). **Done 2026-12-12 (DESIGN.md "Dark theme"): 30 textures, including every
   Curios slot icon in the pack (TerraCurio's, bundled in Confluence, was the one the user saw). User-tested in the dev
   client with the dark pack on: works. Full-pack test by the user: works, and turning the dark pack off returns the
   light look. Not tried: `darkTheme = OFF`.**

Next (not started):
- Inventory Profiles Next's "≡" button above the inventory panel's top-left corner overlaps the first tab (user: later).
- After updating Traveler's Backpack, Confluence, JL or Curios, rerun `tools/DarkTextures.java` and compare paths.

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
- 2026-12-12: renamed to "MKS Inventory Tabs" (display name only, see Decisions). Added `origin`
  (github.com/maplenet2/mks-inventory-tabs) and `dist/` to `.gitignore`.
- 2026-12-12: the user installed the phase 7 jar in the instance: works as intended, and turning the dark pack off
  brings the light menus back. The user considers the mod ready to push; the repo has no remote yet.
- 2026-12-12: phase 6 committed (43f42d3). Phase 7: learned the dark pack's rule (grey × 0.4) from vanilla container
  textures; `tools/DarkTextures.java` (options keep/white/dark, nested jars `outer!inner`) with side-by-side previews
  checked for every file; `DarkTheme` pack via `AddPackFindersEvent` (required, TOP, hidden; `openFull` decides per
  load); config `darkTheme`/`darkThemePacks`; JL `Utils.FONT_COLOR`. Dev `run\resourcepacks` gained the dark pack
  (enabled in `run\options.txt`). User test 1: menus dark, but Curios ring slots still light. Darkened Curios' and the
  pack's slot icons (scan of `data/*/curios/slots`): no change. A temporary debug listener showed our pack does win
  for `curios:textures/slot/*`; the rings were TerraCurio's `terra_curio:slot/accessory` (jar inside Confluence's
  jar, missed by the scan). Added it; rescanned all bundled jars (only one). User-tested: works. Committed.
- 2026-12-12: phase 6. Full-pack test by the user (phase 5 jar in the instance): loaded fine. The client log's only
  invtabs ERROR was "no 'inventory' tab definition" from NeoForge's early resource load (no tab files yet); now a
  debug line and no summary line. The log's critical MixinTransformerError is ironsable's (known pack issue). Added
  `compat/SmoothGuiCompat` (Smooth GUI 2.1.0 checked with javap: `ScreenMixin` wraps `render` in `renderWithTooltip`;
  `SmoothGui.displacement` public static float) and the translation in `TabEvents.onRenderPost`; Curios' screen in
  `inventory.json`. Researched the dark theme (see phase 7). Dev `run\mods` gained smoothgui 2.1.0 (+ the pack's
  `smoothgui.json`). User-tested: row slides with Aptitudes, tabs present and working on the Curios screen. Committed.
- 2026-12-12: phase 5 follow-ups from the user: ParCool icon → `parcool:parcool_guide`; keybind `close_screen: false`
  (Traveler's Backpack, no world flash during the server round trip); widget `press_anywhere` (Confluence, verified
  its button only sends `OpenMenuPacketC2S`); cursor hold continues while `ReturnToTab.awaitingScreen()`; tooltip z+500
  (item icons drew over it on non-container screens). User-tested: guide icon, no flash, tooltip in front. Committed.
- 2026-12-12: phase 4 committed (258d005). Phase 5: researched the candidates in the modlist (keys from each jar's
  lang file); the user chose Traveler's Backpack plus ParCool and Soulcerer Overview. Added `StaticCall`, the
  `static_method` action, `available_when` (`TabCondition`, per-tick cache, fail-open), greyed/hidden display with
  `[tabs.<id>] whenUnavailable`, frame `none` and `skip_if`, icon `tint`/`background`, ReturnToTab following a new
  screen of the same tab. All three jars checked with javap (TB 10.1.42, ParCool 4.0.2.0, Confluence 1.2.13). Dev
  `run\mods` gained ParCool and Traveler's Backpack; the test-tab pack is off in `run\options.txt`.
- 2026-12-12: phase 3 committed (9d98fdc). Phase 4: scrolling in `TabBar` (arrows = vanilla `recipe_book/page_*`
  sprites, `MouseScrolled.Pre`, scroll kept per session and clamped, selected tab scrolled into view on each new screen),
  clicks anywhere on a bar with arrows are consumed, sprite column by position (corner sprites only flush with the
  panel corners), `tabOrder` unknown ids in the startup line, README order section. User-tested in the dev client: works (carried-item click and tabOrder typo not tried).
  User keeps the default tab order.
- 2026-12-12: phase 3 user test: works (4 tabs, JL's own tabs gone). Follow-ups from the user: (1)+(3) the cursor
  jumped to the middle on Inventory → Aptitudes and Confluence → Inventory: `CursorKeeper` + `MouseHandlerMixin`
  (HEAD cancel on `grabMouse()` while holding; checked against MouseHandler/Minecraft.setScreen 21.1.267). (2) the
  Aptitudes panel didn't join its tab: `frame.joins_tab`. (4) Esc on a full-screen menu goes back to the tab it was
  opened from: `ReturnToInventory` became `ReturnToTab`, config `fullScreenMenusCloseTo` (enum, TranslatableEnum names).
  Also fixed the hideOriginalButton comments (Aptitudes applies at once). User-tested in the dev client: all four work.
- 2026-12-12: phase 3. `screen` action (public no-arg constructor via MethodHandle), Aptitudes tab, `[tabs.aptitudes]`
  config, `JustLevelingGate` + `InvTabsMixinPlugin` + `JustLevelingDrawTabsMixin` (static HEAD cancels on
  `DrawTabs.render` / `mouseClicked`, descriptors checked on the 1.2.9 jar), JL declared optional in mods.toml.
  Dev client with JL + Atlas + Confluence: mixin enabled, 4 tabs active, JL tabs absorbed: yes. In-game test pending.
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
