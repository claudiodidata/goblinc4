# Goblin C4 - Hytale Plugin

- Goblin C4 - official - (https://www.curseforge.com/hytale/mods/goblin-c4)
- Donates - (https://ko-fi.com/didata)

A Hytale server plugin that adds a craftable, stick-to-anywhere C4 charge with
a 5-second fuse and an 8×8×8 destruction radius.

> ⚠️ **Experimental / unmaintained.** This project is not feature-complete and
> is no longer under active development. It's released here for free so the
> community can use it, fork it, or continue building on it. Check the
> "Known issues" section below before relying on it in a live server.

## Features

- Sticks to any of the 5 surrounding faces (floor, walls, ceiling) and rotates
  with the player's facing direction
- Press **F** to arm it — detonates after a 5-second fuse
- **8×8×8 destruction radius** (512 blocks) with correct per-block drops,
  including full tree felling (trunks, branches, leaves)
- Floating blocks (grass, plants, mushrooms, flowers) collapse realistically
  after the blast
- Linear falloff player damage (50 HP at the center → 0 HP at 5+ blocks away),
  flagged as environmental damage (no PvP death penalty)
- Craftable at the **Alchemy Bench > Alchemy Bombs**: 1 Empty Potion + 2 Iron
  Bar + 5 Boom Powder + 1 Popberry Bomb, 2s craft time

## Requirements

- Java 17
- A Hytale server matching `ServerVersion` in
  [assets/manifest.json](assets/manifest.json) (`2026.03.26-89796e57b`)
- `libs/HytaleServer.jar` present locally (not committed — provide your own
  copy from your server install to compile)

## Building

```bash
./gradlew build
```

The plugin jar is produced at `build/libs/goblinc4-1.0.0.jar`.

## Installing

Copy the built jar into your Hytale server's plugins/mods directory and
restart the server.

## Project structure

```
src/main/java/com/goblinc4/
├── GoblinC4Plugin.java          # plugin entry point
├── GoblinC4Manager.java         # pure countdown/state logic
├── GameGoblinC4Manager.java     # world integration (sound, particles, explosion)
├── BlockPos.java                # immutable key for active bomb map
├── block/GoblinC4BlockEntity.java
├── explosion/ExplosionHandler.java
└── systems/
    ├── GoblinC4PlaceSystem.java  # PlaceBlockEvent → registers the bomb
    ├── GoblinC4UseSystem.java    # UseBlockEvent.Pre → arms the countdown
    └── GoblinC4BreakSystem.java  # BreakBlockEvent → cancels countdown
```

## Known issues

- Placeholder sound files/IDs — beep and explosion audio may not play correctly
- No custom particle systems yet (spark, fire, smoke, debris)
- Bedrock is not yet immune to the explosion

## Contributing

Forks, issues, and pull requests are welcome — there's no active maintainer,
but community contributions and continuations are very much encouraged.

## License

[MIT](LICENSE) — do whatever you want with it, just keep the copyright notice.

## Support

If this project was useful to you and you'd like to support the original
author, a donation link is available on the project's CurseForge page.
Completely optional — the mod stays free either way.
