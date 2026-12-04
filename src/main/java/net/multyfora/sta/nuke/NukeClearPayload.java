package net.multyfora.sta.nuke;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record NukeClearPayload() implements CustomPacketPayload {

    public static final Type<NukeClearPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "nuke_clear"));

    public static final StreamCodec<RegistryFriendlyByteBuf, NukeClearPayload> STREAM_CODEC =
            StreamCodec.unit(new NukeClearPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
