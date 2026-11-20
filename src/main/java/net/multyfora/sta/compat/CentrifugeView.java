package net.multyfora.sta.compat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class CentrifugeView {

    public static final int WIDTH = 140;
    public static final int HEIGHT = 50;
    public static final int INPUT_Y = 15;
    public static final int OUTPUT_X = 116;
    public static final int PRODUCT_Y = 4;
    public static final int WASTE_Y = 26;
    public static final int ARROW_X = 86;
    public static final int ARROW_Y = 16;
    public static final int SPEED_Y = 41;
    public static final int TEXT_COLOR = 0xFF808080;

    private static final int MACHINE_X = 48;
    private static final int MACHINE_Y = 6;
    private static final float MACHINE_SCALE = 2.0F;
    private static final int MACHINE_CENTER = MACHINE_X + 16;

    private CentrifugeView() {
    }

    public static int inputX(int index, int count) {
        return count == 1 ? 14 : 4 + index * 20;
    }

    public static int speedX(Component text) {
        return MACHINE_CENTER - Minecraft.getInstance().font.width(text) / 2;
    }

    public static void drawMachine(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().translate(MACHINE_X, MACHINE_Y, 0.0F);
        graphics.pose().scale(MACHINE_SCALE, MACHINE_SCALE, 1.0F);
        graphics.renderItem(new ItemStack(SplittheAtom.BASIC_CENTRIFUGE.get()), 0, 0);
        graphics.pose().popPose();
    }
}
