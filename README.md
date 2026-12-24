# Relto

A **Myst, Riven & Uru–inspired** Fabric mod for **Minecraft `26.4.1`** (Fabric Loader `0.20.1`, Fabric API `0.170.1+26.4.1`), designed for single-player exploration and Steam Deck–friendly controller/trackpad play.

## Installation (Prism Launcher / Steam Deck)
1. Create a **Minecraft `26.4.1`** instance with **Fabric Loader `0.20.1`** (Java 25).
2. Install **Fabric API `0.170.1+26.4.1`** from Modrinth inside Prism Launcher.
3. Download **`relto-1.0.0-mc26.4.1.jar`** from the [Releases](https://github.com/ScottyD0ES/relto/releases) page and add it in Prism Launcher's **Mods** tab.

## Core Features
- **Relto Floating Sanctuary (`relto:relto`):** Your permanent, peaceful floating island hub with a starter Library Gazebo, bed, Bookstands, Overworld return book, spinning "nowhere" compass, and *Uru*-style cliff fall-off gentle return.
- **Descriptive & Linking Books:**
  - **Descriptive Book:** Opens the two-page World Builder UI shaped by where & when you write (realm, coordinates, time of day), with World Style, World Scope, Terrain Relief, 9 curated Biomes, Subterranean Layers (including Hidden Lush Oasis Caverns), Day/Night Cycle, 0–3 Suns & Moons, 3-slot Weather Mix, Indigenous Tribes, Development Tiers, Village Styles, Planet Hostility, and 5 Drift/Resource sliders.
  - **Linking Book:** Bookmarks your exact coordinates in any Age or vanilla realm for direct travel.
  - **Bookstand Pedestal:** Displays books open for 1-click linking and emits a Redstone Comparator signal (0–15) tracking the linked Age's Stability.
- **Monumental Arrival Daises & Cohesive Terraced Settlements:** Arrival Daises centered at `(0, Y, 0)` plus level paved streets, staircases, bridges, Channelwood Tree-Fort Canopies, Mountain-Cut Cliff Dwellings, and Underground Cavern Sanctuaries.
- **Tribes & Faction Emblems:** Villagers (intact vanilla professions & trading) or Piglins & Hoglins (immune to zombification, intact bartering) with Cooperative vs. Warring tribes, visible faction dress/banners, First-Contact trust rules, and Offering Shrines.
- **Planetary Seasons & Real-Time Star Fissure Collapse:** Spring → Summer → Autumn → Winter seasonal shifts plus Riven-style extraction degradation, tremors, live block-by-block Star Fissures, and permanent disk cleanup on `0%` collapse.

## Crafting Recipes (Auto-Unlock in Recipe Book)
- **Relto Book:** `Book` + `Feather` + `Lapis Lazuli`
- **Overworld Book:** `Book` + `Any Sapling` + `Lapis Lazuli`
- **Blank Descriptive Book:** `Book`, `Feather`, `Ink Sac`, `2 Lapis Lazuli`, `2 Gold Ingots`
- **Blank Linking Book:** `Book` + `Ink Sac` + `Lapis Lazuli` + `Copper Ingot`
- **Bookstand Pedestal:** `3 Planks` + `4 Stone Bricks`
- **Seismograph Resonator:** `Compass` + `2 Copper Ingots` + `Redstone` + `Lapis Lazuli`
- **Offering Shrine:** `Chest` + `Gold Ingot` + `7 Deepslate Bricks`

## Building from Source
Requires **Java 25**:
```bash
./gradlew build
```
Output JAR is written to `build/libs/relto-1.0.0.jar`.
