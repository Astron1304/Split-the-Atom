package net.multyfora.sta.nuke;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;

public record EmpPayload(ResourceKey<Level> dimension, long start, int duration, List<Emp.Zone> zones)
        implements CustomPacketPayload {

    public static final Type<EmpPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, "emp"));

    public static final StreamCodec<RegistryFriendlyByteBuf, EmpPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeResourceKey(payload.dimension());
                buf.writeVarLong(payload.start());
                buf.writeVarInt(payload.duration());
                buf.writeVarInt(payload.zones().size());
                for (Emp.Zone zone : payload.zones()) {
                    buf.writeInt(zone.minX());
                    buf.writeInt(zone.minZ());
                    buf.writeInt(zone.maxX());
                    buf.writeInt(zone.maxZ());
                    buf.writeDouble(zone.cx());
                    buf.writeDouble(zone.cy());
                    buf.writeDouble(zone.cz());
                    buf.writeDouble(zone.radius());
                    buf.writeDouble(zone.fixed());
                }
            },
            buf -> {
                ResourceKey<Level> dimension = buf.readResourceKey(Registries.DIMENSION);
                long start = buf.readVarLong();
                int duration = buf.readVarInt();
                int count = buf.readVarInt();
                List<Emp.Zone> zones = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    zones.add(new Emp.Zone(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readDouble(),
                            buf.readDouble(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
                }
                return new EmpPayload(dimension, start, duration, zones);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
