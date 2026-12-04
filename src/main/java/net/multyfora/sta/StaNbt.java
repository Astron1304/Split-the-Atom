package net.multyfora.sta;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;

public final class StaNbt {

    private static final String OFFSET = "Offset";

    private StaNbt() {
    }

    public static void putRelative(CompoundTag tag, String key, BlockPos origin, BlockPos pos) {
        tag.put(key + OFFSET, NbtUtils.writeBlockPos(pos.subtract(origin)));
    }

    @Nullable
    public static BlockPos getRelative(CompoundTag tag, String key, BlockPos origin) {
        if (tag.contains(key + OFFSET)) {
            return NbtUtils.readBlockPos(tag, key + OFFSET).map(origin::offset).orElse(null);
        }
        return NbtUtils.readBlockPos(tag, key).orElse(null);
    }
}
