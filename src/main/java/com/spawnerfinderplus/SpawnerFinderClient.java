package com.spawnerfinderplus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.util.Identifier;

public final class SpawnerFinderClient implements ClientModInitializer {
    public static final String MOD_ID = "spawnerfinderplus";
    public static final Identifier HUD_LAYER_ID = Identifier.of(MOD_ID, "spawner_hud");

    @Override
    public void onInitializeClient() {
        // Periodic block-entity scanner (runs every 15 ticks, zero full-block chunk scans)
        ClientTickEvents.END_CLIENT_TICK.register(SpawnerScanner::onClientTick);

        // Compact top-right HUD overlay (auto-hides when no spawners are in loaded chunks)
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.HOTBAR,
            HUD_LAYER_ID,
            SpawnerHudOverlay::render
        );

        // Lightweight in-world floating label for spawners within 24 blocks
        WorldRenderEvents.END_MAIN.register(SpawnerWorldRenderer::render);
    }
}
