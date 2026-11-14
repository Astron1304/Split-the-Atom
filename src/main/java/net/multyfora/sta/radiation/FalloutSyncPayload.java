package net.multyfora.sta.radiation;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record FalloutSyncPayload(List<CompoundTag> plumes, double intensity, double hourTicks)
        implements CustomPacketPayload {

    public static final Type<FalloutSyncPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "fallout_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, FalloutSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.plumes().size());
                for (CompoundTag tag : payload.plumes()) {
                    buf.writeNbt(tag);
                }
                buf.writeDouble(payload.intensity());
                buf.writeDouble(payload.hourTicks());
            },
            buf -> {
                int count = Math.min(buf.readVarInt(), 4096);
                List<CompoundTag> plumes = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    plumes.add(buf.readNbt());
                }
                return new FalloutSyncPayload(plumes, buf.readDouble(), buf.readDouble());
            });

    public static FalloutSyncPayload of(FalloutSavedData data) {
        List<CompoundTag> plumes = new ArrayList<>();
        for (FalloutPlume plume : data.plumes()) {
            plumes.add(plume.save());
        }
        return new FalloutSyncPayload(plumes, RadiationConfig.falloutEnabled() ? RadiationConfig.falloutIntensity()
                : 0.0D, RadiationConfig.radHourTicks());
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
