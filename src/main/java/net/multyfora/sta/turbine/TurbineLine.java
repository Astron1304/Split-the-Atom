package net.multyfora.sta.turbine;

import java.util.ArrayList;
import java.util.List;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.heat.HeatTuning;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public record TurbineLine(List<BlockPos> sections, @Nullable BlockPos far, Status status) {

    public enum Status {
        SEALED("turbine_line_sealed"),
        NO_TURBINE("turbine_line_no_turbine"),
        BARE_SECTION("turbine_line_bare"),
        OPEN_END("turbine_line_open"),
        SAME_ROLE("turbine_line_same_role"),
        TOO_LONG("turbine_line_too_long"),
        UNLOADED("turbine_line_unloaded");

        private final String key;

        Status(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }
    }

    public boolean sealed() {
        return status == Status.SEALED;
    }

    public static TurbineLine trace(Level level, BlockPos capPos, BlockState capState) {
        Direction inward = capState.getValue(TurbineCasingCapBlock.FACING).getOpposite();
        Direction.Axis axis = inward.getAxis();
        List<BlockPos> sections = new ArrayList<>();
        boolean bare = false;
        BlockPos.MutableBlockPos cursor = capPos.mutable().move(inward);
        while (true) {
            if (!level.isLoaded(cursor)) {
                return new TurbineLine(sections, null, Status.UNLOADED);
            }
            BlockState state = level.getBlockState(cursor);
            if (!(state.getBlock() instanceof SmallTurbineBlock) || state.getValue(SmallTurbineBlock.AXIS) != axis) {
                break;
            }
            if (sections.size() >= HeatTuning.TURBINE_LINE_MAX_SECTIONS) {
                return new TurbineLine(sections, null, Status.TOO_LONG);
            }
            bare |= state.getValue(SmallTurbineBlock.CASING) == TurbineCasing.NONE;
            sections.add(cursor.immutable());
            cursor.move(inward);
        }
        if (sections.isEmpty()) {
            return new TurbineLine(sections, null, Status.NO_TURBINE);
        }

        BlockState farState = level.getBlockState(cursor);
        boolean capped = farState.getBlock() instanceof TurbineCasingCapBlock
                && farState.getValue(TurbineCasingCapBlock.FACING) == inward;
        BlockPos far = capped ? cursor.immutable() : null;
        if (bare) {
            return new TurbineLine(sections, far, Status.BARE_SECTION);
        }
        if (!capped) {
            return new TurbineLine(sections, null, Status.OPEN_END);
        }
        if (farState.getValue(TurbineCasingCapBlock.ROLE) == capState.getValue(TurbineCasingCapBlock.ROLE)) {
            return new TurbineLine(sections, far, Status.SAME_ROLE);
        }
        return new TurbineLine(sections, far, Status.SEALED);
    }
}
