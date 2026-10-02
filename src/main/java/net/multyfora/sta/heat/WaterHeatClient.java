package net.multyfora.sta.heat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.multyfora.sta.SplittheAtom;

import com.simibubi.create.content.equipment.goggles.GogglesItem;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SplittheAtom.MODID, value = Dist.CLIENT)
public class WaterHeatClient {

    private static final int REFRESH_AFTER = HeatTuning.REVALIDATE_INTERVAL;

    private static final int RETRY_AFTER = 40;

    private static final Map<BlockPos, WaterBodyInfo> KNOWN = new HashMap<>();
    private static BlockPos hovered;
    private static BlockPos lastQueried;
    private static int ticksSinceQuery;
    private static boolean overlayEnabled;

    private WaterHeatClient() {
    }

    public static void handle(WaterBodyInfo info) {
        KNOWN.put(info.pos(), info);
    }

    public static void setOverlayEnabled(boolean enabled) {
        overlayEnabled = enabled;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset();
            return;
        }

        BlockPos lookingAt = LookTarget.findFluid(mc.player);
        if (lookingAt == null ? hovered != null : !lookingAt.equals(hovered)) {
            hovered = lookingAt;
            lastQueried = null;
            KNOWN.clear();
        }
        if (hovered == null) {
            return;
        }
        ticksSinceQuery++;

        if (KNOWN.containsKey(hovered)) {

            if (!hovered.equals(lastQueried) || ticksSinceQuery >= REFRESH_AFTER) {
                lastQueried = hovered;
                ticksSinceQuery = 0;
                PacketDistributor.sendToServer(new WaterBodyQuery(hovered));
            }
            return;
        }

        if (hovered.equals(lastQueried) && ticksSinceQuery < RETRY_AFTER) {
            return;
        }
        lastQueried = hovered;
        ticksSinceQuery = 0;
        PacketDistributor.sendToServer(new WaterBodyQuery(hovered));
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "water_temperature"),
                WaterHeatClient::renderOverlay);
    }

    private static void renderOverlay(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (!overlayEnabled || mc.player == null || mc.options.hideGui || hovered == null) {
            return;
        }
        if (!GogglesItem.isWearingGoggles(mc.player)) {
            return;
        }
        WaterBodyInfo info = KNOWN.get(hovered);
        if (info == null) {
            return;
        }

        List<Component> lines = describe(info);
        if (lines.isEmpty()) {
            return;
        }
        var font = mc.font;

        int width = 0;
        for (Component line : lines) {
            width = Math.max(width, font.width(line));
        }

        int x = graphics.guiWidth() / 2 - width / 2;
        int y = graphics.guiHeight() / 2 - font.lineHeight * lines.size() - 6;
        int padding = 3;
        graphics.fill(x - padding, y - padding, x + width + padding,
                y + font.lineHeight * lines.size() + padding - 2, 0xF0100010);

        int lineY = y;
        for (Component line : lines) {
            graphics.drawString(font, line, x, lineY, 0xFFFFFF, false);
            lineY += font.lineHeight;
        }
    }

    private static List<Component> describe(WaterBodyInfo info) {
        List<Component> lines = new ArrayList<>();
        if (info.blockCount() <= 0 && !info.unheatable()) {
            return lines;
        }
        lines.add(Component.translatable("goggles.sta.water_title").withStyle(ChatFormatting.AQUA));
        if (info.unheatable()) {
            lines.add(Component.translatable("goggles.sta.too_large").withStyle(ChatFormatting.GRAY));
        } else {
            lines.add(Component.translatable("goggles.sta.temperature", kelvin(info.temperature()),
                    kelvin(info.temperature() - WaterPhysics.ZERO_CELSIUS)).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("goggles.sta.blocks", info.blockCount())
                    .withStyle(ChatFormatting.DARK_GRAY));
            if (info.boilProgress() > 0.0D) {
                lines.add(Component.translatable("goggles.sta.boiling",
                        Math.round(info.boilProgress() * 100.0D)).withStyle(ChatFormatting.GOLD));
            }
        }
        return lines;
    }

    private static String kelvin(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static void reset() {
        KNOWN.clear();
        hovered = null;
        lastQueried = null;
        ticksSinceQuery = 0;
    }
}
