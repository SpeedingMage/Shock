# Shock

Shock is a Minecraft Java Edition 1.19.2 Forge mod for the OptiFine + Forge client/server stack.

When a player is gliding with an elytra and hits a block or entity, the impact creates an explosion. Explosion power scales with the player's flight speed, so faster impacts produce a larger and more damaging blast.

## Build

Use Java 17.

```powershell
gradle build
```

If you prefer the Gradle wrapper, generate it locally with an installed Gradle:

```powershell
gradle wrapper --gradle-version 7.5.1
.\gradlew build
```

## Configuration

After the mod has been loaded once, Forge creates the server config:

```text
world/serverconfig/shock-server.toml
```

Available settings:

- `noBoostMaxSpeed`: speeds at or below this value do not trigger an explosion.
- `fireworkSpeed`: calibration speed for a typical firework-boosted impact.
- `fireworkExplosionPower`: explosion power at `fireworkSpeed`, tuned to break roughly a 5-block radius through stone by default.
- `riptideSpeed`: calibration speed for a fast riptide-plus-elytra impact.
- `riptideExplosionPower`: explosion power at `riptideSpeed`, tuned to break roughly a 20-block radius through stone by default.
- `maxExplosionPower`: cap for scaled explosion power.
- `cooldownTicks`: per-player delay between impact explosions.
- `breakBlocks`: whether explosions destroy blocks.

If you already launched an older build, delete or update the old `shock-server.toml` so Forge writes the new calibration keys.
