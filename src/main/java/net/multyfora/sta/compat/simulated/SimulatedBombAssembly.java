package net.multyfora.sta.compat.simulated;

import java.util.ArrayList;
import java.util.List;

import dev.simulated_team.simulated.index.SimBlockMovementChecks;

import net.multyfora.sta.bomb.NuclearBombFootprintBlock;
import net.multyfora.sta.bomb.NuclearBombPartBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public final class SimulatedBombAssembly {

    private SimulatedBombAssembly() {
    }

    public static void register() {
        SimBlockMovementChecks.registerAdditionalBlocks((state, level, pos, visited) -> {
            BlockPos master = pos;
            BlockState masterState = state;
            if (state.getBlock() instanceof NuclearBombPartBlock) {
                master = NuclearBombPartBlock.masterPos(state, pos);
                masterState = level.getBlockState(master);
            }
            if (!(masterState.getBlock() instanceof NuclearBombFootprintBlock footprint)) {
                return List.of();
            }
            Direction facing = masterState.getValue(NuclearBombFootprintBlock.FACING);
            List<BlockPos> extra = new ArrayList<>();
            if (!visited.contains(master)) {
                extra.add(master);
            }
            for (int[] c : footprint.tier().cells()) {
                BlockPos cell = footprint.tier().world(master, c[0], c[1], c[2], facing);
                if (!visited.contains(cell) && level.getBlockState(cell).getBlock() instanceof NuclearBombPartBlock) {
                    extra.add(cell);
                }
            }
            return extra;
        });
    }
}
