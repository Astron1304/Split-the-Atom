package net.multyfora.sta.pump;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public class IndustrialPumpFilterSlot extends ValueBoxTransform {

    private static final Vector3f PANEL = new Vector3f(8f, 2.848f, 15.465f);
    private static final float PANEL_TILT = -22.5f;

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Vector3f local = new Vector3f(PANEL).div(16f).sub(0.5f, 0.5f, 0.5f);
        blockstateRotation(state.getValue(IndustrialPumpBlock.FACING)).transform(local);
        return new Vec3(local.x + 0.5, local.y + 0.5, local.z + 0.5);
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        ms.mulPose(blockstateRotation(state.getValue(IndustrialPumpBlock.FACING)));
        ms.mulPose(Axis.YP.rotationDegrees(180));
        ms.mulPose(Axis.XP.rotationDegrees(PANEL_TILT));
    }

    private static Quaternionf blockstateRotation(Direction facing) {
        int x = facing == Direction.DOWN ? 180 : facing.getAxis().isHorizontal() ? 90 : 0;
        int y = facing.getAxis().isVertical() ? 0 : ((int) facing.toYRot() + 180) % 360;
        return new Quaternionf().rotateYXZ((float) Math.toRadians(-y), (float) Math.toRadians(-x), 0f);
    }
}
