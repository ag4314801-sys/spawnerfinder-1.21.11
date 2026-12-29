package com.spawnerfinderplus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import org.joml.Matrix3x2fStack;

/**
 * Compact bottom-center HUD overlay positioned directly above the hotbar/status bars
 * so it stays clear of mobile/Pojav touch controls, ChestFinder+, and server scoreboards.
 */
public final class SpawnerHudOverlay {
    // Configurable HUD anchor and scale constants
    public static final int HUD_BOTTOM_MARGIN = 58; // Distance above bottom screen edge (clears hotbar + hearts + armor)
    public static final int HUD_OFFSET_X = 0;       // Horizontal offset (+right, -left)
    public static final int HUD_OFFSET_Y = 0;       // Vertical offset (+down, -up)
    public static final float HUD_SCALE = 0.85f;    // Crisp slightly scaled-down HUD text

    private static final int PADDING_X = 7;
    private static final int PADDING_Y = 4;
    private static final int LINE_SPACING = 2;
    private static final double VERTICAL_THRESHOLD_BLOCKS = 6.0;
    private static final float FADE_IN_DURATION_MS = 320.0f;

    // Base RGB palette (alpha applied dynamically for smooth fade-in & pulse)
    private static final int BG_RGB = 0x111622;          // Dark slate charcoal
    private static final float BG_MAX_ALPHA = 0.56f;     // ~55% translucent pill
    private static final int BORDER_RGB = 0x55B8D8;      // Soft aqua-slate 1px accent border
    private static final float BORDER_MAX_ALPHA = 0.45f;

    private static final int ARROW_BASE_RGB = 0x55FFFF;  // Glowing Aqua/Cyan
    private static final int ARROW_PULSE_RGB = 0xD4FFFF; // Bright shimmer peak
    private static final int SEPARATOR_RGB = 0x7A869A;   // Subtle dot separator
    private static final int DISTANCE_RGB = 0xFFD700;    // Warm Gold/Yellow
    private static final int COORDS_RGB = 0xB8C2CC;      // Soft Cool Gray/Silver
    private static final int VERT_UP_RGB = 0xFBBF24;     // Amber ▲
    private static final int VERT_DOWN_RGB = 0xFB7185;   // Coral ▼

    // Spawner type color coding
    private static final int COLOR_ZOMBIE = 0x55FF55;    // Soft Green
    private static final int COLOR_SKELETON = 0xF0F0F0;  // Crisp White
    private static final int COLOR_SPIDER = 0xFF5555;    // Lavender-Red
    private static final int COLOR_BLAZE = 0xFFAA00;     // Gold
    private static final int COLOR_SILVERFISH = 0xCBD5E1;// Silver
    private static final int COLOR_TRIAL = 0x00E5FF;     // Bright Aqua
    private static final int COLOR_OMINOUS = 0xFF55FF;   // Magenta
    private static final int COLOR_DEFAULT = 0xE5E7EB;   // Clean Neutral White

    private static final String[] DIRECTION_ARROWS = {
        "↑", "↗", "→", "↘", "↓", "↙", "←", "↖"
    };

    private SpawnerHudOverlay() {
    }

    public static void render(DrawContext context, RenderTickCounter tickCounter) {
        List<SpawnerInfo> snapshot = SpawnerScanner.getActiveSpawners();
        if (snapshot.isEmpty()) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null || client.options.hudHidden) {
            return;
        }

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();

        // Strictly verify every entry right before rendering to prevent any ghost spawners
        List<SpawnerInfo> validEntries = new ArrayList<>(snapshot.size());
        for (SpawnerInfo info : snapshot) {
            if (SpawnerScanner.isValidSpawner(world, info.pos())) {
                validEntries.add(info);
            }
        }

        if (validEntries.isEmpty()) {
            return;
        }

        // Keep sorted live by exact 3D Euclidean distance every frame
        validEntries.sort(Comparator.comparingDouble(info -> info.squaredDistanceTo(playerX, playerY, playerZ)));
        int count = Math.min(validEntries.size(), SpawnerScanner.MAX_DISPLAYED_SPAWNERS);

        long now = System.currentTimeMillis();
        // Smooth breathing wave in [0.0, 1.0] (~2.2s period)
        float breath = (float) (0.5 + 0.5 * Math.sin(now * 0.0028));
        int pulsedArrowRgb = lerpRgb(ARROW_BASE_RGB, ARROW_PULSE_RGB, breath * 0.65f);

        TextRenderer textRenderer = client.textRenderer;
        List<RenderedLine> lines = new ArrayList<>(count);
        int maxLineWidth = 0;
        float maxFade = 0.0f;

        for (int i = 0; i < count; i++) {
            SpawnerInfo info = validEntries.get(i);
            BlockPos pos = info.pos();

            double dx = (pos.getX() + 0.5) - playerX;
            double dy = (pos.getY() + 0.5) - playerY;
            double dz = (pos.getZ() + 0.5) - playerZ;
            int distMeters = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));

            String arrow = computeDirectionArrow(dx, dz, player.getYaw());
            String typeText = info.displayName();
            String sepText = " • ";
            String distText = distMeters + "m";
            String coordText = " (" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + ")";

            String vertText = "";
            int vertRgb = COORDS_RGB;
            if (dy > VERTICAL_THRESHOLD_BLOCKS) {
                vertText = " ▲";
                vertRgb = VERT_UP_RGB;
            } else if (dy < -VERTICAL_THRESHOLD_BLOCKS) {
                vertText = " ▼";
                vertRgb = VERT_DOWN_RGB;
            }

            float rawProgress = Math.min(1.0f, Math.max(0.0f, (now - info.firstSeenMillis()) / FADE_IN_DURATION_MS));
            float fade = rawProgress * rawProgress * (3.0f - 2.0f * rawProgress); // smoothstep
            if (fade > maxFade) {
                maxFade = fade;
            }

            int baseTypeRgb = resolveTypeRgb(info);
            // Gentle highlight shimmer on the closest spawner's type label
            int finalTypeRgb = (i == 0) ? lerpRgb(baseTypeRgb, 0xFFFFFF, breath * 0.18f) : baseTypeRgb;

            int lineWidth = textRenderer.getWidth(arrow + " ")
                + textRenderer.getWidth(typeText)
                + textRenderer.getWidth(sepText)
                + textRenderer.getWidth(distText)
                + textRenderer.getWidth(coordText)
                + (vertText.isEmpty() ? 0 : textRenderer.getWidth(vertText));

            if (lineWidth > maxLineWidth) {
                maxLineWidth = lineWidth;
            }

            lines.add(new RenderedLine(
                arrow + " ",
                typeText,
                sepText,
                distText,
                coordText,
                vertText,
                pulsedArrowRgb,
                finalTypeRgb,
                vertRgb,
                fade
            ));
        }

        if (maxFade < 0.04f) {
            return;
        }

        int lineHeight = textRenderer.fontHeight;
        int boxWidth = maxLineWidth + (PADDING_X * 2);
        int boxHeight = (count * lineHeight) + ((count - 1) * LINE_SPACING) + (PADDING_Y * 2);

        float scaledWidth = boxWidth * HUD_SCALE;
        float scaledHeight = boxHeight * HUD_SCALE;

        float anchorX = (context.getScaledWindowWidth() - scaledWidth) * 0.5f + HUD_OFFSET_X;
        float anchorY = (context.getScaledWindowHeight() - HUD_BOTTOM_MARGIN - scaledHeight) + HUD_OFFSET_Y;

        int bgColor = withAlpha(BG_RGB, BG_MAX_ALPHA * maxFade);
        int borderColor = withAlpha(BORDER_RGB, BORDER_MAX_ALPHA * maxFade);

        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(anchorX, anchorY);
        matrices.scale(HUD_SCALE, HUD_SCALE);

        // Sleek rounded-corner translucent dark pill (1px trimmed corners)
        drawRoundedPill(context, 0, 0, boxWidth, boxHeight, bgColor, borderColor);

        int textY = PADDING_Y;
        for (RenderedLine line : lines) {
            int alphaByte = Math.round(255.0f * line.fade());
            if (alphaByte >= 8) {
                int cursorX = PADDING_X;

                cursorX = drawSegment(context, textRenderer, line.arrow(), cursorX, textY, withAlphaByte(line.arrowRgb(), alphaByte));
                cursorX = drawSegment(context, textRenderer, line.type(), cursorX, textY, withAlphaByte(line.typeRgb(), alphaByte));
                cursorX = drawSegment(context, textRenderer, line.separator(), cursorX, textY, withAlphaByte(SEPARATOR_RGB, alphaByte));
                cursorX = drawSegment(context, textRenderer, line.distance(), cursorX, textY, withAlphaByte(DISTANCE_RGB, alphaByte));
                cursorX = drawSegment(context, textRenderer, line.coords(), cursorX, textY, withAlphaByte(COORDS_RGB, alphaByte));

                if (!line.vertical().isEmpty()) {
                    drawSegment(context, textRenderer, line.vertical(), cursorX, textY, withAlphaByte(line.verticalRgb(), alphaByte));
                }
            }
            textY += lineHeight + LINE_SPACING;
        }

        matrices.popMatrix();
    }

    private static int drawSegment(DrawContext context, TextRenderer textRenderer, String text, int x, int y, int argb) {
        context.drawText(textRenderer, text, x, y, argb, true);
        return x + textRenderer.getWidth(text);
    }

    private static void drawRoundedPill(DrawContext context, int x, int y, int w, int h, int fillColor, int borderColor) {
        // Interior fill with 1px rounded corners
        context.fill(x + 1, y + 1, x + w - 1, y + h - 1, fillColor);

        // Thin 1px accent border (corners omitted for a clean rounded pill silhouette)
        context.fill(x + 1, y, x + w - 1, y + 1, borderColor);             // Top edge
        context.fill(x + 1, y + h - 1, x + w - 1, y + h, borderColor);     // Bottom edge
        context.fill(x, y + 1, x + 1, y + h - 1, borderColor);             // Left edge
        context.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);     // Right edge
    }

    public static int resolveTypeRgb(SpawnerInfo info) {
        if (info.ominous()) {
            return COLOR_OMINOUS;
        }
        if (info.trialSpawner()) {
            return COLOR_TRIAL;
        }

        String lower = info.displayName().toLowerCase(Locale.ROOT);
        if (lower.contains("zombie") || lower.contains("husk") || lower.contains("drowned")) {
            return COLOR_ZOMBIE;
        }
        if (lower.contains("skeleton") || lower.contains("stray") || lower.contains("bogged")) {
            return COLOR_SKELETON;
        }
        if (lower.contains("spider")) {
            return COLOR_SPIDER;
        }
        if (lower.contains("blaze") || lower.contains("magma")) {
            return COLOR_BLAZE;
        }
        if (lower.contains("silverfish")) {
            return COLOR_SILVERFISH;
        }
        return COLOR_DEFAULT;
    }

    private static int withAlpha(int rgb, float alpha) {
        int a = Math.max(0, Math.min(255, Math.round(alpha * 255.0f)));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int withAlphaByte(int rgb, int alphaByte) {
        int a = Math.max(0, Math.min(255, alphaByte));
        return (a << 24) | (rgb & 0x00FFFFFF);
    }

    private static int lerpRgb(int rgbA, int rgbB, float t) {
        float clamped = Math.max(0.0f, Math.min(1.0f, t));
        int rA = (rgbA >> 16) & 0xFF;
        int gA = (rgbA >> 8) & 0xFF;
        int bA = rgbA & 0xFF;

        int rB = (rgbB >> 16) & 0xFF;
        int gB = (rgbB >> 8) & 0xFF;
        int bB = rgbB & 0xFF;

        int r = Math.round(rA + (rB - rA) * clamped);
        int g = Math.round(gA + (gB - gA) * clamped);
        int b = Math.round(bA + (bB - bA) * clamped);
        return (r << 16) | (g << 8) | b;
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

    private record RenderedLine(
        String arrow,
        String type,
        String separator,
        String distance,
        String coords,
        String vertical,
        int arrowRgb,
        int typeRgb,
        int verticalRgb,
        float fade
    ) {
    }
}
