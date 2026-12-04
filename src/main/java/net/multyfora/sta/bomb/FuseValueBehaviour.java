package net.multyfora.sta.bomb;

import com.google.common.collect.ImmutableList;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsBoard;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsFormatter;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import net.createmod.catnip.math.AngleHelper;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class FuseValueBehaviour extends ScrollValueBehaviour {

    public static final int MIN_SECONDS = 1;
    public static final int MAX_SECONDS = 60;
    static final int ALTITUDE_ROW = 100;

    private final NuclearBombBlockEntity bomb;

    public FuseValueBehaviour(NuclearBombBlockEntity bomb) {
        super(Component.translatable("sta.nuclear_bomb.fuse_setting"), bomb, new Slot(bomb));
        this.bomb = bomb;
        between(Integer.MIN_VALUE, Integer.MAX_VALUE);
        onlyActiveWhen(() -> NuclearBombFittings.fuse(bomb.tier(), bomb.fuseType()) != null
                && NuclearBombFittings.fuse(bomb.tier(), bomb.fuseType()).slot() != null && !bomb.armed());
    }

    private int altitudeFloor() {
        return bomb.getLevel() == null ? -64 : bomb.getLevel().getMinBuildHeight();
    }

    private int altitudeRows() {
        int top = bomb.getLevel() == null ? 320 : bomb.getLevel().getMaxBuildHeight();
        return Math.max(1, (top - altitudeFloor() + ALTITUDE_ROW - 1) / ALTITUDE_ROW);
    }

    @Override
    public ValueSettingsBoard createBoard(Player player, BlockHitResult hitResult) {
        if (bomb.fuseType() == BombFuse.ALTITUDE) {
            ImmutableList.Builder<Component> rows = ImmutableList.builder();
            for (int row = 0; row < altitudeRows(); row++) {
                int low = altitudeFloor() + row * ALTITUDE_ROW;
                rows.add(Component.translatable("sta.nuclear_bomb.altitude_band", low, low + ALTITUDE_ROW - 1));
            }
            return new ValueSettingsBoard(Component.translatable("sta.nuclear_bomb.altitude_title"), ALTITUDE_ROW - 1, 10,
                    rows.build(), new ValueSettingsFormatter(this::formatSetting));
        }
        return new ValueSettingsBoard(Component.translatable("sta.nuclear_bomb.timer_title"), MAX_SECONDS, 10,
                ImmutableList.of(Component.translatable("sta.nuclear_bomb.timer_row")),
                new ValueSettingsFormatter(this::formatSetting));
    }

    private MutableComponent formatSetting(ValueSettings settings) {
        if (bomb.fuseType() == BombFuse.ALTITUDE) {
            return Component.translatable("sta.nuclear_bomb.altitude_value",
                    altitudeFloor() + settings.row() * ALTITUDE_ROW + settings.value());
        }
        return Component.translatable("sta.nuclear_bomb.seconds_value", Math.max(MIN_SECONDS, settings.value()));
    }

    @Override
    public ValueSettings getValueSettings() {
        if (bomb.fuseType() == BombFuse.ALTITUDE) {
            int offset = Math.max(0, bomb.altitude() - altitudeFloor());
            return new ValueSettings(Math.min(altitudeRows() - 1, offset / ALTITUDE_ROW), offset % ALTITUDE_ROW);
        }
        return new ValueSettings(0, bomb.timerSeconds());
    }

    @Override
    public void setValueSettings(Player player, ValueSettings settings, boolean ctrlDown) {
        if (settings.equals(getValueSettings())) {
            return;
        }
        if (bomb.fuseType() == BombFuse.ALTITUDE) {
            bomb.setAltitude(altitudeFloor() + settings.row() * ALTITUDE_ROW + settings.value());
        } else {
            bomb.setTimerSeconds(Math.max(MIN_SECONDS, settings.value()));
        }
        playFeedbackSound(this);
    }

    @Override
    public String formatValue() {
        return bomb.fuseType() == BombFuse.ALTITUDE ? "Y" + bomb.altitude() : bomb.timerSeconds() + "s";
    }

    @Override
    public int getValue() {
        return bomb.fuseType() == BombFuse.ALTITUDE ? bomb.altitude() : bomb.timerSeconds();
    }

    @Override
    public void write(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
    }

    @Override
    public void read(CompoundTag nbt, HolderLookup.Provider registries, boolean clientPacket) {
    }

    static Vec3 turn(Vec3 local, Direction facing) {
        float angle = (180.0F - facing.toYRot()) * ((float) Math.PI / 180.0F);
        double cos = Math.cos(angle);
        double sin = Math.sin(angle);
        return new Vec3(local.x * cos + local.z * sin, local.y, -local.x * sin + local.z * cos);
    }

    static final class Slot extends ValueBoxTransform {

        private final NuclearBombBlockEntity bomb;

        Slot(NuclearBombBlockEntity bomb) {
            this.bomb = bomb;
        }

        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            NuclearBombFittings.Fuse fuse = NuclearBombFittings.fuse(bomb.tier(), bomb.fuseType());
            if (fuse == null || fuse.slot() == null) {
                return null;
            }
            float[] s = fuse.slot();
            Vec3 local = new Vec3(s[0] / 16.0D, s[1] / 16.0D, (s[2] - 0.5D) / 16.0D);
            return turn(local, bomb.facing()).add(0.5D, 0.5D, 0.5D);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack ms) {
            ms.mulPose(Axis.YP.rotationDegrees(AngleHelper.horizontalAngle(bomb.facing()) + 180.0F));
        }

        @Override
        public float getScale() {
            return 0.5F;
        }
    }
}
