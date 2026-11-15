package net.multyfora.sta.cable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public final class CableNet {

    private static int version;

    private CableNet() {
    }

    public static void changed() {
        version++;
    }

    public static int version() {
        return version;
    }

    public record End(BlockPos pos, Direction face, boolean settled, int length) {

        public static final End DEAD = new End(null, null, true, 0);
        public static final End UNLOADED = new End(null, null, false, 0);

        public boolean found() {
            return pos != null;
        }
    }

    public static End walk(Level level, BlockPos from, Direction out) {
        BlockPos.MutableBlockPos cursor = from.mutable().move(out);
        Direction back = out.getOpposite();
        for (int step = 0; step < CableTuning.MAX_WALK; step++) {
            if (!level.isLoaded(cursor)) {
                return End.UNLOADED;
            }
            BlockState state = level.getBlockState(cursor);
            if (!CableShape.isCable(state)) {
                return CableShape.hasPort(state, back) ? new End(cursor.immutable(), back, true, step) : End.DEAD;
            }
            if (!CableShape.connected(state, back)) {
                return End.DEAD;
            }
            Direction next = null;
            for (Direction side : Direction.values()) {
                if (side != back && CableShape.connected(state, side)) {
                    next = side;
                    break;
                }
            }
            if (next == null) {
                return End.DEAD;
            }
            cursor.move(next);
            back = next.getOpposite();
        }
        return End.DEAD;
    }

    public static CableEndpointBlockEntity endpoint(Level level, End end) {
        if (!end.found() || !level.isLoaded(end.pos())) {
            return null;
        }
        return level.getBlockEntity(end.pos()) instanceof CableEndpointBlockEntity endpoint ? endpoint : null;
    }
}
