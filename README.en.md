<h1><img src="assets/brand/icon.png" width="56" height="56" align="absmiddle" alt=""> Chemiera (化工纪元)</h1>

[简体中文](README.md) · **English**

![Chemiera project cover](assets/brand/cover.jpg)

> `main` tracks 4.x. Chemiera changes some Machinera recipes. Before adding it to an existing factory, back up the world and test a copy on the same Minecraft version and loader. Check [affected production lines](docs/LINKAGE.md) and [stored materials](docs/LEGACY.md).

Chemiera (`chera`) is an industrial chemistry add-on for [Machinera](https://github.com/Alexme9125/Machinera). Your first pyrolysis furnace turns wheat into plant ash and charcoal. Mix the ash with bone meal for fertilizer, or leach, filter and crystallize it to make potassium carbonate. Mines can recover metals from spent solutions and tailings, and refineries supply fuel for excavators, bulldozers, tunnel boring machines and road rollers.

## Gallery

These screenshots are from a NeoForge 1.21.1 test world. Click an image to open it at full size.

<table>
  <tr>
    <td align="center">
      <a href="docs/screenshots/fleet.png"><img src="docs/screenshots/fleet.png" alt="Construction vehicles and machines" width="260"></a><br>
      Construction vehicles and machines
    </td>
    <td align="center">
      <a href="docs/screenshots/synthesis-en.png"><img src="docs/screenshots/synthesis-en.png" alt="Ammonia synthesis" width="260"></a><br>
      Ammonia synthesis
    </td>
    <td align="center">
      <a href="docs/screenshots/battery-en.png"><img src="docs/screenshots/battery-en.png" alt="Advanced RE-Battery in Wikiera" width="260"></a><br>
      Advanced RE-Battery in Wikiera
    </td>
  </tr>
</table>

[Machine animations](docs/screenshots/machine-showcase.gif) · [Vehicle preview](docs/earthworks.gif) · [Reaction notes](docs/screenshots/reaction-en.png) · [Machinera recipe changes](docs/screenshots/linkage-en.png)

## Download and install

Choose [Machinera 4.2.0](https://github.com/Alexme9125/Machinera/releases/tag/v4.2.0) and the Chemiera JAR below for the same Minecraft version and loader. Put both files in your instance's `mods/` directory. In multiplayer, use the same files on the server and all clients.

| Minecraft | Loader | Java | Artifact |
| --- | --- | ---: | --- |
| 1.19.2 | Forge 43.5.0 | 17 | [chera-forge-1.19.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-forge-1.19.2-4.2.0.jar) |
| 1.20.1 | Forge 47.4.28 | 17 | [chera-forge-1.20.1-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-forge-1.20.1-4.2.0.jar) |
| 1.21.1 | NeoForge 21.1.265 | 21 | [chera-neoforge-1.21.1-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-1.21.1-4.2.0.jar) |
| 26.1.2 | NeoForge 26.1.2.128 | 25 | [chera-neoforge-26.1.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-26.1.2-4.2.0.jar) |
| 26.2 | NeoForge 26.2.0.95 | 25 | [chera-neoforge-26.2-4.2.0.jar](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/chera-neoforge-26.2-4.2.0.jar) |

[4.2.0 release notes](https://github.com/Alexme9125/Chemiera/releases/tag/v4.2.0) · [SHA-256 checksums](https://github.com/Alexme9125/Chemiera/releases/download/v4.2.0/SHA256SUMS.txt)

Check the blast furnaces, reaction pools and battery lines in existing factories. On older Machinera builds that lack a recipe selection button, see [restarting a factory](docs/LINKAGE.md). New ores generate in new chunks, and you can prospect for oil in existing chunks.

## Mining

All twelve ores have deepslate variants. Ordinary drops stack with the same ore mined from stone. Silk Touch preserves the deepslate block. Both forms work in the same recipes.

## Getting started

1. Craft a pyrolysis furnace. Put an iron plate in each corner, a circuit at the top center and a furnace at the bottom center. Place a basic machine casing between two pieces of glass in the middle row.
2. Place a generator beside the pyrolysis furnace and load it with one piece of coal. Put four units of wheat into the pyrolysis furnace and leave the fluid inlet empty. After 160 ticks at 24 FE/t, collect two portions of plant ash and one piece of charcoal.
3. Combine one portion of ash with one bone meal to make three units of Machinera fertilizer. For potash, feed two portions of ash and 500 mB of water into an agitated dissolver.

Machines select a matching recipe automatically. Click the progress arrow or output panel to select one yourself. Hover over the input or output heading to see all quantities per batch. With Wikiera installed, press `H` and open Chemiera to browse by goal, machine or material. Machinera entries such as the [Advanced RE-Battery](docs/screenshots/battery-en.png) also show the revised steps.

[Production guide](docs/PROCESS.md) · [Machine controls and Wikiera](docs/WIKIERA.md) · [Process data](spec/processes.tsv) · [Recipe changes](docs/LINKAGE.md) (detailed guides in Chinese)

## Era mod ecosystem

| Mod | Dependency | Integration |
| --- | --- | --- |
| [Machinera](https://github.com/Alexme9125/Machinera) | Required | Supplies FE power, machines and industrial materials. Chemiera changes recipes for steel, batteries, circuit boards and other products. |
| [Wikiera](https://github.com/Alexme9125/Wikiera) | Optional | Covers 12 production routes, machine operation, reaction notes and the revised Machinera recipes. |
| [Ecolera](https://github.com/Alexme9125/Ecolera) | Optional | Adds 12 processes using natural gas, water gas and culture medium to the 271 base processes. |

[JEI](docs/LIVE_JEI.md) and [EMI](docs/LIVE_EMI.md) are optional recipe viewers. The standalone handbook from early test builds has been removed; older saves may report a missing item, and existing handbooks do not convert to encyclopedia items.

## License and notice

- Source code is licensed under LGPL-3.0-only ([LICENSE](LICENSE) · [COPYING](COPYING)).
- Original artwork, models, the project icon and the cover are licensed under CC BY-SA 4.0 ([LICENSE-ASSETS](LICENSE-ASSETS) · [Asset credits](assets/SOURCES.md)).
- Third-party content in screenshots belongs to its respective owners. See [NOTICE.md](NOTICE.md) for credits.

## Contribute and build from source

[Report an issue](https://github.com/Alexme9125/Chemiera/issues/new) · [Open a pull request](https://github.com/Alexme9125/Chemiera/compare) · [Process API](docs/ADDON_INTEGRATION.md) · [Gameplay rules](docs/GAMEPLAY_RULES.md) · [Material tags](docs/MATERIAL_TAGS.md) · [Test records](docs/VALIDATION.md)

When reporting an issue, include your Minecraft, loader and mod versions, steps to reproduce it and the result you observed.

All five targets use the Gradle 9.2.1 wrapper. Install JDKs 17, 21 and 25, along with Python 3.9 or later and Pillow. Use `gradlew.bat` on Windows.

1. Place the five Machinera 4.2.0 release JARs in `.mhera-libs/` at the repository root.
2. Run `./gradlew :common:jar` in a checkout of [Wikiera 4.2.0](https://github.com/Alexme9125/Wikiera/tree/v4.2.0). Copy `src/common/build/libs/common-4.2.0.jar` into Chemiera's `.mhera-libs/` and rename it to `wikiera-common-4.2.0.jar`. This library is only needed at compile time.
3. Run the commands below in the Chemiera repository. The JARs and checksums go to `dist/`. Other mods are distributed separately.

```sh
python3 -B tools/chemistry/generate.py
./gradlew spotlessApply check
./gradlew build :forge:1.19.2:reobfJar :forge:1.20.1:reobfJar
python3 -B tools/verify.py --dist
python3 -B tools/verify_tags.py --dist dist --index docs/material-tags.tsv
```

After changing textures, run `./gradlew :neoforge:1.21.1:generateChemieraResources`, inspect the result and run `python3 -B tools/verify.py --assets --update` to refresh the asset credits.
