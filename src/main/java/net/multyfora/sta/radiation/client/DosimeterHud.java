package net.multyfora.sta.radiation.client;

import net.multyfora.sta.StaClientConfig;
import net.multyfora.sta.radiation.DeviceComponents;
import net.multyfora.sta.radiation.DosimeterItem;
import net.multyfora.sta.radiation.RadiationFormat;
import net.multyfora.sta.radiation.RadiationStatusPayload;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;

public final class DosimeterHud {

    public static final int WIDTH = 116;
    public static final int HEIGHT = 66;
    private static final int SHEET_Y = 64;
    private static final int LCD_X0 = 8;
    private static final int LCD_X1 = 108;
    private static final int LCD_Y = 18;
    private static final int INK = 0xFF26301E;

    private static float power;
    private static float previousPower;
    private static float backlight;
    private static float previousBacklight;

    private DosimeterHud() {
    }

    public static void tick(Minecraft mc) {
        previousPower = power;
        previousBacklight = backlight;
        LocalPlayer player = mc.player;
        boolean holding = player != null && !held(player).isEmpty();
        power = Mth.clamp(power + (holding ? 0.12F : -0.12F), 0.0F, 1.0F);
        boolean raised = holding && player.isUsingItem() && player.getUseItem().getItem() instanceof DosimeterItem;
        backlight = Mth.clamp(backlight + (raised ? 0.2F : -0.08F), 0.0F, 1.0F);
    }

    public static ItemStack held(LocalPlayer player) {
        if (player.getMainHandItem().getItem() instanceof DosimeterItem) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().getItem() instanceof DosimeterItem) {
            return player.getOffhandItem();
        }
        return ItemStack.EMPTY;
    }

    public static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.options.hideGui || !StaClientConfig.geigerHud()) {
            return;
        }
        float partial = delta.getGameTimeDeltaPartialTick(false);
        float shown = Mth.lerp(partial, previousPower, power);
        ItemStack device = held(player);
        if (shown <= 0.0F || device.isEmpty()) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int x = width / 2 - 91 - 8 - WIDTH;
        boolean offhandShown = !player.getOffhandItem().isEmpty() && player.getMainArm() == HumanoidArm.RIGHT;
        if (offhandShown) {
            x -= 29;
        }
        int y = height - HEIGHT - 1;
        if (x < 2) {
            x = width / 2 - 91;
            y = height - 52 - HEIGHT - (GeigerClient.active() ? RadiationHud.HEIGHT + 2 : 0);
        }
        y += Math.round((1.0F - RadiationHud.slide(shown)) * (HEIGHT + 4));

        graphics.blit(RadiationHud.TEXTURE, x, y, 0, SHEET_Y, WIDTH, HEIGHT, RadiationHud.SHEET_W,
                RadiationHud.SHEET_H);
        Font font = mc.font;
        graphics.drawString(font, Component.translatable("hud.sta.dosimeter.title"), x + 6, y + 2,
                RadiationHud.TITLE, false);

        double dose = DeviceComponents.dosimeterDose(device);
        int tier = DosimeterItem.tier(dose);
        boolean blink = mc.level != null && mc.level.getGameTime() % 16L < 8L;
        for (int i = 0; i < 3; i++) {
            if (tier > i && (i < 2 || blink)) {
                graphics.blit(RadiationHud.TEXTURE, x + 89 + i * 8, y + 3, 144 + i * 6, 8, 5, 5,
                        RadiationHud.SHEET_W, RadiationHud.SHEET_H);
            }
        }

        float light = Mth.lerp(partial, previousBacklight, backlight);
        if (light > 0.0F) {
            int alpha = (int) (light * 90.0F);
            graphics.fill(x + LCD_X0, y + LCD_Y, x + LCD_X1, y + LCD_Y + 16, (alpha << 24) | 0xD8F2A0);
        }

        boolean using = player.isUsingItem() && player.getUseItem() == device;
        boolean clearing = using && player.isShiftKeyDown();
        if (clearing) {
            float fraction = Mth.clamp((player.getTicksUsingItem() + partial) / DosimeterItem.RESET_TICKS, 0.0F, 1.0F);
            Component label = Component.translatable("hud.sta.dosimeter.reset");
            graphics.drawString(font, label, x + (LCD_X0 + LCD_X1) / 2 - font.width(label) / 2, y + LCD_Y + 2, INK,
                    false);
            int bar = Math.round(fraction * (LCD_X1 - LCD_X0 - 8));
            graphics.fill(x + LCD_X0 + 4, y + LCD_Y + 12, x + LCD_X0 + 4 + bar, y + LCD_Y + 14, INK);
        } else {
            String value = RadiationFormat.dose(dose);
            graphics.pose().pushPose();
            graphics.pose().translate(x + (LCD_X0 + LCD_X1) / 2.0F - font.width(value), y + LCD_Y + 1, 0.0F);
            graphics.pose().scale(2.0F, 2.0F, 1.0F);
            graphics.drawString(font, value, 0, 0, INK, false);
            graphics.pose().popPose();
        }

        RadiationStatusPayload status = ClientRadiation.status();
        row(graphics, font, x, y + 43, Component.translatable("hud.sta.dosimeter.rate"),
                RadiationFormat.rate(status.doseRate()));
        row(graphics, font, x, y + 56, Component.translatable("hud.sta.dosimeter.day"),
                RadiationFormat.dose(status.dayDose()));
    }

    private static void row(GuiGraphics graphics, Font font, int x, int y, Component label, String value) {
        graphics.drawString(font, label, x + 12, y, 0xFFE2E2E2, true);
        graphics.drawString(font, value, x + 108 - font.width(value), y, 0xFFFFFFFF, true);
    }
}
