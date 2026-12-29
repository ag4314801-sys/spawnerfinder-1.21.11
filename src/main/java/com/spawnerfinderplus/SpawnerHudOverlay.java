package com.spawnerfinderplus;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.util.math.BlockPos;

/**
 * Compact top-right HUD overlay anchored out of the way of other mods (e.g., ChestFinder+).
 * Automatically hides completely when no spawners are present in loaded chunks.
 */
public final class SpawnerHudOverlay {
    // Configurable HUD anchor margins and offsets (pixels from top-right corner)
    public static final int HUD_MARGIN_X = 8;
    public static final int HUD_MARGIN_Y = 8;
    public static final int HUD_OFFSET_X = 0;
    public static final int HUD_OFFSET_Y = 0;

    private static final int PADDING_X = 6;
    private static final int PADDING_Y = 4;
    private static final int LINE_SPACING = 2;
    private static final double VERTICAL_THRESHOLD_BLOCKS = 8.0;

    // ARGB colors (1.21.6+ requires explicit alpha channel)
    private static final int BG_COLOR = 0xB010141C;
    private static final int BORDER_COLOR = 0x554A5568;
    private static final int COLOR_REGULAR = 0xFFF3F4F6;
    private static final int COLOR_TRIAL = 0xFF7DD3FC;
    private static final int COLOR_OMINOUS = 0xFFFCA5A5;

    private static final String[] DIRECTION_ARROWS = {
        "↑", "↗", "→", "↘", "↓", "↙", "←", "↖"
    };

    private SpawnerHudOverlay() {
    }

    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        List<SpawnerInfo> spawners = SpawnerScanner.getNearbySpawners();
        if (spawners.isEmpty()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        if (player == null || client.world == null || client.options.hudHidden) {
            return;
        }

        TextRenderer textRenderer = client.textRenderer;
        int count = spawners.size();
        String[] lines = new String[count];
        int[] colors = new int[count];

        int maxTextWidth = 0;
        for (int i = 0; i < count; i++) {
            SpawnerInfo info = spawners.get(i);
            String line = formatEntry(info, player);
            lines[i] = line;
            colors[i] = resolveLineColor(info);

            int width = textRenderer.getWidth(line);
            if (width > maxTextWidth) {
                maxTextWidth = width;
            }
        }

        int lineHeight = textRenderer.fontHeight;
        int boxWidth = maxTextWidth + (PADDING_X * 2);
        int boxHeight = (count * lineHeight) + ((count - 1) * LINE_SPACING) + (PADDING_Y * 2);

        int screenWidth = context.getScaledWindowWidth();
        int x1 = screenWidth - HUD_MARGIN_X - boxWidth + HUD_OFFSET_X;
        int y1 = HUD_MARGIN_Y + HUD_OFFSET_Y;
        int x2 = x1 + boxWidth;
        int y2 = y1 + boxHeight;

        // Translucent dark pill/box background
        context.fill(x1, y1, x2, y2, BG_COLOR);

        // Subtle 1px outline
        context.fill(x1, y1, x2, y1 + 1, BORDER_COLOR);
        context.fill(x1, y2 - 1, x2, y2, BORDER_COLOR);
        context.fill(x1, y1 + 1, x1 + 1, y2 - 1, BORDER_COLOR);
        context.fill(x2 - 1, y1 + 1, x2, y2 - 1, BORDER_COLOR);

        int textX = x1 + PADDING_X;
        int textY = y1 + PADDING_Y;
        for (int i = 0; i < count; i++) {
            context.drawText(textRenderer, lines[i], textX, textY, colors[i], true);
            textY += lineHeight + LINE_SPACING;
        }
    }

    private static int resolveLineColor(SpawnerInfo info) {
        if (info.ominous()) {
            return COLOR_OMINOUS;
        }
        if (info.trialSpawner()) {
            return COLOR_TRIAL;
        }
        return COLOR_REGULAR;
    }

    private static String formatEntry(SpawnerInfo info, ClientPlayerEntity player) {
        BlockPos pos = info.pos();
        double dx = (pos.getX() + 0.5) - player.getX();
        double dy = (pos.getY() + 0.5) - player.getY();
        double dz = (pos.getZ() + 0.5) - player.getZ();

        String arrow = computeDirectionArrow(dx, dz, player.getYaw());
        String verticalSuffix = "";
        if (dy > VERTICAL_THRESHOLD_BLOCKS) {
            verticalSuffix = " ▲";
        } else if (dy < -VERTICAL_THRESHOLD_BLOCKS) {
            verticalSuffix = " ▼";
        }

        return arrow + " " + info.displayName() + " • " + info.distanceMeters() + "m" + verticalSuffix;
    }

    /**
     * Computes an 8-way relative direction arrow comparing the player's horizontal look
     * direction to the XZ vector pointing toward the spawner.
     */
    private static String computeDirectionArrow(double dx, double dz, float playerYawDegrees) {
        if (dx * dx + dz * dz < 1.0E-4) {
            return "↑";
        }

        double yawRad = Math.toRadians(playerYawDegrees);
        // Minecraft yaw: 0 = South (+Z), 90 = West (-X), 180 = North (-Z), -90 = East (+X)
        double forwardX = -Math.sin(yawRad);
        double forwardZ = Math.cos(yawRad);
        double rightX = -Math.cos(yawRad);
        double rightZ = -Math.sin(yawRad);

        double forwardComponent = dx * forwardX + dz * forwardZ;
        double rightComponent = dx * rightX + dz * rightZ;

        double relativeAngleDeg = Math.toDegrees(Math.atan2(rightComponent, forwardComponent));
        int sector = (int) Math.floor(((relativeAngleDeg + 22.5 + 360.0) % 360.0) / 45.0) & 7;
        return DIRECTION_ARROWS[sector];
    }
}
