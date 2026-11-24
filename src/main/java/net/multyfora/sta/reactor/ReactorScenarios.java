package net.multyfora.sta.reactor;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.multyfora.sta.ReactorPlantDemo;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.instrument.Instruments;
import net.multyfora.sta.vat.SteelVatBlockEntity;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class ReactorScenarios {

    public static final double AT_POWER_KELVIN = WaterPhysics.ZERO_CELSIUS + 270.0D;
    public static final int MIN_WARMUP = 200;
    public static final int MAX_WARMUP = 6000;
    public static final int LEAD_IN = 200;
    public static final float HEU_ENRICHMENT = 20.0F;
    public static final double LOCA_FLOW = 400.0D;
    public static final double HYDROGEN_LEAK_FLOW = 25.0D;
    public static final BlockPos VAT_LINK = new BlockPos(-3, 2, 0);
    public static final BlockPos GENERATOR_LINK = new BlockPos(8, 5, -1);
    public static final BlockPos PUMP_LINK = new BlockPos(3, 2, 4);
    public static final BlockPos PRESSURISER_LINK = new BlockPos(4, 2, -1);
    public static final BlockPos AREA_LINK = new BlockPos(-3, 1, -3);
    public static final BlockPos PANEL_CORNER = new BlockPos(-9, 0, 5);
    public static final int PANEL_WIDTH = 11;
    public static final int PANEL_HEIGHT = 5;
    public static final int VIEW_OFFSET = 6;

    public enum Scenario {
        EXCURSION(false, false),
        STEAM_EXPLOSION(true, false),
        BLACKOUT(false, false),
        STUCK_RELIEF(false, false),
        LOCA(false, false),
        HYDROGEN(false, true),
        RUPTURE(false, false);

        private final boolean enriched;
        private final boolean building;

        Scenario(boolean enriched, boolean building) {
            this.enriched = enriched;
            this.building = building;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final class Run {
        private final ServerLevel level;
        private final UUID player;
        private final BlockPos origin;
        private final Scenario scenario;
        private int age;
        private final boolean hold;
        private int faultAt = -1;
        private boolean prepared;
        private boolean ready;

        private Run(ServerLevel level, UUID player, BlockPos origin, Scenario scenario, boolean hold) {
            this.level = level;
            this.player = player;
            this.origin = origin;
            this.scenario = scenario;
            this.hold = hold;
        }
    }

    private static final List<Run> RUNS = new ArrayList<>();

    private ReactorScenarios() {
    }

    public static BlockPos start(ServerLevel level, ServerPlayer player, Scenario scenario, boolean hold) {
        BlockPos origin = player.blockPosition().offset(VIEW_OFFSET, 0, 0);
        buildAt(level, origin, scenario);
        RUNS.removeIf(run -> run.level == level && run.origin.equals(origin));
        RUNS.add(new Run(level, player.getUUID(), origin, scenario, hold));
        player.sendSystemMessage(Component.translatable("commands.sta.reactor.scenario.built",
                Component.translatable("commands.sta.reactor.scenario." + scenario.id())).withStyle(ChatFormatting.GOLD));
        return origin;
    }

    public static void buildAt(ServerLevel level, BlockPos origin, Scenario scenario) {
        ReactorFaults.forget(level);
        clearControlRoom(level, origin);
        ReactorPlantDemo.buildAt(level, origin);
        if (scenario.building) {
            buildReactorBuilding(level, origin);
        } else {
            level.setBlock(origin.offset(AREA_LINK).west(), Blocks.POLISHED_ANDESITE.defaultBlockState(),
                    Block.UPDATE_ALL);
        }
        ReactorPanel.link(level, origin.offset(VAT_LINK), Direction.WEST);
        ReactorPanel.link(level, origin.offset(GENERATOR_LINK), Direction.UP);
        ReactorPanel.link(level, origin.offset(PUMP_LINK), Direction.SOUTH);
        ReactorPanel.link(level, origin.offset(PRESSURISER_LINK), Direction.NORTH);
        ReactorPanel.link(level, origin.offset(AREA_LINK), Direction.EAST);
        buildPanel(level, origin);
    }

    private static void clearControlRoom(ServerLevel level, BlockPos origin) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-12, 0, -8), origin.offset(-4, 14, 8))) {
            if (!level.getBlockState(pos).isAir()) {
                level.setBlock(pos, air, Block.UPDATE_ALL);
            }
        }
        BlockState floor = Blocks.SMOOTH_STONE.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-12, -1, -8), origin.offset(6, -1, 8))) {
            if (level.getBlockState(pos).isAir()) {
                level.setBlock(pos, floor, Block.UPDATE_ALL);
            }
        }
    }

    private static void buildPanel(ServerLevel level, BlockPos origin) {
        BlockPos vat = origin.offset(VAT_LINK);
        BlockPos area = origin.offset(AREA_LINK);
        BlockPos generator = origin.offset(GENERATOR_LINK);
        BlockPos pump = origin.offset(PUMP_LINK);
        BlockPos pressuriser = origin.offset(PRESSURISER_LINK);
        new ReactorPanel(level, origin.offset(PANEL_CORNER), Direction.EAST)
                .reactor(vat, 0)
                .add(8, 4, Instruments.READOUT_SCREEN, area, "")
                .add(8, 3, Instruments.ANNUNCIATOR_PANEL, area, "0")
                .add(8, 2, Instruments.ANALOGUE_GAUGE, area, "air_hydrogen")
                .add(8, 1, Instruments.ANALOGUE_GAUGE, area, "fallout_dose")
                .add(8, 0, Instruments.WARNING_LIGHT, area, "")
                .add(9, 4, Instruments.READOUT_SCREEN, generator, "")
                .add(9, 3, Instruments.ANNUNCIATOR_PANEL, generator, "0")
                .add(9, 2, Instruments.ANALOGUE_GAUGE, generator, "pressure")
                .add(9, 1, Instruments.LEVEL_METER, generator, "water_level")
                .add(9, 0, Instruments.WARNING_LIGHT, generator, "")
                .add(10, 4, Instruments.READOUT_SCREEN, pump, "")
                .add(10, 3, Instruments.WARNING_LIGHT, pump, "pump_stopped")
                .add(10, 2, Instruments.ANALOGUE_GAUGE, pressuriser, "pressure")
                .add(10, 1, Instruments.ANALOGUE_GAUGE, pump, "speed")
                .add(10, 0, Instruments.WARNING_LIGHT, pressuriser, "")
                .build(PANEL_WIDTH, PANEL_HEIGHT);
    }

    private static void buildReactorBuilding(ServerLevel level, BlockPos origin) {
        BlockState wall = Blocks.GLASS.defaultBlockState();
        BlockState roof = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        int minX = -4;
        int maxX = 5;
        int minZ = -4;
        int maxZ = 5;
        int top = 16;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int y = -1; y <= top; y++) {
                    boolean shell = x == minX || x == maxX || z == minZ || z == maxZ || y == -1 || y == top;
                    BlockPos pos = origin.offset(x, y, z);
                    if (shell && level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, y == top || y == -1 ? roof : wall, Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public static void tick(ServerLevel level) {
        for (int i = RUNS.size() - 1; i >= 0; i--) {
            Run run = RUNS.get(i);
            if (run.level != level) {
                continue;
            }
            run.age++;
            if (!level.isLoaded(run.origin)) {
                continue;
            }
            SteelVatBlockEntity vat = level.getBlockEntity(run.origin) instanceof SteelVatBlockEntity part
                    ? part.getControllerBE() : null;
            if (!run.prepared && vat != null && run.age > 10) {
                run.prepared = true;
                if (run.scenario.enriched) {
                    enrich(level, vat);
                }
            }
            if (run.faultAt < 0) {
                if (run.ready) {
                    continue;
                }
                boolean hot = vat != null && vat.getTemperature() >= AT_POWER_KELVIN && run.age >= MIN_WARMUP;
                if ((hot || run.age >= MAX_WARMUP) && run.hold) {
                    run.ready = true;
                    tell(run, Component.translatable("commands.sta.reactor.scenario.holding",
                            String.format(Locale.ROOT, "%.0f", vat == null ? 0.0D
                                    : vat.getTemperature() - WaterPhysics.ZERO_CELSIUS),
                            String.format(Locale.ROOT, "%.1f", vat == null ? 0.0D : vat.getPressure() / 1000.0D)));
                } else if (hot || run.age >= MAX_WARMUP) {
                    run.faultAt = run.age + LEAD_IN;
                    tell(run, Component.translatable("commands.sta.reactor.scenario.at_power",
                            String.format(Locale.ROOT, "%.0f", vat == null ? 0.0D
                                    : vat.getTemperature() - WaterPhysics.ZERO_CELSIUS),
                            String.format(Locale.ROOT, "%.1f", vat == null ? 0.0D : vat.getPressure() / 1000.0D),
                            LEAD_IN / 20));
                }
                continue;
            }
            if (run.age < run.faultAt) {
                continue;
            }
            RUNS.remove(i);
            if (vat == null) {
                tell(run, Component.translatable("commands.sta.reactor.scenario.lost"));
                continue;
            }
            initiate(level, vat, run.scenario);
            tell(run, Component.translatable("commands.sta.reactor.scenario.fault",
                    Component.translatable("commands.sta.reactor.scenario." + run.scenario.id() + ".fault")));
        }
    }

    public static void initiate(ServerLevel level, SteelVatBlockEntity vat, Scenario scenario) {
        vat.primeOperation(vat.getFissionPower());
        switch (scenario) {
            case EXCURSION, STEAM_EXPLOSION -> ReactorFaults.ejectRods(level, vat);
            case BLACKOUT -> {
                ReactorFaults.scram(level, vat);
                ReactorFaults.cutPower(level, vat.getBlockPos());
            }
            case HYDROGEN -> {
                ReactorFaults.scram(level, vat);
                ReactorFaults.cutPower(level, vat.getBlockPos());
                vat.setBreakFlow(HYDROGEN_LEAK_FLOW);
            }
            case STUCK_RELIEF -> {
                ReactorFaults.scram(level, vat);
                ReactorFaults.cutPower(level, vat.getBlockPos());
                vat.setReliefFault(SteelVatBlockEntity.ReliefFault.STUCK_OPEN);
            }
            case LOCA -> {
                ReactorFaults.scram(level, vat);
                vat.setBreakFlow(LOCA_FLOW);
            }
            case RUPTURE -> {
                vat.setReliefFault(SteelVatBlockEntity.ReliefFault.FAILED_SHUT);
                ReactorFaults.scram(level, vat);
                ReactorFaults.cutPower(level, vat.getBlockPos());
            }
        }
    }

    private static void enrich(ServerLevel level, SteelVatBlockEntity vat) {
        BlockPos centre = vat.getShape().center();
        int reach = vat.getShape().radius();
        for (BlockPos pos : BlockPos.betweenClosed(centre.offset(-reach, 1, -reach),
                centre.offset(reach, vat.getShape().height() - 1, reach))) {
            if (level.getBlockEntity(pos) instanceof FuelRodBlockEntity rod) {
                rod.setEnrichment(HEU_ENRICHMENT);
            }
        }
    }

    private static void tell(Run run, Component message) {
        ServerPlayer player = run.level.getServer().getPlayerList().getPlayer(run.player);
        if (player != null) {
            player.sendSystemMessage(message.copy().withStyle(ChatFormatting.GOLD));
        }
    }

    public static int release(ServerLevel level, UUID player) {
        int released = 0;
        for (Run run : RUNS) {
            if (run.level == level && run.player.equals(player) && run.faultAt < 0) {
                run.ready = false;
                run.faultAt = run.age + 20;
                released++;
            }
        }
        return released;
    }

    public static boolean pending(ServerLevel level, BlockPos origin) {
        return RUNS.stream().anyMatch(run -> run.level == level && run.origin.equals(origin));
    }

    public static void clear(ServerLevel level) {
        RUNS.removeIf(run -> run.level == level);
        ReactorFaults.forget(level);
    }
}
