# SpawnerFinder+ (Fabric 1.21.11)

Lightweight, zero-lag client-side Fabric mod for Minecraft **1.21.11** that detects active Monster Spawners and Trial Spawners via loaded chunk block entities.

## What's New in v1.1.0
- **Zero Ghost / Looted Spawners**: Verifies chunk loaded status, exact `Blocks.SPAWNER` / `Blocks.TRIAL_SPAWNER` block state, and live `!blockEntity.isRemoved()` on every scan (10 ticks), every client tick, and every HUD/world render frame. Clears immediately on disconnect, dimension switch, or teleport.
- **Live 3D Distance & Exact Coordinates**: Recalculates exact Euclidean distance and 8-way direction arrow every frame, showing `[Arrow] [Type] • [Distance]m (X, Y, Z) [▲/▼]`.
- **Bottom-Center Mobile/Pojav-Friendly HUD**: Anchored cleanly above the hotbar/hearts/armor bar (`HUD_BOTTOM_MARGIN`, `HUD_OFFSET_X/Y`, `HUD_SCALE` in `SpawnerHudOverlay.java`), capped at the 3 closest active spawners, and auto-hidden when none are nearby.
- **Styled Pill & Subtle Animations**: Translucent rounded dark pill (~55% alpha) with a 1px accent border, color-coded mob types, warm gold distances, silver coordinates, smooth fade-in, and a gentle breathing pulse on the direction arrow and closest entry.

## Building
Push to GitHub and run the **Build SpawnerFinder+** workflow under **Actions**, or build locally with Java 21:
```bash
gradle wrapper --gradle-version 9.2.1
./gradlew build
```
