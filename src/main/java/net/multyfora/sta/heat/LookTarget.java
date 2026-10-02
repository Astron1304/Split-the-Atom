package net.multyfora.sta.heat;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.Level;
public final class LookTarget {
    private static final double REACH = 64.0D;
    private static final int MAX_LOOK_DOWN = 16;

    private LookTarget() {
    }
    public static BlockPos findFluid(Level level, BlockHitResult hit) {
        if (hit == null || hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }

        BlockPos hitPos = hit.getBlockPos();
        if (hasFluid(level, hitPos)) {
            return hitPos;
        }
        BlockPos inFront = hitPos.relative(hit.getDirection());
        if (hasFluid(level, inFront)) {
            return inFront;
        }
        hitPos = inFront;
        for (int i = 1; i <= MAX_LOOK_DOWN; i++) {
            BlockPos below = hitPos.below(i);
            if (hasFluid(level, below)) {
                return below;
            }
        }
        return null;
    }

    public static BlockPos findFluid(Player player) {
        BlockHitResult hit = player.pick(REACH, 0.0F, true) instanceof BlockHitResult blockHit ? blockHit : null;
        return findFluid(player.level(), hit);
    }

    private static boolean hasFluid(Level level, BlockPos pos) {
        return !level.getFluidState(pos).isEmpty();
    }
}
