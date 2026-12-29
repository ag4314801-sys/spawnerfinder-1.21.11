package com.spawnerfinderplus;

import net.minecraft.util.math.BlockPos;

/**
 * Immutable snapshot of a verified active spawner in loaded chunks.
 */
public record SpawnerInfo(
    BlockPos pos,
    String displayName,
    boolean trialSpawner,
    boolean ominous,
    long firstSeenMillis
) {
    public double squaredDistanceTo(double px, double py, double pz) {
        double dx = (pos.getX() + 0.5) - px;
        double dy = (pos.getY() + 0.5) - py;
        double dz = (pos.getZ() + 0.5) - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    public double distanceTo(double px, double py, double pz) {
        return Math.sqrt(squaredDistanceTo(px, py, pz));
    }
}
