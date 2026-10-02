package net.multyfora.sta;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.tank.ReinforcedFluidTank;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.fluids.pump.PumpBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.CogWheelBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;

public final class SteamDemo {

    private static final int WIDTH = 3;
    private static final int HEIGHT = 4;
    private static final double DEMO_PRESSURE = 1200.0D;
    private static final int STEAM_FILL = 40000;
    private static final int STEAM_LOW = 2000;
    private static final int MOTOR_SPEED = 64;

    private static boolean enabled;
    private static boolean built;
    private static int countdown = 60;
    private static BlockPos lastBase;
    private static ServerLevel lastLevel;
    private static double pressure = DEMO_PRESSURE;

    private SteamDemo() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static double getPressureSetting() {
        return pressure;
    }

    public static void setPressureSetting(double value) {
        pressure = Mth.clamp(value, 0.0D, HeatTuning.TANK_MAX_PRESSURE);
    }

    public static boolean setEnabled(boolean value) {
        enabled = value;
        if (enabled) {
            countdown = 60;
            built = false;
            pressure = DEMO_PRESSURE;
        } else {
            clearSteam();
            built = false;
        }
        return enabled;
    }

    public static void tick(ServerLevel level) {
        if (!enabled || level.players().isEmpty()) {
            return;
        }
        lastLevel = level;
        if (level.getDayTime() % 24000L != 1000L) {
            level.setDayTime(1000L);
        }
        ServerPlayer player = level.players().get(0);
        if (countdown > 0) {
            countdown--;
            return;
        }
        if (!built) {
            build(level, player);
            SplittheAtom.LOGGER.info("[steamDemo] stood a vessel and pump run at {}", lastBase);
            built = true;
            return;
        }
        keepVesselPressurised(level);
    }

    private static void build(ServerLevel level, ServerPlayer player) {
        Direction forward = player.getDirection();
        Direction right = forward.getClockWise();
        BlockPos base = player.blockPosition().relative(forward, 6);

        int alongLo = (right.getStepX() < 0 || right.getStepZ() < 0) ? -5 : -3;
        int alongHi = (right.getStepX() < 0 || right.getStepZ() < 0) ? 3 : 5;
        for (int dx = (right.getStepX() != 0 ? alongLo : -3); dx <= (right.getStepX() != 0 ? alongHi : 3); dx++) {
            for (int dz = (right.getStepZ() != 0 ? alongLo : -3); dz <= (right.getStepZ() != 0 ? alongHi : 3); dz++) {
                level.setBlockAndUpdate(base.offset(dx, -1, dz), Blocks.COBBLESTONE.defaultBlockState());
                for (int dy = 0; dy < HEIGHT + 3; dy++) {
                    BlockPos above = base.offset(dx, dy, dz);
                    BlockState state = level.getBlockState(above);
                    if (!state.isAir() && !state.is(Blocks.COBBLESTONE)) {
                        level.setBlockAndUpdate(above, Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }

        BlockState tank = SplittheAtom.REINFORCED_TANK.get().defaultBlockState();
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                for (int z = 0; z < WIDTH; z++) {
                    level.setBlockAndUpdate(base.offset(x, y, z), tank);
                }
            }
        }

        int along = (right.getStepX() + right.getStepZ()) > 0 ? 3 : 1;
        BlockPos pumpPos = base.offset(
                right.getStepX() != 0 ? right.getStepX() * along : 1, 0,
                right.getStepZ() != 0 ? right.getStepZ() * along : 1);
        BlockPos pipePos = pumpPos.relative(right);
        BlockPos cogPos = pumpPos.above();
        BlockPos motorPos = pipePos.above();

        level.setBlockAndUpdate(pumpPos, AllBlocks.MECHANICAL_PUMP.get().defaultBlockState()
                .setValue(PumpBlock.FACING, right));
        level.setBlockAndUpdate(pipePos, AllBlocks.FLUID_PIPE.get().defaultBlockState());
        level.setBlockAndUpdate(cogPos, AllBlocks.COGWHEEL.get().defaultBlockState()
                .setValue(CogWheelBlock.AXIS, right.getAxis()));
        level.setBlockAndUpdate(motorPos, AllBlocks.CREATIVE_MOTOR.get().defaultBlockState()
                .setValue(CreativeMotorBlock.FACING, right.getOpposite()));
        if (level.getBlockEntity(motorPos) instanceof CreativeMotorBlockEntity motor) {
            motor.generatedSpeed.setValue(MOTOR_SPEED);
        }

        if (level.getBlockEntity(base) instanceof ReinforcedTankBlockEntity vessel) {
            vessel.setPressure(pressure);
            ReinforcedFluidTank contents = vessel.vesselInventory();
            if (contents != null) {
                contents.clearSteam();
                contents.fillSteam(STEAM_FILL, FluidAction.EXECUTE);
            }
        }
        lastBase = base;
        aim(player, base, pipePos, right);
    }

    private static void keepVesselPressurised(ServerLevel level) {
        if (lastBase == null || !(level.getBlockEntity(lastBase) instanceof ReinforcedTankBlockEntity vessel)) {
            built = false;
            return;
        }
        if (Math.abs(vessel.getPressure() - pressure) > 0.5D) {
            vessel.setPressure(pressure);
        }
        ReinforcedFluidTank contents = vessel.vesselInventory();
        if (contents != null && contents.getSteamAmount() < STEAM_LOW) {
            contents.fillSteam(STEAM_FILL, FluidAction.EXECUTE);
        }
    }

    private static void clearSteam() {
        if (lastLevel == null || lastBase == null
                || !(lastLevel.getBlockEntity(lastBase) instanceof ReinforcedTankBlockEntity vessel)) {
            return;
        }
        ReinforcedFluidTank contents = vessel.vesselInventory();
        if (contents != null) {
            contents.clearSteam();
        }
    }

    private static void aim(ServerPlayer player, BlockPos base, BlockPos pipe, Direction right) {
        Vec3 from = new Vec3(base.getX() + WIDTH / 2.0D, base.getY() + HEIGHT / 2.0D,
                base.getZ() + WIDTH / 2.0D);
        Vec3 to = new Vec3(pipe.getX() + 0.5D + right.getStepX() * 0.5D, base.getY() + 0.5D,
                pipe.getZ() + 0.5D + right.getStepZ() * 0.5D);
        Vec3 target = from.lerp(to, 0.55D);
        Vec3 eye = player.getEyePosition();
        double dx = target.x - eye.x;
        double dy = target.y - eye.y;
        double dz = target.z - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float horizontal = (float) Math.sqrt(dx * dx + dz * dz);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }
}
