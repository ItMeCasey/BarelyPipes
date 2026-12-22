# Changelog

## 2026.12.3

- Changed: a pipe that runs straight through a block has no node any more. Corners, splits and ends keep theirs, and what moves is seen all the way through.
- New (26.x): the Storage Pipe is part of the Barely Storage network. It carries the network to the machines and pipes it joins, and every bundle with one takes Barely Storage's buses, Interfaces and terminals on its sides, up to one on each side. The Pipe Tool in Wrench mode takes them off again.
- Sides that are set to import or export at a Barely Storage machine keep working as before: they only move items and join nothing.
- With Barely Storage installed there is one Storage Pipe to craft, ours. Barely Storage's own pipe crafts into it.
- Needs Barely Core 2026.12.26, and Barely Storage 2026.12.1 or newer when that is installed.

## 2026.12.2

- Barely Pipes now needs Barely Core.
- New look: gunmetal pipes with a trim in the color of the kind of pipe. The tier is the color of the windows and the glyph.
- New: working pipes show it. A faint light passes through the windows of item, fluid, energy and gas pipes in the direction things move, ME, Dense ME and Storage pipes sparkle softly, and a Redstone Pipe brightens while it carries a signal. The `animatePipes` option turns it off.
- New: the Pipe Tool replaces the Pipe Wrench and the Conduit Tool. Right-click the air to switch between Wrench, Settings and Build. Tools you already have turn into it.
- Changed: sneak and right-click with the tool takes out only the pipe you point at.
- Changed: settings are copied from one connector to another: mode, distribution, filter and priority. Missing Filter and Priority Upgrades come from your inventory.
- Changed: the network of the pipe you look at is outlined while you hold the tool.
- Changed: the names Import and Export are swapped. Import puts things into the block, Export takes them out of it. Pipes you already set keep doing what they did.
- Changed: every pipe menu is now a Barely Core window with its glyphs, and it opens from the connector.
- Changed: connectors show the glyph of the pipe with small chevrons for the direction, and the item icons are the connectors.
- Changed: only a better pipe in your main hand upgrades a pipe in place.
- Fixed: mining a pipe showed no particles.

## 2026.12.1 (Forge and NeoForge 1.21.1 and 1.20.1)

- Fixed: hovering an item in the player inventory of the pipe configuration screen showed no tooltip.

## 2026.11.6

- New: optional ModJS scripting. With ModJS installed, server scripts get a `BarelyPipes` global: `onTransfer` (a network moved items, fluid, energy or gas), `onNetworkChanged` (a network was created, changed or removed), `networks()`, `networkAt(...)` and the speed table `tiers()`. It only watches; it never changes a pipe. Without ModJS nothing is loaded or recorded. All ten builds. See docs/scripting.md.
- Removed: hint text. The explanatory tooltips on the face mode, distribution mode, filter and priority buttons, the "click with ..." lines on the filter and upgrade places, the Storage Pipe item description and the "Takes N upgrades" line are gone; buttons keep their plain names, and the Show Me What This Is, Jade and WTHIT filter lines no longer explain what an empty list does. The Conduit Tool run messages say only that a run started.

## 2026.11.5 (Forge and NeoForge 26.3 only)

- Fixed: ghost slots on the plug screens ignored left clicks and right clicks on Minecraft 26.3. Minecraft 26.3 renumbered the mouse buttons (left is now 1, middle 2, right 3), and the mod still compared clicks against 0 and 1. The other eight builds are unchanged and stay at 2026.11.4.

## 2026.11.4

- Changed: the import, export and open arrows now sit on the four sides of each plug, where you see them from normal angles, instead of in the margins of the plug's end face (which a pipe's own core hides when you look along it). One small outlined arrow points into the pipe for import and out toward the neighbor for export, and open has a head at each end. All ten builds; checked in a client on NeoForge 26.1.2 and NeoForge 1.21.1.
- Checked, no change needed: BarelyStorage racks, terminals and the assembler draw their top faces with the released BarelyStorage 2026.11.3 (NeoForge 26.1.2); Jade and WTHIT show the pipe lines on every build that has them, including Forge 1.20.1 in a real Forge 47.4.28 install.

## 2026.11.3

- New: Jade and WTHIT plugins show the exact pipe under the crosshair (type and tier, side and part, mode, connection, throughput, upgrades, distribution), the same lines as the Show Me What This Is overlay. WTHIT works on all ten builds; Jade on NeoForge 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3 and Forge 1.20.1 (Jade has no other Forge builds). Both are optional and add nothing when not installed.
- Fixed: Jade's configuration screen showed a raw key for the Barely Pipes plugin name.
- Checked, no change needed: ME pipes join real AE2 grids (NeoForge 1.20.1, 1.21.1 and 26.1.2), the Gas Pipe moves chlorine into a Mekanism Chemical Infuser as well as hydrogen between tanks, the pipe screen opens on a dedicated server, and a 784-bundle block carrying fluid, items and energy keeps the server tick far under budget.

## 2026.11.2

- Show Me What This Is (all ten builds): the overlay now names the exact pipe you look at, such as Gold Item Pipe, Diamond Energy Pipe or Storage Pipe, with that pipe's item as the icon, instead of "Pipe Bundle". Detail lines give the side and whether you are on an arm, the core or a plug, the mode, what the side connects to, the throughput, Speed and Capacity upgrades, Filter and Priority; the core also lists the other pipes of the bundle.
- Fixed: the side names (Down, Up, North, South, West, East) were missing from the language file, so the Pipe Wrench and Conduit Tool messages showed raw keys.
- Fixed: the outline and collision of pipes, plugs and the bundle now match what is drawn (arms were drawn 2 pixels wide but outlined 3), and a click on a plug, an arm or the plate beside a plug picks that pipe and face. The Pipe Wrench and Conduit Tool act on the face the arm or plug points to, not on the side of it you happened to click.
- Fixed: the Gas Pipe's plug glyph was nearly invisible (gold and iron on a yellow field); it now sits on a dark field like the Item Pipe's. The Storage glyph in the pipe screen was off-white and half a pixel off center; it is now a centered white 13 by 13 picture.
- Fixed: glyphs in the pipe screen are centered to the pixel in their buttons (mode and distribution buttons are 21 pixels, the Priority buttons 17, so the 13 pixel picture has equal margins).
- New: plugs show arrows beside their glyph: pointing toward the glyph for Import (into the pipe), away for Export (out of the pipe), both for Open. Off shows none. They update when the mode changes.

## 2026.11.1

First version. Barely Pipes is the pipe bundles of AeroFlux as a mod of its own.

- One block, the pipe bundle, holding up to seven pipes: fluid, item, redstone, energy, gas, ME (Dense ME takes its place) and storage.
- Three tiers (iron, gold, diamond) for item, fluid, energy and gas pipes. Using a higher-tier pipe on a bundle upgrades the pipe in place and keeps its settings.
  - Fluid 250, 650 and 1,800 mB per tick; energy 4,000, 16,000 and 64,000 FE per tick; gas 800, 2,400 and 7,000 mB per tick; items 4, 8 and 16 per operation every 16, 12 and 8 ticks.
- Redstone pipe (one channel), ME pipe (8 channels) and Dense ME pipe (32 channels) with a single set of textures.
- New Storage Pipe: joins BarelyStorage racks, cables and nodes and ordinary inventories, at the gold item pipe's rate. Recipe on Minecraft 26.1.2, 26.2 and 26.3 only (BarelyStorage has no other builds).
- Per-face connection modes (Open, Import, Export, Off, Blocked) and distribution modes (round robin, first to last, last to first, random).
- Speed and Capacity upgrades for a whole pipe (three slots) and Filter and Priority upgrades for one face.
- The pipe screen with glyphs: face mode, distribution, throughput, upgrade slots, filter and priority.
- Pipe Wrench: cycles a face's mode, or the distribution mode while sneaking.
- Conduit Tool: Edit, Remove, Remove run, Copy, Paste (also along a run) and Inspect, with a claim check through the standard permission events.
- ME pipes join Applied Energistics 2 grids; the Gas Pipe joins Mekanism tanks and machines and moves their gases and chemicals, on Minecraft 1.20.1 (Forge and NeoForge) and 1.21.1 (NeoForge). Mekanism has no build for 1.21.1 Forge, 26.1.2, 26.2 or 26.3, so on those seven builds the Gas Pipe item exists but is inert.
- Recipes with vanilla ingredients for every pipe, tool and upgrade (ME pipe recipes load only with AE2).
- Config file `config/barelypipes-common.toml` with `debugLogging` and `protectionEnabled`.
- Forge and NeoForge on Minecraft 1.20.1, 1.21.1, 26.1.2, 26.2 and 26.3. The release is ten jars, one per loader and Minecraft version, named `barelypipes-<loader>-mc<mc>-<version>.jar`.
- Not in this version: item viewer plugins (BEI, REI, JEI, EMI), Show Me What This Is and Jade plugins, configurable tier rates.
