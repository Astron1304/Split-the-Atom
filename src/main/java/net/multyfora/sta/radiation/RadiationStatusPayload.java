package net.multyfora.sta.radiation;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record RadiationStatusPayload(float ambient, float doseRate, float lifetime, float dayDose, float external,
        float internal,
        float nausea, float fatigue, float fever, float bleeding, float gut, float vascular, float failure,
        int skinLevel, int phase, int collapseTicks, int sealedPieces, boolean exempt)
        implements CustomPacketPayload {

    public static final Type<RadiationStatusPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "radiation_status"));

    public static final StreamCodec<RegistryFriendlyByteBuf, RadiationStatusPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeFloat(payload.ambient());
                buf.writeFloat(payload.doseRate());
                buf.writeFloat(payload.lifetime());
                buf.writeFloat(payload.dayDose());
                buf.writeFloat(payload.external());
                buf.writeFloat(payload.internal());
                buf.writeFloat(payload.nausea());
                buf.writeFloat(payload.fatigue());
                buf.writeFloat(payload.fever());
                buf.writeFloat(payload.bleeding());
                buf.writeFloat(payload.gut());
                buf.writeFloat(payload.vascular());
                buf.writeFloat(payload.failure());
                buf.writeByte(payload.skinLevel());
                buf.writeByte(payload.phase());
                buf.writeVarInt(payload.collapseTicks());
                buf.writeByte(payload.sealedPieces());
                buf.writeBoolean(payload.exempt());
            },
            buf -> new RadiationStatusPayload(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat(),
                    buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(), buf.readByte(),
                    buf.readVarInt(), buf.readByte(), buf.readBoolean()));

    public static final RadiationStatusPayload CLEAR = new RadiationStatusPayload(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
            0, 0, 0, 0, true);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
