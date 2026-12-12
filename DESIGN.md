# Inventory Tabs - design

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
| `id` | string | Unique id, used in config (`disabledTabs`, `tabOrder`). Defaults to the file name. |
| `requires_mod` | string or list | The tab exists only if all these mod ids are loaded. Omit for always-on tabs. |
| `title` | string | Translation key for the tooltip. Default `invtabs.tab.<id>`, from our lang file. |
| `icon` | object | Exactly one of `{"item": "ns:id"}`, `{"sprite": "ns:path"}` (GUI atlas sprite) or `{"texture": "ns:path.png", "size": 16}`. A built-in `{"player_head": true}` for the Inventory tab. |
| `order` | int | Default position (default 1000); lower comes first. `tabOrder` in config overrides it. |
| `open` | object | How to open the menu; see "Open actions". |
| `screens` | list of class names | While one of these screens is open, this tab is the selected one and the bar is drawn on it. Matched with `isInstance` on the class and its superclasses, looked up by name (never loaded eagerly). |
| `return_to_inventory` | bool | Default `true`. Closing a screen this tab opened goes back to the inventory. Ignored when the global config is off. |
| `frame` | `{ "width": w, "height": h }` or `{ "methods": [x, y, width, height] }` | For non-container screens. Either a centred panel of a fixed size, or the names of four public no-arg `int` methods on the screen. The methods are called through `MethodHandle`s cached per screen class, which follows the mod's own layout (Antique Atlas full-screen). Default: centred 176×166. Container screens use their real `leftPos/topPos/imageWidth`. |

Built-in files (phase order):

```jsonc
// inventory.json
{ "id": "inventory", "title": "container.inventory", "icon": { "player_head": true }, "order": 0,
  "open": { "type": "inventory" }, "screens": ["net.minecraft.client.gui.screens.inventory.InventoryScreen"] }

// aptitudes.json  (Just Leveling Fork)
{ "id": "aptitudes", "requires_mod": "justlevelingfork", "title": "screen.aptitude.title",
  "icon": { "item": "justlevelingfork:leveling_book" }, "order": 10,
  "open": { "type": "screen", "class": "com.seniors.justlevelingfork.client.screen.JustLevelingScreen" },
  "screens": ["com.seniors.justlevelingfork.client.screen.JustLevelingScreen"],
  "frame": { "width": 176, "height": 166 } }

// antique_atlas.json
{ "id": "antique_atlas", "requires_mod": "antique_atlas", "title": "invtabs.tab.antique_atlas",
  "icon": { "texture": "antique_atlas:textures/item/atlas.png", "size": 16 }, "order": 20,
  "open": { "type": "keybind", "key": "key.antique_atlas.open" },
  "screens": ["folk.sisby.antique_atlas.gui.AtlasScreen"],
  "frame": { "methods": ["getGuiX", "getGuiY", "getWidth", "getHeight"] } }

// confluence.json
{ "id": "confluence", "requires_mod": "confluence", "title": "invtabs.tab.confluence",
  "icon": { "sprite": "confluence:widget/extra_inventory_button" }, "order": 30,
  "open": { "type": "widget", "sprite": "confluence:widget/extra_inventory_button", "hide_original": true },
  "screens": ["org.confluence.mod.client.gui.container.ExtraInventoryScreen"],
  "return_to_inventory": false }
```
(Confluence's `ExtraInventoryScreen.onClose()` already reopens the inventory, so our return logic stays out of its way.)

The Inventory tab is always first. It cannot be disabled, but the whole mod can (`enabled = false`).

## Open actions
Every action starts on the client thread from a tab click. Each one plays `SoundEvents.UI_BUTTON_CLICK`.

### `keybind` - press the mod's key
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
1. `ScreenEvent.Init.Post` at `EventPriority.LOWEST` (after the target mod's own listener), only on screens where
   that mod adds the button (`InventoryScreen`, and `CreativeModeInventoryScreen` if creative is enabled).
2. Scan `event.getListenersList()` for an `ImageButton` whose `((ImageButtonAccessor) b).invtabs$getSprites().enabled()`
   equals `sprite`. An optional matcher `"message": "<translation key>"` checks a plain button's
   `getMessage().getContents()`.
3. Remember the button in a `WeakHashMap<Screen, Map<tabId, AbstractButton>>`. If `hide_original` and
   `hideReplacedButtons`, call `event.removeListener(button)`. It then stops rendering and taking clicks, and the
   target mod's later `visible`/`setPosition` changes do nothing. (Confluence's `InventoryScreenMixin` changes both
   when the recipe book toggles.)
4. On a tab click, call `button.onPress()`. Confluence's press handler takes care of the carried stack itself and sends
   its own packet.
5. If no matching button is found on this screen, the tab is hidden on this screen only.

### `screen` - construct the mod's screen
`Class.forName(name, false, modClassLoader)` → `MethodHandles.publicLookup().findConstructor(cls, methodType(void.class))`,
cached once per tab. Then `mc.setScreen(handle.invoke())`. Close the current container screen first with `onClose()`
only if it is a container screen, so menus stay in sync. If anything fails, log once and disable the tab for the session.

### `inventory` - the built-in Inventory tab
If the current screen is a container screen, call `onClose()`, then `mc.setScreen(new InventoryScreen(player))`. The
same Confluence-style carried-stack care applies: don't drop the cursor stack. Phase 1 decides whether we carry it
over or let it return to the inventory.

## Return to inventory
- `ReturnToInventory.armed = tab` is set when a tab with `return_to_inventory` runs its action.
- `ScreenEvent.Opening`: when the new screen matches the armed tab's `screens`, remember that screen instance.
  When any other screen opens, disarm.
- `ScreenEvent.Closing` on the remembered instance sets `pending = true`.
- `ClientTickEvent.Post`: if `pending`, `mc.screen == null` and the player is alive, `setScreen(new InventoryScreen(player))`.
  Either way, clear the state.
- Opening a menu with the mod's own key never arms this, so pressing M in the world still closes to the game.

## Rendering and layout
Coordinates follow vanilla `CreativeModeInventoryScreen.renderTabButton` / `getTabX`: 26×32 tabs, 27 px apart,
`y = topPos - 28`.

| Thing | Value |
| --- | --- |
| Anchor (container screens) | `screen.getGuiLeft()`, `getGuiTop()`, `getXSize()`. Read every frame, so the recipe-book shift (`leftPos` +77) is followed automatically. |
| Anchor (other screens) | the tab's `frame`: a fixed size centred, or the screen's own bounds methods |
| Unselected tab | sprite `minecraft:container/creative_inventory/tab_top_unselected_{1..7}` (by column), drawn with the sub-region blit `blitSprite(sprite, 26, 32, 0, 0, x, y, 26, 28)` so it stops at the panel edge |
| Selected tab | `tab_top_selected_{1..7}`, full 26×32, so it overlaps the panel by 4 px and merges with it |
| Icon | 16×16 at `(x + 5, y + 9)` (selected) / `(x + 5, y + 10)` (unselected) |
| Hover | the tooltip shows `title` (`guiGraphics.renderTooltip(font, text, mx, my)`) |
| Skip the bar | when `top < 28` (no room above the panel, e.g. Atlas full-screen), or the screen is creative and `showInCreative = false` |

Using vanilla sprites means the pack's GUI resource pack (the dark theme in the screenshots) restyles the tabs for free.

Hooks (no mixins):
- **Container screens:** draw everything in `ContainerScreenEvent.Render.Background`. It fires after `renderBg`
  (the panel) and before widgets, slots, items and tooltips (`AbstractContainerScreen.render`). Note:
  `ScreenEvent.BackgroundRendered` does **not** fire for container screens, because
  `AbstractContainerScreen.renderBackground` overrides `Screen.renderBackground` without calling super.
- **Other screens:** draw in `ScreenEvent.Render.Post`. Our tooltip is drawn in `Render.Post` on all screens.
- **Clicks:** `ScreenEvent.MouseButtonPressed.Pre` on button 0 inside a tab rect → run the action and cancel the event,
  so the screen behind never sees the click.
- **Scroll:** `ScreenEvent.MouseScrolled.Pre` while the mouse is over the bar → shift by one tab and cancel.

### Overflow / scrolling
- `slots = floor((panelWidth + 1) / 27)`, which is 6 on the 176 px inventory.
- If `tabs > slots`, 10 px ◀ ▶ arrow buttons take the bar ends, and `slots = floor((panelWidth - 22 + 1) / 27)`.
  Clicking an arrow or using the wheel moves `firstVisible` by 1.
- The selected tab is always scrolled into view when a screen opens. `firstVisible` is kept per session, not saved.

## Just Leveling absorption
- Mixin `compat.JustLevelingDrawTabsMixin`, `@Mixin(targets = "com.seniors.justlevelingfork.client.gui.DrawTabs")`:
  - `@Inject(method = "render", at = @At("HEAD"), cancellable = true)` on
    `render(GuiGraphics, int, int, int, int, int)V`, calling `ci.cancel()` while absorption is on (re-read from
    config, so it can be toggled live).
  - `@Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)` on `mouseClicked(I)V` → cancel.
  - Cancelling `render` also stops JL from allocating two screens per frame.
- JL calls `DrawTabs.render` from both `MixInventoryScreen.renderBg` and `JustLevelingScreen.render`, so this
  one mixin covers both screens. JL's Wormhole ender-chest button in the same `renderBg` mixin is not touched.
- `InvTabsMixinPlugin implements IMixinConfigPlugin`, in the style of `mods\_archive\AD-CompPatch` (`AdVersionGate.java` + `mixin\AdCompatMixinPlugin.java`).
  `shouldApplyMixin` returns true for the JL mixin only when `LoadingModList.get().getModFileById("justlevelingfork")`
  reports exactly version `1.2.9`. Otherwise it logs `JL <v> not supported; its own tabs stay visible` and skips it.
- `neoforge.mods.toml`: `justlevelingfork` is `type="optional"`, `versionRange="*"`, `ordering="AFTER"`, `side="CLIENT"`.
- The rest of the mod checks the same gate. If JL's tabs were not absorbed, our bar is offset by 2×27 px on
  `InventoryScreen` to sit beside JL's tabs instead of on top of them (`TabBar.reservedSlots`). Until phase 3 this
  offset applies whenever JL is loaded.

## Config (`config/invtabs-client.toml`, `ModConfigSpec`, type CLIENT)
| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | `true` | Master switch. |
| `disabledTabs` | `[]` | Tab ids to hide, e.g. `["antique_atlas"]`. |
| `tabOrder` | `[]` | Optional explicit order of tab ids; unlisted tabs follow by `order`. |
| `hideReplacedButtons` | `true` | Hide the original buttons of `widget` tabs (Confluence's tree). |
| `returnToInventory` | `true` | Global switch for the per-tab `return_to_inventory`. |
| `showInCreative` | `false` | Draw the bar on the creative inventory (it would collide with creative tabs). |
| `absorbJustLevelingTabs` | `true` | Hide JL's tabs and show Aptitudes in our bar. |

`ModConfigEvent.Loading/Reloading` rebuilds the tab list.

## Code layout (planned)
```
maplenet2/invtabs/
  InventoryTabs.java            @Mod(dist = CLIENT): config, listeners, startup log line
  config/TabsConfig.java        ModConfigSpec
  tab/TabDefinition.java        record + Codec (JSON)
  tab/TabIcon.java              item | sprite | texture | player_head, with a cached render
  tab/OpenAction.java           sealed: Keybind, Widget, Screen, Inventory
  tab/TabRegistry.java          reload listener, ModList/config filtering, sorting, ClassValue screen → tab
  client/TabBar.java            layout, drawing, hit testing, scroll state
  client/TabEvents.java         NeoForge event subscribers (game bus)
  client/WidgetCapture.java     per-screen captured buttons
  client/ReturnToInventory.java
  mixin/KeyMappingAccessor.java     @Accessor("clickCount") get+set   (vanilla, client)
  mixin/ImageButtonAccessor.java    @Accessor("sprites")              (vanilla, client)
  mixin/compat/JustLevelingDrawTabsMixin.java
  mixin/InvTabsMixinPlugin.java
resources/assets/invtabs/invtabs/tabs/*.json, lang/en_us.json
```

## Startup log line
`[Inventory Tabs] active: 4 tabs [inventory, aptitudes, antique_atlas, confluence]; JL tabs absorbed: yes`
It is logged after the first resource load. It lists the tabs that survived the mod and config filters, plus a
`skipped: [...]` list with reasons.

## Test checklist
1. The log line is present. `tools\triage.ps1` shows no mixin apply errors for `invtabs`.
2. E: the bar shows Inventory selected, then Aptitudes, Antique Atlas and Confluence. JL's own tabs and Confluence's tree are gone.
3. Click Atlas: the map opens. Esc → back to the inventory. M while the map is open → back to the inventory. M in the world → closes to the game.
4. Click Confluence: its extra inventory opens with the bar shown and Confluence selected. Esc / the Inventory tab → back. The cursor item is not lost.
5. Click Aptitudes: the JL screen opens with our bar. The Inventory tab goes back.
6. Toggle the recipe book: the bar follows the panel.
7. Add test tabs until there are more than 6 (copy JSON with fake ids, no `requires_mod`): the arrows and mouse wheel scroll, and the selected tab stays visible.
8. `disabledTabs = ["antique_atlas"]`: the Atlas tab disappears without a restart (config reload).
9. Creative mode: no bar by default. Confluence's tree is still hidden or shown as configured.
10. GUI scale 1-4 and a small window: no overlap with JEI's side panels.
11. Dedicated server: the jar on the server does nothing and doesn't crash (`dist = CLIENT`).
