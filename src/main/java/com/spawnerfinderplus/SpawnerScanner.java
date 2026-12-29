package com.spawnerfinderplus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.block.enums.TrialSpawnerState;
import net.minecraft.block.spawner.MobSpawnerLogic;
import net.minecraft.block.spawner.TrialSpawnerData;
import net.minecraft.block.spawner.TrialSpawnerLogic;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientChunkManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.chunk.WorldChunk;

/**
 * Zero-lag spawner scanner that inspects only chunk block entities every 15 ticks.
 */
public final class SpawnerScanner {
    public static final int SCAN_INTERVAL_TICKS = 15;
    public static final int MAX_DISPLAYED_SPAWNERS = 4;

    private static int tickCounter = 0;
    private static volatile List<SpawnerInfo> nearbySpawners = List.of();

    private SpawnerScanner() {
    }

    public static List<SpawnerInfo> getNearbySpawners() {
        return nearbySpawners;
    }

    public static void onClientTick(MinecraftClient client) {
        ClientWorld world = client.world;
        ClientPlayerEntity player = client.player;

        if (world == null || player == null) {
            if (!nearbySpawners.isEmpty()) {
                nearbySpawners = List.of();
            }
            tickCounter = 0;
            return;
        }

        if (++tickCounter < SCAN_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        scanLoadedChunks(client, world, player);
    }

    private static void scanLoadedChunks(MinecraftClient client, ClientWorld world, ClientPlayerEntity player) {
        ClientChunkManager chunkManager = world.getChunkManager();
        int viewDistance = client.options.getClampedViewDistance();
        int centerChunkX = player.getBlockX() >> 4;
        int centerChunkZ = player.getBlockZ() >> 4;

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();

        List<SpawnerInfo> found = new ArrayList<>();

        for (int cx = centerChunkX - viewDistance; cx <= centerChunkX + viewDistance; cx++) {
            for (int cz = centerChunkZ - viewDistance; cz <= centerChunkZ + viewDistance; cz++) {
                WorldChunk chunk = chunkManager.getWorldChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }

                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity instanceof MobSpawnerBlockEntity mobSpawner) {
                        BlockPos pos = mobSpawner.getPos();
                        double distSq = squaredDistanceToCenter(pos, playerX, playerY, playerZ);
                        String label = resolveMobSpawnerName(mobSpawner, world, pos);
                        found.add(new SpawnerInfo(pos.toImmutable(), label, distSq, false, false));
                    } else if (blockEntity instanceof TrialSpawnerBlockEntity trialSpawner) {
                        BlockPos pos = trialSpawner.getPos();
                        double distSq = squaredDistanceToCenter(pos, playerX, playerY, playerZ);
                        TrialSpawnerLogic logic = trialSpawner.getSpawner();
                        boolean ominous = logic != null && logic.isOminous();
                        String label = resolveTrialSpawnerName(trialSpawner, world);
                        found.add(new SpawnerInfo(pos.toImmutable(), label, distSq, true, ominous));
                    }
                }
            }
        }

        if (found.isEmpty()) {
            nearbySpawners = List.of();
            return;
        }

        found.sort(Comparator.comparingDouble(SpawnerInfo::distanceSq));
        if (found.size() > MAX_DISPLAYED_SPAWNERS) {
            nearbySpawners = List.copyOf(found.subList(0, MAX_DISPLAYED_SPAWNERS));
        } else {
            nearbySpawners = List.copyOf(found);
        }
    }

    private static double squaredDistanceToCenter(BlockPos pos, double px, double py, double pz) {
        double dx = (pos.getX() + 0.5) - px;
        double dy = (pos.getY() + 0.5) - py;
        double dz = (pos.getZ() + 0.5) - pz;
        return dx * dx + dy * dy + dz * dz;
    }

    private static String resolveMobSpawnerName(MobSpawnerBlockEntity spawner, ClientWorld world, BlockPos pos) {
        try {
            MobSpawnerLogic logic = spawner.getLogic();
            if (logic != null) {
                Entity rendered = logic.getRenderedEntity(world, pos);
                if (rendered != null) {
                    return rendered.getType().getName().getString();
                }
            }
        } catch (Exception ignored) {
            // Fall back cleanly if entity construction fails on exotic/custom spawners
        }
        return "Spawner";
    }

    private static String resolveTrialSpawnerName(TrialSpawnerBlockEntity trialSpawner, ClientWorld world) {
        try {
            TrialSpawnerLogic logic = trialSpawner.getSpawner();
            if (logic == null) {
                return "Trial (Idle)";
            }

            TrialSpawnerState state = logic.getSpawnerState();
            if (state == TrialSpawnerState.COOLDOWN) {
                return "Trial (CD)";
            }
            if (state == TrialSpawnerState.INACTIVE) {
                return "Trial (Idle)";
            }

            TrialSpawnerData data = logic.getData();
            Entity displayEntity = data != null ? data.setDisplayEntity(logic, world, state) : null;
            if (displayEntity != null) {
                String mobName = displayEntity.getType().getName().getString();
                String prefix = logic.isOminous() ? "Ominous: " : "Trial: ";
                return prefix + mobName;
            }
        } catch (Exception ignored) {
            // Fall back cleanly if trial spawner data is not yet synced
        }
        return "Trial (Idle)";
    }
}
