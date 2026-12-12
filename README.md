# Inventory Tabs

Puts other mods' menus and buttons into tabs above the player inventory.

> **Status:** in development. Built so far: the Inventory and Antique Atlas tabs. Aptitudes, Confluence and scrolling are still to come. See `NOTES.md`.

- Minecraft 1.21.1, NeoForge 21.1.x
- Side: **client only**. Players install it; servers don't need it, and it does nothing on a server.
- Dependencies: none. Supported mods are found automatically when they are installed.

## What it does

Open your inventory (E) and a row of tabs appears along the top:

| Tab | Shown when | Opens |
| --- | --- | --- |
| Inventory | always | the normal inventory |
| Aptitudes | Just Leveling Fork is installed | the Aptitudes screen (replaces Just Leveling's own tabs) |
| Antique Atlas | Antique Atlas is installed | the map, the same as pressing M (atlas item icon) |
| Confluence | Confluence: Otherworld is installed | the extra inventory (replaces the small tree button) |

- Closing a menu you opened from a tab (Esc) takes you back to the inventory. Opening it with the mod's own key still
  closes to the game as before.
- When there are too many tabs, arrows appear at the ends of the row, and the mouse wheel over the row scrolls it.
- The tabs use the vanilla creative-tab textures, so GUI resource packs restyle them.
- More mods can be added with a small JSON file, from this mod or a resource pack (see `DESIGN.md`).

## Turning tabs off

Edit `config/invtabs-client.toml`:

Each mod has its own section. You can also change these in game: Mods → Inventory Tabs → Config.

```toml
[tabs.antique_atlas]
    # hide the Antique Atlas tab
    showTab = false

[tabs.confluence]
    showTab = true
    # keep Confluence's tree button as well as the tab
    hideOriginalButton = false
```

## Closing menus

- Menus that look like the inventory (Confluence's) close to the game with Esc, just like the inventory does.
- Full-screen menus opened from a tab (the Antique Atlas map) go back to the inventory with Esc. Set
  `returnToInventory = false` to close them to the game instead.

## Checking that it works

- Search `latest.log` for `[Inventory Tabs] active:`. The line lists the tabs that are active, and why any were skipped.
- In game, press E and click each tab. Esc on the map takes you back to the inventory; Esc on Confluence's menu
  closes it.

## Building

JDK 21 and an internet connection the first time. No Gradle install needed.

```
gradlew.bat build
```

The jar is created at `build\libs\invtabs-neoforge-1.21.1-1.0.0.jar`. To release a new version, change
`mod_version` in `gradle.properties`.

## License

MIT. See `LICENSE`.
