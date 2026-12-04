package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RadiationEventPayload(int event) implements CustomPacketPayload {

    public static final Type<RadiationEventPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_event"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RadiationEventPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeByte(payload.event()),
            buf -> new RadiationEventPayload(buf.readByte()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
