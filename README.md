# MKS Inventory Tabs

Puts other mods' menus and buttons into tabs above the player inventory.

Made by maplenet2 exclusively for the MKS modpacks. It is unlisted: it ships only inside those packs.

> **Status:** finished for MKS4: Inventory, Quests, Traveler's Backpack, Confluence, Antique Atlas, Aptitudes, ParCool Skill Tree,
> Soulcerer Overview and My Team tabs, with scrolling, Curios and Smooth GUI support, and dark menus with the dark GUI pack. See `NOTES.md`.

- Minecraft 1.21.1, NeoForge 21.1.x
- Side: **client only**. Players install it; servers don't need it, and it does nothing on a server.
- Dependencies: none. Supported mods are found automatically when they are installed.

## What it does

Open your inventory (E) and a row of tabs appears along the top:

| Tab | Shown when | Opens |
| --- | --- | --- |
| Inventory | always | the normal inventory. Curios' screen counts as part of it, so the row shows there too |
| Quests | FTB Quests is installed | the quest book. It fills the screen, so the tab row isn't shown on it; Esc takes you back |
| My Team | FTB Teams is installed | your FTB team. The tab row isn't shown on it; Esc takes you back |
| Traveler's Backpack | Traveler's Backpack is installed | the backpack on your back. Greyed out (or hidden, see below) while you aren't wearing one |
| Confluence | Confluence: Otherworld is installed | the extra inventory (replaces the small tree button) |
| Antique Atlas | Antique Atlas is installed | the map, the same as pressing M (atlas item icon) |
| Aptitudes | Just Leveling Fork is installed | the Aptitudes screen (replaces Just Leveling's own tabs) |
| ParCool Skill Tree | ParCool! is installed | ParCool's skill tree (ParCool Guide icon) |
| Soulcerer Overview | Confluence: Otherworld is installed | Confluence's Soulcerer Overview (Soulcerer Emblem icon). It fills the screen, so the tab row isn't shown on it; Esc takes you back |

- Esc works like the inventory's for menus that look like the inventory, and goes back to the tab you came from
  in full-screen menus. See "Closing menus" below.
- Switching tabs keeps the mouse cursor where it is.
- When there are too many tabs, arrows appear at the ends of the row, and the mouse wheel over the row scrolls it.
  The tab of the menu you're in is always scrolled into view when the menu opens.
- The tabs use the vanilla creative-tab textures, so GUI resource packs restyle them.
- With Smooth GUI installed, the row slides in together with the menu's panel.
- More mods can be added with a small JSON file, from this mod or a resource pack (see `DESIGN.md`).

## Turning tabs off

Edit `config/invtabs-client.toml`. Each mod has its own section. You can also change these in game: Mods →
MKS Inventory Tabs → Config.

```toml
[tabs.aptitudes]
    showTab = true
    # keep Just Leveling's own Inventory/Aptitudes tabs (our row moves over to make room)
    hideOriginalButton = false

[tabs.antique_atlas]
    # hide the Antique Atlas tab
    showTab = false

[tabs.confluence]
    showTab = true
    # keep Confluence's tree button as well as the tab
    hideOriginalButton = false

[tabs.travelersbackpack]
    showTab = true
    # GREYED_OUT (default) = dimmed with a hint while no backpack is worn; HIDDEN = only shown while you wear one
    whenUnavailable = "HIDDEN"
```

## Changing the order

List tab ids in `tabOrder`. Tabs you don't list follow in their usual order, and the Inventory tab is always first.
A misspelt id is reported in the log line (see "Checking that it works").

```toml
tabOrder = ["antique_atlas", "aptitudes"]
```

The ids are `inventory`, `travelersbackpack`, `antique_atlas`, `aptitudes`, `ftbquests`, `confluence`, `parcool`,
`confluence_soulcerer` and `ftbteams` (that is the default order).

## Closing menus

- Menus that look like the inventory (Confluence's) close to the game with Esc, just like the inventory does.
- Full-screen menus opened from a tab (the Antique Atlas map) go back with Esc to the tab you opened them from:
  open the map from Aptitudes, and Esc takes you back to Aptitudes. If that tab can't reopen, you land in the
  inventory. Change it with `fullScreenMenusCloseTo`:

```toml
# PREVIOUS_TAB (default), INVENTORY (always the inventory) or GAME (close to the game)
fullScreenMenusCloseTo = "PREVIOUS_TAB"
```

## Dark theme for mod menus

With the "Default Dark Mode" resource pack enabled, some mod menus stay light because the pack doesn't cover them.
This mod adds dark versions for Traveler's Backpack, Confluence's extra inventory, Aptitudes (including its header
text) and Curios (panel and slot icons). They switch on and off with the dark pack by themselves, and the extra pack
doesn't show in the Resource Packs menu. To force it:

```toml
# AUTO (default: on while a pack named below is enabled), ON or OFF
darkTheme = "AUTO"
darkThemePacks = ["Default-Dark-Mode"]
```

## Checking that it works

- Search `latest.log` for `[MKS Inventory Tabs] active:`. The line lists the tabs that are active, and why any were skipped.
- `[MKS Inventory Tabs] dark theme for mod menus: on|off (...)` says whether the dark textures are in use and why.
- In game, press E and click each tab. Esc on the map takes you back to the tab you opened it from; Esc on
  Confluence's menu closes it. The cursor stays put when you switch tabs.

## Building

JDK 21 and an internet connection the first time. No Gradle install needed.

```
gradlew.bat build
```

The jar is created at `build\libs\invtabs-neoforge-1.21.1-1.2.0.jar`. To release a new version, change
`mod_version` in `gradle.properties`.

## License

MIT. See `LICENSE`.
