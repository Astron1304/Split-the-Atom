package net.multyfora.sta.pump;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = SplittheAtom.MODID, value = Dist.CLIENT)
public class PumpFilterWheel {

    private static final int HOLD_TICKS = 6;
    private static final int PAGE_SIZE = 10;
    private static final double SELECT_RADIUS = 10.0;
    private static final int WHEEL_RADIUS = 80;
    private static final int ICON_SIZE = 24;
    private static final int HOLD_DOT_RADIUS = 16;
    private static final int OPEN_ANIM_TICKS = 6;
    private static final double STAGGER = 0.04;
    private static final int RING_SEGMENTS = 72;
    private static final double TAU = Math.PI * 2.0;

    private static BlockPos pos;
    private static int holdTicks;
    private static boolean open;
    private static List<Fluid> fluids = List.of();
    private static int page;
    private static int openTicks;
    private static double baseX;
    private static double baseY;
    private static int settleTicks;
    private static int selectedIndex = -1;

    private PumpFilterWheel() {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            reset(mc, false);
            return;
        }
        if (open) {
            tickOpen(mc);
            return;
        }

        BlockPos aimed = aimedSlot(mc);
        if (aimed == null) {
            holdTicks = 0;
            pos = null;
            return;
        }
        if (!aimed.equals(pos)) {
            pos = aimed;
            holdTicks = 0;
        }
        holdTicks++;
        if (holdTicks >= HOLD_TICKS)
            openWheel(mc);
    }

    private static BlockPos aimedSlot(Minecraft mc) {
        if (mc.screen != null || !mc.options.keyUse.isDown())
            return null;
        if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            return null;
        if (!(mc.level.getBlockEntity(hit.getBlockPos()) instanceof IndustrialPumpBlockEntity pump))
            return null;
        PumpFilteringBehaviour filter = pump.getFiltering();
        if (filter == null || !filter.testHit(hit.getLocation()))
            return null;
        return hit.getBlockPos();
    }

    @SubscribeEvent
    public static void onClickInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem())
            return;
        if (!open && holdTicks <= 0)
            return;
        event.setSwingHand(false);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!open)
            return;
        event.setCanceled(true);
        if (event.getScrollDeltaY() == 0)
            return;
        int pages = pageCount();
        if (pages <= 1)
            return;
        int direction = event.getScrollDeltaY() > 0 ? -1 : 1;
        page = (page + direction + pages) % pages;
        selectedIndex = -1;
        openTicks = 0;
    }

    private static void openWheel(Minecraft mc) {
        open = true;
        holdTicks = 0;
        openTicks = 0;

        fluids = new ArrayList<>();
        for (Fluid fluid : BuiltInRegistries.FLUID) {
            if (fluid == Fluids.EMPTY)
                continue;
            if (fluid instanceof FlowingFluid flowing && flowing.getSource() != fluid)
                continue;
            fluids.add(fluid);
        }
        fluids.sort(Comparator.comparingInt((Fluid fluid) -> namespaceRank(BuiltInRegistries.FLUID.getKey(fluid)))
                .thenComparing(BuiltInRegistries.FLUID::getKey));

        page = 0;
        selectedIndex = -1;
        if (pos != null && mc.level.getBlockEntity(pos) instanceof IndustrialPumpBlockEntity pump) {
            ResourceLocation current = pump.getFilterFluid();
            if (current != null)
                for (int i = 0; i < fluids.size(); i++)
                    if (current.equals(BuiltInRegistries.FLUID.getKey(fluids.get(i)))) {
                        page = i / PAGE_SIZE;
                        selectedIndex = i % PAGE_SIZE + 1;
                        break;
                    }
        }

        mc.mouseHandler.releaseMouse();
        mc.mouseHandler.setIgnoreFirstMove();
        baseX = mc.mouseHandler.xpos();
        baseY = mc.mouseHandler.ypos();
        settleTicks = 1;
    }

    private static void tickOpen(Minecraft mc) {
        boolean released = !mc.options.keyUse.isDown();
        boolean interrupted = mc.screen != null || mc.level == null || mc.player == null;
        if (released || interrupted) {
            if (released && !interrupted)
                apply(mc);
            reset(mc, released && !interrupted);
            return;
        }
        if (mc.options.keyAttack.isDown()) {
            reset(mc, true);
            return;
        }

        if (openTicks < OPEN_ANIM_TICKS)
            openTicks++;

        double x = mc.mouseHandler.xpos();
        double y = mc.mouseHandler.ypos();
        if (settleTicks > 0) {
            baseX = x;
            baseY = y;
            settleTicks--;
            return;
        }

        double scale = (double) mc.getWindow().getGuiScaledWidth() / mc.getWindow().getScreenWidth();
        double scaleH = (double) mc.getWindow().getGuiScaledHeight() / mc.getWindow().getScreenHeight();
        double dx = (x - baseX) * scale;
        double dy = (y - baseY) * scaleH;

        double distance = Math.sqrt(dx * dx + dy * dy);
        if (distance < SELECT_RADIUS)
            return;

        int sectors = fluidsOnPage() + 1;
        double step = TAU / sectors;
        double angle = Math.atan2(dy, dx) + Math.PI / 2.0;
        angle = ((angle % TAU) + TAU) % TAU;
        selectedIndex = Math.min(sectors - 1, (int) (angle / step));
    }

    private static void apply(Minecraft mc) {
        if (pos == null || selectedIndex < 0)
            return;
        ResourceLocation fluid = selectedIndex == 0 ? null
                : BuiltInRegistries.FLUID.getKey(fluidAt(selectedIndex));
        PacketDistributor.sendToServer(new PumpFilterSelectPayload(pos, fluid));
    }

    private static void reset(Minecraft mc, boolean regrab) {
        if (open && regrab && mc.screen == null)
            mc.mouseHandler.grabMouse();
        open = false;
        holdTicks = 0;
        pos = null;
        selectedIndex = -1;
        fluids = List.of();
        page = 0;
        openTicks = 0;
        settleTicks = 0;
    }

    private static int pageCount() {
        return Math.max(1, (fluids.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    private static int fluidsOnPage() {
        return Math.min(PAGE_SIZE, fluids.size() - page * PAGE_SIZE);
    }

    private static Fluid fluidAt(int sector) {
        return fluids.get(page * PAGE_SIZE + (sector - 1));
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR,
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "pump_filter_wheel"),
                PumpFilterWheel::render);
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null)
            return;
        if (!open && holdTicks <= 0)
            return;

        int centerX = graphics.guiWidth() / 2;
        int centerY = graphics.guiHeight() / 2;

        if (!open) {
            renderHoldProgress(graphics, centerX, centerY);
            return;
        }

        float p = Mth.clamp((openTicks + delta.getGameTimeDeltaPartialTick(false)) / OPEN_ANIM_TICKS, 0f, 1f);
        int sectors = fluidsOnPage() + 1;
        double step = 360.0 / sectors;

        renderRing(graphics, centerX, centerY, p);

        double maxDelay = (sectors - 1) * STAGGER;
        double denom = Math.max(0.001, 1.0 - maxDelay);
        for (int i = 0; i < sectors; i++) {
            double pi = clamp01((p - i * STAGGER) / denom);
            if (pi <= 0)
                continue;

            double radius = WHEEL_RADIUS * easeOutBack(pi);
            double mid = Math.toRadians(-90.0 + step * (i + 0.5));
            int x = (int) Math.round(centerX + Math.cos(mid) * radius - ICON_SIZE / 2.0);
            int y = (int) Math.round(centerY + Math.sin(mid) * radius - ICON_SIZE / 2.0);
            float scale = 0.5f + 0.5f * (float) pi;
            float alpha = (float) pi;

            graphics.pose().pushPose();
            double scx = x + ICON_SIZE / 2.0;
            double scy = y + ICON_SIZE / 2.0;
            graphics.pose().translate(scx, scy, 0);
            graphics.pose().scale(scale, scale, 1);
            graphics.pose().translate(-scx, -scy, 0);

            if (i == 0)
                drawAnyIcon(graphics, mc, x, y, alpha);
            else
                drawFluidIcon(graphics, mc, x, y, fluidAt(i), alpha);
            if (i == selectedIndex)
                graphics.renderOutline(x - 2, y - 2, ICON_SIZE + 4, ICON_SIZE + 4,
                        alphaColor(alpha, 0xFFFFFF));

            graphics.pose().popPose();
        }

        if (selectedIndex >= 0) {
            Component label = selectedIndex == 0
                    ? Component.translatable("gui.sta.pump_filter.any")
                    : fluidAt(selectedIndex).getFluidType().getDescription();
            int width = mc.font.width(label);
            int y = centerY + WHEEL_RADIUS + ICON_SIZE / 2 + 6 + (int) ((1.0 - p) * 6);
            graphics.drawString(mc.font, label, centerX - width / 2, y,
                    alphaColor(p, 0xFFFFFF), true);
        }

        int pages = pageCount();
        if (pages > 1) {
            Component pageLabel = Component.literal((page + 1) + " / " + pages);
            int width = mc.font.width(pageLabel);
            int y = centerY - WHEEL_RADIUS - ICON_SIZE / 2 - 16;
            graphics.drawString(mc.font, pageLabel, centerX - width / 2, y,
                    alphaColor(p, 0xC0C0C0), true);
        }
    }

    private static void renderRing(GuiGraphics graphics, int centerX, int centerY, float p) {
        int alpha = (int) (120 * p);
        if (alpha < 4)
            return;
        double radius = WHEEL_RADIUS * (0.3 + 0.7 * easeOutCubic(p));
        int color = (Math.min(255, alpha) << 24) | 0x141C2E;
        for (int s = 0; s < RING_SEGMENTS; s++) {
            double a = Math.toRadians(-90.0 + 360.0 * s / RING_SEGMENTS);
            int x = (int) Math.round(centerX + Math.cos(a) * radius);
            int y = (int) Math.round(centerY + Math.sin(a) * radius);
            graphics.fill(x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    private static void renderHoldProgress(GuiGraphics graphics, int centerX, int centerY) {
        for (int i = 0; i < holdTicks; i++) {
            double angle = Math.toRadians(-90.0 + (i + 0.5) * (360.0 / HOLD_TICKS));
            int x = (int) Math.round(centerX + Math.cos(angle) * HOLD_DOT_RADIUS - 2);
            int y = (int) Math.round(centerY + Math.sin(angle) * HOLD_DOT_RADIUS - 2);
            graphics.fill(x, y, x + 4, y + 4, 0xFFFFFFFF);
        }
    }

    private static void drawFluidIcon(GuiGraphics graphics, Minecraft mc, int x, int y, Fluid fluid,
                                      float alpha) {
        IClientFluidTypeExtensions props = IClientFluidTypeExtensions.of(fluid);
        TextureAtlasSprite sprite = mc.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(props.getStillTexture());
        int tint = props.getTintColor();
        graphics.blit(x, y, 0, ICON_SIZE, ICON_SIZE, sprite,
                ((tint >> 16) & 0xFF) / 255f,
                ((tint >> 8) & 0xFF) / 255f,
                (tint & 0xFF) / 255f,
                ((tint >> 24) & 0xFF) / 255f * alpha);
    }

    private static void drawAnyIcon(GuiGraphics graphics, Minecraft mc, int x, int y, float alpha) {
        int bg = Math.max(4, Math.min(160, (int) (0xA0 * alpha)));
        graphics.fill(x, y, x + ICON_SIZE, y + ICON_SIZE, bg << 24);
        graphics.renderOutline(x, y, ICON_SIZE, ICON_SIZE, alphaColor(alpha, 0xBBBBBB));
        Component any = Component.literal("X");
        graphics.drawCenteredString(mc.font, any, x + ICON_SIZE / 2,
                y + (ICON_SIZE - mc.font.lineHeight) / 2, alphaColor(alpha, 0xFF6666));
    }

    private static int alphaColor(float alpha, int rgb) {
        int a = Math.max(4, Math.min(255, (int) (alpha * 255.0f)));
        return (a << 24) | rgb;
    }

    private static int namespaceRank(ResourceLocation id) {
        if (id.getNamespace().equals(ResourceLocation.DEFAULT_NAMESPACE))
            return 0;
        if (id.getNamespace().equals(SplittheAtom.MODID))
            return 1;
        return 2;
    }

    private static double clamp01(double t) {
        return Math.max(0.0, Math.min(1.0, t));
    }

    private static double easeOutBack(double t) {
        if (t <= 0)
            return 0;
        if (t >= 1)
            return 1;
        double c1 = 1.70158;
        double c3 = c1 + 1.0;
        double u = t - 1.0;
        return 1.0 + c3 * u * u * u + c1 * u * u;
    }

    private static double easeOutCubic(double t) {
        if (t <= 0)
            return 0;
        if (t >= 1)
            return 1;
        double u = 1.0 - t;
        return 1.0 - u * u * u;
    }
}
