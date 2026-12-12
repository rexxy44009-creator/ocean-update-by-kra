# Mariana Depths (Forge 1.20.1)

A deep-ocean world mod.

* Oceans are **about 100 blocks deep** on average (68 to 132).
* The **Mariana Trench**: long winding canyons whose floor is **500 to 600 blocks** below the surface.
  A **"MARIANA TRENCH ZONE"** title appears when you swim down into one.
* **Deep Sea Pressure**: a status effect (levels I to X) that damages you every second while you are
  under water. The deeper you are, the higher the level and the more damage it does.

## How it fits in vanilla height limits

Vanilla worlds only go from Y -64 to 320, which allows a maximum of about 127 blocks of water. So this mod
adds its own dimension type that goes from **Y -576 to 320** and its own terrain generator. You get it as:

1. **A world type** - Create New World > More tab > World Type > **Deep Ocean (Mariana)**. Best way to play.
2. **A dimension** - in any world, as an operator run `/mariana enter`.

## Build the jar (Windows)

1. Install a JDK (Java 17 is ideal; Gradle can also download it automatically).
2. Open a terminal in this folder and run:  `gradlew.bat build`
   (first run downloads Forge and Minecraft, so it takes a few minutes and needs internet)
3. Your mod is `build\libs\marianadepths-1.0.0.jar`

Install: put the jar in `%appdata%\.minecraft\mods` with Forge 1.20.1 (47.x) installed.
To test straight from the source without installing: `gradlew.bat runClient`

## Commands (operator, permission level 2)

| Command | What it does |
|---|---|
| `/mariana enter` | Go to the Deep Ocean dimension (spawn island). |
| `/mariana exit` | Back to the normal overworld spawn. |
| `/mariana trench` | Teleport to the water above the nearest deep part of the trench. Then swim down. |

You start on a grassy spawn island with a few trees. The trench is usually 500 to 1000 blocks away.

## Pressure damage

Only while your **eyes are in water** (air pockets and diving-bell bases are safe). Armor does not help,
but Resistance, Protection enchantments and absorption do. Creative and spectator players are immune.

| Level | Depth (blocks below sea) | Damage per second |
|---|---|---|
| I | 35 - 95 | 0.5 (a quarter heart) |
| II | 95 - 155 | 1.2 |
| III | 155 - 215 | 1.9 |
| IV | 215 - 275 | 2.6 |
| V | 275 - 335 | 3.3 |
| VI | 335 - 395 | 4.0 |
| VII | 395 - 455 | 4.7 |
| VIII | 455 - 515 | 5.4 |
| IX | 515 - 575 | 6.1 |
| X | 575+ | 6.8 (a bit over 3 hearts) |

Everything is adjustable in `config/marianadepths-common.toml` after the first launch: turn pressure off,
change the start depth, blocks per level, base damage and damage per level.

## Notes

* Back up your worlds. A world that uses this mod will not load if you later remove the mod.
* The water columns are very tall (up to 600 blocks), so use a lower render distance if the game stutters.
* The terrain maths (`OceanTerrain.java`) is plain Java and was tested on its own: the ordinary ocean averages
  100 blocks of water, and trench floors measure 500 to 600 across many seeds.
