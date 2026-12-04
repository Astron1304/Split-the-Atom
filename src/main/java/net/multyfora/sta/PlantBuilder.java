package net.multyfora.sta;

import java.util.ArrayList;
import java.util.List;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;

import net.multyfora.sta.pump.IndustrialPumpBlock;
import net.multyfora.sta.reactor.ControlRodGuideBlock;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class PlantBuilder {

    private record Motor(BlockPos pos, Direction facing, int rpm) {
    }

    public final ServerLevel level;
    public final BlockPos origin;
    private final int signX;
    private final int signZ;
    private final List<BlockPos> pipes;
    private final List<Motor> motors;

    public PlantBuilder(ServerLevel level, BlockPos origin) {
        this(level, origin, 1, 1, new ArrayList<>(), new ArrayList<>());
    }

    private PlantBuilder(ServerLevel level, BlockPos origin, int signX, int signZ, List<BlockPos> pipes,
            List<Motor> motors) {
        this.level = level;
        this.origin = origin;
        this.signX = signX;
        this.signZ = signZ;
        this.pipes = pipes;
        this.motors = motors;
    }

    public PlantBuilder mirrored(boolean acrossX, boolean acrossZ) {
        return new PlantBuilder(level, origin, acrossX ? -signX : signX, acrossZ ? -signZ : signZ, pipes, motors);
    }

    public BlockPos at(int x, int y, int z) {
        return origin.offset(signX * x, y, signZ * z);
    }

    public Direction turn(Direction direction) {
        if (direction.getAxis() == Direction.Axis.X && signX < 0
                || direction.getAxis() == Direction.Axis.Z && signZ < 0) {
            return direction.getOpposite();
        }
        return direction;
    }

    public void clear(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = at(x, y, z);
                    if (!level.getBlockState(pos).isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    }
                }
            }
        }
    }

    public void set(int x, int y, int z, BlockState state) {
        level.setBlockAndUpdate(at(x, y, z), state);
    }

    public void box(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, BlockState state) {
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    set(x, y, z, state);
                }
            }
        }
    }

    public void pipe(int x, int y, int z) {
        set(x, y, z, SplittheAtom.REINFORCED_FLUID_PIPE.get().defaultBlockState());
        pipes.add(at(x, y, z));
    }

    public void pipes(int fromX, int fromY, int fromZ, int toX, int toY, int toZ) {
        for (int x = Math.min(fromX, toX); x <= Math.max(fromX, toX); x++) {
            for (int y = Math.min(fromY, toY); y <= Math.max(fromY, toY); y++) {
                for (int z = Math.min(fromZ, toZ); z <= Math.max(fromZ, toZ); z++) {
                    pipe(x, y, z);
                }
            }
        }
    }

    public void pump(int x, int y, int z, Direction facing, Direction side) {
        Direction turned = turn(facing);
        Direction cog = turn(side);
        set(x, y, z, SplittheAtom.INDUSTRIAL_PUMP.get().defaultBlockState()
                .setValue(IndustrialPumpBlock.FACING, turned));
        level.setBlockAndUpdate(at(x, y, z).relative(cog), AllBlocks.COGWHEEL.getDefaultState()
                .setValue(RotatedPillarKineticBlock.AXIS, turned.getAxis()));
    }

    public void motor(int x, int y, int z, Direction facing, int rpm) {
        motors.add(new Motor(at(x, y, z), turn(facing), rpm));
    }

    public void controlRodDrive(int x, int lid, int z) {
        int stroke = lid;
        set(x, lid, z, ControlRodGuideBlock.rodPlaced(SplittheAtom.CONTROL_ROD_GUIDE.get().defaultBlockState()));
        set(x, lid - 1, z, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
        for (int y = lid + 1; y <= lid + stroke; y++) {
            set(x, y, z, SplittheAtom.CONTROL_ROD.get().defaultBlockState());
        }
        int piston = lid + stroke + 1;
        set(x, piston, z, AllBlocks.STICKY_MECHANICAL_PISTON.getDefaultState()
                .setValue(BlockStateProperties.FACING, Direction.DOWN)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE, true));
        for (int y = piston + 1; y <= piston + stroke - 2; y++) {
            set(x, y, z, AllBlocks.PISTON_EXTENSION_POLE.getDefaultState()
                    .setValue(BlockStateProperties.FACING, Direction.DOWN));
        }
        motor(x + 1, piston, z, Direction.WEST, 0);
    }

    public void vat(int radius, int lid, BlockState fuel) {
        BlockState casing = SplittheAtom.STEEL_VAT.get().defaultBlockState();
        BlockState glass = SplittheAtom.REACTOR_GLASS_CASING.get().defaultBlockState();
        for (int dx = -radius - 1; dx <= radius + 1; dx++) {
            for (int dz = -radius - 1; dz <= radius + 1; dz++) {
                if (!SteelVatStructure.inFootprint(dx, dz, radius)) {
                    continue;
                }
                boolean wall = SteelVatStructure.isWall(dx, dz, radius);
                boolean channel = !wall && dx % 2 == 0 && dz % 2 == 0;
                set(dx, 0, dz, casing);
                for (int y = 1; y < lid; y++) {
                    if (wall) {
                        set(dx, y, dz, casing);
                    } else if (!channel) {
                        set(dx, y, dz, fuel);
                    }
                }
                if (channel) {
                    controlRodDrive(dx, lid, dz);
                } else {
                    set(dx, lid, dz, glass);
                }
            }
        }
    }

    public void startMotors() {
        for (Motor motor : motors) {
            level.setBlockAndUpdate(motor.pos(), AllBlocks.CREATIVE_MOTOR.getDefaultState()
                    .setValue(CreativeMotorBlock.FACING, motor.facing()));
            if (level.getBlockEntity(motor.pos()) instanceof CreativeMotorBlockEntity creative) {
                creative.generatedSpeed.setValue(motor.rpm());
            }
        }
    }

    public void refreshPipes() {
        for (BlockPos pos : pipes) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof FluidPipeBlock pipe) {
                BlockState updated = pipe.updateBlockState(state, Direction.UP, null, level, pos);
                if (updated != state) {
                    level.setBlockAndUpdate(pos, updated);
                }
            }
        }
    }
}
