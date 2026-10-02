package net.multyfora.sta;

import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.tank.ReinforcedTankBlockEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class BurstDemo {

    private static final int WIDTH = 3;
    private static final int HEIGHT = 4;
    private static final int BURST_AFTER = 12;
    private static final int REST_AFTER = 170;

    private static boolean enabled;
    private static int countdown = 50;
    private static int step;
    private static BlockPos lastBase;

    private BurstDemo() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static boolean setEnabled(boolean value) {
        enabled = value;
        return enabled;
    }

    public static void tick(ServerLevel level) {
        if (!enabled || level.players().isEmpty()) {
            return;
        }
        if (level.getDayTime() % 24000L != 1000L) {
            level.setDayTime(1000L);
        }
        ServerPlayer player = level.players().get(0);
        if (countdown > 0) {
            countdown--;
            if (step == 2 && countdown == REST_AFTER - 60 && lastBase != null) {
                level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(lastBase).inflate(12.0D, 6.0D, 12.0D))
                        .forEach(net.minecraft.world.entity.item.ItemEntity::discard);
            }
            return;
        }
        switch (step) {
            case 0 -> {
                standVessel(level, player);
                SplittheAtom.LOGGER.info("[burstDemo] stood a vessel at {}", lastBase);
                step = 1;
                countdown = BURST_AFTER;
            }
            case 1 -> {
                burst(level);
                SplittheAtom.LOGGER.info("[burstDemo] burst it");
                step = 2;
                countdown = REST_AFTER;
            }
            default -> {
                step = 0;
            }
        }
    }

    private static void standVessel(ServerLevel level, ServerPlayer player) {
        BlockPos base = player.blockPosition().relative(player.getDirection(), 6);

        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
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
        lastBase = base;
        aim(player);
    }

    private static void burst(ServerLevel level) {
        if (lastBase == null || !(level.getBlockEntity(lastBase) instanceof ReinforcedTankBlockEntity tank)) {
            return;
        }
        tank.vessel().setPressure(HeatTuning.TANK_MAX_PRESSURE + 1.0D);
    }

    private static void aim(ServerPlayer player) {
        if (lastBase == null) {
            return;
        }
        double cx = lastBase.getX() + WIDTH / 2.0D;
        double cy = lastBase.getY() + HEIGHT / 2.0D;
        double cz = lastBase.getZ() + WIDTH / 2.0D;
        Vec3 eye = player.getEyePosition();
        double dx = cx - eye.x;
        double dy = cy - eye.y;
        double dz = cz - eye.z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float horizontal = (float) Math.sqrt(dx * dx + dz * dz);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), yaw, pitch);
    }
}
