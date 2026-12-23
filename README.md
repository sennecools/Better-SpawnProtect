<!-- github-only -->
<div align="center">

# Better-SpawnProtect

**A protected, visible spawn area for NeoForge servers.**

![Minecraft version](https://img.shields.io/badge/minecraft-1.21.1-62B47A)
![Loader](https://img.shields.io/badge/loader-NeoForge-F16436)
![Side](https://img.shields.io/badge/side-server--side-4FACFE)
[![License](https://img.shields.io/badge/license-MIT-lightgrey)](LICENSE)

</div>

<!-- /github-only -->
Better-SpawnProtect turns a square around your spawn into a safe zone. Players cannot build or get hurt there, hostile
mobs do not spawn, and a particle border shows where the zone ends.

**Minecraft 1.21.1** · **NeoForge 21.1.268 or newer (21.1.x)** · **Java 21** · Server-side, players install nothing

## Features

- **Build protection:** players cannot break or place blocks, or harm item frames, armor stands and animals.
- **Safe players:** no damage and a full hunger bar inside the zone.
- **No hostile spawns** and no explosion damage inside the zone.
- **Particle border** that appears when a player comes close, in a color you choose.
- **Enter and leave messages** above the hotbar, with a soft chime.

Every protection can be switched off on its own.

## Installation

1. Put the Better-SpawnProtect JAR in the `mods/` folder of your NeoForge server and start the server.
2. Make yourself operator by typing `op YourName` in the server console. Join, stand in the middle of your spawn and run
   `/spawnprotect setcenter`.
3. Choose the size with `/spawnprotect setradius 100`, then check the result with `/spawnprotect info`.

Do not skip step 2: until you set a center, the zone is around X 0, Z 0, which is often not where players spawn.

Operators are not protected or restricted, so test the zone with a player who is not an operator.

## Configuration

The first start creates `config/betterspawnprotect.json` with these defaults:

```json
{
  "dimension": "minecraft:overworld",
  "centerX": 0,
  "centerZ": 0,
  "radius": 150,
  "protectBuild": true,
  "blockHostileSpawns": true,
  "noDamage": true,
  "noHungerLoss": true,
  "noExplosions": true,
  "particleBorderEnabled": true,
  "borderViewDistance": 18,
  "borderColorHex": "#F59E0B"
}
```

After editing the file, run `/spawnprotect reload`. No restart is needed.

| Setting | What it does |
|---|---|
| `dimension` | World the zone is in, as a full ID such as `minecraft:overworld` or `minecraft:the_nether`. There is one zone. |
| `centerX`, `centerZ` | Middle of the zone in block coordinates. `/spawnprotect setcenter` fills in these and `dimension`. |
| `radius` | Blocks from the center to each edge, at least 1. `150` protects a square of 301 by 301 blocks, at every height. |
| `protectBuild` | Stops players from breaking and placing blocks, and from hitting or right-clicking mobs, animals, vehicles and decorations. |
| `blockHostileSpawns` | Stops hostile mobs from spawning, also from spawners, spawn eggs and `/summon`. |
| `noDamage` | Players in the zone take no damage, also not from other players. The void and `/kill` still work. |
| `noHungerLoss` | Keeps the hunger bar of players in the zone full. |
| `noExplosions` | Explosions do not affect blocks, players or other entities in the zone, unless someone with bypass set them off. |
| `particleBorderEnabled` | Shows the particle border. |
| `borderViewDistance` | How close a player must be to the edge to see the border, from 1 to 128 blocks. |
| `borderColorHex` | Border color as `#` and six hex digits. |

A setting you leave out uses its default. A misspelled setting or wrong value is an error, and your file is never
overwritten because of it:

- **On reload:** the command shows what is wrong and the current settings stay active.
- **On server start:** the error is in `logs/latest.log`, and the default settings are used until you fix the file.

## Commands and Permissions

| Command | What it does | Who can use it |
|---|---|---|
| `/spawnprotect info` | Shows the active settings | Operator level 2 |
| `/spawnprotect reload` | Reloads the config file | Operator level 2 |
| `/spawnprotect setradius <blocks>` | Changes the radius and saves it | Operator level 2 |
| `/spawnprotect setcenter` | Moves the zone to where you stand, including the dimension, and saves it | Operator level 2 |

The commands also work in the server console, without the `/`. There, `spawnprotect setcenter` uses the world spawn
point.

| Permission | What it does | Who has it |
|---|---|---|
| `betterspawnprotect.bypass` | Ignores build, damage, hunger and explosion protection | Nobody by default. Operators of level 2 and up always bypass. |

To let a builder work at spawn without making them operator, give them this permission with a permissions mod such as
LuckPerms. It does not give access to the commands.

## Good to Know

- **Chests stay open to everyone.** Doors, buttons and containers in the zone keep working for all players, so do not
  leave valuables in a chest at spawn.
- **Villagers and mounts are blocked too.** With `protectBuild` on, players without bypass cannot trade with villagers,
  ride animals or use minecarts and boats in the zone.
- **Mobs can still walk in.** Only spawning is blocked. Name-tagged mobs are left alone.
- **Not everything that changes blocks is covered.** Pistons, dispensers, flowing water and lava, spreading fire and
  endermen picking up blocks are not stopped.
- **Minecraft has its own spawn protection.** `spawn-protection` in `server.properties` is 16 blocks by default and also
  stops non-operators from using doors and chests there. Set it to `0` and restart to use only this mod.

## Building

With Java 21, run `./gradlew build`. The JAR ends up in `build/libs/`; use the one without `-sources` in its name.

## License

[MIT](LICENSE)
