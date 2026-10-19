package net.multyfora.sta.centrifuge;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.tank.CreativeFluidTankBlockEntity;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.base.HorizontalKineticBlock;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import net.neoforged.neoforge.fluids.FluidStack;

public final class UraniumFactoryDemo {

    public static final int MIN_STAGES = 1;
    public static final int MAX_STAGES = 6;
    public static final int DEFAULT_STAGES = 4;

    private static final int MOTOR_RPM = 128;
    private static final int TOP = 16;
    private static final int FIRST_STAGE = 8;
    private static final int STAGE_HEIGHT = 4;

    private UraniumFactoryDemo() {
    }

    public static void build(ServerLevel level, ServerPlayer player, int stages) {
        build(level, player.blockPosition().offset(4, 0, -4), stages);
        player.sendSystemMessage(Component.translatable("commands.sta.factory.built", stages,
                String.format(Locale.ROOT, "%.2f", productEnrichment(stages))).withStyle(ChatFormatting.GOLD));
    }

    public static Layout build(ServerLevel level, BlockPos corner, int stages) {
        Layout layout = new Layout(level, corner.offset(3, -bottom(stages), 6), stages);
        layout.clear();
        layout.uraniumLane();
        layout.fluoriteLane();
        layout.cascade();
        layout.pelletLine();
        return layout;
    }

    public static BlockPos size(int stages) {
        return new BlockPos(12, TOP - bottom(stages) + 1, 9);
    }

    public static float productEnrichment(int stages) {
        float enrichment = hundredths(CentrifugeTuning.firstPass());
        for (int i = 1; i < stages; i++) {
            enrichment = hundredths(CentrifugeTuning.enrich(enrichment));
        }
        return enrichment;
    }

    private static float hundredths(float percent) {
        return Math.round(percent * 100.0F) / 100.0F;
    }

    private static int lastStage(int stages) {
        return FIRST_STAGE - STAGE_HEIGHT * (stages - 1);
    }

    private static int bottom(int stages) {
        return lastStage(stages) - 9;
    }

    public static final class Layout {

        private final ServerLevel level;
        private final BlockPos origin;
        private final int stages;

        private Layout(ServerLevel level, BlockPos origin, int stages) {
            this.level = level;
            this.origin = origin;
            this.stages = stages;
        }

        public BlockPos pelletChest() {
            return pos(5, lastStage(stages) - 9, 0);
        }

        public BlockPos centrifuge(int stage) {
            return pos(4, FIRST_STAGE - STAGE_HEIGHT * stage, 0);
        }

        public Map<String, BlockPos> checkpoints() {
            Map<String, BlockPos> checkpoints = new LinkedHashMap<>();
            checkpoints.put("uranium crusher", pos(-1, 14, 0));
            checkpoints.put("water pump", pos(1, 12, -1));
            checkpoints.put("water mixer", pos(1, 14, 0));
            checkpoints.put("water mixer basin", pos(1, 12, 0));
            checkpoints.put("heated mixer", pos(2, 13, 0));
            checkpoints.put("heated mixer basin", pos(2, 11, 0));
            checkpoints.put("fluorite crusher", pos(4, 14, -4));
            checkpoints.put("washing depot", pos(4, 12, -4));
            checkpoints.put("fluoride hopper", pos(4, FIRST_STAGE, -1));
            for (int stage = 0; stage < stages; stage++) {
                checkpoints.put("centrifuge " + (stage + 1), centrifuge(stage));
                checkpoints.put("stage chest " + (stage + 1), centrifuge(stage).below(2));
            }
            int y = lastStage(stages);
            checkpoints.put("powder crusher", pos(4, y - 4, 0));
            checkpoints.put("press depot", pos(5, y - 7, 0));
            checkpoints.put("pellet chest", pelletChest());
            return checkpoints;
        }

        private void clear() {
            for (int x = -3; x <= 8; x++) {
                for (int z = -6; z <= 2; z++) {
                    for (int y = bottom(stages); y <= TOP; y++) {
                        level.setBlock(pos(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }

        private void uraniumLane() {
            crate(-1, TOP, 0, new ItemStack(SplittheAtom.URANIUM_ORE_ITEM.get()));
            chute(-1, TOP - 1, 0);
            crusher(-1, 14, 0);
            chute(-1, 13, 0);
            hopper(-1, 12, 0, Direction.EAST);
            hopper(0, 12, 0, Direction.EAST);

            basin(1, 12, 0, Direction.EAST);
            mixer(1, 14, 0);
            set(1, 12, -2, AllBlocks.CREATIVE_FLUID_TANK.getDefaultState());
            if (level.getBlockEntity(pos(1, 12, -2)) instanceof CreativeFluidTankBlockEntity tank) {
                ((CreativeFluidTankBlockEntity.CreativeSmartFluidTank) tank.getTankInventory())
                        .setContainedFluid(new FluidStack(Fluids.WATER, 1000));
            }
            set(1, 12, -1, AllBlocks.MECHANICAL_PUMP.getDefaultState()
                    .setValue(DirectionalKineticBlock.FACING, Direction.SOUTH));
            set(2, 12, -1, cog(Direction.Axis.Z));
            motor(2, 12, -2, Direction.SOUTH, MOTOR_RPM);

            set(2, 10, 0, AllBlocks.BLAZE_BURNER.getDefaultState()
                    .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED));
            if (level.getBlockEntity(pos(2, 10, 0)) instanceof BlazeBurnerBlockEntity burner) {
                burner.isCreative = true;
            }
            basin(2, 11, 0, Direction.EAST);
            mixer(2, 13, 0);

            chute(3, 10, 0);
            chute(3, 9, 0);
            hopper(3, FIRST_STAGE, 0, Direction.EAST);
        }

        private void fluoriteLane() {
            int z = -4;
            crate(4, TOP, z, new ItemStack(SplittheAtom.FLUORITE_ORE_ITEM.get()));
            chute(4, TOP - 1, z);
            crusher(4, 14, z);
            chute(4, 13, z);

            set(4, 12, z, AllBlocks.DEPOT.getDefaultState());
            set(5, 11, z, Blocks.GLASS.defaultBlockState());
            set(5, 12, z - 1, Blocks.GLASS.defaultBlockState());
            set(5, 12, z + 1, Blocks.GLASS.defaultBlockState());
            set(5, 12, z, Blocks.WATER.defaultBlockState());
            set(6, 12, z, AllBlocks.ENCASED_FAN.getDefaultState()
                    .setValue(DirectionalKineticBlock.FACING, Direction.WEST));
            motor(7, 12, z, Direction.WEST, MOTOR_RPM);

            smartChute(4, 11, z, new ItemStack(SplittheAtom.FLUORIDE.get()));
            chute(4, 10, z);
            chute(4, 9, z);
            for (int hopperZ = z; hopperZ < 0; hopperZ++) {
                hopper(4, FIRST_STAGE, hopperZ, Direction.SOUTH);
            }
        }

        private void cascade() {
            for (int stage = 0; stage < stages; stage++) {
                int y = FIRST_STAGE - STAGE_HEIGHT * stage;
                set(4, y, 0, SplittheAtom.BASIC_CENTRIFUGE.get().defaultBlockState());
                set(5, y, 0, cog(Direction.Axis.Y));
                motor(5, y - 1, 0, Direction.UP, MOTOR_RPM * 2);
                chute(4, y - 1, 0);
                set(4, y - 2, 0, Blocks.CHEST.defaultBlockState());
                smartChute(4, y - 3, 0, new ItemStack(SplittheAtom.URANIUM_HEXAFLUORIDE.get()));
            }
        }

        private void pelletLine() {
            int y = lastStage(stages);
            crusher(4, y - 4, 0);
            chute(4, y - 5, 0);
            chute(4, y - 6, 0);
            hopper(4, y - 7, 0, Direction.EAST);
            set(5, y - 7, 0, AllBlocks.DEPOT.getDefaultState());
            set(5, y - 5, 0, AllBlocks.MECHANICAL_PRESS.getDefaultState()
                    .setValue(HorizontalKineticBlock.HORIZONTAL_FACING, Direction.NORTH));
            motor(5, y - 5, -1, Direction.SOUTH, MOTOR_RPM);
            smartChute(5, y - 8, 0, new ItemStack(SplittheAtom.FUEL_PELLET.get()));
            set(5, y - 9, 0, Blocks.CHEST.defaultBlockState());
        }

        private void crusher(int x, int y, int z) {
            for (int side : new int[] {-1, 1}) {
                set(x + side, y, z, AllBlocks.CRUSHING_WHEEL.getDefaultState()
                        .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.Z));
                motor(x + side, y, z - 1, Direction.SOUTH, side * MOTOR_RPM);
            }
        }

        private void mixer(int x, int y, int z) {
            set(x, y, z, AllBlocks.MECHANICAL_MIXER.getDefaultState());
            set(x, y, z + 1, cog(Direction.Axis.Y));
            motor(x, y - 1, z + 1, Direction.UP, MOTOR_RPM);
        }

        private void basin(int x, int y, int z, Direction output) {
            set(x, y, z, AllBlocks.BASIN.getDefaultState().setValue(BasinBlock.FACING, output));
        }

        private void crate(int x, int y, int z, ItemStack filter) {
            set(x, y, z, AllBlocks.CREATIVE_CRATE.getDefaultState());
            setFilter(x, y, z, filter);
        }

        private void chute(int x, int y, int z) {
            set(x, y, z, AllBlocks.CHUTE.getDefaultState());
        }

        private void smartChute(int x, int y, int z, ItemStack filter) {
            set(x, y, z, AllBlocks.SMART_CHUTE.getDefaultState());
            setFilter(x, y, z, filter);
        }

        private void hopper(int x, int y, int z, Direction facing) {
            set(x, y, z, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        }

        private void motor(int x, int y, int z, Direction facing, int rpm) {
            set(x, y, z, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(CreativeMotorBlock.FACING, facing));
            if (level.getBlockEntity(pos(x, y, z)) instanceof CreativeMotorBlockEntity motor) {
                motor.generatedSpeed.setValue(rpm);
            }
        }

        private static BlockState cog(Direction.Axis axis) {
            return AllBlocks.COGWHEEL.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, axis);
        }

        private void setFilter(int x, int y, int z, ItemStack filter) {
            BlockEntity entity = level.getBlockEntity(pos(x, y, z));
            FilteringBehaviour filtering = entity == null ? null
                    : BlockEntityBehaviour.get(entity, FilteringBehaviour.TYPE);
            if (filtering != null) {
                filtering.setFilter(filter);
            }
        }

        private void set(int x, int y, int z, BlockState state) {
            level.setBlockAndUpdate(pos(x, y, z), state);
        }

        private BlockPos pos(int x, int y, int z) {
            return origin.offset(x, y, z);
        }
    }
}
