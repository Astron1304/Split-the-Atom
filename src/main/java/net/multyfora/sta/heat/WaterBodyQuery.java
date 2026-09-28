package net.multyfora.sta.heat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record WaterBodyQuery(BlockPos pos) implements CustomPacketPayload {
    public static final Type<WaterBodyQuery> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "water_body_query"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WaterBodyQuery> STREAM_CODEC = StreamCodec.of(
            (buf, query) -> buf.writeBlockPos(query.pos()),
            buf -> new WaterBodyQuery(buf.readBlockPos()));

    public WaterBodyQuery {
        pos = pos.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
