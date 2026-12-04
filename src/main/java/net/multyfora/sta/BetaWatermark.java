package net.multyfora.sta;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID, value = Dist.CLIENT)
public final class BetaWatermark {

    private static final Component TEXT = Component.literal("Split the Atom Beta test " + version() + ". Not for share");

    private BetaWatermark() {
    }

    private static String version() {
        return ModList.get().getModContainerById(SplittheAtom.MODID)
                .map(container -> "v" + container.getModInfo().getVersion())
                .orElse("");
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (Minecraft.getInstance().screen == null) {
            draw(event.getGuiGraphics(), 0);
        }
    }

    @SubscribeEvent
    public static void onRenderScreen(ScreenEvent.Render.Post event) {
        Font font = Minecraft.getInstance().font;
        draw(event.getGuiGraphics(), event.getScreen() instanceof TitleScreen ? font.lineHeight + 1 : 0);
    }

    private static void draw(GuiGraphics graphics, int lift) {
        Font font = Minecraft.getInstance().font;
        int x = graphics.guiWidth() - font.width(TEXT) - 2;
        int y = graphics.guiHeight() - font.lineHeight - 1 - lift;
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 1000);
        graphics.drawString(font, TEXT, x, y, 0xB0FFFFFF, true);
        graphics.pose().popPose();
    }
}
