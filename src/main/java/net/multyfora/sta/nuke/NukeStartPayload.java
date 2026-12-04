package net.multyfora.sta.nuke;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public record NukeStartPayload(int id, ResourceKey<Level> dimension, double x, double y, double z, float power,
        double groundY, double solidY, long startTick, long serverTick) implements CustomPacketPayload {

    public static final Type<NukeStartPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "nuke_start"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NukeStartPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.id());
                buf.writeResourceKey(payload.dimension());
                buf.writeDouble(payload.x());
                buf.writeDouble(payload.y());
                buf.writeDouble(payload.z());
                buf.writeFloat(payload.power());
                buf.writeDouble(payload.groundY());
                buf.writeDouble(payload.solidY());
                buf.writeVarLong(payload.startTick());
                buf.writeVarLong(payload.serverTick());
            },
            buf -> new NukeStartPayload(buf.readVarInt(), buf.readResourceKey(Registries.DIMENSION),
                    buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readFloat(), buf.readDouble(),
                    buf.readDouble(), buf.readVarLong(), buf.readVarLong()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
