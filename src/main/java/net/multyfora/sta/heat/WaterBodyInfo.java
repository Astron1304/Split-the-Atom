package net.multyfora.sta.heat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WaterBodyInfo(BlockPos pos, double temperature, int blockCount, boolean unheatable,
        double boilProgress) implements CustomPacketPayload {
    public static final Type<WaterBodyInfo> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "water_body_info"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaterBodyInfo> STREAM_CODEC = StreamCodec.of(
            (buf, info) -> {
                buf.writeBlockPos(info.pos());
                buf.writeDouble(info.temperature());
                buf.writeVarInt(info.blockCount());
                buf.writeBoolean(info.unheatable());
                buf.writeDouble(info.boilProgress());
            },
            buf -> new WaterBodyInfo(buf.readBlockPos(), buf.readDouble(), buf.readVarInt(), buf.readBoolean(),
                    buf.readDouble()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static WaterBodyInfo of(BlockPos pos, WaterBody body) {
        return new WaterBodyInfo(pos.immutable(), body.getTemperature(), body.getBlockCount(),
                body.isUnheatable(), body.getBoilProgress());
    }

    public static WaterBodyInfo none(BlockPos pos) {
        return new WaterBodyInfo(pos.immutable(), HeatTuning.AMBIENT_TEMPERATURE, 0, false, 0.0D);
    }
}
