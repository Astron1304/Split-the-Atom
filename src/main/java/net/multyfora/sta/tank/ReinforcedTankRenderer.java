package net.multyfora.sta.tank;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankRenderer;

import net.multyfora.sta.reactor.HeatPipeNetwork;

import net.createmod.catnip.platform.NeoForgeCatnipServices;
import net.createmod.catnip.render.FluidRenderHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

public class ReinforcedTankRenderer extends FluidTankRenderer {

    private static final ResourceLocation TUBE_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sta", "block/reactor_heat_pipe_tube");
    private static final ResourceLocation STRIP_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sta", "block/reactor_heat_pipe_tube_strip");
    private static final ResourceLocation STEEL_TEXTURE =
            ResourceLocation.fromNamespaceAndPath("sta", "block/reactor_heat_pipe_steel");
    private static final int RESCAN_TICKS = 10;
    private static final float BUNDLE_WATER_ALPHA = 0.35F;
    private static final long RELIGHT_NANOS = 50_000_000L;
    private static final int BUNDLE_WATER_TINT = 0x4A9CB4;
    private static final Direction[] DIRECTIONS = Direction.values();

    private static final Map<ReinforcedTankBlockEntity, Bundle> BUNDLES = new WeakHashMap<>();
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ExecutorService PLANNER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "sta steam generator tubes");
        thread.setDaemon(true);
        return thread;
    });
    private static final int[][] WIND_FORWARD = { { 0, 0 }, { 0, 1 }, { 1, 1 }, { 1, 0 } };
    private static final int[][] WIND_BACK = { { 0, 0 }, { 1, 0 }, { 1, 1 }, { 0, 1 } };

    public ReinforcedTankRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderSafe(FluidTankBlockEntity blockEntity, float partialTicks, PoseStack ms,
            MultiBufferSource buffer, int light, int overlay) {
        if (!(blockEntity instanceof ReinforcedTankBlockEntity tank) || !tank.isController()) {
            return;
        }
        if (!tank.hasWindows()) {
            if (tank.boiler.isActive()) {
                renderAsBoiler(tank, partialTicks, ms, buffer, light, overlay);
            }
            return;
        }

        ReinforcedFluidTank inventory = tank.vesselInventory();
        if (inventory == null) {
            return;
        }
        if (tank.isSteamGenerator()) {
            renderTubeBundle(tank, ms, buffer);
        }

        TankColumn column = TankColumn.of(tank.getHeight(), inventory.getFluidAmount(),
                inventory.getSteamAmount(), inventory.getCapacity());
        if (column.isEmpty()) {
            return;
        }

        float hull = TankColumn.hullWidth();
        float xMin = hull;
        float xMax = xMin + tank.getWidth() - 2 * hull;
        float zMin = hull;
        float zMax = zMin + tank.getWidth() - 2 * hull;

        ms.pushPose();
        if (column.hasLiquid() && tank.isSteamGenerator()) {
            renderThinned(inventory.getFluid(), xMin, column.liquidMin(), zMin, xMax, column.liquidMax(), zMax,
                    buffer, ms, light, BUNDLE_WATER_ALPHA);
        } else if (column.hasLiquid()) {
            render(inventory.getFluid(), xMin, column.liquidMin(), zMin, xMax, column.liquidMax(), zMax, buffer, ms,
                    light);
        }
        if (column.hasVapour()) {
            render(inventory.getSteam(), xMin, column.vapourMin(), zMin, xMax, column.vapourMax(), zMax, buffer, ms,
                    light);
        }
        ms.popPose();
    }

    private static void renderTubeBundle(ReinforcedTankBlockEntity tank, PoseStack ms, MultiBufferSource buffer) {
        Level level = tank.getLevel();
        if (level == null) {
            return;
        }
        SteamGeneratorBundle.Mesh mesh = bundleFor(tank, level);
        int[] quads = mesh.quads();
        if (quads.length == 0 && mesh.sweeps().length == 0) {
            return;
        }
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        TextureAtlasSprite copper = atlas.apply(TUBE_TEXTURE);
        TextureAtlasSprite strip = atlas.apply(STRIP_TEXTURE);
        TextureAtlasSprite steel = atlas.apply(STEEL_TEXTURE);
        VertexConsumer builder = buffer.getBuffer(RenderType.solid());
        PoseStack.Pose pose = ms.last();
        int[] lights = lightsFor(tank, level, mesh);
        float[] shades = new float[DIRECTIONS.length];
        for (Direction direction : DIRECTIONS) {
            shades[direction.ordinal()] = level.getShade(direction, true);
        }
        float[] corner = new float[3];
        for (int i = 0; i < quads.length; i += SteamGeneratorBundle.QUAD) {
            Direction direction = DIRECTIONS[quads[i]];
            int axis = direction.getAxis().ordinal();
            int uAxis = SteamGeneratorBundle.uAxis(axis);
            int vAxis = SteamGeneratorBundle.vAxis(axis);
            int u0 = quads[i + 2];
            int v0 = quads[i + 3];
            int light = lights[quads[i + 6]];
            int shade = (int) (shades[direction.ordinal()] * 255.0F);
            int tileU = Math.floorDiv(u0, 16) * 16;
            int tileV = Math.floorDiv(v0, 16) * 16;
            int material = quads[i + 7];
            boolean tube = material != SteamGeneratorBundle.STEEL;
            int run = material - SteamGeneratorBundle.RUN_X;
            boolean acrossU = tube && run == vAxis;
            boolean acrossV = tube && run == uAxis;
            TextureAtlasSprite sprite = acrossU || acrossV ? strip : tube ? copper : steel;
            boolean sideways = axis != Direction.Axis.Y.ordinal();
            int[][] order = direction == Direction.UP || direction == Direction.NORTH || direction == Direction.EAST
                    ? WIND_FORWARD
                    : WIND_BACK;
            for (int[] pick : order) {
                int u = quads[i + 2 + 2 * pick[0]];
                int v = quads[i + 3 + 2 * pick[1]];
                corner[axis] = quads[i + 1] / 16.0F;
                corner[uAxis] = u / 16.0F;
                corner[vAxis] = v / 16.0F;
                float texU;
                float texV;
                if (acrossU || acrossV) {
                    int acrossAxis = acrossU ? uAxis : vAxis;
                    int across = acrossU ? u - u0 : v - v0;
                    texU = (acrossAxis == Direction.Axis.Y.ordinal() ? 2 - across : across) / 16.0F;
                    texV = (acrossU ? v - tileV : u - tileU) / 16.0F;
                } else {
                    texU = (u - tileU) / 16.0F;
                    float t = (v - tileV) / 16.0F;
                    texV = sideways ? 1.0F - t : t;
                }
                builder.addVertex(pose, corner[0], corner[1], corner[2])
                        .setColor(shade, shade, shade, 255)
                        .setUv(sprite.getU(texU), sprite.getV(texV))
                        .setLight(light)
                        .setNormal(pose, direction.getStepX(), direction.getStepY(), direction.getStepZ());
            }
        }
        float[] sweeps = mesh.sweeps();
        for (int i = 0; i < sweeps.length; i += SteamGeneratorBundle.SWEEP) {
            float nx = sweeps[i + 20];
            float ny = sweeps[i + 21];
            float nz = sweeps[i + 22];
            int shade = (int) (level instanceof ClientLevel client ? client.getShade(nx, ny, nz, true) * 255.0F : 255.0F);
            int light = lights[(int) sweeps[i + 23]];
            for (int v = 0; v < 4; v++) {
                builder.addVertex(pose, sweeps[i + v * 3] / 16.0F, sweeps[i + v * 3 + 1] / 16.0F,
                                sweeps[i + v * 3 + 2] / 16.0F)
                        .setColor(shade, shade, shade, 255)
                        .setUv(strip.getU(sweeps[i + 12 + v * 2] / 16.0F), strip.getV(sweeps[i + 13 + v * 2] / 16.0F))
                        .setLight(light)
                        .setNormal(pose, nx, ny, nz);
            }
        }
    }

    private static int[] lightsFor(ReinforcedTankBlockEntity tank, Level level, SteamGeneratorBundle.Mesh mesh) {
        Bundle bundle = BUNDLES.get(tank);
        int width = mesh.width();
        int size = width * width * mesh.height();
        long now = System.nanoTime();
        if (bundle.lights.length != size || now - bundle.litAt > RELIGHT_NANOS) {
            if (bundle.lights.length != size) {
                bundle.lights = new int[size];
            }
            BlockPos origin = tank.getBlockPos();
            for (int block = 0; block < size; block++) {
                int bx = block % width;
                int bz = (block / width) % width;
                int by = block / (width * width);
                bundle.lights[block] = LevelRenderer.getLightColor(level, origin.offset(bx, by, bz));
            }
            bundle.litAt = now;
        }
        return bundle.lights;
    }

    private static SteamGeneratorBundle.Mesh bundleFor(ReinforcedTankBlockEntity tank, Level level) {
        Bundle bundle = BUNDLES.computeIfAbsent(tank, key -> new Bundle());
        if (bundle.building != null && bundle.building.isDone()) {
            bundle.mesh = bundle.building.getNow(SteamGeneratorBundle.Mesh.EMPTY);
            bundle.building = null;
        }
        int width = tank.getWidth();
        int height = tank.getHeight();
        boolean resized = width != bundle.width || height != bundle.height;
        if (resized) {
            bundle.mesh = SteamGeneratorBundle.Mesh.EMPTY;
        }
        long now = level.getGameTime();
        boolean due = resized || now - bundle.scanned >= RESCAN_TICKS || now < bundle.scanned;
        if (bundle.building == null && due) {
            bundle.scanned = now;
            List<SteamGeneratorBundle.Port> ports = scanPorts(tank, level, width, height);
            if (width != bundle.width || height != bundle.height || !ports.equals(bundle.ports)) {
                bundle.width = width;
                bundle.height = height;
                bundle.ports = ports;
                bundle.building = CompletableFuture
                        .supplyAsync(() -> SteamGeneratorBundle.build(width, height, ports), PLANNER)
                        .exceptionally(error -> {
                            LOGGER.error("Couldn't lay out the tubes of a {}x{} steam generator for {}", width, height,
                                    ports, error);
                            return SteamGeneratorBundle.Mesh.EMPTY;
                        });
            }
        }
        return bundle.mesh;
    }

    private static List<SteamGeneratorBundle.Port> scanPorts(ReinforcedTankBlockEntity tank, Level level, int width,
            int height) {
        List<SteamGeneratorBundle.Port> ports = new ArrayList<>();
        BlockPos origin = tank.getBlockPos();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                for (int z = 0; z < width; z++) {
                    for (Direction direction : DIRECTIONS) {
                        int nx = x + direction.getStepX();
                        int ny = y + direction.getStepY();
                        int nz = z + direction.getStepZ();
                        if (nx >= 0 && ny >= 0 && nz >= 0 && nx < width && ny < height && nz < width) {
                            continue;
                        }
                        if (HeatPipeNetwork.isHeatPipe(level, origin.offset(nx, ny, nz))) {
                            ports.add(new SteamGeneratorBundle.Port(direction, x, y, z));
                        }
                    }
                }
            }
        }
        return ports;
    }

    private static final class Bundle {
        int width;
        int height;
        List<SteamGeneratorBundle.Port> ports = List.of();
        long scanned;
        int[] lights = new int[0];
        long litAt;
        SteamGeneratorBundle.Mesh mesh = SteamGeneratorBundle.Mesh.EMPTY;
        CompletableFuture<SteamGeneratorBundle.Mesh> building;
    }

    private static void renderThinned(FluidStack stack, float xMin, float yMin, float zMin, float xMax, float yMax,
            float zMax, MultiBufferSource buffer, PoseStack ms, int light, float alpha) {
        if (stack.isEmpty()) {
            return;
        }
        IClientFluidTypeExtensions fluid = IClientFluidTypeExtensions.of(stack.getFluid());
        TextureAtlasSprite texture = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(fluid.getStillTexture(stack));
        int tint = fluid.getTintColor(stack);
        if (stack.getFluid().isSame(Fluids.WATER)) {
            tint = (tint & 0xFF000000) | BUNDLE_WATER_TINT;
        }
        int color = (tint & 0xFFFFFF) | Math.round(((tint >>> 24) & 0xFF) * alpha) << 24;
        int luminosity = Math.max((light >> 4) & 0xF, stack.getFluid().getFluidType().getLightLevel(stack));
        int lit = (light & 0xF00000) | luminosity << 4;
        VertexConsumer builder = FluidRenderHelper.getFluidBuilder(buffer);
        for (Direction side : DIRECTIONS) {
            if (side == Direction.DOWN) {
                continue;
            }
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            if (side.getAxis() == Direction.Axis.X) {
                FluidRenderHelper.renderStillTiledFace(side, zMin, yMin, zMax, yMax, positive ? xMax : xMin, builder,
                        ms, lit, color, texture);
            } else if (side.getAxis() == Direction.Axis.Z) {
                FluidRenderHelper.renderStillTiledFace(side, xMin, yMin, xMax, yMax, positive ? zMax : zMin, builder,
                        ms, lit, color, texture);
            } else {
                FluidRenderHelper.renderStillTiledFace(side, xMin, zMin, xMax, zMax, yMax, builder, ms, lit, color,
                        texture);
            }
        }
    }

    private static void render(FluidStack stack, float xMin, float yMin, float zMin, float xMax, float yMax,
            float zMax, MultiBufferSource buffer, PoseStack ms, int light) {
        if (stack.isEmpty()) {
            return;
        }
        NeoForgeCatnipServices.FLUID_RENDERER.renderFluidBox(stack, xMin, yMin, zMin, xMax, yMax, zMax, buffer, ms,
                light, false, true);
    }
}
