package com.spawnerfinderplus;

import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Lightweight in-world floating label rendered above nearby spawners within 24 blocks.
 */
public final class SpawnerWorldRenderer {
    public static final double MAX_LABEL_DISTANCE = 24.0;
    private static final double MAX_LABEL_DISTANCE_SQ = MAX_LABEL_DISTANCE * MAX_LABEL_DISTANCE;
    private static final float LABEL_SCALE = 0.02f;
    private static final int LABEL_BG_COLOR = 0x70000000;
    private static final int COLOR_REGULAR = 0xFFF3F4F6;
    private static final int COLOR_TRIAL = 0xFF7DD3FC;
    private static final int COLOR_OMINOUS = 0xFFFCA5A5;

    private SpawnerWorldRenderer() {
    }

    public static void render(WorldRenderContext context) {
        List<SpawnerInfo> spawners = SpawnerScanner.getNearbySpawners();
        if (spawners.isEmpty()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) {
            return;
        }

        MatrixStack matrices = context.matrices();
        VertexConsumerProvider consumers = context.consumers();
        if (matrices == null || consumers == null) {
            return;
        }

        Camera camera = client.gameRenderer.getCamera();
        Vec3d cameraPos = camera.getCameraPos();
        TextRenderer textRenderer = client.textRenderer;

        for (SpawnerInfo info : spawners) {
            if (info.distanceSq() > MAX_LABEL_DISTANCE_SQ) {
                continue;
            }

            BlockPos pos = info.pos();
            double x = pos.getX() + 0.5 - cameraPos.x;
            double y = pos.getY() + 1.35 - cameraPos.y;
            double z = pos.getZ() + 0.5 - cameraPos.z;

            int textColor = info.ominous() ? COLOR_OMINOUS : (info.trialSpawner() ? COLOR_TRIAL : COLOR_REGULAR);
            Text label = Text.literal(info.displayName());
            float halfWidth = textRenderer.getWidth(label) / 2.0f;

            matrices.push();
            matrices.translate(x, y, z);
            matrices.multiply(camera.getRotation());
            matrices.scale(LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE);

            Matrix4f positionMatrix = matrices.peek().getPositionMatrix();
            textRenderer.draw(
                label,
                -halfWidth,
                0.0f,
                textColor,
                false,
                positionMatrix,
                consumers,
                TextRenderer.TextLayerType.NORMAL,
                LABEL_BG_COLOR,
                LightmapTextureManager.MAX_LIGHT_COORDINATE
            );

            matrices.pop();
        }
    }
}
