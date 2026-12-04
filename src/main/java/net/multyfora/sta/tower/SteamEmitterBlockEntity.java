package net.multyfora.sta.tower;

import java.util.List;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.particle.CoolingPlumeParticle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;

public class SteamEmitterBlockEntity extends SmartBlockEntity {

    public static final double MIN_STRENGTH = 0.25D;
    public static final double MAX_STRENGTH = 1.15D;
    public static final double RATED_VAPOUR = 0.8D;

    private static final String KEY_STRENGTH = "Strength";

    private double strength = 1.0D;
    private DraftSite site;

    public SteamEmitterBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.STEAM_EMITTER_ENTITY.get(), pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public double getStrength() {
        return strength;
    }

    public void setStrength(double strength) {
        this.strength = Mth.clamp(strength, MIN_STRENGTH, MAX_STRENGTH);
        setChanged();
        sendData();
    }

    public double getEvaporation() {
        return RATED_VAPOUR * strength * strength;
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || !level.isClientSide) {
            return;
        }
        site = DraftSite.resolve(site, level, worldPosition);
        site.tick(level);
        CoolingPlumeParticle.keep(level, site);
    }

    @Override
    public void invalidate() {
        super.invalidate();
        if (site != null && level != null) {
            DraftSite.leave(site, level, worldPosition);
        }
        site = null;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putDouble(KEY_STRENGTH, strength);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        strength = tag.contains(KEY_STRENGTH)
                ? Mth.clamp(tag.getDouble(KEY_STRENGTH), MIN_STRENGTH, MAX_STRENGTH) : 1.0D;
    }
}
