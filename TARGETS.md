# MKS Inventory Tabs - target mods

One section per mod that has (or will get) a tab: how its menu opens and the evidence for it.
Always check against the **installed** version: search `D:\Claude\MKS4\tools\modlist.txt`. If a `_reference`
clone has a different version, check the jar with `javap` (see "Adding a new mod").

## Summary
| Tab id | Mod id | Installed (2026-12-11) | Action | Active screen class | Status |
| --- | --- | --- | --- | --- | --- |
| `inventory` | minecraft | 1.21.1 | `inventory` | `net.minecraft.client.gui.screens.inventory.InventoryScreen`, `top.theillusivec4.curios.client.gui.CuriosScreen` | done (phase 1; Curios screen phase 6, user-tested) |
| `antique_atlas` | antique_atlas | 2.1.1+1.21-neoforge | `keybind` `key.antique_atlas.open` | `folk.sisby.antique_atlas.gui.AtlasScreen` | done (phase 1) |
| `confluence` | confluence | 1.2.13 | `widget` sprite `confluence:widget/extra_inventory_button` | `org.confluence.mod.client.gui.container.ExtraInventoryScreen` | done (phase 2) |
| `aptitudes` | justlevelingfork | 1.2.9 | `screen` + DrawTabs mixin (gated 1.2.9) | `com.seniors.justlevelingfork.client.screen.JustLevelingScreen` | done (phase 3), user-tested |
| `travelersbackpack` | travelersbackpack | 10.1.42 | `keybind` `key.travelersbackpack.inventory` + `available_when` `AttachmentUtils.isWearingBackpack` | `com.tiviacz.travelersbackpack.client.screens.AbstractBackpackScreen` | done (phase 5), user-tested |
| `parcool` | parcool | 4.0.2.0 | `static_method` `GuiHelper.openSkillTreeGui(player)` | `com.alrex.parcool.client.gui.screen.ParCoolTabletScreen` | done (phase 5), user-tested |
| `confluence_soulcerer` | confluence | 1.2.13 | `keybind` `key.confluence.soulcerer.overview` | `org.confluence.mod.client.gui.container.soulcerer.SoulOverviewScreen` (frame `none`) | done (phase 5), user-tested |
| `ftbquests` | ftbquests | 2101.1.42 (2026-12-23) | `static_method` `ClientQuestFile.openGui()` | `dev.ftb.mods.ftblibrary.ui.ScreenWrapper` (frame `none`) | done (1.1.0), user-tested |
| `ftbteams` | ftbteams | 2101.1.12 (2026-12-23) | `static_method` `OpenGUIMessage.sendToServer()`, `close_screen: false` | `dev.ftb.mods.ftblibrary.ui.ScreenWrapper` (frame `none`) | done (1.2.0), user-tested |

---

## FTB Quests 2101.1.42 (FTB Library 2101.1.41)
- **Source:** the installed jars, decompiled (`jar-find.ps1 -Mod ftbquests -Class ClientQuestFile -Decompile`).
- **How it opens:** `dev.ftb.mods.ftbquests.client.ClientQuestFile.openGui()`, public static, no arguments. The key
  `key.ftbquests.quests` has no default binding and calls the same method. It opens nothing (a toast instead) while
  quests are disabled or locked; our 3-tick fallback then reopens the inventory.
- **Screen:** `BaseScreen.openGui()` sets `new ScreenWrapper(this)`. **Every** FTB window (Teams, Library config, item
  pickers) is a `ScreenWrapper`, so they all count as this tab's screen. Harmless with `frame: none` (no bar on them).
- **Closing:** `BaseScreen.closeGui(true)` first closes to "no screen", then sets the previous screen if there is one. A
  sub-window therefore fires Closing before the quest book opens again: `ReturnToTab.onOpening` clears `pending`.
- **Icon:** item `ftbquests:book`. Title reuses FTB's `sidebar_button.ftbquests.quests` ("Quests").
- FTB's own Quests button is hidden by the pack config `config\ftblibrary-client.snbt` (`configs\MKS4-config`), not by us.

## FTB Teams 2101.1.12 (FTB Library 2101.1.41)
- **How it opens:** `dev.ftb.mods.ftbteams.net.OpenGUIMessage.sendToServer()`, public static, no arguments. The server
  answers with `OpenMyTeamGUIMessage`, which runs `FTBTeamsClient.openMyTeamGui(...)` on the client. The key
  `key.ftbteams.open_gui` has no default binding and sends the same message.
- **Screen:** `MyTeamScreen` in a `ScreenWrapper`, 80% of the window. `new BaseScreen()` remembers the open screen as its
  previous screen, hence `close_screen: false` handling (DESIGN.md, `static_method`).
- **Icon:** `ftbteams:textures/teams.png` (16×16). Title: FTB's `sidebar_button.ftbteams.my_team` ("My Team").
- FTB's own button is hidden by the same pack config.

## Antique Atlas 2.1.1+1.21-neoforge
- **Source:** `_reference\antique-atlas-neoforge`, tag `v2.1.1+1.21-neoforge` + 1 CI commit, so it matches the jar.
  Its library Surveyor is in `_reference\surveyor-neoforge`.
- **How it opens:** `AntiqueAtlasKeybindings.ATLAS_KEYMAPPING = new KeyMapping("key.antique_atlas.open", KEYSYM, 77 /*M*/, ...)`.
  `onClientTick` (`ClientTickEvent.Post`) runs `while (ATLAS_KEYMAPPING.consumeClick()) AntiqueAtlas.openAtlasScreen();`.
- **Quirk:** `openAtlasScreen()` returns `null` and does nothing unless `Minecraft.getInstance().screen == null`, and,
  when `requireItem = true`, unless the player holds an atlas. So the tab must close the inventory before pressing
  the key, and fall back to reopening the inventory if nothing opened.
- **Closing:** `AtlasScreen.keyPressed` closes on the same key (`onClose()` → `setScreen(null)` in
  `gui\core\Component.closeChild`). Esc closes too. Our return-to-inventory hooks `ScreenEvent.Closing`.
- **Screen:** `AtlasScreen extends gui.core.Component extends Screen` (not a container screen). Book 310×218
  (`AtlasRenderer.DEFAULT_BOOK_WIDTH/HEIGHT`), or 90% of the window when `fullscreen = true`.
- **Pack config:** `config\antique-atlas.toml` has `fullscreen = true` and `requireItem = false`. Full-screen leaves no
  room above the book, so the bar is skipped on this screen (see NOTES Decisions).
- **Icon:** the atlas item texture `assets/antique_atlas/textures/item/atlas.png` (16×16; the item is a renamed book with a model override, so it is drawn as a texture) → `{"texture": "antique_atlas:textures/item/atlas.png", "size": 16}`. The mod logo `icon.png` (48×48) was the first choice; the user preferred the item.

## Confluence: Otherworld 1.2.13
- **Source:** `_reference\confluence` is **1.3.0** (newer). Verified against the installed jar
  `ConfluenceOtherworld-neoforge-1.2.13-1.21.1-261123.jar` with `javap -p -c` on `ExtraInventoryScreen.class`.
  The same methods and the same calls are there.
- **How it opens:** `GameClientEvents.screen$Init$Post` (`ScreenEvent.Init.Post`) adds
  `ExtraInventoryScreen.getExtraInventoryButton(screen, isInventoryScreen)` to `InventoryScreen` and
  `CreativeModeInventoryScreen`. It is an `ImageButton` 16×16 at `(guiLeft - 16 + offsetX, guiTop + 2 + offsetY)` with
  `WidgetSprites(confluence:widget/extra_inventory_button, ..._highlighted)`. Its press takes the carried stack off
  the cursor and sends `OpenMenuPacketC2S(EXTRA_INVENTORY, stack)`. The server opens `ExtraInventoryMenu`.
- **Quirk:** `InventoryScreenMixin` keeps the button in `confluence$extraButton` and sets `visible = !recipeBookVisible`
  and its x on `init` and on recipe-book toggle. Setting `visible = false` would not last, so we
  `removeListener` it instead.
- **Closing:** `ExtraInventoryScreen.onClose()` opens `new InventoryScreen(player)` and sends Curios'
  `CPacketOpenVanilla(stack)`. It doesn't override `keyPressed`, so Esc reaches that `onClose()`. The user wants Esc
  to close to the game, as in the inventory. `close_to: auto` resolves to GAME for this container screen, and our
  `ScreenEvent.KeyPressed.Pre` handler calls `player.closeContainer()` instead. E (the inventory key) keeps
  Confluence's own behaviour: back to the inventory.
- **Config of its own:** `extraInventoryButtonOffsetX/Y` in Confluence's client config. The button moves, but its
  sprite stays the same, so our matcher still finds it.
- **Icon:** the GUI sprite `confluence:widget/extra_inventory_button` (the tree). The mod logo `1.2.0.png` sits at the
  jar root, outside `assets/`, so it can't be loaded as a resource.

## Just Leveling Fork 1.2.9
- **Source:** `_reference\JustLeveling-Fork` at `ba1dc93` "Sync 1.2.9 release metadata", which matches the jar.
- **No tab library.** Tabs are `client.gui.DrawTabs`: a static `ArrayList<Tabs>` rebuilt **every frame** with
  `new InventoryScreen(player)` and `new JustLevelingScreen()`, drawn from `textures/gui/container/tabs.png` at
  `x = (screenW - 176)/2 + i*27 + recipeOffset`, `y = (screenH - 166)/2 - 28`.
  It is called from `mixin.MixInventoryScreen` (`@Inject renderBg TAIL`) and from `JustLevelingScreen.render`.
  The click is latched in `DrawTabs.mouseClicked(int)` and fired during the next render.
- **Signatures for our mixin:** `public static void render(GuiGraphics, int, int, int, int, int)` and
  `public static void mouseClicked(int)`.
- **How it opens:** no keybind. `new JustLevelingScreen()` (public no-arg constructor) → `setScreen`.
- **Leave alone:** the Wormhole ender-chest button in `MixInventoryScreen.renderBg` (a skill feature).
- **Verified on the jar** (javap, 2026-12-12): `DrawTabs.render (Lnet/minecraft/client/gui/GuiGraphics;IIIII)V` and
  `mouseClicked (I)V`, both public static; `JustLevelingScreen` extends `Screen` and has a public no-arg constructor;
  `neoforge.mods.toml` version string is exactly `1.2.9`.
- **Closing:** `JustLevelingScreen.onClose()` resets its page/search state, calls `DrawTabs.onClose()`, then
  `super.onClose()` (to the game). It is a 176x166 inventory-sized panel, so the tab uses `close_to: mod`.
- **Dev client needs:** architectury 13.0.12, YACL 3.8.2, cloth-config 15.0.140 (copied into `run\mods`).
- **Icon:** item `justlevelingfork:leveling_book` (`RegistryItems.LEVELING_BOOK`).
- **Dependencies (not ours):** architectury, YACL, cloth-config. They are needed only to run JL in the dev client.

---

## Traveler's Backpack 10.1.42
- **Source:** no `_reference` clone; checked the installed jar with `javap -p -c`.
- **How it opens:** `ModClientEventHandler.OPEN_BACKPACK = new KeyMapping("key.travelersbackpack.inventory", 66 /*B*/, ...)`.
  `NeoForgeClientEventHandler.clientTickEvent` (`ClientTickEvent.Pre`): if `AttachmentUtils.isWearingBackpack(player)`,
  `OPEN_BACKPACK.consumeClick()` sends `ServerboundActionTagPacket` and the server opens the backpack menu. No
  screen check, but the tab closes the current screen first anyway (keybind action).
- **Worn check:** `public static boolean AttachmentUtils.isWearingBackpack(Player)`. The mod calls it on the client
  itself, so the worn state is synced. Used as the tab's `available_when` (greyed out or hidden while no backpack is
  worn; user decision 2026-12-12, greyed out by default).
- **Screens:** `BackpackScreen` and `BackpackSettingsScreen`, both `AbstractBackpackScreen` → `AbstractContainerScreen`,
  so `close_to: auto` = Esc to the game. A backpack opened from the hand or a placed block also shows the bar with
  this tab selected.
- **No flash:** the tab uses `"close_screen": false`, so the current screen stays until the server opens the backpack.
- **Not touched:** its worn-backpack icon on the inventory (`showBackpackIconInInventory = true` in the pack's
  `travelersbackpack-client.toml`) is a different feature (`renderBackpackIcon` / `hideBackpackIcon`).
- **Icon:** item `travelersbackpack:standard`.

## ParCool! 4.0.2.0
- **Source:** no `_reference` clone; checked the installed jar with `javap -p -c`.
- **How it opens:** key `key.parcool.open_setting_skilltree`, but ParCool reads it through its own
  `ParCoolKeyBinds.Input.state().isJustPressed()` in `InputHandler.onTick` (`ClientTickEvent.Pre`), not through
  `consumeClick`, so the `keybind` action can't press it. The handler calls `GuiHelper.openSkillTreeGui(Player)` when
  the server config `enable_skill_tree_ui` is true (it is in the pack), else `GuiHelper.openSettingGui(Player)`.
  Both are `public static`, so the tab uses the new `static_method` action on `openSkillTreeGui`.
- **Screens:** `ParCoolSkillTreeScreen`, `ParCoolSettingScreen` and `ParCoolGuideScreen` all extend
  `ParCoolTabletScreen` (a plain `Screen`), so `screens` names the base class. `init()` centres a 256×160 tablet
  (`(width - 256) / 2`, `(height - 160) / 2`), so `frame` is fixed 256×160. Fullscreen mode (`public boolean
  isFullscreen()`) fills the window: `skip_if: isFullscreen`. Full-screen → `close_to: auto` = back to the previous tab.
  Moving between its own screens (skill tree ↔ settings) keeps the return target (`ReturnToTab` follows a new screen of
  the same tab).
- **Icon:** item `parcool:parcool_guide` (user decision 2026-12-12). The Climb Up skill icon was tried first
  (`textures/parcool_actions/climb_up.png`, white figure on transparent, then on a white square) and rejected.

## Confluence Soulcerer Overview (Confluence 1.2.13)
- **Source:** `_reference\confluence` is 1.3.0 (screen in `client.gui.container`); in the 1.2.13 jar it is
  `org.confluence.mod.client.gui.container.soulcerer.SoulOverviewScreen`, public no-arg constructor.
- **How it opens:** `ClientSoulHandler` loops `ModKeyBindings.SOUL_OVERVIEW.get().consumeClick()` (key
  `key.confluence.soulcerer.overview`, "Soulcerer Overview") and sets `new SoulOverviewScreen()`. The `keybind` action
  is used rather than `screen`, so Confluence's own checks (soul skills enabled) still apply.
- **Layout:** widgets are placed from the window edges (`width`, `height`) and it has its own navigation tabs, so it
  fills the window: `frame: none` (no bar on it). Non-container → Esc returns to the previous tab.
- **Icon:** item `confluence:soulcerer_emblem`. Title reuses Confluence's key name `key.confluence.soulcerer.overview`.

## Adding a new mod (checklist)
1. **Version:** search `tools\modlist.txt` for the mod id. Note the exact version, and whether it's client (C) or both (CS).
2. **Source:** use `_reference\<mod>` if its version matches. If it doesn't, clone the matching tag, or extract the
   classes from the jar in the instance's `mods\` (`jar xf` into the scratchpad) and read them with `javap -p -c`.
3. **Find how the menu opens**, and pick the action:
   - A KeyMapping consumed with `consumeClick()` in a tick handler → `keybind` (note the mapping name).
   - A button the mod adds to the inventory → `widget` (note the sprite id or message key; check whether the mod's
     own code later changes `visible` or the position).
   - A public no-arg `Screen` → `screen`.
   - A public static "open" method the key handler calls (when the key isn't read with `consumeClick`) → `static_method`.
   - Only usable sometimes (needs something worn or held) and the mod has a public static boolean check →
     `available_when` (and the `whenUnavailable` config option: pass the 5th argument to `tab(...)`).
   - Anything else (it needs a server packet, an item in hand, or a key read in `InputEvent.Key`): write it down here
     and decide whether to add a new action type (for example `command`).
4. **Find the screen class** shown while the menu is open (for `screens`), and whether it is an `AbstractContainerScreen`
   (if not, note its panel size for `frame`).
5. **Check what happens on close.** The default `close_to: auto` gives Esc → game for inventory-like (container)
   screens and → inventory for full-screen menus. Set `game`, `inventory` or `mod` only if that's wrong for this mod.
6. **Pick an icon** from the jar: an item id, a GUI sprite, or a texture under `assets/`. Anything at the jar root
   can't be used.
7. Add `src/main/resources/assets/invtabs/invtabs/tabs/<id>.json` and its `invtabs.tab.<id>` lang key, plus a
   `tab(b, id, name, hideComment, unavailableWhen)` line in `TabsConfig` with `invtabs.configuration.tab.<id>` lang. Add a section
   in this file.
8. Test with the DESIGN.md checklist items that apply. Update the Summary table.

## Curios 9.6.1+1.21.1 (part of the Inventory tab, phase 6)
- **User decision:** no tab of its own. Curios' screen is the inventory with a slot panel on the left, so it is listed in
  `inventory.json` `screens`: the row shows on it with Inventory selected (a missing class name is harmless).
- **Screen:** `top.theillusivec4.curios.client.gui.CuriosScreen extends EffectRenderingInventoryScreen<CuriosContainer>`
  (server menu, opened by Curios' own button in the inventory). `leftPos`/`imageWidth` are the main 176 px panel; the slot
  panel (`panelWidth`) is drawn left of `leftPos`, so our row sits above the main panel only. Recipe book shifts `leftPos` as usual.
- **Its buttons:** `CuriosButton` at `getGuiLeft() + xOffset - 2, height/2 + yOffset - 2` (config `buttonCorner =
  TOP_LEFT`: 26, -75 → inside the panel by the player preview); `CosmeticButton` at the slot panel's top, above it;
  `PageButton`s and `RenderButton`s inside the slot panel. None overlap the tab row.
- **Not Curios:** in the pack a small "≡" button sits just above the main panel's top-left corner, where the
  Inventory tab is drawn. It is **Inventory Profiles Next**'s (user, 2026-12-12). Left alone for now; revisit later.
- **Textures:** `curios:textures/gui/curios/inventory.png` (slot panel, page/render buttons). The dark pack ships
  `curios:textures/gui/inventory.png`, the pre-9.x path, so it no longer applies (phase 7 dark theme).
- **Slot icons:** blocks-atlas sprites from `textures/slot/` (Curios' `assets/minecraft/atlases/blocks.json`,
  `directory` source), all `555555`. Icons in the pack (data `*/curios/slots/*.json`, scanned 2026-12-12, including
  bundled jars): Curios' 11, Iron's `curios:slot/spellbook_slot`, Cataclysm `item/empty_{ring,talisman,waist}_slot`,
  Ammo Box, Ace's `slot/sheath`, and **TerraCurio 1.3.3** (bundled in Confluence's jar) `terra_curio:slot/accessory` for
  its 6 "accessory" slots: the rings shown in Confluence's left panel and the Curios panel.
- **Known limit (accepted by the user):** Curios → another tab → Esc returns to the plain inventory, because the Inventory
  tab's action opens `InventoryScreen`.

## Smooth GUI 2.1.0+mc1.21 (compat, phase 6)
- Slides screens in by wrapping `Screen.render` inside `renderWithTooltip` (`ScreenMixin.wrapScreenRender`,
  MixinExtras `@WrapOperation`) with `pose.translate(0, -SmoothGui.displacement, 0)`. `SmoothGui.onRender(screen)` sets
  the public static `displacement` at the start of every screen render (0 when the screen isn't animated:
  `enableAnimation`, `shouldAnimateScreen`).
- The pack's `config\smoothgui.json` has `defaultOnlyInventories: false`, so non-container screens (Aptitudes) animate.
  Our row on those screens is drawn in `ScreenEvent.Render.Post`, outside the translation, so it stayed still.
  `compat/SmoothGuiCompat` reads `displacement` (public static getter by reflection, resolved once) and
  `TabEvents.onRenderPost` translates the row by the same offset. Container screens draw the row inside `render`.

## Candidates (checked 2026-12-12; the user chose only Traveler's Backpack for now)
Keys checked in each jar's lang file. Not suitable: Iron's spell wheel and Traveler's Toolbelt (hold-to-use radials),
Spice of Life: Carrot Edition (food book needs the item), Waystones (needs a waystone), MineColonies (block menus),
TACZ (needs a gun).
| Mod id | Version | Why it might fit |
| --- | --- | --- |
| minecraft | 1.21.1 | Advancements: `keybind key.advancements`, frame 252×140 (proven by the dev test pack) |
| curios | 9.6.1+1.21.1 | Done differently in phase 6: its screen is part of the Inventory tab (see above) |
| accessories | 1.1.0-beta.54+1.21.1 | Key `accessories.key.open_accessories_screen` and its own inventory button |
| immersive_worldmap | 0.2.0 | Key `key.immersive_worldmap.open_lod_viewer`; overlaps Antique Atlas |
| emotecraft | 2.4.12 | Key `key.emotecraft.fastchoose` opens a full-screen emote wheel; may feel odd as a tab |
