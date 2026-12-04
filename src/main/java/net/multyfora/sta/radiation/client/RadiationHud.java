package net.multyfora.sta.radiation.client;

import java.util.Locale;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.radiation.GeigerCounterItem;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class RadiationHud {

    public static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "textures/gui/radiation_hud.png");
    public static final int SHEET_W = 256;
    public static final int SHEET_H = 256;
    public static final int TITLE = 0xFF4A2A0A;
    public static final int WIDTH = 140;
    public static final int HEIGHT = 56;

    private static final int PIVOT_X = 28;
    private static final int PIVOT_Y = 47;
    private static final int NEEDLE = 22;
    private static final double SWEEP = Math.toRadians(52.0D);
    private static final int FIELD_X0 = 57;
    private static final int FIELD_X1 = 135;

    private static int flash;

    private RadiationHud() {
    }

    public static void tick(int counts) {
        if (counts > 0) {
            flash = 2;
        } else if (flash > 0) {
            flash--;
        }
    }

    public static float slide(float power) {
        float u = 1.0F - power;
        return 1.0F - u * u * u;
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !StaClientConfig.geigerHud() || !GeigerClient.active()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float power = GeigerClient.power(partial);
        if (power <= 0.0F) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int x = width / 2 + 91 + 8;
        int y = height - HEIGHT - 1;
        if (x + WIDTH > width - 2) {
            x = width / 2 + 91 - WIDTH;
            y = height - 52 - HEIGHT;
        }
        y += Math.round((1.0F - slide(power)) * (HEIGHT + 4));

        graphics.blit(TEXTURE, x, y, 0, 0, WIDTH, HEIGHT, SHEET_W, SHEET_H);
        Font font = mc.font;
        graphics.drawString(font, Component.translatable("hud.sta.geiger.title"), x + 6, y + 2, TITLE, false);

        double gray = GeigerClient.measuredGray();
        int tier = GeigerCounterItem.tier(gray);
        if (flash > 0 || tier >= 4) {
            int lamp = tier >= 3 ? 2 : tier >= 2 ? 1 : 0;
            graphics.blit(TEXTURE, x + 128, y + 3, 144 + lamp * 6, 0, 5, 5, SHEET_W, SHEET_H);
        }
        drawNeedle(graphics, x + PIVOT_X, y + PIVOT_Y, GeigerClient.needle(partial));

        String value = format(gray);
        int centre = x + (FIELD_X0 + FIELD_X1) / 2;
        graphics.drawString(font, value, centre - font.width(value) / 2, y + 20, 0xFFFFFFFF, true);
        int colour = switch (tier) {
            case 0, 1 -> 0xFF9ED67E;
            case 2 -> 0xFFF0D070;
            case 3 -> 0xFFF09050;
            default -> (mc.level != null && mc.level.getGameTime() % 10L < 5L) ? 0xFFFF5040 : 0xFFC03020;
        };
        Component label = Component.translatable("hud.sta.geiger.tier." + tier);
        graphics.drawString(font, label, centre - font.width(label) / 2, y + 40, colour, false);
    }

    private static void drawNeedle(GuiGraphics graphics, int pivotX, int pivotY, float position) {
        double angle = -SWEEP + 2.0D * SWEEP * Mth.clamp(position, 0.0F, 1.02F);
        double dx = Math.sin(angle);
        double dy = -Math.cos(angle);
        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        for (double t = 3.0D; t <= NEEDLE; t += 0.35D) {
            int px = pivotX + (int) Math.round(dx * t - 0.5D);
            int py = pivotY + (int) Math.round(dy * t - 0.5D);
            if (px == lastX && py == lastY) {
                continue;
            }
            lastX = px;
            lastY = py;
            int colour = t > NEEDLE - 6 ? 0xFFB0281E : 0xFF26201A;
            graphics.fill(px, py, px + 1, py + 1, colour);
        }
        graphics.fill(pivotX - 1, pivotY - 1, pivotX + 1, pivotY + 1, 0xFF3A322A);
    }

    public static String format(double gray) {
        if (gray < 1.0E-6D) {
            return String.format(Locale.ROOT, "%.2f µGy/h", gray * 1.0E6D);
        }
        if (gray < 1.0E-3D) {
            double micro = gray * 1.0E6D;
            return String.format(Locale.ROOT, micro < 10.0D ? "%.2f µGy/h" : micro < 100.0D ? "%.1f µGy/h"
                    : "%.0f µGy/h", micro);
        }
        if (gray < 1.0D) {
            double milli = gray * 1.0E3D;
            return String.format(Locale.ROOT, milli < 10.0D ? "%.2f mGy/h" : milli < 100.0D ? "%.1f mGy/h"
                    : "%.0f mGy/h", milli);
        }
        return String.format(Locale.ROOT, gray < 10.0D ? "%.2f Gy/h" : "%.1f Gy/h", gray);
    }
}
