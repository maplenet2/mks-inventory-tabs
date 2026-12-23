# MKS Inventory Tabs - design

The implementation spec. NOTES.md has the status and decisions; TARGETS.md has the per-mod research.
Every class and method name below was checked against `_reference\neoforge-21.1.234-sources` or the target mod's
source/jar on 2026-12-12. Recheck against the decompiled 21.1.267 sources in `build\moddev\artifacts` once the mod builds.

## Goals and constraints
- **No required dependencies.** It never compiles against a target mod. Target mods are found by `ModList.isLoaded`
  and by class name strings.
- **Client only.** `@Mod(value = InventoryTabs.MOD_ID, dist = Dist.CLIENT)`. All mixins go in the `client` array.
- **Compatibility first.** Prefer NeoForge events over mixins. Only two mixins touch vanilla classes, and both are
  `@Accessor`s that change no behaviour. One optional `@Inject` mixin targets Just Leveling, gated on its exact version.
- **Performance.** Screens without tabs cost one cached class lookup per event. Nothing is allocated per frame, and
  the tab list is rebuilt only on resource reload or config change.

## Tab definitions (data)
One JSON file per tab, at `assets/<namespace>/invtabs/tabs/<id>.json`, loaded through the client ResourceManager
(`RegisterClientReloadListenersEvent`, mod bus). Built-in tabs ship in our jar under the `invtabs` namespace.
Resource packs (and KubeJS client assets) can add tabs, or replace a built-in one by using the same path.

| Field | Type | Meaning |
| --- | --- | --- |
| `id` | string | Unique id, used in config (`[tabs.<id>]`, `tabOrder`). Defaults to the file name. |
| `requires_mod` | string or list | The tab exists only if all these mod ids are loaded. Omit for always-on tabs. |
| `title` | string | Translation key for the tooltip. Default `invtabs.tab.<id>`, from our lang file. |
| `icon` | object | Exactly one of `{"item": "ns:id"}`, `{"sprite": "ns:path"}` (GUI atlas sprite) or `{"texture": "ns:path.png", "size": 16}`. Texture icons also take `"tint": "#RRGGBB"` (multiplies the texture colour) and `"background": "#RRGGBB"` (a square behind the icon with a soft half-transparent 1 px edge; not used by the built-in tabs any more). A built-in `{"player_head": true}` for the Inventory tab. |
| `order` | int | Default position (default 1000); lower comes first. `tabOrder` in config overrides it. |
| `open` | object | How to open the menu; see "Open actions". |
| `screens` | list of class names | While one of these screens is open, this tab is the selected one and the bar is drawn on it. Matched with `isInstance` on the class and its superclasses, looked up by name (never loaded eagerly). |
| `close_to` | `auto` \| `game` \| `inventory` \| `mod` | Where closing the tab's screen leads; see "Closing". Default `auto`: `game` for inventory-like (container) screens, `inventory` for full-screen menus. |
| `available_when` | object | Optional. `{"method": "pkg.Class.method", "args": ["player"], "hint": "translation.key"}`: a public static `boolean` method (via `StaticCall`, no compile dependency). While it returns false the tab is greyed out (dimmed, hint as a grey second tooltip line, clicks do nothing) or hidden, per `[tabs.<id>] whenUnavailable`. Cached once per client tick; if the call throws, the tab counts as available (logged once). A missing method skips the tab with the reason in the startup line. Never applied to the selected tab. Used by Traveler's Backpack (`AttachmentUtils.isWearingBackpack`). |
| `frame` | `"none"`, `{ "width": w, "height": h }` or `{ "methods": [x, y, width, height] }` | For non-container screens. `"none"`: the screen fills the window (Confluence's Soul Overview), so the bar is never drawn on it; the tab still opens it and the close rules still apply. Object forms also take `"skip_if": "method"`: a public no-arg `boolean` method on the screen; while it returns true the bar is not drawn (ParCool's `isFullscreen`). Either a centred panel of a fixed size, or the names of four public no-arg `int` methods on the screen. The methods are called through `MethodHandle`s cached per screen class, which follows the mod's own layout (Antique Atlas full-screen). Default: centred 176×166. Optional `"joins_tab": true` (either form): the screen draws a vanilla-style panel there, so the selected tab overlaps its top edge by 4 px and joins it, as on the inventory (Aptitudes). Default false: every tab stops at the panel edge (right for the Atlas book). Container screens use their real `leftPos/topPos/imageWidth`. |

Built-in files (the order the user chose on 2026-12-23: Inventory 0, Traveler's Backpack 10, Antique Atlas 20, Aptitudes 30, FTB Quests 40, Confluence 50, ParCool 60, Soulcerer Overview 70, FTB Teams 80). `ftbquests.json` and `ftbteams.json` are described in TARGETS.md:

```jsonc
// inventory.json
{ "id": "inventory", "title": "container.inventory", "icon": { "player_head": true }, "order": 0,
  "open": { "type": "inventory" }, "screens": ["net.minecraft.client.gui.screens.inventory.InventoryScreen"] }

// aptitudes.json  (Just Leveling Fork)
{ "id": "aptitudes", "requires_mod": "justlevelingfork", "title": "screen.aptitude.title",
  "icon": { "item": "justlevelingfork:leveling_book" }, "order": 30,
  "open": { "type": "screen", "class": "com.seniors.justlevelingfork.client.screen.JustLevelingScreen" },
  "screens": ["com.seniors.justlevelingfork.client.screen.JustLevelingScreen"],
  "close_to": "mod", "frame": { "width": 176, "height": 166, "joins_tab": true } }

// antique_atlas.json
{ "id": "antique_atlas", "requires_mod": "antique_atlas", "title": "invtabs.tab.antique_atlas",
  "icon": { "texture": "antique_atlas:textures/item/atlas.png", "size": 16 }, "order": 20,
  "open": { "type": "keybind", "key": "key.antique_atlas.open" },
  "screens": ["folk.sisby.antique_atlas.gui.AtlasScreen"],
  "frame": { "methods": ["getGuiX", "getGuiY", "getWidth", "getHeight"] } }

// confluence.json
{ "id": "confluence", "requires_mod": "confluence", "title": "invtabs.tab.confluence",
  "icon": { "sprite": "confluence:widget/extra_inventory_button" }, "order": 50,
  "open": { "type": "widget", "sprite": "confluence:widget/extra_inventory_button", "hide_original": true, "press_anywhere": true },
  "screens": ["org.confluence.mod.client.gui.container.ExtraInventoryScreen"] }

// confluence_soulcerer.json  (Confluence's Soul Overview: fills the window, so no bar on it)
{ "id": "confluence_soulcerer", "requires_mod": "confluence", "title": "key.confluence.soulcerer.overview",
  "icon": { "item": "confluence:soulcerer_emblem" }, "order": 70,
  "open": { "type": "keybind", "key": "key.confluence.soulcerer.overview" },
  "screens": ["org.confluence.mod.client.gui.container.soulcerer.SoulOverviewScreen"], "frame": "none" }

// parcool.json
{ "id": "parcool", "requires_mod": "parcool", "title": "invtabs.tab.parcool",
  "icon": { "item": "parcool:parcool_guide" }, "order": 60,
  "open": { "type": "static_method", "method": "com.alrex.parcool.client.gui.GuiHelper.openSkillTreeGui", "args": ["player"] },
  "screens": ["com.alrex.parcool.client.gui.screen.ParCoolTabletScreen"],
  "frame": { "width": 256, "height": 160, "skip_if": "isFullscreen" } }

// travelersbackpack.json
{ "id": "travelersbackpack", "requires_mod": "travelersbackpack", "title": "invtabs.tab.travelersbackpack",
  "icon": { "item": "travelersbackpack:standard" }, "order": 10,
  "open": { "type": "keybind", "key": "key.travelersbackpack.inventory", "close_screen": false },
  "screens": ["com.tiviacz.travelersbackpack.client.screens.AbstractBackpackScreen"],
  "available_when": { "method": "com.tiviacz.travelersbackpack.capability.AttachmentUtils.isWearingBackpack",
                      "args": ["player"], "hint": "invtabs.tab.travelersbackpack.unavailable" } }
```
(Confluence's screen is a container screen, so `close_to: auto` means GAME. Esc closes to the game even though
Confluence's own `onClose()` would reopen the inventory.)

The Inventory tab is always first. It cannot be disabled, but the whole mod can (`enabled = false`).

## Open actions
Every action starts on the client thread from a tab click. Each one plays `SoundEvents.UI_BUTTON_CLICK`.

### `keybind` - press the mod's key
`"close_screen": false` (Traveler's Backpack): don't close the current screen first. For mods that read the key with a
screen open and open their menu through the server: the current screen stays until the server's menu replaces it,
instead of the world showing for the round trip (the "flash" the user saw, 2026-12-12). Only safe for server-opened
menus, since the server's `openMenu` closes the current container; a client-only screen would leave it open.

1. Resolve `key` against `Minecraft.options.keyMappings` by `KeyMapping.getName()`. Cache the result per tab;
   invalidate it on reload. If the key is not found, hide the tab and log one warning.
2. If a screen is open, call `screen.onClose()` (the same path as Esc). For container screens this sends the
   container-close packet, so it doesn't desync the server's crafting grid. Many mods open their menu only when
   `screen == null` (Antique Atlas does).
3. `((KeyMappingAccessor) mapping).invtabs$setClickCount(clickCount + 1)`. The owning mod's own
   `while (KEY.consumeClick())` loop in its tick handler then opens the menu, exactly as if the player had pressed the key.
4. Fallback: if `mc.screen` is still `null` two client ticks later, reopen `InventoryScreen`. The menu refused to open,
   for example Atlas with `requireItem` and no atlas in hand.

Limitation: mods that react in `InputEvent.Key` or poll `isDown()` instead of using `consumeClick()` need a
`screen` or `widget` action. TARGETS.md records which kind each target is.

### `widget` - press the button the mod already adds
`"press_anywhere": true` (Confluence): from a screen without the button, press the button captured last time
(`WidgetCapture.lastFound`) instead of opening the inventory first, so the inventory doesn't flash in between. Only for
buttons whose press doesn't use their screen: Confluence's sends `OpenMenuPacketC2S` with `player.containerMenu`'s
carried item, and the server's `openMenu` closes the current container. If nothing was captured yet (the inventory
hasn't been opened with the bar), the normal path runs.

JSON: `{ "type": "widget", "sprite": "ns:path" | "message": "<translation key>", "hide_original": true, "on": [screen class names] }`.
`on` lists the screens the button lives on; the default is `InventoryScreen`.
1. `WidgetCapture.onInitPost`: `ScreenEvent.Init.Post` at `EventPriority.LOWEST`, after the target mod's own listener.
   It runs on every (re)init of a screen that shows our bar. Screens without a bar (the creative inventory) keep their
   buttons.
2. For each widget tab hosted by this screen, scan `event.getListenersList()` for an `AbstractButton` that matches:
   - an `ImageButton` whose `((ImageButtonAccessor) b).invtabs$getSprites().enabled()` equals `sprite`, or
   - a button whose `getMessage().getContents()` is `TranslatableContents` with key `message`.
3. Keep the button (only for the current screen, through a `WeakReference`). If `hide_original` and
   the tab's `hideOriginalButton` config (falling back to the JSON) is on, call `event.removeListener(button)` after the scan, because the list is the live `children`.
   The button then stops rendering and taking clicks, and the target mod's later `visible`/`setPosition` changes do
   nothing. (Confluence's `InventoryScreenMixin` changes both when the recipe book toggles.)
4. On a tab click, call `button.onPress()`. Confluence's press handler takes care of the carried stack itself and sends
   its own packet. On a screen without the button (e.g. the Atlas), when `on` includes `InventoryScreen`: open the
   inventory first, which captures the button during its init, then press it.
5. If a hosting screen has no matching button (the mod turned it off), the tab is hidden on that screen only
   (`WidgetCapture.visibleOn`).

### `screen` - construct the mod's screen
JSON: `{ "type": "screen", "class": "<fully qualified Screen subclass>" }`.
`Class.forName(name, false, OpenAction.class.getClassLoader())` (the game-layer loader sees every mod) →
`MethodHandles.publicLookup().findConstructor(cls, methodType(void.class))`, resolved once, at the first rebuild.
If the class is missing, isn't a `Screen`, or has no public no-arg constructor, the tab is skipped with the reason in
the startup line. On click: create the screen, then `Screens.closeAll` (Esc path, so container menus close properly),
then `setScreen`. If the constructor throws, log it and stay on the current screen.

### `static_method` - call the mod's own "open" method
`{"type": "static_method", "method": "pkg.Class.method", "args": ["player"]}` (`args` is `[]` or `["player"]`).
For mods whose key can't be pressed through `KeyMapping.clickCount` because they read it their own way (ParCool
reads `ParCoolKeyBinds.Input.state().isJustPressed()`), but whose key handler calls a public static method. Found
once by name with `Class.getMethods()` (public, static, matching parameters), then called through a cached
`MethodHandle` (`StaticCall.java`, shared with `available_when`). A missing method skips the tab with the reason. On
click: `Screens.closeAll`, `ReturnToTab.expect(tab, true)` (before the call, since the screen opens during it; the
fallback reopens the inventory if nothing opens), then the call. Exceptions are logged.

`"close_screen": false` (FTB Teams): the method only asks the server, and the screen opens when the answer arrives. The
current screen stays until then, with no time limit (`ReturnToTab.expectOver`). FTB's screens then try to reopen that same
screen object when they close; for a container screen its menu is already closed, so `onOpening` cancels that one opening
and the normal return to the previous tab runs instead.

Tabs that share a screen class (`ftbquests`, `ftbteams`: both `ScreenWrapper`) are told apart by the tab that was
clicked (`TabRegistry.isScreenOf`), not by `tabFor`.

### `inventory` - the built-in Inventory tab
`Screens.openInventory`: if the current screen is another container screen, call `onClose()`, the Esc path. Its own
close logic handles the cursor stack, and Confluence's reopens the inventory by itself. Then, like the vanilla
inventory key: `player.sendOpenInventory()` when `gameMode.isServerControlledInventory()` (riding), otherwise
`setScreen(new InventoryScreen(player))`.

## Closing (`close_to`, `CloseTo.java`)
User rule (2026-12-12): a menu that looks like the inventory closes to the game, like Esc in the inventory. A
full-screen menu goes back to the tab it was opened from (second rule, 2026-12-12; the inventory if that fails). `auto` turns that into: container screen → `game`, other screen → `inventory`.

| Rule | Behaviour |
| --- | --- |
| `game` | `ScreenEvent.KeyPressed.Pre` with Esc (and `shouldCloseOnEsc()`) on the tab's screen is cancelled. A container screen then closes with `player.closeContainer()` (the vanilla container close, skipping the mod's `onClose()` override); any other screen with `setScreen(null)`. This applies however the screen was opened. Never applied to the inventory tab itself. The inventory key (E) keeps the mod's behaviour (Confluence: back to the inventory). |
| `inventory` | Return to the previous tab, below. Only when a tab opened the screen. The global `fullScreenMenusCloseTo` picks the previous tab (default), always the inventory, or the game. (The value is still called `inventory`: the inventory is where it always ends up if the previous tab fails.) |
| `mod` | Nothing; the mod's own close behaviour. |

### Return to the previous tab (`ReturnToTab.java`)
- A tab click runs through `ReturnToTab.run(mc, tab, from)`, where `from` is the tab of the screen the player is on.
  The action calls `ReturnToTab.expect(tab, fallback)`, which records `from` as the return tab.
- `ScreenEvent.Opening`: when the new screen matches that tab's `screens` and the rule resolves to `inventory` for
  that screen, remember the screen instance. Otherwise, and when any other screen opens, disarm.
- `ScreenEvent.Closing` on the remembered instance sets `pending` (only a close to "no screen" gets here: a close to
  another screen fires Opening first, which disarms).
- `ClientTickEvent.Post`, if `pending`, `mc.screen == null` and the player is alive: run the return tab's action
  again (with no `from`, so closing that one goes to the inventory). If the return tab is the inventory or missing,
  the setting is not `PREVIOUS_TAB`, or the action throws, open the inventory. If the action opens nothing at once,
  a 3-tick fallback opens the inventory unless a screen opens first.
- Example: Aptitudes → Atlas tab → Esc → Aptitudes. Confluence → Atlas → Esc → Confluence (the widget action opens
  the inventory and presses the hidden tree button; the inventory shows for the server round trip).
- If the menu opens another screen of the same tab (ParCool: skill tree → settings), the remembered screen follows it,
  so Esc from there still returns.
- While a tab still waits for its screen (`awaitingScreen()`: e.g. the server is opening the backpack), the cursor
  hold doesn't end at the tick end; the server may close the current container (close packet, then open packet).
- Opening a menu with the mod's own key never arms this, so pressing M in the world still closes to the game.

### Keeping the cursor still (`CursorKeeper.java`, `MouseHandlerMixin`)
Vanilla moves the cursor to the middle of the window whenever the game passes through "no screen":
`setScreen(null)` calls `MouseHandler.grabMouse()` (centres and hides it) and the next `setScreen(screen)` calls
`releaseMouse()` (centred again). A direct screen-to-screen switch keeps it. Many actions close the current screen
first (Atlas only opens with no screen open; container menus must close properly), so:
- `ReturnToTab.run` and a pending return call `CursorKeeper.hold()`.
- `MouseHandlerMixin` (vanilla, client) cancels `grabMouse()` at HEAD while holding. The mouse is never grabbed,
  so the later `releaseMouse()` does nothing and the cursor stays where it was.
- The hold ends at the end of the first client tick with a screen open. If none opens within 10 ticks, the skipped
  `grabMouse()` runs then, so the game never stays without a screen and with a free cursor. Esc-to-game
  (`close_to: game`) cancels any hold first.

## Rendering and layout
Coordinates follow vanilla `CreativeModeInventoryScreen.renderTabButton` / `getTabX`: 26×32 tabs, 27 px apart,
`y = topPos - 28`.

| Thing | Value |
| --- | --- |
| Anchor (container screens) | `screen.getGuiLeft()`, `getGuiTop()`, `getXSize()`. Read every frame, so the recipe-book shift (`leftPos` +77) is followed automatically. |
| Anchor (other screens) | the tab's `frame`: a fixed size centred, or the screen's own bounds methods |
| Unselected tab | sprite `minecraft:container/creative_inventory/tab_top_unselected_{1..7}` (by column), drawn with the sub-region blit `blitSprite(sprite, 26, 32, 0, 0, x, y, 26, 28)` so it stops at the panel edge |
| Selected tab | `tab_top_selected_{1..7}`, full 26×32, so it overlaps the panel by 4 px and merges with it (container screens, and frames with `joins_tab`); otherwise cut at 28 px like the others |
| Icon | 16×16 at `(x + 5, y + 9)` (selected) / `(x + 5, y + 10)` (unselected) |
| Hover | the tooltip shows `title` (`guiGraphics.renderTooltip(font, text, mx, my)`), drawn at z+500 so it is in front of item icons (on non-container screens the row is at z+300 and items add 250) |
| Skip the bar | when `top < 28` (no room above the panel, e.g. Atlas full-screen); the creative inventory never matches a tab, so it gets no bar (survival-only by design) |

Using vanilla sprites means the pack's GUI resource pack (the dark theme in the screenshots) restyles the tabs for free.

Hooks (no mixins for drawing or input):
- **Container screens:** draw everything in `ContainerScreenEvent.Render.Background`. It fires after `renderBg`
  (the panel) and before widgets, slots, items and tooltips (`AbstractContainerScreen.render`). Note:
  `ScreenEvent.BackgroundRendered` does **not** fire for container screens, because
  `AbstractContainerScreen.renderBackground` overrides `Screen.renderBackground` without calling super.
- **Other screens:** draw the whole row in `ScreenEvent.Render.Post` at z+300 (on top of the screen). Our tooltip is drawn in `Render.Post` on all screens.
  `Render.Post` runs after `Screen.render`, outside Smooth GUI's slide-in translation, so the row is translated by
  `SmoothGuiCompat.offsetY()` (Smooth GUI's public `displacement`, 0 without the mod) to move with the panel.
- **Clicks:** `ScreenEvent.MouseButtonPressed.Pre` on button 0 inside a tab rect → run the action and cancel the event,
  so the screen behind never sees the click.
- **Scroll:** `ScreenEvent.MouseScrolled.Pre` while the mouse is over the bar → shift by one tab and cancel.

### Overflow / scrolling (phase 4, `TabBar`)
- Our part of the bar starts after Just Leveling's own two tabs when those still draw (`reservedSlots`), and ends at the
  panel's right edge. `fit = floor((barWidth + 1) / 27)`, which is 6 on the 176 px inventory.
- If more tabs are shown than fit, the vanilla recipe-book page arrows (`recipe_book/page_backward|forward`, 12×17,
  `_highlighted` on hover) take the two ends of the bar, vertically centred in the 28 px row, and
  `visible = floor((barWidth - 26 + 1) / 27)` tabs (5 on the inventory) are centred between them.
- Clicking an arrow or using the mouse wheel over the bar (either axis; up/left = towards the start) moves the row by
  one tab, with the click sound. An arrow is hidden at its end of the row. With arrows, every left click on the bar
  is cancelled, so a click where an arrow is hidden can't drop the carried item as an outside click.
- `scroll` (index of the first visible tab) is kept for the session, not saved, and clamped on every layout. The first
  layout of each new screen instance scrolls its selected tab into view.
- Sprite columns by position: column 1 only for a tab flush with the panel's left corner, column 7 only for one flush
  with the right corner, the middle sprite (column 2) everywhere else. (Before phase 4 the column was the slot number,
  which would have put the corner sprite mid-row on wide frames such as the Atlas book.)
- Dev test: `run\resourcepacks\invtabs-test` (gitignored, enabled in `run\options.txt`) adds an Advancements tab
  (`keybind key.advancements`, frame 252×140) and five filler tabs (`inventory` action) for 10 tabs in total.

## Just Leveling absorption
- Mixin `mixin/compat/JustLevelingDrawTabsMixin`, `@Pseudo @Mixin(targets = "com.seniors.justlevelingfork.client.gui.DrawTabs")`.
  Descriptors were checked with javap on the installed 1.2.9 jar:
  - `@Inject(method = "render(Lnet/minecraft/client/gui/GuiGraphics;IIIII)V", at = @At("HEAD"), cancellable = true)`
  - `@Inject(method = "mouseClicked(I)V", at = @At("HEAD"), cancellable = true)`
  - Both handlers are static (the targets are static), and cancel while `JustLevelingCompat.hideOwnTabs()`. That is
    read every call, so a config change applies live. Cancelling `render` also stops JL from allocating two screens
    per frame.
- JL calls `DrawTabs.render` from both `MixInventoryScreen.renderBg` and `JustLevelingScreen.render`, so this
  one mixin covers both screens. JL's Wormhole ender-chest button in the same `renderBg` mixin is not touched.
- `compat/JustLevelingGate` (no Minecraft classes, cached): `LoadingModList.get().getModFileById("justlevelingfork")`,
  where the mod's version must be exactly `1.2.9`. Pattern from `mods\_archive\AD-CompPatch` (`AdVersionGate`).
- `mixin/InvTabsMixinPlugin` (the `"plugin"` in `invtabs.mixins.json`): vanilla accessors always apply;
  `compat.JustLeveling*` applies only when the gate is active. It logs `Just Leveling mixin enabled: ...` or
  `... NOT applied: ...` (silent when JL isn't installed), and `Applied JustLevelingDrawTabsMixin to ...` when JL's
  class loads (the first time the inventory draws).
- `compat/JustLevelingCompat.hideOwnTabs()` = gate active && `[tabs.aptitudes] hideOriginalButton` && the aptitudes
  tab is active. If the player turns our Aptitudes tab off, JL's own tabs come back, so there is always a way in.
- `neoforge.mods.toml`: `justlevelingfork` is `type="optional"`, `versionRange="*"`, `ordering="NONE"`, `side="CLIENT"`.
- If JL's tabs still draw (`ownTabsVisible()`: unsupported version, or turned off in config), our row starts 2 slots
  right on `InventoryScreen` and on JL's own screen (`TabBar.reservedSlots`), beside JL's tabs instead of over them.
- Aptitudes uses `close_to: mod`. JL's screen is an inventory-sized panel, and its own Esc already closes to the game
  after resetting its state in `onClose()`, so we leave it alone (it matches the user's rule for inventory-like menus).

## Config (`config/invtabs-client.toml`, `ModConfigSpec`, type CLIENT)
| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch. |
| `tabOrder` | `[]` | Optional explicit order of tab ids; unlisted tabs follow by `order`. The inventory tab is always first. Ids no tab file has (typos) are named in the startup line: `; tabOrder has unknown ids [...]`. |
| `fullScreenMenusCloseTo` | `PREVIOUS_TAB` | Where the `inventory` close rule goes: `PREVIOUS_TAB` (the tab it was opened from; the inventory if that fails), `INVENTORY`, or `GAME`. Replaced the boolean `returnToInventory` (2026-12-12). |
| `darkTheme` | `AUTO` | Dark textures for other mods' menus (see "Dark theme"): `AUTO` (on while a pack from `darkThemePacks` is enabled), `ON`, `OFF`. A change that flips the result reloads resources. |
| `darkThemePacks` | `["Default-Dark-Mode"]` | `AUTO` turns the theme on when an enabled resource pack's id contains one of these (ignoring case). |
| `[tabs.<id>] showTab` | `true` | Per tab: show it (when its mod is installed). |
| `[tabs.<id>] hideOriginalButton` | `true` | Only for tabs that replace something: `confluence` (the tree button) and `aptitudes` (Just Leveling's own Inventory/Aptitudes tabs). |
| `[tabs.<id>] whenUnavailable` | `GREYED_OUT` | Only for tabs with `available_when` (`travelersbackpack`): `GREYED_OUT` (dimmed, with a hint) or `HIDDEN` (not shown until available; the tabs after it shift). User decision 2026-12-12: greyed out by default. |

Per-mod settings (user decision 2026-12-12) instead of global lists. NeoForge builds the config layout when the mod
is constructed, before tab JSON loads, so each **built-in** tab needs one `tab(b, id, name, replacedButton)` line in
`TabsConfig`. Tabs added by resource packs have no section; their JSON (`hide_original`) decides.
Creative mode is out of scope (user, 2026-12-12): the mod is for survival, so there is no `showInCreative`.

`ModConfigEvent.Loading/Reloading` rebuilds the tab list. `hideOriginalButton` applies at the next inventory init.

## Dark theme for other mods' menus (phase 7, `client/DarkTheme.java`)
The pack's "Default Dark Mode" GUI pack (2025.5.0) misses several menus: its Traveler's Backpack and Curios files use
paths those mods no longer have, and it has nothing for Confluence, Just Leveling or TerraCurio. Its text shader only
lightens vanilla's label grey (`0x404040` → `0xAAAAAA`).

- **Textures:** dark copies live in `src/main/resources/resourcepacks/dark_menus/assets/...`, made by
  `tools/DarkTextures.java` from the installed jars, listed in `tools/dark-textures.txt` (30 files: Traveler's Backpack
  screen textures, Confluence `extra_inventory`, JL `skill_page_1..3`, Curios panel, and every Curios slot icon in the
  pack, including TerraCurio's inside Confluence's jar). Run from the mod folder:
  `java tools/DarkTextures.java C:/Users/admin/curseforge/minecraft/Instances/MKS4/mods`.
- **Rule:** learned by comparing vanilla container textures with the dark pack's copies: every grey × 0.4
  (`C6C6C6`→`4F4F4F`, `8B8B8B`→`383838`, `FFFFFF`→`666666`, `555555`→`222222`, `373737`→`161616`). Near-greys (channels
  within 12) the same; coloured and transparent pixels kept. Per-file rectangles: `keep=` unchanged, `white=` near-whites
  stay (button glyphs), `dark=` greys below `0x80` stay (parts that were already dark: JL stat buttons, Curios scrollbar).
  Check new files with a side-by-side preview before shipping.
- **Pack:** `AddPackFindersEvent` (client resources) adds `mod/invtabs:dark_menus`: required, `Pack.Position.TOP`,
  `hidden()` (not in the Resource Packs menu). Its `ResourcesSupplier.openFull` runs on every resource load
  (`PackRepository.openAllSelected`, after the new selection is set) and returns the real `PathPackResources` when the
  theme is on, an empty `PackResources` when off. So toggling the dark pack in the menu switches ours too. Verified in
  dev: our pack is last in the "Reloading ResourceManager" list, and `getResourceStack`/`listResources` for a slot icon
  resolve to it (atlas sprites are found by listing).
- **Detection:** `darkTheme` = ON/OFF, or AUTO: any `getSelectedIds()` entry containing a `darkThemePacks` name. Logged
  once per change: `[MKS Inventory Tabs] dark theme for mod menus: on (darkTheme = AUTO, pack file/... enabled)`.
- **Just Leveling text:** `com.seniors.justlevelingfork.client.core.Utils.FONT_COLOR` is a public static non-final int
  (`Color(62,62,62)`), read at draw time. Set to `0xFFAAAAAA` while the theme is on, restored when off, on the next
  `ScreenEvent.Opening` (so JL's class isn't loaded mid-reload). No mixin.
- **Licence:** the dark files are derived from those mods' art. Fine for MKS4; check each licence before any public release.

## Code layout
```
maplenet2/invtabs/
  InventoryTabs.java            @Mod(dist = CLIENT): config + config screen, reload listener, game-bus listeners
  config/TabsConfig.java        ModConfigSpec; one tab(...) line per built-in tab ([tabs.<id>])
  tab/TabDefinition.java        record, parsed from JSON with GsonHelper
  tab/TabIcon.java              item | sprite | texture | player_head, cached
  tab/OpenAction.java           sealed: Inventory, Keybind, Widget, ScreenAction
  tab/CloseTo.java              close_to rule: auto | game | inventory | mod
  tab/Frame.java                panel bounds for non-container screens: none, fixed or by method names; skip_if
  tab/StaticCall.java           a public static method found by name (static_method action, available_when)
  tab/TabCondition.java         available_when: per-tick cached check + hint
  tab/TabRegistry.java          reload listener (Loader), ModList/config filtering, sorting, screen class → tab cache,
                                startup log line
  client/TabBar.java            layout, drawing, hit testing (no per-frame allocation)
  client/TabEvents.java         game-bus listeners: Init.Post, render, mouse, Esc, Opening/Closing, tick
  client/WidgetCapture.java     finds/hides the buttons widget tabs press
  client/ReturnToTab.java       runs tab actions; return-to-previous-tab on close + "nothing opened" fallback
  client/CursorKeeper.java      keeps the cursor still while a tab switch passes through "no screen"
  client/Screens.java           close/open helpers that follow the vanilla key paths
  client/DarkTheme.java         hidden dark_menus pack (on/off per resource load), JL font colour
tools/DarkTextures.java + dark-textures.txt   generates resources/resourcepacks/dark_menus from the installed jars
  compat/JustLevelingGate.java  exact-version gate (no Minecraft classes; used by the mixin plugin)
  compat/JustLevelingCompat.java runtime: hide JL's tabs? describe for the log line
  compat/SmoothGuiCompat.java   Smooth GUI's slide-in offset (reflection, optional) for rows drawn in Render.Post
  mixin/KeyMappingAccessor.java     @Accessor("clickCount") get+set   (vanilla, client)
  mixin/ImageButtonAccessor.java    @Accessor("sprites")              (vanilla, client)
  mixin/MouseHandlerMixin.java      HEAD cancel on grabMouse() while CursorKeeper holds (vanilla, client)
  mixin/InvTabsMixinPlugin.java     applies compat.JustLeveling* only on the supported JL version
  mixin/compat/JustLevelingDrawTabsMixin.java
resources/assets/invtabs/invtabs/tabs/*.json, lang/en_us.json, invtabs.mixins.json
```
Scrolling (phase 4) lives in `TabBar` (layout, arrows, hit tests) and `TabEvents` (arrow clicks, `MouseScrolled.Pre`).

## Startup log line
`[MKS Inventory Tabs] active: 4 tabs [inventory, aptitudes, antique_atlas, confluence]; JL tabs absorbed: yes`
It is logged after the first resource load. It lists the tabs that survived the mod and config filters, plus a
`skipped: [...]` list with reasons.

## Test checklist
1. The log line is present. `tools\triage.ps1` shows no mixin apply errors for `invtabs`.
2. E: the bar shows Inventory selected, then Aptitudes, Antique Atlas and Confluence. JL's own tabs and Confluence's tree are gone.
3. Click Atlas: the map opens. Esc → back to the inventory. From Aptitudes or Confluence: Esc → back to that tab. M while the map is open → back to the inventory. M in the world → closes to the game.
4. Click Confluence: its extra inventory opens with the bar shown and Confluence selected. Esc / the Inventory tab → back. The cursor item is not lost.
5. Click Aptitudes: the JL screen opens with our bar, the selected tab joined to the panel. The Inventory tab goes back.
5b. Every tab switch keeps the mouse cursor where it was (no jump to the middle of the window).
6. Toggle the recipe book: the bar follows the panel.
7. Add test tabs until there are more than 6 (copy JSON with fake ids, no `requires_mod`): the arrows and mouse wheel scroll, and the selected tab stays visible.
8. `[tabs.antique_atlas] showTab = false`: the Atlas tab disappears without a restart (config reload).
8b. Esc on Confluence's screen closes to the game; Esc on the Atlas map (opened from a tab) returns to the tab it was opened from.
9. Creative mode (out of scope): no bar, and Confluence's tree stays visible there.
10. GUI scale 1-4 and a small window: no overlap with JEI's side panels.
11. Dedicated server: the jar on the server does nothing and doesn't crash (`dist = CLIENT`).
12. Traveler's Backpack: without a worn backpack the tab is dimmed, its tooltip adds the grey hint, and a click does nothing; with one worn it opens the backpack (bar on top), Esc → game. `whenUnavailable = "HIDDEN"`: the tab is gone until a backpack is worn.
13. ParCool: the tab opens the skill tree with the bar above the tablet; settings from inside the tablet keep the tab selected; Esc → back to the previous tab; fullscreen tablet → no bar.
14. Soulcerer Overview: the tab opens it (no bar on it); Esc → back to the previous tab.
15. Curios: its screen shows the row with Inventory selected; every tab works from it.
16. Smooth GUI: the row slides in together with the Aptitudes panel.
17. Dark theme (Default Dark Mode on): Traveler's Backpack (each tier, settings), Confluence's extra inventory,
    Aptitudes (all pages; header text light grey), Curios' panel and every empty Curios slot icon are dark.
    Turning the dark pack off in Resource Packs brings back the light textures and JL's dark text; `darkTheme = OFF`
    does the same and reloads resources.
