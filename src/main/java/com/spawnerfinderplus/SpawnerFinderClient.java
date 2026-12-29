package com.spawnerfinderplus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.util.Identifier;

public final class SpawnerFinderClient implements ClientModInitializer {
    public static final String MOD_ID = "spawnerfinderplus";
    public static final Identifier HUD_LAYER_ID = Identifier.of(MOD_ID, "spawner_hud");

    @Override
    public void onInitializeClient() {
        // Periodic block-entity scanner (10-tick full rebuild + every-tick ghost pruning)
        ClientTickEvents.END_CLIENT_TICK.register(SpawnerScanner::onClientTick);

        // Immediately clear cached spawners on server/world disconnect
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SpawnerScanner.clear());

        // Compact bottom-center HUD overlay (auto-hides when no valid spawners are nearby)
        HudElementRegistry.attachElementAfter(
            VanillaHudElements.HOTBAR,
            HUD_LAYER_ID,
            SpawnerHudOverlay::render
        );

        // Lightweight in-world floating label for verified spawners within 24 blocks
        WorldRenderEvents.END_MAIN.register(SpawnerWorldRenderer::render);
    }
}
