package com.spawnerfinderplus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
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
 * Zero-lag spawner scanner that inspects only loaded chunk block entities every 10 ticks,
 * prunes broken/unloaded spawners every tick, and clears state on world/dimension/teleport changes.
 */
public final class SpawnerScanner {
    public static final int SCAN_INTERVAL_TICKS = 10;
    public static final int MAX_DISPLAYED_SPAWNERS = 3;
    private static final double TELEPORT_RESET_DISTANCE_SQ = 64.0 * 64.0;

    private static int tickCounter = 0;
    private static ClientWorld lastWorld = null;
    private static double lastPlayerX = Double.NaN;
    private static double lastPlayerY = Double.NaN;
    private static double lastPlayerZ = Double.NaN;

    private static final Map<BlockPos, Long> FIRST_SEEN_TIMES = new HashMap<>();
    private static volatile List<SpawnerInfo> activeSpawners = List.of();

    private SpawnerScanner() {
    }

    public static List<SpawnerInfo> getActiveSpawners() {
        return activeSpawners;
    }

    public static void clear() {
        activeSpawners = List.of();
        FIRST_SEEN_TIMES.clear();
        tickCounter = 0;
        lastWorld = null;
        lastPlayerX = Double.NaN;
        lastPlayerY = Double.NaN;
        lastPlayerZ = Double.NaN;
    }

    /**
     * Strictly verifies that a spawner still exists in a loaded chunk, has a spawner BlockState,
     * and has a live, non-removed spawner BlockEntity.
     */
    public static boolean isValidSpawner(ClientWorld world, BlockPos pos) {
        if (world == null || pos == null) {
            return false;
        }

        int chunkX = pos.getX() >> 4;
        int chunkZ = pos.getZ() >> 4;
        ClientChunkManager chunkManager = world.getChunkManager();
        if (!chunkManager.isChunkLoaded(chunkX, chunkZ) || chunkManager.getWorldChunk(chunkX, chunkZ) == null) {
            return false;
        }

        BlockState state = world.getBlockState(pos);
        if (!state.isOf(Blocks.SPAWNER) && !state.isOf(Blocks.TRIAL_SPAWNER)) {
            return false;
        }

        BlockEntity blockEntity = world.getBlockEntity(pos);
        if (blockEntity == null || blockEntity.isRemoved()) {
            return false;
        }

        return blockEntity instanceof MobSpawnerBlockEntity || blockEntity instanceof TrialSpawnerBlockEntity;
    }

    public static void onClientTick(MinecraftClient client) {
        ClientWorld world = client.world;
        ClientPlayerEntity player = client.player;

        if (world == null || player == null) {
            if (!activeSpawners.isEmpty() || lastWorld != null) {
                clear();
            }
            return;
        }

        double px = player.getX();
        double py = player.getY();
        double pz = player.getZ();

        // Detect world/dimension change or large teleport
        boolean worldChanged = world != lastWorld;
        boolean teleported = false;
        if (!worldChanged && !Double.isNaN(lastPlayerX)) {
            double dx = px - lastPlayerX;
            double dy = py - lastPlayerY;
            double dz = pz - lastPlayerZ;
            teleported = (dx * dx + dy * dy + dz * dz) > TELEPORT_RESET_DISTANCE_SQ;
        }

        lastWorld = world;
        lastPlayerX = px;
        lastPlayerY = py;
        lastPlayerZ = pz;

        if (worldChanged || teleported) {
            activeSpawners = List.of();
            FIRST_SEEN_TIMES.clear();
            tickCounter = SCAN_INTERVAL_TICKS; // trigger immediate fresh scan
        } else {
            // Prune any broken/looted/unloaded spawners every single tick
            pruneInvalidSpawners(world);
        }

        if (++tickCounter < SCAN_INTERVAL_TICKS) {
            return;
        }
        tickCounter = 0;

        rebuildFromLoadedChunks(client, world, player);
    }

    private static void pruneInvalidSpawners(ClientWorld world) {
        List<SpawnerInfo> current = activeSpawners;
        if (current.isEmpty()) {
            return;
        }

        List<SpawnerInfo> stillValid = null;
        for (int i = 0; i < current.size(); i++) {
            SpawnerInfo info = current.get(i);
            if (!isValidSpawner(world, info.pos())) {
                if (stillValid == null) {
                    stillValid = new ArrayList<>(current.subList(0, i));
                }
                FIRST_SEEN_TIMES.remove(info.pos());
            } else if (stillValid != null) {
                stillValid.add(info);
            }
        }

        if (stillValid != null) {
            activeSpawners = stillValid.isEmpty() ? List.of() : List.copyOf(stillValid);
        }
    }

    private static void rebuildFromLoadedChunks(MinecraftClient client, ClientWorld world, ClientPlayerEntity player) {
        ClientChunkManager chunkManager = world.getChunkManager();
        int viewDistance = client.options.getClampedViewDistance();
        int centerChunkX = player.getBlockX() >> 4;
        int centerChunkZ = player.getBlockZ() >> 4;

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();
        long now = System.currentTimeMillis();

        List<SpawnerInfo> found = new ArrayList<>();
        Set<BlockPos> seenPositions = new HashSet<>();

        for (int cx = centerChunkX - viewDistance; cx <= centerChunkX + viewDistance; cx++) {
            for (int cz = centerChunkZ - viewDistance; cz <= centerChunkZ + viewDistance; cz++) {
                if (!chunkManager.isChunkLoaded(cx, cz)) {
                    continue;
                }
                WorldChunk chunk = chunkManager.getWorldChunk(cx, cz);
                if (chunk == null) {
                    continue;
                }

                for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                    if (blockEntity == null || blockEntity.isRemoved()) {
                        continue;
                    }

                    BlockPos pos = blockEntity.getPos();
                    if (!isValidSpawner(world, pos)) {
                        continue;
                    }

                    BlockPos immutablePos = pos.toImmutable();
                    if (blockEntity instanceof MobSpawnerBlockEntity mobSpawner) {
                        String label = resolveMobSpawnerName(mobSpawner, world, immutablePos);
                        long firstSeen = FIRST_SEEN_TIMES.computeIfAbsent(immutablePos, k -> now);
                        seenPositions.add(immutablePos);
                        found.add(new SpawnerInfo(immutablePos, label, false, false, firstSeen));
                    } else if (blockEntity instanceof TrialSpawnerBlockEntity trialSpawner) {
                        TrialSpawnerLogic logic = trialSpawner.getSpawner();
                        boolean ominous = logic != null && logic.isOminous();
                        String label = resolveTrialSpawnerName(trialSpawner, world);
                        long firstSeen = FIRST_SEEN_TIMES.computeIfAbsent(immutablePos, k -> now);
                        seenPositions.add(immutablePos);
                        found.add(new SpawnerInfo(immutablePos, label, true, ominous, firstSeen));
                    }
                }
            }
        }

        // Remove stale fade-in timestamps for spawners no longer present
        FIRST_SEEN_TIMES.keySet().retainAll(seenPositions);

        if (found.isEmpty()) {
            activeSpawners = List.of();
            return;
        }

        found.sort(Comparator.comparingDouble(info -> info.squaredDistanceTo(playerX, playerY, playerZ)));
        if (found.size() > MAX_DISPLAYED_SPAWNERS) {
            activeSpawners = List.copyOf(found.subList(0, MAX_DISPLAYED_SPAWNERS));
        } else {
            activeSpawners = List.copyOf(found);
        }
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
