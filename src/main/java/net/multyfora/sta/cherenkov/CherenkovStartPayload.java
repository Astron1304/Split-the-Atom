package net.multyfora.sta.cherenkov;

import java.util.Optional;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public record CherenkovStartPayload(int id, ResourceKey<Level> dimension, double x, double y, double z, float scale,
        long startTick, int durationTicks, Optional<BlockPos> vessel) implements CustomPacketPayload {

    public static final Type<CherenkovStartPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "cherenkov_start"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CherenkovStartPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.id());
                buf.writeResourceKey(payload.dimension());
                buf.writeDouble(payload.x());
                buf.writeDouble(payload.y());
                buf.writeDouble(payload.z());
                buf.writeFloat(payload.scale());
                buf.writeVarLong(payload.startTick());
                buf.writeVarInt(payload.durationTicks());
                buf.writeOptional(payload.vessel(), (b, pos) -> b.writeBlockPos(pos));
            },
            buf -> new CherenkovStartPayload(buf.readVarInt(), buf.readResourceKey(Registries.DIMENSION),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readVarLong(),
                    buf.readVarInt(), buf.readOptional(b -> b.readBlockPos())));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
