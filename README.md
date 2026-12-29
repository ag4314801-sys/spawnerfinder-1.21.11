# SpawnerFinder+ (Fabric 1.21.11)

Lightweight, zero-lag client-side Fabric mod for Minecraft **1.21.11** that detects nearby Monster Spawners and Trial Spawners via loaded chunk block entities.

## Features
- **Zero-Lag Detection**: Scans `WorldChunk#getBlockEntities()` every 15 ticks (no block-by-block scanning) and keeps up to the 4 closest spawners.
- **Regular & Trial Spawners**: Identifies mob types for `MobSpawnerBlockEntity` and `TrialSpawnerBlockEntity` (`Trial: <Mob>`, `Ominous: <Mob>`, `Trial (Idle)`, `Trial (CD)`).
- **Auto-On / Auto-Off**: Draws nothing when no spawner is in loaded chunks.
- **Compact Top-Right HUD**: Anchored to the top-right corner with configurable `HUD_MARGIN_X/Y` and `HUD_OFFSET_X/Y` constants in `SpawnerHudOverlay.java`, displaying 8-way relative direction arrows (`↑ ↗ → ↘ ↓ ↙ ← ↖`) and vertical indicators (`▲`/`▼` when `> 8` blocks above/below).
- **Clean In-World Labels**: Renders a subtle floating label above detected spawners within 24 blocks.

## Building
Push this repository to GitHub and trigger the **Build SpawnerFinder+** workflow under **Actions**, or build locally with Java 21:
```bash
gradle wrapper --gradle-version 9.2.1
./gradlew build
```
The compiled mod JAR will be in `build/libs/`.
