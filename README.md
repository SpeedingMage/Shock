# Shock

Shock is a Minecraft Java Edition 1.21.1 Fabric mod.

When a player is gliding with an elytra and hits a block or entity, the impact creates an explosion. Explosion power scales with the player's flight speed, so faster impacts produce a larger and more damaging blast.

## Build

Use Java 21.

```powershell
.\gradlew build
```

If the Gradle wrapper doesn't exist, generate it:

```powershell
gradle wrapper --gradle-version 8.8
.\gradlew build
```

The output JAR will be at `build/libs/shock-1.21.11-fabric-1.1.0.jar`.

## Configuration

After the mod has been loaded once, Fabric creates the config file:

```text
config/shock.json
```

Available settings:

- `noBoostMaxSpeed`: speeds at or below this value do not trigger an explosion (default: 1.10).
- `fireworkSpeed`: calibration speed for a typical firework-boosted impact (default: 1.75).
- `fireworkExplosionPower`: explosion power at `fireworkSpeed`, tuned to break roughly a 5-block radius through stone (default: 40.0).
- `riptideSpeed`: calibration speed for a fast riptide-plus-elytra impact (default: 3.20).
- `riptideExplosionPower`: explosion power at `riptideSpeed`, tuned to break roughly a 20-block radius through stone (default: 160.0).
- `maxExplosionPower`: cap for scaled explosion power (default: 240.0).
- `cooldownTicks`: per-player delay between impact explosions (default: 20).
- `breakBlocks`: whether explosions destroy blocks (default: true).
