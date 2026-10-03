package net.multyfora.sta.pump;

import org.jetbrains.annotations.Nullable;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PumpFilterSelectPayload(BlockPos pos, @Nullable ResourceLocation fluid)
        implements CustomPacketPayload {

    public static final Type<PumpFilterSelectPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "pump_filter_select"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PumpFilterSelectPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBlockPos(payload.pos());
                buf.writeBoolean(payload.fluid() != null);
                if (payload.fluid() != null)
                    buf.writeResourceLocation(payload.fluid());
            },
            buf -> {
                BlockPos pos = buf.readBlockPos();
                ResourceLocation fluid = buf.readBoolean() ? buf.readResourceLocation() : null;
                return new PumpFilterSelectPayload(pos, fluid);
            });

    public PumpFilterSelectPayload {
        pos = pos.immutable();
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
