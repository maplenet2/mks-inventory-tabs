# Inventory Tabs - target mods

One section per mod that has (or will get) a tab: how its menu opens and the evidence for it.
Always check against the **installed** version: search `D:\Claude\MKS4\tools\modlist.txt`. If a `_reference`
clone has a different version, check the jar with `javap` (see "Adding a new mod").

## Summary
| Tab id | Mod id | Installed (2026-12-11) | Action | Active screen class | Status |
| --- | --- | --- | --- | --- | --- |
| `inventory` | minecraft | 1.21.1 | `inventory` | `net.minecraft.client.gui.screens.inventory.InventoryScreen` | done (phase 1) |
| `antique_atlas` | antique_atlas | 2.1.1+1.21-neoforge | `keybind` `key.antique_atlas.open` | `folk.sisby.antique_atlas.gui.AtlasScreen` | done (phase 1) |
| `confluence` | confluence | 1.2.13 | `widget` sprite `confluence:widget/extra_inventory_button` | `org.confluence.mod.client.gui.container.ExtraInventoryScreen` | done (phase 2) |
| `aptitudes` | justlevelingfork | 1.2.9 | `screen` + DrawTabs mixin (gated 1.2.9) | `com.seniors.justlevelingfork.client.screen.JustLevelingScreen` | done (phase 3), user-tested |

---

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

## Adding a new mod (checklist)
1. **Version:** search `tools\modlist.txt` for the mod id. Note the exact version, and whether it's client (C) or both (CS).
2. **Source:** use `_reference\<mod>` if its version matches. If it doesn't, clone the matching tag, or extract the
   classes from the jar in the instance's `mods\` (`jar xf` into the scratchpad) and read them with `javap -p -c`.
3. **Find how the menu opens**, and pick the action:
   - A KeyMapping consumed with `consumeClick()` in a tick handler → `keybind` (note the mapping name).
   - A button the mod adds to the inventory → `widget` (note the sprite id or message key; check whether the mod's
     own code later changes `visible` or the position).
   - A public no-arg `Screen` → `screen`.
   - Anything else (it needs a server packet, an item in hand, or a key read in `InputEvent.Key`): write it down here
     and decide whether to add a new action type (for example `command`).
4. **Find the screen class** shown while the menu is open (for `screens`), and whether it is an `AbstractContainerScreen`
   (if not, note its panel size for `frame`).
5. **Check what happens on close.** The default `close_to: auto` gives Esc → game for inventory-like (container)
   screens and → inventory for full-screen menus. Set `game`, `inventory` or `mod` only if that's wrong for this mod.
6. **Pick an icon** from the jar: an item id, a GUI sprite, or a texture under `assets/`. Anything at the jar root
   can't be used.
7. Add `src/main/resources/assets/invtabs/invtabs/tabs/<id>.json` and its `invtabs.tab.<id>` lang key, plus a
   `tab(b, id, name, replacedButton)` line in `TabsConfig` with `invtabs.configuration.tab.<id>` lang. Add a section
   in this file.
8. Test with the DESIGN.md checklist items that apply. Update the Summary table.

## Candidates to look at later (none checked yet)
From `tools\modlist.txt` on 2026-12-11. Check how each one opens before adding it.
| Mod id | Version | Why it might fit |
| --- | --- | --- |
| travelersbackpack | 10.1.42 | Opening the worn backpack is likely bound to a key |
| curios | 9.6.1+1.21.1 | Adds its own button to the inventory (`widget`) |
| accessories | 1.1.0-beta.54+1.21.1 | Adds its own button/screen next to the inventory |
| immersive_worldmap | 0.2.0 | A world map; check whether it has a key or a screen |
| irons_spellbooks | 1.21.1-3.16.4 | Check for a spellbook/inscription screen that opens without a block |
| patchouli | 1.21.1-93 | Guide books need the item; probably a `command`- or item-based action |
