package net.multyfora.sta.bomb;

import java.util.List;

import javax.annotation.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;

import net.minecraft.world.entity.player.Player;
import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;
import net.multyfora.sta.StaGoggles;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.fuel.Enrichment;
import net.multyfora.sta.nuke.NukeEffects;
import net.multyfora.sta.siren.NukeWarnings;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class NuclearBombBlockEntity extends BlockEntity implements IHaveGoggleInformation {

    private static final String KEY_FUSE = "Fuse";
    private static final String KEY_ENRICHMENT = "Enrichment";
    private static final String KEY_PELLETS = "Pellets";
    private static final int SAFE = -1;

    private static final float ALARM_VOLUME = 6.0F;
    private static final int FINAL_SECONDS = 60;
    private static final int LAST_MOMENTS = 20;
    private static final int DOUBLE_O_SEVEN = 7 * 20;
    private static final double WITNESS_RADIUS = 32.0D;

    private int fuse = SAFE;
    @Nullable
    private Float enrichment;
    @Nullable
    private Integer pellets;

    public NuclearBombBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.NUCLEAR_BOMB_ENTITY.get(), pos, state);
    }

    public NuclearBombTier tier() {
        return ((NuclearBombBlock) getBlockState().getBlock()).tier();
    }

    public boolean armed() {
        return fuse != SAFE;
    }

    public int fuse() {
        return fuse;
    }

    public float fuseProgress(float partialTick) {
        if (!armed()) {
            return 0.0F;
        }
        return Mth.clamp((tier().fuseTicks() - fuse + partialTick) / tier().fuseTicks(), 0.0F, 1.0F);
    }

    void arm() {
        if (armed() || level == null) {
            return;
        }
        fuse = tier().fuseTicks();
        level.setBlock(worldPosition, getBlockState().setValue(NuclearBombBlock.ARMED, true), Block.UPDATE_ALL);
        level.playSound(null, worldPosition, StaSounds.BOMB_ARMED.get(), SoundSource.BLOCKS, ALARM_VOLUME, 1.0F);
        if (level instanceof ServerLevel server) {
            StaAdvancements.awardNear(server, Vec3.atCenterOf(worldPosition), WITNESS_RADIUS, StaAdvancements.BOMB_ARMED);
        }
        sync();
    }

    void disarm(@Nullable Player player) {
        if (player != null && armed() && fuse <= DOUBLE_O_SEVEN) {
            StaAdvancements.award(player, StaAdvancements.BOMB_DEFUSED_LATE);
        }
        fuse = SAFE;
        if (level != null) {
            level.setBlock(worldPosition, getBlockState().setValue(NuclearBombBlock.ARMED, false), Block.UPDATE_ALL);
        }
        sync();
    }

    void tick() {
        if (level == null || fuse == SAFE) {
            return;
        }
        if (fuse > 0) {
            fuse--;
        }
        if (level.isClientSide) {
            return;
        }
        setChanged();
        if (fuse <= 0) {
            detonate();
        } else {
            alarm();
            if (level instanceof ServerLevel server && fuse % 10 == 0) {
                NukeWarnings.report(server, Vec3.atCenterOf(worldPosition), tier().power(enrichment),
                        NukeWarnings.HOLD_TICKS);
            }
        }
    }

    private void alarm() {
        int interval = fuse <= LAST_MOMENTS ? 4 : fuse <= FINAL_SECONDS ? 10 : 20;
        if (fuse % interval == 0) {
            float pitch = 1.0F + 0.5F * fuseProgress(0.0F);
            level.playSound(null, worldPosition, StaSounds.BOMB_BEEP.get(), SoundSource.BLOCKS, ALARM_VOLUME, pitch);
        }
    }

    private void detonate() {
        if (!(level instanceof ServerLevel server) || NukeEffects.active().size() >= NukeEffects.MAX_ACTIVE) {
            return;
        }
        NuclearBombTier tier = tier();
        Vec3 burst = Vec3.atCenterOf(worldPosition);
        server.removeBlock(worldPosition, false);
        NukeEffects.detonate(server, burst, tier.power(enrichment), true);
    }

    private void sync() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        NuclearBombTier tier = tier();
        StaGoggles.header(tooltip, "nuclear_bomb");
        StaGoggles.stat(tooltip, "bomb_yield", ChatFormatting.GOLD, "bomb_kilotons", StaGoggles.whole(tier.power(enrichment)));
        if (armed()) {
            StaGoggles.stat(tooltip, "bomb_fuse", ChatFormatting.RED, "bomb_seconds",
                    StaGoggles.whole(Math.ceil(fuse / 20.0D)));
        } else {
            StaGoggles.stat(tooltip, "bomb_fuse", ChatFormatting.GREEN, "bomb_seconds",
                    StaGoggles.whole(tier.fuseTicks() / 20.0D));
        }
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt(KEY_FUSE, fuse);
        if (enrichment != null) {
            tag.putFloat(KEY_ENRICHMENT, enrichment);
        }
        if (pellets != null) {
            tag.putInt(KEY_PELLETS, pellets);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fuse = tag.contains(KEY_FUSE) ? tag.getInt(KEY_FUSE) : SAFE;
        enrichment = tag.contains(KEY_ENRICHMENT) ? tag.getFloat(KEY_ENRICHMENT) : null;
        pellets = tag.contains(KEY_PELLETS) ? tag.getInt(KEY_PELLETS) : null;
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        enrichment = input.get(Enrichment.ENRICHMENT.get());
        pellets = input.get(Enrichment.PELLETS.get());
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (enrichment != null) {
            components.set(Enrichment.ENRICHMENT.get(), enrichment);
        }
        if (pellets != null) {
            components.set(Enrichment.PELLETS.get(), pellets);
        }
    }

    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove(KEY_ENRICHMENT);
        tag.remove(KEY_PELLETS);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    public Direction facing() {
        return getBlockState().getValue(NuclearBombBlock.FACING);
    }
}
