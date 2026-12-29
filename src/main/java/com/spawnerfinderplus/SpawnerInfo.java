package com.spawnerfinderplus;

import net.minecraft.util.math.BlockPos;

/**
 * Immutable snapshot of a detected spawner in loaded chunks.
 */
public record SpawnerInfo(
    BlockPos pos,
    String displayName,
    double distanceSq,
    boolean trialSpawner,
    boolean ominous
) {
    public double distance() {
        return Math.sqrt(distanceSq);
    }

    public int distanceMeters() {
        return (int) Math.round(distance());
    }
}
