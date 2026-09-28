package net.multyfora.sta.heat;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
public record GoggleOverlayState(boolean enabled) implements CustomPacketPayload {
    public static final Type<GoggleOverlayState> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "goggle_overlay_state"));

    public static final StreamCodec<RegistryFriendlyByteBuf, GoggleOverlayState> STREAM_CODEC = StreamCodec.of(
            (buf, state) -> buf.writeBoolean(state.enabled()),
            buf -> new GoggleOverlayState(buf.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
