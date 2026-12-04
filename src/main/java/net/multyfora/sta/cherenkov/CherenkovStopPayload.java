package net.multyfora.sta.cherenkov;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record CherenkovStopPayload(int id) implements CustomPacketPayload {

    public static final int ALL = -1;

    public static final Type<CherenkovStopPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "cherenkov_stop"));

    public static final StreamCodec<RegistryFriendlyByteBuf, CherenkovStopPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeInt(payload.id()),
            buf -> new CherenkovStopPayload(buf.readInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
