package net.multyfora.sta.ponder;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;

import java.util.Map;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.PlantBuilder;
import net.multyfora.sta.cable.CableConnectorBlock;
import net.multyfora.sta.cable.CableJunctionBlock;
import net.multyfora.sta.generator.GeneratorBlock;
import net.multyfora.sta.instrument.InstrumentBlock;
import net.multyfora.sta.instrument.InstrumentBlockEntity;
import net.multyfora.sta.instrument.Instruments;
import net.multyfora.sta.instrument.SystemLinkBlock;
import net.multyfora.sta.turbine.TurbineCommands;
import net.multyfora.sta.turbine.TurbineSize;
import net.multyfora.sta.centrifuge.BasicCentrifugeBlock;
import net.multyfora.sta.pressuriser.PressuriserBlock;
import net.multyfora.sta.radiation.WasteDrumBlock;
import net.multyfora.sta.reactor.ControlRodGuideBlock;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.registries.DeferredBlock;

public final class PonderLayouts {

    private static final Map<String, Vec3i> SHIFTS = Map.ofEntries(
            Map.entry("accumulator/basics", new Vec3i(1, 0, 0)),
            Map.entry("cable/basics", new Vec3i(1, 0, 2)),
            Map.entry("cable_splitter/usage", new Vec3i(0, 0, 1)),
            Map.entry("centrifuge/basics", new Vec3i(0, 0, -1)),
            Map.entry("centrifuge/enrichment", new Vec3i(0, 0, 1)),
            Map.entry("condenser/structure", new Vec3i(0, 0, 0)),
            Map.entry("condenser/usage", new Vec3i(1, 0, 2)),
            Map.entry("cooling_tower/circuit", new Vec3i(1, 0, 1)),
            Map.entry("cooling_tower/shell", new Vec3i(1, 0, 1)),
            Map.entry("cooling_tower/usage", new Vec3i(1, 0, 2)),
            Map.entry("electric_generator/basics", new Vec3i(1, 0, 3)),
            Map.entry("fuel_rod/core", new Vec3i(1, 0, 1)),
            Map.entry("industrial_pump/usage", new Vec3i(1, 0, 2)),
            Map.entry("instrument/basics", new Vec3i(1, 0, 0)),
            Map.entry("nuclear_bomb/effects", new Vec3i(0, 0, -1)),
            Map.entry("nuclear_bomb/usage", new Vec3i(-2, 0, -2)),
            Map.entry("plant/overview", new Vec3i(3, 0, 1)),
            Map.entry("radiation/meters", new Vec3i(0, 0, 2)),
            Map.entry("radiation/protection", new Vec3i(-1, 0, 1)),
            Map.entry("radiation/shielding", new Vec3i(0, 0, 2)),
            Map.entry("radiation/spent_fuel", new Vec3i(0, 0, 1)),
            Map.entry("reactor/loop", new Vec3i(-1, 0, 2)),
            Map.entry("reinforced_fluid_pipe/pressure", new Vec3i(-1, 0, 1)),
            Map.entry("reinforced_tank/boiler", new Vec3i(1, 0, 0)),
            Map.entry("steel_cable/usage", new Vec3i(0, 0, 2)),
            Map.entry("turbine/assembly", new Vec3i(0, 0, 1)),
            Map.entry("turbine/operation", new Vec3i(1, 0, 3)));

    private PonderLayouts() {
    }

    static Vec3i shift(String name) {
        return SHIFTS.getOrDefault(name, Vec3i.ZERO);
    }

    static BlockState cog(Direction.Axis axis) {
        return AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, axis);
    }

    static BlockState largeCog(Direction.Axis axis) {
        return AllBlocks.LARGE_COGWHEEL.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, axis);
    }

    static BlockState shaft(Direction.Axis axis) {
        return AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, axis);
    }

    static void registerAll() {
        fuel();
        reactor();
        steam();
        electric();
        weapons();
        radiation();
        overview();
        instruments();
    }

    private static void instruments() {
        PonderExport.add(PonderExport.layout("instrument/basics", 8, 5, 7)
                .build(b -> {
                    pressuriser(b, 1, 1, 2, Direction.Axis.X);
                    b.set(0, 2, 2, AllBlocks.CREATIVE_MOTOR.getDefaultState()
                            .setValue(BlockStateProperties.FACING, Direction.EAST));
                    b.set(1, 3, 2, Instruments.SYSTEM_LINK.get().defaultBlockState()
                            .setValue(SystemLinkBlock.FACING, Direction.UP));
                    box(b, 2, 1, 6, 6, 3, 6, AllBlocks.INDUSTRIAL_IRON_BLOCK.getDefaultState());
                    instrument(b, Instruments.READOUT_SCREEN, 3, 2, 5, true, "");
                    instrument(b, Instruments.ANALOGUE_GAUGE, 4, 2, 5, true, "pressure");
                    instrument(b, Instruments.LEVEL_METER, 5, 2, 5, true, "speed");
                    instrument(b, Instruments.WARNING_LIGHT, 3, 3, 5, true, "venting");
                    instrument(b, Instruments.ANNUNCIATOR_PANEL, 4, 3, 5, true, "0");
                    instrument(b, Instruments.ANALOGUE_GAUGE, 6, 1, 4, false, "set_point");
                })
                .settle(20));
    }

    private static void instrument(PlantBuilder b, DeferredBlock<InstrumentBlock> block, int x, int y, int z,
            boolean flat, String shown) {
        b.set(x, y, z, block.get().defaultBlockState().setValue(InstrumentBlock.FACING, Direction.NORTH)
                .setValue(InstrumentBlock.FLAT, flat));
        if (b.level.getBlockEntity(b.at(x, y, z)) instanceof InstrumentBlockEntity instrument) {
            instrument.linkTo(b.at(1, 3, 2), shown);
        }
    }

    private static void overview() {
        BlockState accumulator = SplittheAtom.ACCUMULATOR.get().defaultBlockState();
        PonderExport.add(PonderExport.layout("steel_cable/usage", 9, 5, 5)
                .build(b -> {
                    box(b, 1, 1, 2, 1, 2, 2, accumulator);
                    box(b, 7, 1, 2, 7, 2, 2, accumulator);
                })
                .then(20, b -> {
                    b.set(1, 3, 2, connector(Direction.DOWN));
                    b.set(7, 3, 2, connector(Direction.DOWN));
                })
                .settle(20));

        PonderExport.add(PonderExport.layout("plant/overview", 10, 13, 14)
                .build(b -> {
                    reactorBlock(b, (dx, y, dz) -> y >= 3 && y <= 4 && (dx < 0 || dz < 0));
                    b.set(4, 4, 4, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
                    b.set(4, 5, 4, ControlRodGuideBlock.rodPlaced(
                            SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState()));
                    b.set(4, 6, 4, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
                    b.set(4, 7, 4, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
                    b.set(4, 8, 4, AllBlocks.ROPE_PULLEY.getDefaultState()
                            .setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.X));
                    b.set(3, 8, 4, shaft(Direction.Axis.X));
                    TurbineCommands.place(b.level, b.at(8, 7, 10), Direction.WEST, TurbineSize.LOW_PRESSURE);
                    box(b, 7, 1, 9, 7, 3, 9, AllBlocks.METAL_GIRDER.getDefaultState());
                    box(b, 7, 1, 11, 7, 3, 11, AllBlocks.METAL_GIRDER.getDefaultState());
                    box(b, 3, 1, 9, 3, 2, 11, SplittheAtom.CONDENSER.get().defaultBlockState());
                    box(b, 0, 1, 5, 1, 1, 6, SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState());
                    box(b, 0, 5, 5, 1, 5, 6, SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState());
                    box(b, 1, 1, 10, 1, 6, 10, AllBlocks.METAL_GIRDER.getDefaultState());
                })
                .then(40, b -> {
                    reactorLoop(b);
                    for (int y = 4; y <= 11; y++) {
                        b.pipe(9, y, 4);
                    }
                    for (int z = 5; z <= 10; z++) {
                        b.pipe(9, 11, z);
                    }
                    b.set(2, 7, 10, shaft(Direction.Axis.X));
                    box(b, 0, 7, 10, 1, 7, 10, SplittheAtom.ELECTRIC_GENERATOR.get().defaultBlockState()
                            .setValue(GeneratorBlock.HORIZONTAL_AXIS, Direction.Axis.X));
                    b.pipe(4, 1, 10);
                    b.pump(5, 1, 10, Direction.EAST, Direction.SOUTH);
                    for (int x = 6; x <= 8; x++) {
                        b.pipe(x, 1, 10);
                    }
                    for (int z = 5; z <= 9; z++) {
                        b.pipe(8, 1, z);
                    }
                    for (int x = 1; x <= 3; x++) {
                        b.pipe(x, 1, 7);
                    }
                    b.pump(3, 1, 8, Direction.SOUTH, Direction.EAST);
                    for (int x = 0; x <= 3; x++) {
                        b.pipe(x, 1, 12);
                    }
                    b.pump(0, 1, 11, Direction.NORTH, Direction.EAST);
                    b.pipe(0, 1, 10);
                    for (int y = 1; y <= 5; y++) {
                        b.pipe(0, y, 9);
                    }
                    b.pipe(0, 5, 8);
                    b.pipe(0, 5, 7);
                })
                .then(20, PlantBuilder::refreshPipes)
                .settle(40));
    }

    static void reactorBlock(PlantBuilder b, Glass glass) {
        vat(b, 4, 1, 4, 1, 4, true, glass);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (SteelVatStructure.isInterior(dx, dz, 1)) {
                    for (int y = 2; y <= 4; y++) {
                        b.set(4 + dx, y, 4 + dz, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                    }
                }
            }
        }
        box(b, 8, 1, 3, 9, 3, 4, SplittheAtom.REINFORCED_TANK.get().defaultBlockState());
    }

    static void reactorLoop(PlantBuilder b) {
        b.set(4, 2, 1, heatPipe());
        b.set(5, 2, 1, heatPipe());
        b.set(6, 2, 1, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(BlockStateProperties.FACING, Direction.EAST));
        b.set(6, 1, 1, cog(Direction.Axis.X));
        b.set(7, 2, 1, heatPipe());
        b.set(8, 2, 1, heatPipe());
        b.set(8, 2, 2, heatPipe());
        pressuriser(b, 5, 3, 1, Direction.Axis.Z);
        b.set(5, 4, 0, shaft(Direction.Axis.Z));
        b.set(7, 3, 4, heatPipe());
    }

    private static void radiation() {
        BlockState drum = SplittheAtom.NUCLEAR_WASTE_DRUM.get().defaultBlockState()
                .setValue(WasteDrumBlock.FILLED, true);

        PonderExport.add(PonderExport.layout("radiation/meters", 7, 3, 5)
                .keep(3, 2, 6, 2)
                .build(b -> {
                    b.set(1, 1, 2, drum);
                    b.set(1, 1, 1, drum);
                    b.set(1, 2, 2, drum);
                }));

        PonderExport.add(PonderExport.layout("radiation/shielding", 9, 4, 5)
                .keep(4, 1, 7, 3)
                .build(b -> {
                    b.set(1, 1, 2, drum);
                    b.set(1, 1, 1, drum);
                    b.set(1, 1, 3, drum);
                }));

        PonderExport.add(PonderExport.layout("radiation/waste", 6, 5, 6)
                .build(b -> {
                    BlockState concrete = Blocks.GRAY_CONCRETE.defaultBlockState();
                    for (int x = 1; x <= 4; x++) {
                        for (int z = 1; z <= 4; z++) {
                            boolean edge = x == 1 || x == 4 || z == 1 || z == 4;
                            for (int y = 1; y <= 3; y++) {
                                if (edge && !(z == 1 && (x == 2 || x == 3) && y <= 2)) {
                                    b.set(x, y, z, concrete);
                                }
                            }
                            b.set(x, 4, z, concrete);
                        }
                    }
                    box(b, 2, 1, 2, 3, 2, 3, drum);
                }));

        PonderExport.add(PonderExport.layout("radiation/spent_fuel", 9, 4, 7)
                .build(b -> {
                    BlockState water = Blocks.WATER.defaultBlockState();
                    BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
                    for (int x = 4; x <= 8; x++) {
                        for (int z = 1; z <= 5; z++) {
                            boolean edge = x == 4 || x == 8 || z == 1 || z == 5;
                            b.set(x, 1, z, edge ? stone : water);
                            b.set(x, 2, z, edge ? stone : water);
                        }
                    }
                    b.set(6, 1, 3, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                    b.set(1, 1, 3, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                }));

        PonderExport.add(PonderExport.layout("radiation/protection", 7, 3, 5)
                .keep(2, 2, 2, 2)
                .build(b -> {
                    b.set(4, 0, 1, Blocks.WATER.defaultBlockState());
                    b.set(5, 0, 1, Blocks.WATER.defaultBlockState());
                    b.set(4, 0, 2, Blocks.WATER.defaultBlockState());
                    b.set(5, 0, 2, Blocks.WATER.defaultBlockState());
                }));
    }

    static void shaped(PlantBuilder b, int x, int y, int z, BlockState state) {
        BlockPos pos = b.at(x, y, z);
        b.level.setBlock(pos, Block.updateFromNeighbourShapes(state, b.level, pos), Block.UPDATE_ALL);
    }

    static void cables(PlantBuilder b, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++) {
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++) {
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) {
                    shaped(b, x, y, z, SplittheAtom.CABLE.get().defaultBlockState());
                }
            }
        }
    }

    static BlockState connector(Direction facing) {
        return SplittheAtom.CABLE_CONNECTOR.get().defaultBlockState().setValue(CableConnectorBlock.FACING, facing);
    }

    static void box(PlantBuilder b, int x1, int y1, int z1, int x2, int y2, int z2, BlockState state) {
        b.box(x1, y1, z1, x2, y2, z2, state);
    }

    private static void steam() {
        BlockState tank = SplittheAtom.REINFORCED_TANK.get().defaultBlockState();
        BlockState burner = AllBlocks.BLAZE_BURNER.getDefaultState();

        PonderExport.add(PonderExport.layout("reinforced_tank/boiler", 7, 7, 6)
                .build(b -> {
                    box(b, 2, 1, 2, 3, 1, 3, burner);
                    box(b, 2, 2, 2, 3, 4, 3, tank);
                })
                .then(20, b -> {
                    b.pipe(2, 5, 2);
                    b.pipe(2, 6, 2);
                    b.pipe(0, 3, 2);
                    b.pump(1, 3, 2, Direction.EAST, Direction.UP);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("reinforced_fluid_pipe/pressure", 7, 6, 6)
                .build(b -> {
                    b.set(3, 1, 3, burner);
                    box(b, 3, 2, 3, 3, 3, 3, tank);
                })
                .then(20, b -> {
                    b.pipe(3, 3, 2);
                    b.pipe(3, 3, 1);
                    b.pipe(3, 3, 0);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("turbine/assembly", 12, 10, 9)
                .build(b -> {
                    TurbineCommands.place(b.level, b.at(1, 5, 4), Direction.EAST, TurbineSize.STANDARD);
                    box(b, 3, 1, 4, 3, 2, 4, AllBlocks.METAL_GIRDER.getDefaultState());
                    box(b, 7, 1, 4, 7, 1, 4, AllBlocks.METAL_GIRDER.getDefaultState());
                })
                .settle(60));

        PonderExport.add(PonderExport.layout("turbine/operation", 13, 13, 9)
                .build(b -> {
                    box(b, 0, 1, 3, 1, 1, 4, burner);
                    box(b, 0, 2, 3, 1, 4, 4, tank);
                    box(b, 8, 1, 4, 10, 1, 4, SplittheAtom.CONDENSER.get().defaultBlockState());
                    TurbineCommands.place(b.level, b.at(4, 6, 4), Direction.EAST, TurbineSize.LOW_PRESSURE);
                    box(b, 5, 1, 3, 5, 2, 3, AllBlocks.METAL_GIRDER.getDefaultState());
                    box(b, 5, 1, 5, 5, 2, 5, AllBlocks.METAL_GIRDER.getDefaultState());
                    b.set(10, 6, 4, shaft(Direction.Axis.X));
                    box(b, 11, 6, 4, 12, 6, 4, SplittheAtom.ELECTRIC_GENERATOR.get().defaultBlockState()
                            .setValue(GeneratorBlock.HORIZONTAL_AXIS, Direction.Axis.X));
                    box(b, 12, 1, 4, 12, 5, 4, AllBlocks.METAL_GIRDER.getDefaultState());
                })
                .then(40, b -> {
                    for (int y = 5; y <= 11; y++) {
                        b.pipe(1, y, 4);
                    }
                    for (int x = 2; x <= 4; x++) {
                        b.pipe(x, 11, 4);
                    }
                    b.pipe(9, 1, 3);
                    b.pump(9, 1, 2, Direction.NORTH, Direction.UP);
                    for (int x = 1; x <= 9; x++) {
                        b.pipe(x, 1, 1);
                    }
                    b.pipe(1, 1, 2);
                    b.pipe(1, 2, 2);
                    b.pump(7, 1, 4, Direction.EAST, Direction.NORTH);
                    b.pipe(6, 1, 4);
                    b.pipe(11, 1, 4);
                    b.pipe(11, 1, 5);
                    b.pipe(11, 1, 6);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(60));

        PonderExport.add(PonderExport.layout("condenser/usage", 8, 6, 8)
                .build(b -> box(b, 2, 1, 3, 4, 2, 4, SplittheAtom.CONDENSER.get().defaultBlockState()))
                .then(20, b -> {
                    b.pipe(3, 3, 3);
                    b.pipe(3, 4, 3);
                    b.pipe(3, 1, 2);
                    b.pump(3, 1, 1, Direction.NORTH, Direction.UP);
                    b.pipe(3, 1, 0);
                    b.pipe(0, 1, 3);
                    b.pump(1, 1, 3, Direction.EAST, Direction.UP);
                    b.pipe(5, 1, 4);
                    b.pipe(6, 1, 4);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("condenser/structure", 6, 4, 6)
                .build(b -> box(b, 1, 1, 1, 3, 2, 2, SplittheAtom.CONDENSER.get().defaultBlockState()))
                .settle(40));

        PonderExport.add(PonderExport.layout("cooling_tower/usage", 8, 8, 8)
                .build(b -> {
                    box(b, 3, 1, 3, 4, 1, 4, SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState());
                    box(b, 3, 5, 3, 4, 5, 4, SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState());
                    b.set(6, 1, 4, AllBlocks.FLUID_TANK.getDefaultState());
                })
                .then(20, b -> {
                    b.pipe(0, 1, 3);
                    b.pipe(1, 1, 3);
                    b.pump(1, 2, 3, Direction.UP, Direction.WEST);
                    b.pipes(1, 3, 3, 1, 5, 3);
                    b.pipe(2, 5, 3);
                    b.pipe(3, 1, 2);
                    b.pump(3, 1, 1, Direction.NORTH, Direction.WEST);
                    b.pipe(3, 1, 0);
                    b.pump(5, 1, 4, Direction.WEST, Direction.UP);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("cooling_tower/shell", 8, 13, 8)
                .build(b -> {
                    BlockState shell = Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
                    for (int y = 1; y <= 12; y++) {
                        for (int i = 0; i <= 5; i++) {
                            b.set(i, y, 0, shell);
                            b.set(i, y, 5, shell);
                            b.set(0, y, i, shell);
                            b.set(5, y, i, shell);
                        }
                    }
                    box(b, 1, 12, 1, 4, 12, 4, shell);
                    box(b, 2, 1, 2, 3, 1, 3, SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState());
                    box(b, 2, 6, 2, 3, 6, 3, SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState());
                })
                .then(20, b -> {
                    b.pipes(4, 6, 2, 6, 6, 2);
                    b.pipes(2, 1, 4, 2, 1, 6);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("cooling_tower/circuit", 8, 6, 8)
                .build(b -> {
                    box(b, 1, 1, 1, 3, 1, 1, SplittheAtom.CONDENSER.get().defaultBlockState());
                    box(b, 5, 1, 4, 6, 1, 5, SplittheAtom.COOLING_TOWER_BASIN.get().defaultBlockState());
                    box(b, 5, 4, 4, 6, 4, 5, SplittheAtom.COOLING_TOWER_SPRAY.get().defaultBlockState());
                })
                .then(20, b -> {
                    b.pipes(2, 2, 1, 2, 3, 1);
                    b.pump(2, 1, 0, Direction.NORTH, Direction.WEST);
                    b.pump(4, 1, 1, Direction.EAST, Direction.UP);
                    b.pipes(5, 1, 1, 5, 4, 1);
                    b.pipes(5, 4, 2, 5, 4, 3);
                    b.pump(4, 1, 4, Direction.WEST, Direction.UP);
                    b.pipes(0, 1, 4, 3, 1, 4);
                    b.pipes(0, 1, 1, 0, 1, 3);
                })
                .then(10, PlantBuilder::refreshPipes)
                .settle(40));

        PonderExport.add(PonderExport.layout("industrial_pump/usage", 7, 4, 5)
                .build(b -> {
                    box(b, 0, 1, 2, 0, 2, 2, AllBlocks.FLUID_TANK.getDefaultState());
                    box(b, 6, 1, 2, 6, 2, 2, AllBlocks.FLUID_TANK.getDefaultState());
                })
                .then(20, b -> {
                    b.pipe(1, 1, 2);
                    b.pipe(2, 1, 2);
                    b.pump(3, 1, 2, Direction.EAST, Direction.UP);
                    b.pipe(4, 1, 2);
                    b.pipe(5, 1, 2);
                })
                .then(10, b -> {
                    b.refreshPipes();
                    fillTank(b, 0, 1, 2, new FluidStack(Fluids.WATER, 16000));
                })
                .settle(20));

        PonderExport.add(PonderExport.layout("nuclear_bomb/effects", 11, 4, 11)
                .build(b -> {
                    b.set(5, 1, 5, SplittheAtom.NUCLEAR_BOMB_SMALL.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                    b.set(7, 1, 2, Blocks.STONE_BRICKS.defaultBlockState());
                    b.set(8, 1, 2, Blocks.STONE_BRICKS.defaultBlockState());
                    b.set(7, 2, 2, Blocks.GLASS.defaultBlockState());
                    b.set(8, 2, 2, Blocks.GLASS.defaultBlockState());
                    for (int x = 1; x <= 3; x++) {
                        for (int z = 8; z <= 9; z++) {
                            b.set(x, 0, z, Blocks.FARMLAND.defaultBlockState()
                                    .setValue(BlockStateProperties.MOISTURE, 7));
                            b.set(x, 1, z, Blocks.WHEAT.defaultBlockState()
                                    .setValue(BlockStateProperties.AGE_7, 7));
                        }
                    }
                    b.set(9, 1, 9, Blocks.WATER_CAULDRON.defaultBlockState()
                            .setValue(BlockStateProperties.LEVEL_CAULDRON, 3));
                })
                .settle(20));
    }

    private static void electric() {
        BlockState generator = SplittheAtom.ELECTRIC_GENERATOR.get().defaultBlockState()
                .setValue(GeneratorBlock.HORIZONTAL_AXIS, Direction.Axis.X);
        BlockState accumulator = SplittheAtom.ACCUMULATOR.get().defaultBlockState();

        PonderExport.add(PonderExport.layout("electric_generator/basics", 11, 5, 9)
                .build(b -> {
                    box(b, 4, 1, 3, 6, 3, 5, generator);
                    box(b, 1, 1, 0, 2, 1, 0, generator);
                    b.set(2, 2, 4, shaft(Direction.Axis.X));
                    b.set(3, 2, 4, shaft(Direction.Axis.X));
                    b.set(0, 1, 0, shaft(Direction.Axis.X));
                })
                .then(20, b -> {
                    box(b, 10, 1, 4, 10, 2, 4, accumulator);
                    b.set(7, 2, 4, connector(Direction.WEST));
                    b.set(9, 2, 4, connector(Direction.EAST));
                    cables(b, 8, 2, 4, 8, 2, 4);
                })
                .settle(40));

        PonderExport.add(PonderExport.layout("cable/basics", 11, 4, 7)
                .keep(5, 4, 5, 4)
                .build(b -> {
                    box(b, 1, 1, 3, 2, 1, 3, generator);
                    b.set(0, 1, 3, shaft(Direction.Axis.X));
                    box(b, 9, 1, 3, 9, 2, 3, accumulator);
                })
                .then(20, b -> {
                    b.set(3, 1, 3, connector(Direction.WEST));
                    b.set(8, 1, 3, connector(Direction.EAST));
                    cables(b, 4, 1, 3, 7, 1, 3);
                })
                .settle(40));

        PonderExport.add(PonderExport.layout("cable_splitter/usage", 11, 4, 9)
                .build(b -> {
                    box(b, 1, 1, 4, 1, 2, 4, accumulator);
                    box(b, 9, 1, 4, 9, 2, 4, accumulator);
                    box(b, 5, 1, 0, 5, 2, 0, accumulator);
                    box(b, 5, 1, 8, 5, 2, 8, accumulator);
                })
                .then(20, b -> {
                    b.set(2, 1, 4, connector(Direction.WEST));
                    b.set(8, 1, 4, connector(Direction.EAST));
                    b.set(5, 1, 1, connector(Direction.NORTH));
                    b.set(5, 1, 7, connector(Direction.SOUTH));
                    b.set(5, 1, 4, SplittheAtom.CABLE_SPLITTER.get().defaultBlockState()
                            .setValue(CableJunctionBlock.FACING, Direction.WEST)
                            .setValue(CableJunctionBlock.AXIS, Direction.Axis.Y));
                    cables(b, 3, 1, 4, 4, 1, 4);
                    cables(b, 6, 1, 4, 7, 1, 4);
                    cables(b, 5, 1, 2, 5, 1, 3);
                    cables(b, 5, 1, 5, 5, 1, 6);
                })
                .settle(40));

        PonderExport.add(PonderExport.layout("accumulator/basics", 7, 6, 7)
                .build(b -> box(b, 2, 1, 2, 3, 4, 3, accumulator))
                .then(20, b -> {
                    b.set(1, 1, 3, connector(Direction.EAST));
                    cables(b, 0, 1, 3, 0, 1, 3);
                    b.set(1, 1, 2, Blocks.COMPARATOR.defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.EAST));
                    b.set(0, 1, 2, Blocks.REDSTONE_LAMP.defaultBlockState());
                })
                .settle(40));
    }

    private static void weapons() {
        PonderExport.add(PonderExport.layout("nuclear_bomb/usage", 6, 5, 6)
                .build(b -> {
                    b.set(3, 1, 3, SplittheAtom.NUCLEAR_BOMB_STAND_SMALL.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                    b.set(3, 2, 3, SplittheAtom.NUCLEAR_BOMB_SMALL.get().defaultBlockState()
                            .setValue(HorizontalDirectionalBlock.FACING, Direction.NORTH));
                    b.set(4, 1, 3, AllBlocks.ANDESITE_CASING.getDefaultState());
                    b.set(4, 2, 3, AllBlocks.ANDESITE_CASING.getDefaultState());
                    b.set(4, 3, 3, Blocks.LEVER.defaultBlockState()
                            .setValue(LeverBlock.FACE, AttachFace.FLOOR)
                            .setValue(LeverBlock.FACING, Direction.WEST));
                })
                .settle(20));
    }

    interface Glass {
        boolean at(int dx, int y, int dz);
    }

    static void vat(PlantBuilder b, int cx, int floor, int cz, int radius, int height, boolean sealed, Glass glass) {
        BlockState steel = SplittheAtom.STEEL_VAT.get().defaultBlockState();
        BlockState window = SplittheAtom.REACTOR_GLASS_CASING.get().defaultBlockState();
        int top = floor + height - 1;
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (!SteelVatStructure.inFootprint(dx, dz, radius)) {
                    continue;
                }
                boolean wall = SteelVatStructure.isWall(dx, dz, radius);
                boolean flat = dx == 0 || dz == 0;
                b.set(cx + dx, floor, cz + dz, steel);
                for (int y = floor + 1; y <= top; y++) {
                    if (wall) {
                        b.set(cx + dx, y, cz + dz, !(flat && wall) && glass.at(dx, y, dz) ? window : steel);
                    }
                }
                if (sealed) {
                    b.set(cx + dx, top + 1, cz + dz, glass.at(dx, top + 1, dz) ? window : steel);
                }
            }
        }
    }

    static BlockState heatPipe() {
        return SplittheAtom.REACTOR_HEAT_PIPE.get().defaultBlockState();
    }

    static void pressuriser(PlantBuilder b, int x, int y, int z, Direction.Axis axis) {
        BlockState state = SplittheAtom.PRESSURISER.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_AXIS, axis);
        b.set(x, y, z, state.setValue(PressuriserBlock.HALF, DoubleBlockHalf.LOWER));
        b.set(x, y + 1, z, state.setValue(PressuriserBlock.HALF, DoubleBlockHalf.UPPER));
    }

    static void fillTank(PlantBuilder b, int x, int y, int z, FluidStack fluid) {
        IFluidHandler handler = b.level.getCapability(Capabilities.FluidHandler.BLOCK, b.at(x, y, z), null);
        if (handler != null) {
            handler.fill(fluid, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private static void reactor() {
        PonderExport.add(PonderExport.layout("steel_vat/structure", 9, 8, 9)
                .build(b -> vat(b, 4, 1, 4, 2, 5, true, (dx, y, dz) -> false))
                .settle(60));

        PonderExport.add(PonderExport.layout("fuel_rod/core", 11, 7, 9)
                .build(b -> {
                    vat(b, 6, 1, 4, 2, 5, false, (dx, y, dz) -> (dx < 0 || dz < 0) && y >= 2);
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            if (SteelVatStructure.isInterior(dx, dz, 2)) {
                                for (int y = 2; y <= 4; y++) {
                                    b.set(6 + dx, y, 4 + dz, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                                }
                            }
                        }
                    }
                    b.set(0, 1, 4, AllBlocks.FLUID_TANK.getDefaultState());
                    b.set(0, 2, 4, AllBlocks.FLUID_TANK.getDefaultState());
                    b.pipe(0, 3, 4);
                    b.pipe(1, 3, 4);
                    b.pump(2, 3, 4, Direction.EAST, Direction.SOUTH);
                })
                .then(60, b -> {
                    b.refreshPipes();
                    fillTank(b, 0, 1, 4, new FluidStack(Fluids.WATER, 16000));
                })
                .settle(20));

        PonderExport.add(PonderExport.layout("control_rod/usage", 9, 13, 9)
                .build(b -> {
                    vat(b, 4, 1, 4, 2, 5, true, (dx, y, dz) -> y == 6 || (dx < 0 || dz < 0) && y >= 3);
                    b.set(4, 6, 4, SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState());
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            if (SteelVatStructure.isInterior(dx, dz, 2) && (dx != 0 || dz != 0)) {
                                for (int y = 3; y <= 5; y++) {
                                    b.set(4 + dx, y, 4 + dz, SplittheAtom.FUEL_ROD.get().defaultBlockState());
                                }
                            }
                        }
                    }
                    for (int y = 7; y <= 10; y++) {
                        b.set(4, y, 4, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
                    }
                    b.set(4, 11, 4, AllBlocks.ROPE_PULLEY.getDefaultState()
                            .setValue(BlockStateProperties.HORIZONTAL_AXIS, Direction.Axis.Z));
                    b.set(4, 11, 5, shaft(Direction.Axis.Z));
                    b.set(4, 11, 6, shaft(Direction.Axis.Z));
                })
                .settle(60));

        PonderExport.add(PonderExport.layout("reactor/loop", 12, 7, 7)
                .build(b -> reactorBlock(b, (dx, y, dz) -> y == 5 && dx == 0 && dz == 0
                        || y >= 3 && y <= 4 && (dx < 0 || dz < 0)))
                .then(40, b -> {
                    reactorLoop(b);
                    b.pipe(9, 4, 3);
                    b.pipe(9, 5, 3);
                    b.pump(10, 2, 4, Direction.WEST, Direction.DOWN);
                    b.pipe(11, 2, 4);
                })
                .then(20, b -> b.refreshPipes())
                .settle(40));
    }

    private static void fuel() {
        PonderExport.add(PonderExport.layout("centrifuge/enrichment", 7, 3, 5)
                .build(b -> {
                    for (int x = 1; x <= 5; x++) {
                        b.set(x, 0, 2, cog(Direction.Axis.Y));
                    }
                    for (int x = 1; x <= 5; x += 2) {
                        b.set(x, 1, 2, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState()
                                .setValue(BasicCentrifugeBlock.FACING, Direction.NORTH));
                    }
                }));

        PonderExport.add(PonderExport.layout("centrifuge/basics", 5, 4, 5)
                .build(b -> {
                    b.set(2, 0, 2, cog(Direction.Axis.Y));
                    b.set(3, 0, 3, largeCog(Direction.Axis.Y));
                    b.set(2, 1, 2, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState()
                            .setValue(BasicCentrifugeBlock.FACING, Direction.NORTH));
                    b.set(3, 2, 2, Blocks.CHEST.defaultBlockState());
                    b.set(3, 1, 2, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.WEST));
                    b.set(1, 1, 2, AllBlocks.ANDESITE_FUNNEL.getDefaultState()
                            .setValue(BlockStateProperties.FACING, Direction.WEST)
                            .setValue(FunnelBlock.EXTRACTING, true));
                }));
    }
}
