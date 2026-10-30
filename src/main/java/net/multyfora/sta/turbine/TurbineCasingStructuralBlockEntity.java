package net.multyfora.sta.turbine;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

public class TurbineCasingStructuralBlockEntity extends BlockEntity {

    private static final String KEY_MASTER = "Master";

    @Nullable
    private BlockPos master;

    public TurbineCasingStructuralBlockEntity(BlockPos pos, BlockState state) {
        super(SplittheAtom.TURBINE_CASING_STRUCTURE_ENTITY.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,
                SplittheAtom.TURBINE_CASING_STRUCTURE_ENTITY.get(), (be, side) -> {
                    Level level = be.getLevel();
                    BlockPos master = be.getMaster();
                    if (level == null || master == null
                            || !(level.getBlockEntity(master) instanceof TurbineCasingCapBlockEntity cap)) {
                        return null;
                    }
                    return cap.portHandler(be.getBlockPos(), side);
                });
    }

    @Nullable
    public BlockPos getMaster() {
        return master;
    }

    public void setMaster(BlockPos master) {
        this.master = master;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (master != null) {
            tag.put(KEY_MASTER, NbtUtils.writeBlockPos(master));
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        master = tag.contains(KEY_MASTER) ? NbtUtils.readBlockPos(tag, KEY_MASTER).orElse(null) : null;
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
}
