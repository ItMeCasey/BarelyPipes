# Barely Pipes

[![Discord](https://img.shields.io/badge/Discord-Join-5865F2?logo=discord&logoColor=white)](https://discord.gg/HkrYhS7nPb) [![Wiki](https://img.shields.io/badge/Wiki-Read-2ea44f)](https://itmecasey.com/wiki/barelypipes/)

Seven pipes in one block for Minecraft on Forge and NeoForge. It is the pipe system of AeroFlux as a mod of its own: a pipe is two pixels thin and up to seven different pipes share one block, the pipe bundle, so one run carries items, fluid, energy, gas, a redstone signal and an ME network side by side. Every pipe has a connection mode on each face, three tiers, upgrades, and a screen to set it all up. One Pipe Tool sets single faces, copies settings and builds whole runs.

Docs and recipes: https://itmecasey.com/wiki/barelypipes/. Listing text: [`curseforge/DESCRIPTION.md`](curseforge/DESCRIPTION.md).

## Versions and jars

Minecraft 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3, on Forge and NeoForge (ten builds). Release version `2026.12.2`.

| Minecraft | Jar | Loader |
|---|---|---|
| 26.3, 26.2, 26.1.2, 1.21.1, 1.20.1 | `barelypipes-forge-mc<mc>-2026.12.2.jar` | Forge |
| 26.3, 26.2, 26.1.2, 1.21.1, 1.20.1 | `barelypipes-neoforge-mc<mc>-2026.12.2.jar` | NeoForge |

There is no combined jar: Forge and NeoForge builds of the same Minecraft version use the same class names with different code, so each release file is built for one loader and one Minecraft version.

## Install

Put the jar for your Minecraft version and loader into `mods` on the server and on every client, together with [Barely Core](https://www.curseforge.com/minecraft/mc-mods/barely-core), which it needs.

Optional mods unlock their pipes:

- **BarelyStorage** (Minecraft 26.1.2, 26.2 and 26.3 only): the Storage Pipe carries its network and takes its buses, Interfaces and terminals on its sides. It has no recipe on 1.20.1 and 1.21.1, where it can only join ordinary inventories.
- **Applied Energistics 2:** the ME Pipe and Dense ME Pipe join AE2 grids (their recipes load only with AE2).
- **Mekanism** (Minecraft 1.20.1 on Forge and NeoForge, and 1.21.1 on NeoForge only): the Gas Pipe carries Mekanism gases and chemicals between tanks and machines. Mekanism has no build for 1.21.1 Forge, 26.1.2, 26.2 or 26.3, so on those seven builds the Gas Pipe item exists and its recipe loads, but it is inert and connects to nothing.
- **Show Me What This Is** (our own look-at overlay; in all ten builds): looking at a pipe shows exactly which pipe it is, such as Gold Item Pipe or Diamond Energy Pipe, as the overlay's title and icon, with the side, whether you are looking at an arm, the core or a plug, the mode, what it connects to, its throughput, upgrades, Filter and Priority. On the core it also lists the other pipes in the bundle.

## Features

- **Seven pipes, one block:** fluid, item, redstone, energy, gas, ME (Dense ME takes its place) and storage. A bundle holds at most one of each.
- **Three tiers** (iron, gold, diamond) for item, fluid, energy and gas pipes. Using a higher-tier pipe on a bundle upgrades that pipe in place.

  | | iron | gold | diamond |
  |---|---|---|---|
  | Fluid, mB per tick | 250 | 650 | 1,800 |
  | Energy, FE per tick | 4,000 | 16,000 | 64,000 |
  | Gas, mB per tick (needs Mekanism) | 800 | 2,400 | 7,000 |
  | Items per operation | 4 | 8 | 16 |
  | Ticks between operations | 16 | 12 | 8 |

  Redstone (one channel), ME (8 channels), Dense ME (32 channels) and Storage (the gold item pipe's rate) pipes have a single set.
- **Per-face connection modes:** Open, Import (into the machine), Export (out of the machine), Off and Blocked. **Distribution modes:** round robin, first to last, last to first, random.
- **Upgrades:** Speed and Capacity (three slots per tiered pipe, whole pipe), Filter (item and fluid pipes, one per face) and Priority (one per face, -5 to +5).
- **Pipe screen:** right-click a pipe where it meets a face.
- **Pipe Tool:** three modes, switched by right-clicking the air. **Wrench** cycles a face's mode (sneak takes that one pipe out), **Settings** pastes the settings of one connector onto another (sneak copies them), **Build** lays a straight run of up to 64 blocks between two clicks (sneak cancels it). While it is held, the network of the pipe in view is outlined.
- **Working pipes show it:** a faint light passes through the windows in the direction things move; ME and Storage pipes sparkle softly and a Redstone Pipe brightens. Resting pipes are still.
- **Storage Pipe:** carries a BarelyStorage network, holds its parts, and moves items between networks and inventories.
- **ME Pipes:** carry a real AE2 grid.
- Protection: the Pipe Tool asks the standard permission events before it changes or removes pipes.

## Config

`config/barelypipes-common.toml`, created on first start:

| Key | Default | What it does |
|---|---|---|
| `debugLogging` | `false` | Logs extra detail about pipe networks |
| `protectionEnabled` | `true` | The Pipe Tool asks the standard permission events (claim mods) before it acts |
| `animatePipes` | `true` | Working pipes look different from resting ones (each player's own setting) |

Every build has these options. Tier rates are built in and not configurable yet.

## What was checked

Every build runs the unit tests in `common/` and a headless server self test (over 200 checks each: every kind of transfer, the Pipe Tool, the pipe screen's server side, the working state of the pipes). [`PROJECT_STATUS.md`](PROJECT_STATUS.md) lists what was seen in a client and what was not.

## Build and test

One module per loader and Minecraft version (`neoforge-26.1.2`, `forge-1.20.1`, and so on) sharing `common/` (Minecraft-free logic, the unit tests and the resources every build uses). Run Gradle inside a module:

```
cd neoforge-26.1.2
./gradlew build                                  # jar in build/libs, runs the unit tests
cd ..
python scripts/server_check.py neoforge-26.1.2   # headless self test, prints SERVER PASS or SERVER FAIL
```

`python scripts/server_check.py all` runs every layer. `python scripts/make_assets.py <mc> <forge|neoforge>` rewrites the textures, models and recipes of a module; the pipe textures are drawn by `scripts/make_textures.py` from Barely Core's glyphs. Development tools (the self test) build only with `-PdevTools`. On `forge-1.20.1`, `neoforge-1.20.1` and `neoforge-1.21.1`, `-PdevTools` also puts Mekanism into the dev run (it is compile-only otherwise, so it is never in the jar or required) and the self test adds the gas checks; add `-PnoMekanism` to leave it out (with `server_check.py`: set `BARELYPIPES_NO_MEKANISM=1`) and check that the mod loads and passes without Mekanism. [`docs/DESIGN.md`](docs/DESIGN.md) has the design notes and [`docs/PORTING.md`](docs/PORTING.md) how a module is ported.

Branding: `python branding/source/make_icon.py`, then `python branding/source/render_banners.py` (Pillow and Google Chrome).

## Compatibility

### Item and recipe viewers

Barely Pipes ships no viewer plugins; the viewers read its items and shaped recipes natively.

Seen in a real client on **NeoForge 1.21.1** (2026-11-09, frames in `docs/frames/viewers/neoforge-1.21.1/`): a search for "pipe" in **JEI**, **REI**, **EMI** and **BEI** lists every Barely Pipes item with its pipe icon and the "Barely Pipes" mod name on hover, and the recipe view opens in all four (JEI: gold item pipe; REI: redstone pipe, iron ingots and redstone; EMI and BEI: iron fluid pipe, iron ingots and glass, six pipes). REI also opened the redstone pipe recipe on NeoForge 26.2 (`docs/frames/viewers/neoforge-26.2/`).

| Build | JEI | REI | EMI | BEI |
|---|---|---|---|---|
| NeoForge 1.21.1 | seen: items and recipe | seen: items and recipe | seen: items and recipe | seen: items and recipe |
| NeoForge 26.2 | build exists; not run | seen: recipe (needs Architectury, Cloth Config) | no build exists | build exists; not run |
| NeoForge 26.3 | build exists; not run | build exists; not run | no build exists | build exists; not run |
| Forge 26.1.2, 26.2, 26.3 | no build exists | no build exists | no build exists | build exists; not run |
| Forge 1.21.1 | build exists; not run | no build exists | no build exists | build exists; not run |
| NeoForge 26.1.2, NeoForge 1.20.1, Forge 1.20.1 | not run | not run | EMI exists for 1.20.1 Forge only | not run |

Availability read from CurseForge on 2026-11-09. "Not run" means no client was started with that viewer (`python scripts/viewer_check.py <layer> <viewers>` does it).

### In-world info

Show Me What This Is names the exact pipe on all ten builds. **Jade** and **WTHIT** plugins show the same lines (pipe and tier, side and part, mode, connection, throughput, upgrades, distribution). WTHIT is in all ten builds, Jade in NeoForge 1.20.1, 1.21.1, 26.1.2, 26.2, 26.3 and Forge 1.20.1 (Jade has no other Forge builds). Seen in a real client: Jade on NeoForge 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3, and on Forge 1.20.1 (a real Forge 47.4.28 install with the released jar; Jade's own mixin only fails in the ForgeGradle dev client), and WTHIT on NeoForge 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3 and on Forge 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3 (`docs/frames/viewers/`).

### ME pipes and AE2

On NeoForge 1.21.1 with AE2 19.2.18 (and the same on NeoForge 1.20.1 and 26.1.2), two ME Interfaces joined by three bundles with an ME pipe end up in one AE2 grid, and with a gap in the line they stay in separate grids (headless self test, `BARELYPIPES_AE2=1 python scripts/server_check.py neoforge-1.21.1`). A pipe placed before an AE2 block has created its grid node attaches after the next neighbor update. NeoForge 26.2 and 26.3 were not run.


## Version

`YYYY.M.n`, the same in every module's `gradle.properties`. Releases are tags `v<version>`.

## Links

- Wiki: https://itmecasey.com/wiki/barelypipes/
- Issues: https://github.com/ItMeCasey/BarelyPipes/issues
- Source: https://github.com/ItMeCasey/BarelyPipes

License: MIT.
