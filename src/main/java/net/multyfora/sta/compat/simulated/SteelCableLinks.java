package net.multyfora.sta.compat.simulated;

import java.util.List;

import org.joml.Vector3d;

import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import dev.simulated_team.simulated.content.blocks.rope.RopeHolderBlock;
import dev.simulated_team.simulated.content.blocks.rope.RopeStrandHolderBehavior;
import dev.simulated_team.simulated.content.blocks.rope.strand.client.ClientRopeStrand;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.RopeAttachment;
import dev.simulated_team.simulated.content.blocks.rope.strand.server.ServerRopeStrand;
import dev.simulated_team.simulated.index.SimTags;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.cable.CableConnectorBlock;
import net.multyfora.sta.cable.CableConnectorBlockEntity;
import net.multyfora.sta.cable.CableShock;
import net.multyfora.sta.cable.CableTuning;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SteelCableLinks {

    public static final double ATTACH = 9.0D / 16.0D;

    public static final int NONE = 0;
    public static final int BARE = 1;
    public static final int INSULATED = 2;

    private SteelCableLinks() {
    }

    public static void addHolder(SmartBlockEntity be, List<BlockEntityBehaviour> behaviours) {
        behaviours.add(new RopeStrandHolderBehavior(be));
    }

    public static RopeStrandHolderBehavior holder(SmartBlockEntity be) {
        return be.getBehaviour(RopeStrandHolderBehavior.TYPE);
    }

    public static int kind(RopeStrandHolderBehavior holder) {
        return holder instanceof SteelCableHolder cable ? cable.sta$cable() : NONE;
    }

    public static boolean isSteel(RopeStrandHolderBehavior holder) {
        return kind(holder) != NONE;
    }

    public static ItemStack stack(int kind) {
        return new ItemStack(kind == INSULATED ? SplittheAtom.INSULATED_STEEL_CABLE.get()
                : SplittheAtom.STEEL_CABLE.get());
    }

    public static Vec3 attachment(BlockPos pos, BlockState state) {
        Direction back = state.getValue(CableConnectorBlock.FACING).getOpposite();
        return pos.getCenter().add(Vec3.atLowerCornerOf(back.getNormal()).scale(ATTACH));
    }

    public static CableConnectorBlockEntity partner(CableConnectorBlockEntity be) {
        Level level = be.getLevel();
        if (!(level instanceof ServerLevel)) {
            return null;
        }
        RopeStrandHolderBehavior holder = holder(be);
        if (holder == null || !isSteel(holder)) {
            return null;
        }
        ServerRopeStrand strand = holder.getAttachedStrand();
        if (strand == null) {
            return null;
        }
        for (RopeAttachment attachment : strand.getAttachments()) {
            BlockPos pos = attachment.blockAttachment();
            if (!pos.equals(be.getBlockPos()) && level.isLoaded(pos)
                    && level.getBlockEntity(pos) instanceof CableConnectorBlockEntity other) {
                return other;
            }
        }
        return null;
    }

    public static void zap(CableConnectorBlockEntity be) {
        RopeStrandHolderBehavior holder = holder(be);
        if (holder == null || !holder.ownsRope() || kind(holder) != BARE) {
            return;
        }
        ServerRopeStrand strand = holder.getOwnedStrand();
        CableConnectorBlockEntity other = partner(be);
        if (strand == null || !strand.isActive() || other == null
                || !(be.energises(null, 0) || other.energises(null, 0))) {
            return;
        }
        List<Vector3d> points = strand.getPoints();
        if (points.size() < 2) {
            return;
        }
        double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE, maxZ = -Double.MAX_VALUE;
        Vec3[] line = new Vec3[points.size()];
        for (int i = 0; i < line.length; i++) {
            Vector3d point = points.get(i);
            line[i] = new Vec3(point.x, point.y, point.z);
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }
        ServerLevel level = (ServerLevel) be.getLevel();
        AABB bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ).inflate(CableTuning.STEEL_REACH);
        float power = Math.max(be.rate(), other.rate());
        for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, bounds)) {
            if (!CableShock.ready(level, living)) {
                continue;
            }
            AABB body = living.getBoundingBox().inflate(CableTuning.STEEL_REACH);
            Vec3 contact = contact(line, body);
            if (contact != null) {
                CableShock.strike(level, living, contact, power);
            }
        }
    }

    private static Vec3 contact(Vec3[] line, AABB body) {
        Vec3 centre = body.getCenter();
        for (int i = 1; i < line.length; i++) {
            Vec3 a = line[i - 1];
            Vec3 b = line[i];
            if (body.contains(a) || body.clip(a, b).isPresent()) {
                Vec3 along = b.subtract(a);
                double span = along.lengthSqr();
                double t = span < 1.0E-8D ? 0.0D : Math.clamp(centre.subtract(a).dot(along) / span, 0.0D, 1.0D);
                return a.add(along.scale(t));
            }
        }
        return null;
    }

    public static AABB renderBounds(CableConnectorBlockEntity be) {
        RopeStrandHolderBehavior holder = holder(be);
        if (holder == null || !holder.ownsRope()) {
            return null;
        }
        ClientRopeStrand rope = holder.getClientStrand();
        AABB bounds = rope == null ? null : rope.getBounds();
        return bounds == null ? null : bounds.inflate(3.0D);
    }

    @SuppressWarnings("unchecked")
    public static ItemInteractionResult shear(CableConnectorBlock block, ItemStack stack, Level level, BlockPos pos,
            Player player) {
        if (level.isClientSide() || !stack.is(SimTags.Items.DESTROYS_ROPE)
                || !(player instanceof ServerPlayer server)) {
            return null;
        }
        return RopeHolderBlock.shearRope((RopeHolderBlock<CableConnectorBlockEntity>) (Object) block, level, pos,
                server);
    }
}
