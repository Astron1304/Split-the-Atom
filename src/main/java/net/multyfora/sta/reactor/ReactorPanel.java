package net.multyfora.sta.reactor;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.AllBlocks;

import net.multyfora.sta.instrument.InstrumentBlock;
import net.multyfora.sta.instrument.InstrumentBlockEntity;
import net.multyfora.sta.instrument.Instruments;
import net.multyfora.sta.instrument.SystemLinkBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.neoforge.registries.DeferredBlock;

public final class ReactorPanel {

    public record Entry(int column, int row, DeferredBlock<InstrumentBlock> type, BlockPos link, String shown) {
    }

    private final ServerLevel level;
    private final BlockPos corner;
    private final Direction facing;
    private final List<Entry> entries = new ArrayList<>();

    public ReactorPanel(ServerLevel level, BlockPos corner, Direction facing) {
        this.level = level;
        this.corner = corner;
        this.facing = facing;
    }

    public static void link(ServerLevel level, BlockPos at, Direction away) {
        level.setBlock(at, Instruments.SYSTEM_LINK.get().defaultBlockState().setValue(SystemLinkBlock.FACING, away),
                Block.UPDATE_ALL);
    }

    public ReactorPanel add(int column, int row, DeferredBlock<InstrumentBlock> type, BlockPos link, String shown) {
        entries.add(new Entry(column, row, type, link, shown));
        return this;
    }

    public ReactorPanel reactor(BlockPos link, int row) {
        add(0, row + 4, Instruments.READOUT_SCREEN, link, "");
        add(1, row + 4, Instruments.READOUT_SCREEN, link, InstrumentBlockEntity.ALARMS);
        add(2, row + 4, Instruments.READOUT_SCREEN, link, "fission_power");
        add(3, row + 4, Instruments.READOUT_SCREEN, link, "pressure");
        add(4, row + 4, Instruments.READOUT_SCREEN, link, "cladding_temperature");
        add(5, row + 4, Instruments.READOUT_SCREEN, link, "coolant_level");
        add(0, row + 3, Instruments.ANNUNCIATOR_PANEL, link, "0");
        add(1, row + 3, Instruments.ANNUNCIATOR_PANEL, link, "1");
        add(2, row + 3, Instruments.ANNUNCIATOR_PANEL, link, "2");
        add(3, row + 3, Instruments.READOUT_SCREEN, link, "fuel_temperature");
        add(4, row + 3, Instruments.READOUT_SCREEN, link, "decay_heat");
        add(5, row + 3, Instruments.READOUT_SCREEN, link, "vessel_hydrogen");
        add(6, row + 3, Instruments.READOUT_SCREEN, link, "reactivity");
        add(7, row + 3, Instruments.READOUT_SCREEN, link, "reactor_period");
        add(6, row + 4, Instruments.READOUT_SCREEN, link, "core_temperature");
        add(7, row + 4, Instruments.READOUT_SCREEN, link, "primary_flow");
        String[] gauges = { "pressure", "fuel_temperature", "cladding_temperature", "fission_power", "decay_heat",
                "reactor_period", "vessel_hydrogen", "core_temperature" };
        for (int i = 0; i < gauges.length; i++) {
            add(i, row + 2, Instruments.ANALOGUE_GAUGE, link, gauges[i]);
        }
        add(0, row + 1, Instruments.LEVEL_METER, link, "coolant_level");
        add(1, row + 1, Instruments.LEVEL_METER, link, "meltdown");
        add(2, row + 1, Instruments.LEVEL_METER, link, "loop_fill");
        add(3, row + 1, Instruments.READOUT_SCREEN, link, "meltdown");
        add(4, row + 1, Instruments.READOUT_SCREEN, link, "core_heating");
        add(5, row + 1, Instruments.READOUT_SCREEN, link, "fuel_columns");
        add(6, row + 1, Instruments.READOUT_SCREEN, link, "rod_insertion");
        add(7, row + 1, Instruments.READOUT_SCREEN, link, "cold_leg");
        String[] lamps = { "core_runaway", "core_damage", "core_uncovered", "relief_open", "relief_stuck",
                "coolant_leak", "hydrogen", "no_primary_flow" };
        for (int i = 0; i < lamps.length; i++) {
            add(i, row, Instruments.WARNING_LIGHT, link, lamps[i]);
        }
        return this;
    }

    public void build(int width, int height) {
        BlockState backing = AllBlocks.INDUSTRIAL_IRON_BLOCK.getDefaultState();
        Direction along = facing.getCounterClockWise();
        for (int column = 0; column < width; column++) {
            for (int row = 0; row < height; row++) {
                level.setBlock(corner.relative(along, column).above(row), backing, Block.UPDATE_ALL);
            }
        }
        for (Entry entry : entries) {
            BlockPos at = corner.relative(along, entry.column()).above(entry.row()).relative(facing);
            BlockState state = entry.type().get().defaultBlockState().setValue(InstrumentBlock.FACING, facing)
                    .setValue(InstrumentBlock.FLAT, true);
            level.setBlock(at, state, Block.UPDATE_ALL);
            if (level.getBlockEntity(at) instanceof InstrumentBlockEntity instrument) {
                instrument.linkTo(entry.link(), entry.shown());
            }
        }
    }
}
