package net.multyfora.sta.pump;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;

import net.createmod.catnip.math.VecHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class IndustrialPumpFilterSlot extends ValueBoxTransform {

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        return switch (state.getValue(IndustrialPumpBlock.FACING)) {
            case UP -> VecHelper.voxelSpace(15.465, 2.848, 7.900);
            case DOWN -> VecHelper.voxelSpace(15.465, 13.152, 8.100);
            case NORTH -> VecHelper.voxelSpace(15.465, 7.900, 13.152);
            case SOUTH -> VecHelper.voxelSpace(0.535, 7.900, 2.848);
            case EAST -> VecHelper.voxelSpace(2.848, 7.900, 15.465);
            case WEST -> VecHelper.voxelSpace(13.152, 7.900, 0.535);
        };
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
        Direction facing = state.getValue(IndustrialPumpBlock.FACING);
        switch (facing) {
            case DOWN -> ms.mulPose(Axis.XP.rotationDegrees(-180));
            case NORTH -> ms.mulPose(Axis.XP.rotationDegrees(-90));
            case SOUTH -> {
                ms.mulPose(Axis.YP.rotationDegrees(-180));
                ms.mulPose(Axis.XP.rotationDegrees(-90));
            }
            case EAST -> {
                ms.mulPose(Axis.YP.rotationDegrees(-90));
                ms.mulPose(Axis.XP.rotationDegrees(-90));
            }
            case WEST -> {
                ms.mulPose(Axis.YP.rotationDegrees(-270));
                ms.mulPose(Axis.XP.rotationDegrees(-90));
            }
            default -> {
            }
        }
        ms.mulPose(Axis.ZP.rotationDegrees(-22.5f));
        ms.mulPose(Axis.YP.rotationDegrees(-90));
    }
}
