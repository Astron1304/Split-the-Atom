package net.multyfora.sta.bomb;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.CreateClient;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBox;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsScreen;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueSettingsInputHandler;
import com.simibubi.create.foundation.utility.CreateLang;

import net.createmod.catnip.gui.ScreenOpener;
import net.createmod.catnip.outliner.Outliner;
import net.multyfora.sta.SplittheAtom;

import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.extensions.common.IClientBlockExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class NuclearBombClient {

    private static final int HOLD_TICKS = 5;

    private static int heldTicks = -1;
    private static BlockPos heldMaster;

    private NuclearBombClient() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NuclearBombClient::onHighlight);
        NeoForge.EVENT_BUS.addListener(NuclearBombClient::onClientTick);
    }

    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerBlock(new IClientBlockExtensions() {

            @Override
            public boolean addDestroyEffects(BlockState state, Level level, BlockPos pos, ParticleEngine manager) {
                return true;
            }
        }, SplittheAtom.NUCLEAR_BOMB_MEDIUM.get(), SplittheAtom.NUCLEAR_BOMB_LARGE.get(),
                SplittheAtom.NUCLEAR_BOMB_STAND_MEDIUM.get(), SplittheAtom.NUCLEAR_BOMB_STAND_LARGE.get(),
                SplittheAtom.NUCLEAR_BOMB_PART.get());
    }

    static void startHolding(BlockPos master) {
        heldTicks = 0;
        heldMaster = master;
    }

    static boolean holding(BlockPos master) {
        return heldTicks != -1 && master.equals(heldMaster);
    }

    private static void onHighlight(RenderHighlightEvent.Block event) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        BlockPos pos = event.getTarget().getBlockPos();
        BlockState state = level.getBlockState(pos);
        BlockPos master = pos;
        if (state.getBlock() instanceof NuclearBombPartBlock) {
            master = NuclearBombPartBlock.liveMaster(state, level, pos);
            if (master == null) {
                return;
            }
            state = level.getBlockState(master);
        }
        if (!(state.getBlock() instanceof NuclearBombFootprintBlock footprint) || footprint.tier().cells().isEmpty()) {
            return;
        }
        event.setCanceled(true);
        VoxelShape shape = footprint.tier().wholeShape(state.getValue(NuclearBombFootprintBlock.FACING));
        Vec3 camera = event.getCamera().getPosition();
        PoseStack ms = event.getPoseStack();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        double ox = master.getX() - camera.x;
        double oy = master.getY() - camera.y;
        double oz = master.getZ() - camera.z;
        PoseStack.Pose pose = ms.last();
        shape.forAllEdges((x0, y0, z0, x1, y1, z1) -> {
            float dx = (float) (x1 - x0);
            float dy = (float) (y1 - y0);
            float dz = (float) (z1 - z0);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            dx /= length;
            dy /= length;
            dz /= length;
            lines.addVertex(pose, (float) (x0 + ox), (float) (y0 + oy), (float) (z0 + oz)).setColor(0.0F, 0.0F, 0.0F, 0.4F)
                    .setNormal(pose, dx, dy, dz);
            lines.addVertex(pose, (float) (x1 + ox), (float) (y1 + oy), (float) (z1 + oz)).setColor(0.0F, 0.0F, 0.0F, 0.4F)
                    .setNormal(pose, dx, dy, dz);
        });
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            heldTicks = -1;
            return;
        }
        HitResult target = mc.hitResult;
        NuclearBombBlockEntity bomb = null;
        FuseValueBehaviour behaviour = null;
        Direction face = Direction.UP;
        if (target instanceof BlockHitResult hit && mc.level.getBlockState(hit.getBlockPos()).getBlock() instanceof NuclearBombPartBlock) {
            bomb = NuclearBombBlock.bombAt(mc.level, hit.getBlockPos());
            face = hit.getDirection();
            if (bomb != null && bomb.getBehaviour(FuseValueBehaviour.TYPE) instanceof FuseValueBehaviour fuse && fuse.isActive()) {
                behaviour = fuse;
            }
        }
        boolean highlight = behaviour != null && behaviour.testHit(target.getLocation());
        if (behaviour != null) {
            AABB bb = new AABB(Vec3.ZERO, Vec3.ZERO).inflate(0.5D).contract(0.0D, 0.0D, -0.5D).move(0.0D, 0.0D, -0.125D);
            ValueBox box = new ValueBox.TextValueBox(behaviour.label, bb, bomb.getBlockPos(),
                    Component.literal(behaviour.formatValue()));
            box.passive(!highlight).wideOutline();
            Outliner.getInstance().showOutline(behaviour, box.transform(behaviour.getSlotPositioning())).highlightFace(face);
            if (highlight) {
                List<MutableComponent> tip = new ArrayList<>();
                tip.add(behaviour.label.copy());
                tip.add(CreateLang.translateDirect("gui.value_settings.hold_to_edit"));
                CreateClient.VALUE_SETTINGS_HANDLER.showHoverTip(tip);
            }
        }
        if (heldTicks == -1) {
            return;
        }
        if (!highlight || !bomb.getBlockPos().equals(heldMaster) || !ValueSettingsInputHandler.canInteract(mc.player)
                || !mc.options.keyUse.isDown()) {
            heldTicks = -1;
            return;
        }
        if (heldTicks > 3) {
            mc.player.swinging = false;
        }
        if (heldTicks++ < HOLD_TICKS) {
            return;
        }
        heldTicks = -1;
        ScreenOpener.open(new ValueSettingsScreen(heldMaster, behaviour.createBoard(mc.player, (BlockHitResult) target),
                behaviour.getValueSettings(), behaviour::newSettingHovered, behaviour.netId()));
    }
}
