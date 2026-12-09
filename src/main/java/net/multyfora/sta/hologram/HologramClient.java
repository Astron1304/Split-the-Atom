package net.multyfora.sta.hologram;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.content.equipment.goggles.GogglesItem;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.condenser.CondenserBlockEntity;
import net.multyfora.sta.turbine.TurbinePartBlock;
import net.multyfora.sta.turbine.TurbineRotorBlockEntity;
import net.multyfora.sta.turbine.TurbineSteamChestBlockEntity;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;

import dev.engine_room.flywheel.lib.model.baked.EmptyVirtualBlockGetter;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.client.render.model.BakedModelBufferer;
import net.createmod.catnip.ghostblock.GhostBlocks;
import net.createmod.catnip.impl.client.render.ColoringVertexConsumer;
import net.createmod.catnip.render.DefaultSuperRenderTypeBuffer;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID, value = Dist.CLIENT)
public final class HologramClient {

    private static final double RANGE = 26.0D;
    private static final double FULL_RANGE = 18.0D;
    private static final double LABEL_RANGE = 12.0D;
    private static final int MACHINE_REACH = 20;
    private static final int SCAN_INTERVAL = 10;
    private static final int REFRESH_INTERVAL = 3;
    private static final float FADE_STEP = 1.0F / 7.0F;
    private static final float DONE_STEP = 1.0F / 16.0F;
    private static final int DONE_COLOR = 0x8FE38A;
    private static final int BLOCKED_COLOR = 0xFF6B5E;
    private static final int PANEL_COLOR = 0x100010;
    private static final int PART_COLOR = 0xAAAAAA;
    private static final int CHEVRONS = 3;
    private static final float LABEL_SCALE = 0.0145F;
    private static final float SIGHT_STEP = 1.0F / 5.0F;
    private static final float TEXT_ALPHA_FLOOR = 0.11F;
    private static final double LINE_WIDTH = 0.026D;
    private static final double HALO_WIDTH = 0.085D;
    private static final float HALO_STRENGTH = 0.45F;
    private static final double SWEEP_SPEED = 2.2D;
    private static final double SWEEP_REST = 3.0D;

    private static final MultiBufferSource.BufferSource LABEL_BUFFER =
            MultiBufferSource.immediate(new ByteBufferBuilder(1 << 16));

    private static final QuadSink LINE_QUADS = new QuadSink();
    private static final QuadSink GLOW_QUADS = new QuadSink();
    private static final Map<String, Slot> SLOTS = new LinkedHashMap<>();
    private static final List<BlockEntity> MACHINES = new ArrayList<>();
    private static int ticks;
    private static boolean wasWearing;

    private HologramClient() {
    }

    private static final class Slot {
        Hologram hologram;
        boolean wanted;
        float fade;
        float prevFade;
        float done = -1.0F;
        float prevDone = -1.0F;
        boolean inSight = true;
        float sight = 1.0F;
        float prevSight = 1.0F;

        Slot(Hologram hologram) {
            this.hologram = hologram;
        }
    }

    private record Label(Hologram hologram, Vec3 anchor, float alpha, double distance) {
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            SLOTS.clear();
            MACHINES.clear();
            wasWearing = false;
            return;
        }
        boolean wearing = GogglesItem.isWearingGoggles(mc.player);
        if (!wearing && SLOTS.isEmpty()) {
            MACHINES.clear();
            wasWearing = false;
            return;
        }
        ticks++;
        Vec3 eye = mc.player.getEyePosition();
        if (wearing && (!wasWearing || ticks % SCAN_INTERVAL == 0)) {
            scan(level, eye);
        }
        if (!wearing || !wasWearing || ticks % REFRESH_INTERVAL == 0) {
            refresh(level, eye, wearing);
        }
        wasWearing = wearing;
        advance();
    }

    private static void scan(ClientLevel level, Vec3 eye) {
        MACHINES.clear();
        int chunkX = SectionPos.blockToSectionCoord(eye.x);
        int chunkZ = SectionPos.blockToSectionCoord(eye.z);
        int reach = Mth.ceil((RANGE + MACHINE_REACH) / 16.0D);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX + dx, chunkZ + dz);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof TurbineSteamChestBlockEntity || be instanceof TurbineRotorBlockEntity
                            || be instanceof CondenserBlockEntity condenser && condenser.isController()) {
                        if (Vec3.atCenterOf(be.getBlockPos()).distanceTo(eye) <= RANGE + MACHINE_REACH) {
                            MACHINES.add(be);
                        }
                    }
                }
            }
        }
    }

    private static void refresh(ClientLevel level, Vec3 eye, boolean wearing) {
        List<Hologram> found = new ArrayList<>();
        if (wearing) {
            MACHINES.removeIf(be -> be.isRemoved() || be.getLevel() != level);
            Set<Long> lines = new HashSet<>();
            ItemStack held = Minecraft.getInstance().player.getMainHandItem();
            for (BlockEntity be : MACHINES) {
                if (be instanceof TurbineRotorBlockEntity) {
                    BlockState state = be.getBlockState();
                    if (state.getBlock() instanceof TurbinePartBlock && !state.getValue(TurbinePartBlock.ASSEMBLED)) {
                        HologramBlading.line(level, be.getBlockPos(), held, lines, found);
                    }
                } else if (be instanceof TurbineSteamChestBlockEntity chest && chest.isAssembled()) {
                    HologramSources.turbine(level, chest, found);
                } else if (be instanceof CondenserBlockEntity condenser && condenser.isController()
                        && condenser.isFormed()) {
                    HologramSources.condenser(level, condenser, eye, found);
                }
            }
        }
        Set<String> seen = new HashSet<>();
        for (Hologram hologram : found) {
            if (hologram.centre().distanceTo(eye) > RANGE) {
                continue;
            }
            Slot slot = SLOTS.get(hologram.id());
            if (!hologram.done()) {
                seen.add(hologram.id());
                if (slot == null) {
                    slot = new Slot(hologram);
                    SLOTS.put(hologram.id(), slot);
                }
                slot.hologram = hologram;
                slot.wanted = true;
                slot.done = slot.prevDone = -1.0F;
                slot.inSight = inSight(level, eye, hologram.centre().add(hologram.label()));
            } else if (slot != null && slot.done < 0.0F && slot.fade > 0.25F) {
                seen.add(hologram.id());
                slot.hologram = hologram;
                slot.done = slot.prevDone = 0.0F;
            }
        }
        for (Map.Entry<String, Slot> entry : SLOTS.entrySet()) {
            if (seen.contains(entry.getKey())) {
                continue;
            }
            Slot slot = entry.getValue();
            Hologram hologram = slot.hologram;
            if (wearing && slot.wanted && slot.done < 0.0F && slot.fade > 0.25F && hologram.ghost() != null
                    && level.getBlockState(hologram.pos()).is(hologram.ghost().getBlock())) {
                slot.done = slot.prevDone = 0.0F;
            }
            slot.wanted = false;
        }
    }

    private static boolean inSight(ClientLevel level, Vec3 eye, Vec3 anchor) {
        if (anchor.distanceTo(eye) > LABEL_RANGE) {
            return false;
        }
        BlockHitResult hit = level.clip(new ClipContext(eye, anchor, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static void advance() {
        Iterator<Slot> iterator = SLOTS.values().iterator();
        while (iterator.hasNext()) {
            Slot slot = iterator.next();
            slot.prevFade = slot.fade;
            slot.prevDone = slot.done;
            slot.prevSight = slot.sight;
            slot.sight = slot.inSight ? Math.min(1.0F, slot.sight + SIGHT_STEP) : Math.max(0.0F, slot.sight - SIGHT_STEP);
            if (slot.done >= 0.0F) {
                slot.done += DONE_STEP;
                if (slot.done >= 1.0F) {
                    iterator.remove();
                }
                continue;
            }
            float target = slot.wanted ? 1.0F : 0.0F;
            slot.fade = slot.fade < target ? Math.min(target, slot.fade + FADE_STEP)
                    : Math.max(target, slot.fade - FADE_STEP);
            if (!slot.wanted && slot.fade <= 0.0F && slot.prevFade <= 0.0F) {
                iterator.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || SLOTS.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            return;
        }
        float partialTicks = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Vec3 look = new Vec3(camera.getLookVector());
        PoseStack ms = event.getPoseStack();
        float seconds = AnimationTickHolder.getRenderTime(level) / 20.0F;
        float breath = (float) Mth.clamp((GhostBlocks.getBreathingAlpha() - 0.35D) / 0.4D, 0.0D, 1.0D);

        SuperRenderTypeBuffer buffer = DefaultSuperRenderTypeBuffer.getInstance();
        LINE_QUADS.clear();
        GLOW_QUADS.clear();
        List<Label> labels = new ArrayList<>();
        for (Slot slot : SLOTS.values()) {
            Hologram hologram = slot.hologram;
            double distance = hologram.centre().distanceTo(cam);
            float reach = 1.0F - smoothstep(FULL_RANGE, RANGE, distance);
            if (reach <= 0.0F) {
                continue;
            }
            if (slot.done >= 0.0F) {
                float progress = Mth.clamp(Mth.lerp(partialTicks, slot.prevDone, slot.done), 0.0F, 1.0F);
                renderCompletion(ms, buffer, cam, slot, progress, reach, seconds);
                continue;
            }
            float fade = smoothstep(0.0F, 1.0F, Mth.lerp(partialTicks, slot.prevFade, slot.fade)) * reach;
            if (fade <= 0.01F) {
                continue;
            }
            int color = hologram.color();
            if (hologram.ghost() != null) {
                renderGhost(ms, buffer, cam, hologram, mix(0xFFFFFF, color, 0.55F), fade * (0.42F + 0.3F * breath),
                        1.0F, seconds);
            }
            int edge = hologram.alert() ? BLOCKED_COLOR : color;
            float edgeAlpha = fade * (hologram.alert() ? 0.55F + 0.35F * breath : 0.28F + 0.22F * breath);
            renderFrame(ms, buffer, cam, hologram, 0.0D, edge, edgeAlpha, fade, seconds);
            if (hologram.arrows()) {
                renderChevrons(ms, buffer, cam, hologram, fade, seconds);
            }
            if (!hologram.labelled()) {
                continue;
            }
            Vec3 anchor = hologram.centre().add(hologram.label());
            float labelAlpha = labelAlpha(anchor, cam, look) * fade
                    * Mth.lerp(partialTicks, slot.prevSight, slot.sight);
            if (labelAlpha > 0.02F) {
                labels.add(new Label(hologram, anchor, labelAlpha, anchor.distanceTo(cam)));
            }
        }
        Matrix4f flushPose = ms.last().pose();
        if (!LINE_QUADS.isEmpty()) {
            LINE_QUADS.flush(buffer.getLateBuffer(HologramRenderTypes.LINE), flushPose);
        }
        if (!GLOW_QUADS.isEmpty()) {
            GLOW_QUADS.flush(buffer.getLateBuffer(HologramRenderTypes.GLOW), flushPose);
        }
        buffer.draw();
        if (!labels.isEmpty() && !mc.options.hideGui) {
            labels.sort((a, b) -> Double.compare(b.distance(), a.distance()));
            renderLabels(ms, camera, cam, labels);
        }
    }

    private static void renderGhost(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 cam, Hologram hologram,
            int tint, float alpha, float scale, float seconds) {
        if (hologram.ghost() == null) {
            return;
        }
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(hologram.ghost());
        VertexConsumer consumer = new ColoringVertexConsumer(buffer.getEarlyBuffer(RenderType.translucent()),
                red(tint), green(tint), blue(tint), Mth.clamp(alpha, 0.0F, 1.0F));
        BlockPos pos = hologram.pos();
        ms.pushPose();
        ms.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
        ms.translate(0.5D, 0.5D, 0.5D);
        if (hologram.spin() != 0.0F) {
            float angle = (seconds * hologram.spin()) % Mth.TWO_PI;
            ms.mulPose(switch (hologram.flow().getAxis()) {
                case X -> Axis.XP.rotation(angle);
                case Y -> Axis.YP.rotation(angle);
                case Z -> Axis.ZP.rotation(angle);
            });
        }
        ms.scale(scale, scale, scale);
        ms.translate(-0.5D, -0.5D, -0.5D);
        BakedModelBufferer.bufferModel(model, pos, EmptyVirtualBlockGetter.FULL_BRIGHT, hologram.ghost(), ms,
                (layer, shade) -> consumer);
        for (Hologram.Part part : hologram.parts()) {
            ms.pushPose();
            ms.translate(0.5D, 0.5D, 0.5D);
            ms.mulPose(part.rotation());
            ms.translate(-0.5D, -0.5D, -0.5D);
            BakedModelBufferer.bufferModel(part.model().get(), pos, EmptyVirtualBlockGetter.FULL_BRIGHT,
                    hologram.ghost(), ms, (layer, shade) -> consumer);
            ms.popPose();
        }
        ms.popPose();
    }

    private static void renderFrame(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 cam, Hologram hologram,
            double grow, int color, float alpha, float fade, float seconds) {
        if (alpha <= 0.01F) {
            return;
        }
        HologramFrame frame = hologram.frame();
        Vec3 centre = hologram.centre();
        AABB box = hologram.box();
        double half = Math.max(box.getXsize(), Math.max(box.getYsize(), box.getZsize())) / 2.0D;
        double scale = 1.0D + grow / Math.max(0.5D, half);
        QuadSink lines = LINE_QUADS;
        QuadSink glow = GLOW_QUADS;
        List<Vec3> segments = frame.segments();
        for (int i = 0; i + 1 < segments.size(); i += 2) {
            Vec3 a = centre.add(segments.get(i).subtract(centre).scale(scale)).subtract(cam);
            Vec3 b = centre.add(segments.get(i + 1).subtract(centre).scale(scale)).subtract(cam);
            ribbon(lines, glow, a, b, color, alpha);
        }
        if (frame.fill() != null) {
            fill(lines, frame.fill().move(-cam.x, -cam.y, -cam.z), color, alpha * 0.14F);
        }
        List<List<Vec3>> sweep = frame.sweep();
        if (!sweep.isEmpty() && grow == 0.0D) {
            double length = sweep.size();
            double travel = (seconds * SWEEP_SPEED) % (length + SWEEP_REST);
            if (travel < length) {
                int index = Mth.floor(travel);
                Vec3 offset = frame.sweepStep().scale(travel - index).subtract(cam);
                float pulse = (float) Math.sin(Math.PI * travel / length) * fade * 0.75F;
                int bright = mix(color, 0xFFFFFF, 0.35F);
                List<Vec3> ring = sweep.get(index);
                for (int i = 0; i < ring.size(); i++) {
                    ribbon(lines, glow, ring.get(i).add(offset), ring.get((i + 1) % ring.size()).add(offset),
                            bright, pulse);
                }
            }
        }
    }

    private static void ribbon(QuadSink lines, QuadSink glow, Vec3 a, Vec3 b, int color,
            float alpha) {
        Vec3 along = b.subtract(a);
        double length = along.length();
        if (length < 1.0E-4D) {
            return;
        }
        Vec3 dir = along.scale(1.0D / length);
        Vec3 mid = a.add(b).scale(0.5D);
        Vec3 sideways = dir.cross(mid);
        double reach = sideways.length();
        if (reach < 1.0E-6D) {
            return;
        }
        double distance = mid.length();
        double widen = Math.max(1.0D, distance / 14.0D);
        Vec3 side = sideways.scale(1.0D / reach);
        Vec3 core = side.scale(LINE_WIDTH * widen / 2.0D);
        Vec3 cap = dir.scale(LINE_WIDTH * widen / 2.0D);
        Vec3 from = a.subtract(cap);
        Vec3 to = b.add(cap);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int bl = color & 0xFF;
        int coreAlpha = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        vertex(lines, from.add(core), r, g, bl, coreAlpha);
        vertex(lines, from.subtract(core), r, g, bl, coreAlpha);
        vertex(lines, to.subtract(core), r, g, bl, coreAlpha);
        vertex(lines, to.add(core), r, g, bl, coreAlpha);
        Vec3 halo = side.scale(HALO_WIDTH * widen);
        int haloAlpha = Mth.clamp((int) (alpha * HALO_STRENGTH * 255.0F), 0, 255);
        vertex(glow, from, r, g, bl, haloAlpha);
        vertex(glow, to, r, g, bl, haloAlpha);
        vertex(glow, to.add(halo), r, g, bl, 0);
        vertex(glow, from.add(halo), r, g, bl, 0);
        vertex(glow, from, r, g, bl, haloAlpha);
        vertex(glow, to, r, g, bl, haloAlpha);
        vertex(glow, to.subtract(halo), r, g, bl, 0);
        vertex(glow, from.subtract(halo), r, g, bl, 0);
    }

    private static void fill(QuadSink consumer, AABB box, int color, float alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        float x0 = (float) box.minX;
        float y0 = (float) box.minY;
        float z0 = (float) box.minZ;
        float x1 = (float) box.maxX;
        float y1 = (float) box.maxY;
        float z1 = (float) box.maxZ;
        float[][] faces = {
                { x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1 },
                { x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0 },
                { x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0 },
                { x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1 },
                { x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0 },
                { x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1 } };
        for (float[] face : faces) {
            for (int i = 0; i < 12; i += 3) {
                consumer.add(face[i], face[i + 1], face[i + 2], r, g, b, a);
            }
        }
    }

    private static void renderCompletion(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 cam, Slot slot,
            float progress, float reach, float seconds) {
        Hologram hologram = slot.hologram;
        float ease = 1.0F - (1.0F - progress) * (1.0F - progress);
        float alpha = (float) Math.pow(1.0F - progress, 1.4F) * reach;
        if (alpha <= 0.01F) {
            return;
        }
        renderGhost(ms, buffer, cam, hologram, mix(0xFFFFFF, DONE_COLOR, 0.7F), alpha * 0.6F, 1.0F + 0.1F * ease,
                seconds);
        renderFrame(ms, buffer, cam, hologram, 0.03D + 0.14D * ease, DONE_COLOR, alpha * 0.9F, alpha, seconds);
    }

    private static void renderChevrons(PoseStack ms, SuperRenderTypeBuffer buffer, Vec3 cam, Hologram hologram,
            float fade, float seconds) {
        Vec3 flow = Vec3.atLowerCornerOf(hologram.flow().getNormal());
        Vec3 centre = hologram.centre();
        Vec3 toCam = cam.subtract(centre);
        Vec3 across = toCam.subtract(flow.scale(toCam.dot(flow)));
        double reach = across.length();
        if (reach < 1.0E-3D) {
            return;
        }
        Vec3 normal = across.scale(1.0D / reach);
        float sideways = (float) Mth.clamp(reach / toCam.length() * 1.8D, 0.0D, 1.0D);
        Vec3 side = flow.cross(normal);
        AABB box = hologram.box();
        double half = (Math.abs(normal.x) * box.getXsize() + Math.abs(normal.y) * box.getYsize()
                + Math.abs(normal.z) * box.getZsize()) / 2.0D;
        boolean wide = half > 0.6D;
        double size = wide ? 1.5D : 1.0D;
        Vec3 lift = normal.scale(wide ? half + 0.25D : 0.3D);
        int color = mix(hologram.color(), 0xFFFFFF, 0.3F);
        QuadSink consumer = GLOW_QUADS;
        for (int i = 0; i < CHEVRONS; i++) {
            double phase = ((seconds * 0.55D + i / (double) CHEVRONS) % 1.0D + 1.0D) % 1.0D;
            float alpha = (float) Math.pow(Math.sin(Math.PI * phase), 1.5D) * fade * sideways * 0.85F;
            if (alpha <= 0.01F) {
                continue;
            }
            Vec3 tip = centre.add(lift).add(flow.scale((phase - 0.5D) * size + 0.06D)).subtract(cam);
            Vec3 back = tip.subtract(flow.scale(0.12D * size));
            strip(consumer, tip, back.add(side.scale(0.11D * size)), normal, color, alpha);
            strip(consumer, tip, back.subtract(side.scale(0.11D * size)), normal, color, alpha);
        }
    }

    private static void strip(QuadSink consumer, Vec3 from, Vec3 to, Vec3 normal, int color,
            float alpha) {
        Vec3 along = to.subtract(from).normalize();
        Vec3 width = along.cross(normal).normalize().scale(0.018D);
        Vec3 start = from.subtract(along.scale(0.012D));
        int a = Mth.clamp((int) (alpha * 255.0F), 0, 255);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        vertex(consumer, start.add(width), r, g, b, a);
        vertex(consumer, start.subtract(width), r, g, b, a);
        vertex(consumer, to.subtract(width), r, g, b, a);
        vertex(consumer, to.add(width), r, g, b, a);
    }

    private static void vertex(QuadSink consumer, Vec3 at, int r, int g, int b, int a) {
        consumer.add(at, r, g, b, a);
    }

    private static float labelAlpha(Vec3 anchor, Vec3 cam, Vec3 look) {
        Vec3 toward = anchor.subtract(cam);
        double distance = toward.length();
        if (distance < 1.0E-3D) {
            return 0.0F;
        }
        float near = 1.0F - smoothstep(LABEL_RANGE - 3.0D, LABEL_RANGE, distance);
        double cosine = toward.scale(1.0D / distance).dot(look);
        double widen = 0.12D * (1.0D - Math.min(distance, 6.0D) / 6.0D);
        float aim = smoothstep(0.86D - widen, 0.95D - widen, cosine);
        return near * aim;
    }

    private static void renderLabels(PoseStack ms, Camera camera, Vec3 cam, List<Label> labels) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        MultiBufferSource.BufferSource source = LABEL_BUFFER;
        for (Label label : labels) {
            Hologram hologram = label.hologram();
            float alpha = label.alpha();
            Component title = hologram.title();
            Component part = hologram.detail() == null ? Component.empty() : hologram.detail();
            int width = Math.max(font.width(title), font.width(part));
            int height = font.lineHeight * 2;
            boolean beside = hologram.beside();

            ms.pushPose();
            Vec3 anchor = label.anchor();
            ms.translate(anchor.x - cam.x, anchor.y - cam.y, anchor.z - cam.z);
            ms.mulPose(camera.rotation());
            float scale = LABEL_SCALE * (float) Mth.clamp(label.distance() / 5.0D, 1.0D, 2.2D);
            ms.scale(scale, -scale, scale);
            Matrix4f pose = ms.last().pose();
            float clearance = 0.62F / scale;
            float x0 = beside ? clearance + 9.0F : -width / 2.0F;
            float y0 = beside ? -height / 2.0F : -height - 9.0F;

            int color = hologram.alert() ? BLOCKED_COLOR : hologram.color();
            VertexConsumer panel = source.getBuffer(HologramRenderTypes.PANEL);
            panel(panel, pose, x0, y0, width, height, color, alpha, beside ? clearance : Float.NaN);
            source.endBatch(HologramRenderTypes.PANEL);

            float textAlpha = TEXT_ALPHA_FLOOR + (1.0F - TEXT_ALPHA_FLOOR) * alpha;
            int titleColor = argb(mix(color, 0xFFFFFF, 0.3F), textAlpha);
            int partColor = argb(PART_COLOR, textAlpha * 0.9F + 0.01F);
            font.drawInBatch(title, x0, y0, titleColor, false, pose, source, Font.DisplayMode.SEE_THROUGH, 0,
                    LightTexture.FULL_BRIGHT);
            font.drawInBatch(part, x0, y0 + font.lineHeight + 1, partColor, false, pose, source,
                    Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
            source.endBatch();
            ms.popPose();
        }
    }

    private static void panel(VertexConsumer consumer, Matrix4f pose, float x0, float y0, int width, int height,
            int color, float alpha, float stemFrom) {
        float x1 = x0 + width;
        float y1 = y0 + height;
        int background = argb(PANEL_COLOR, alpha * 0.86F);
        rect(consumer, pose, x0 - 3, y0 - 4, x1 + 3, y0 - 3, background, background);
        rect(consumer, pose, x0 - 3, y1 + 2, x1 + 3, y1 + 3, background, background);
        rect(consumer, pose, x0 - 3, y0 - 3, x1 + 3, y1 + 2, background, background);
        rect(consumer, pose, x0 - 4, y0 - 3, x0 - 3, y1 + 2, background, background);
        rect(consumer, pose, x1 + 3, y0 - 3, x1 + 4, y1 + 2, background, background);
        int top = argb(color, alpha * 0.8F);
        int bottom = argb(mix(color, 0x000000, 0.45F), alpha * 0.55F);
        rect(consumer, pose, x0 - 3, y0 - 2, x0 - 2, y1 + 1, top, bottom);
        rect(consumer, pose, x1 + 2, y0 - 2, x1 + 3, y1 + 1, top, bottom);
        rect(consumer, pose, x0 - 3, y0 - 3, x1 + 3, y0 - 2, top, top);
        rect(consumer, pose, x0 - 3, y1 + 1, x1 + 3, y1 + 2, bottom, bottom);
        int stem = argb(color, alpha * 0.6F);
        int stemEnd = argb(color, 0.0F);
        if (Float.isNaN(stemFrom)) {
            rect(consumer, pose, -0.5F, y1 + 3, 0.5F, y1 + 9, stem, stemEnd);
        } else {
            float mid = (y0 + y1) / 2.0F;
            consumer.addVertex(pose, stemFrom, mid - 0.5F, 0.0F).setColor(stemEnd);
            consumer.addVertex(pose, stemFrom, mid + 0.5F, 0.0F).setColor(stemEnd);
            consumer.addVertex(pose, x0 - 4, mid + 0.5F, 0.0F).setColor(stem);
            consumer.addVertex(pose, x0 - 4, mid - 0.5F, 0.0F).setColor(stem);
        }
    }

    private static void rect(VertexConsumer consumer, Matrix4f pose, float x0, float y0, float x1, float y1, int top,
            int bottom) {
        consumer.addVertex(pose, x0, y0, 0.0F).setColor(top);
        consumer.addVertex(pose, x0, y1, 0.0F).setColor(bottom);
        consumer.addVertex(pose, x1, y1, 0.0F).setColor(bottom);
        consumer.addVertex(pose, x1, y0, 0.0F).setColor(top);
    }

    private static float smoothstep(double from, double to, double value) {
        double t = Mth.clamp((value - from) / (to - from), 0.0D, 1.0D);
        return (float) (t * t * (3.0D - 2.0D * t));
    }

    private static int mix(int from, int to, float t) {
        int r = (int) Mth.lerp(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = (int) Mth.lerp(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = (int) Mth.lerp(t, from & 0xFF, to & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private static int argb(int rgb, float alpha) {
        return (Mth.clamp((int) (alpha * 255.0F), 0, 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static float red(int rgb) {
        return ((rgb >> 16) & 0xFF) / 255.0F;
    }

    private static float green(int rgb) {
        return ((rgb >> 8) & 0xFF) / 255.0F;
    }

    private static float blue(int rgb) {
        return (rgb & 0xFF) / 255.0F;
    }
}
