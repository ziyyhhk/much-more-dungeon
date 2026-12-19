# Much More Dungeons — Fabric port for Minecraft 26.1

An unofficial Fabric port of **Much More Dungeons 2.0.1** by NightBeam, targeting Minecraft Java **26.1**.

The mod adds four handcrafted dungeons and six jigsaw labyrinths to world generation. Each has its own loot tables, themed spawners, a named guardian and advancements, and many of their chests carry treasure maps that lead toward the next tier of dungeon.

> This repository is not the original project and is not affiliated with NightBeam. Original mod, assets and design: [MeherBenSalem/Much-More-Dungeons](https://github.com/MeherBenSalem/Much-More-Dungeons) ([Modrinth](https://modrinth.com/mod/much-more-dungeons)), licensed under Apache-2.0.

## Requirements

| | |
|---|---|
| Minecraft | Java Edition 26.1 |
| Mod loader | Fabric Loader 0.18.6 or newer |
| Dependency | Fabric API (built against 0.145.1+26.1) |
| Java | Java 25 |
| Side | Client and server (`environment: "*"`) |

## Download and install

Prebuilt jars come from GitHub Actions:

- **Latest build from `main`:** open the repository's **Actions** tab, select the **Build** workflow run for the commit you want, and download the `muchmoredungeons-fabric` artifact. Unzip it to get `muchmoredungeons-fabric-26.1-2.0.1.jar`.
- **Tagged releases:** pushing a tag starting with `v` (for example `v2.0.1`) also publishes a GitHub Release with the jar attached.

To play, install [Fabric Loader](https://fabricmc.net/use/installer/) for Minecraft 26.1, then put [Fabric API](https://modrinth.com/mod/fabric-api) and the downloaded jar into your `mods/` folder and launch the game with Java 25.

## Features

### Handcrafted dungeons

Placed on reasonably flat, dry ground (4×4 height samples over the footprint), with random rotation.

| Structure ID | Name | Loot tier | Named guardian |
|---|---|---|---|
| `outdoor_villa` | Smuggler's Villa | 1 | Smuggler Chief (vindicator) |
| `tower_dungeon` | Arcane Spire | 2 | Spire Illusionist (illusioner) |
| `dungeon_t2` | Cursed Keep | 3 | Keep Warlord (zombie) |
| `soulfire_crypt` | Soulfire Crypt | 4 | Cinder Warden (wither skeleton) |

### Jigsaw labyrinths

Each labyrinth is assembled from 15 room templates (start, halls, ends, vault, and themed rooms such as library, shrine and storeroom).

| Structure ID | Name | Named guardian |
|---|---|---|
| `catacombs` | Forgotten Catacombs | Bone Warden |
| `deepslate_halls` | Abyssal Halls | Abyssal Knight |
| `frost_vaults` | Rimefrost Vaults | Frost Lich |
| `nether_bastille` | Infernal Bastille | Brute Overseer |
| `overgrown_warrens` | Verdant Warrens | Broodmother |
| `sandstone_tomb` | Sunscorched Tomb | Tomb King |

### Shared content

- **Loot:** a regular chest table and a guarded vault table per structure (`chests/<id>` and `chests/<id>_vault`, 20 tables in total).
- **Spawners and guardians:** themed spawners, and a named, persistent guardian with boosted health, armor, attack and equipment. Labyrinth guardians keep the weapon their template assigns.
- **Treasure maps:** Tier II, III and IV dungeon maps in dungeon and labyrinth chests point to structures of that tier.
- **Advancements:** a root, a discovery and a guardian-slaying advancement for each of the 10 structures, plus "all four dungeons" and "all six labyrinths" goals.

World generation is data-driven. Biomes, structure sets (spacing and separation), template pools, loot tables and advancements live under `src/main/resources/data/muchmoredungeons/` and can be tuned or overridden with a datapack.

## Commands

Operators (permission level 2 / gamemaster) can inspect what a dungeon contains:

```
/muchmoredungeons inspect [pos] [fill]
/muchmoredungeons inspect area <from> <to> [fill]
```

`inspect` searches for structures from this mod at `pos` (or the executor's column when omitted), also checking the columns nearby so a `/locate` result can be inspected. It reports chests by loot table, spawners by mob, living guardians and the vault position. `inspect area` scans an arbitrary box, which is useful after `/place structure`. Adding `fill` rolls the chests' loot first and reports the number of item stacks and treasure maps found.

## Configuration

On first launch the mod writes `config/muchmoredungeons.json` (JSON with comments). It is read once at startup, and changes apply after a restart and only to chunks generated afterwards.

| Key | Default | Effect |
|---|---|---|
| `guardians` | `true` | Spawn the named guardian of each handcrafted dungeon when it generates. |
| `dungeons.<id>.enabled` | `true` | Turn a handcrafted dungeon off entirely; it then cannot generate or be located. |
| `dungeons.<id>.chance` | `1.0` | Share of valid spots (0–1, clamped) that actually get the dungeon; `0.5` halves how many generate. |

`<id>` is one of the four handcrafted dungeons: `outdoor_villa`, `tower_dungeon`, `dungeon_t2`, `soulfire_crypt`. The six labyrinths are plain jigsaw structures and are controlled through their structure sets and biome tags in a datapack, not through this config. A broken config file falls back to defaults and is left untouched.

## Building from source

You need JDK 25 (the build uses a Java 25 toolchain) and network access for the Gradle wrapper, Fabric Loom, Minecraft and Fabric dependencies.

```bash
./gradlew build
```

On Windows use `gradlew.bat build`. The build compiles, runs the JUnit tests (`ConfigTest`, `PlacementTest`) and writes the mod jar to `build/libs/muchmoredungeons-fabric-26.1-2.0.1.jar`. Classifier jars in the same folder (such as `-dev`) are not the release jar. For development runs use `./gradlew runClient` or `./gradlew runServer`.

### Continuous integration

`.github/workflows/build.yml` runs on pushes to `main`, pull requests and manual dispatches. It sets up Temurin JDK 25, runs `./gradlew build` with Gradle caching, and uploads the remapped jar (excluding `-dev`, `-sources` and `-javadoc`) as the `muchmoredungeons-fabric` artifact. Pushes of tags starting with `v` also create a GitHub Release with the jar attached.

## Credits and license

- Original mod, assets and design: **NightBeam** ([Modrinth](https://modrinth.com/mod/much-more-dungeons), [upstream source](https://github.com/MeherBenSalem/Much-More-Dungeons)).
- This is an unofficial Fabric port of version 2.0.1 to Minecraft 26.1 and is not affiliated with NightBeam.
- Licensed under the Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE).
