package net.multyfora.sta.reactor.chernobyl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaSounds;
import net.multyfora.sta.burns.SteamBurns;
import net.multyfora.sta.cherenkov.CherenkovEffects;
import net.multyfora.sta.compat.sable.SableCompat;
import net.multyfora.sta.fuel.FuelRodBlock;
import net.multyfora.sta.fuel.FuelRodBlockEntity;
import net.multyfora.sta.particle.ReactorSmokeOptions;
import net.multyfora.sta.particle.StaParticles;
import net.multyfora.sta.particle.SteamJetOptions;
import net.multyfora.sta.radiation.Irradiation;
import net.multyfora.sta.reactor.LidLaunch;
import net.multyfora.sta.reactor.MeltdownTuning;
import net.multyfora.sta.reactor.MeltdownVisuals;
import net.multyfora.sta.reactor.ReactorAccidents;
import net.multyfora.sta.reactor.ReactorFaults;
import net.multyfora.sta.reactor.ReactorTuning;
import net.multyfora.sta.reactor.corium.CoriumBlock;
import net.multyfora.sta.reactor.corium.CoriumBlockEntity;
import net.multyfora.sta.vat.SteelVatBlockEntity;
import net.multyfora.sta.vat.SteelVatStructure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class Chernobyl {

    private static final double CORIUM_DECAY_SHARE = 0.07D;
    private static final Irradiation TYPICAL_CORE = new Irradiation(1.0F, 0.5F, 0L);

    private static final List<Run> RUNS = new ArrayList<>();
    private static final Deque<Take> TAKES = new ArrayDeque<>();

    private Chernobyl() {
    }

    private static final class Take {
        final ResourceKey<Level> dimension;
        final BlockPos vat;
        final ChernobylSet set;
        boolean dirty;
        @Nullable
        UUID lid;

        Take(ResourceKey<Level> dimension, BlockPos vat, ChernobylSet set) {
            this.dimension = dimension;
            this.vat = vat;
            this.set = set;
        }
    }

    private record Debris(FallingBlockEntity entity, boolean burning) {
    }

    private static final class Run {
        final ServerLevel level;
        final BlockPos vat;
        final SteelVatStructure.Shape shape;
        final ChernobylOptions options;
        final RandomSource random;
        final Vec3 core;
        final Vec3 top;
        final int lidY;
        final float steam;
        final float blast;
        final int az5;
        final int blast1;
        final int blast2;
        final int end;
        @Nullable
        final Take take;
        final List<Debris> debris = new ArrayList<>();
        final List<BlockPos> landed = new ArrayList<>();
        int tick;
        int cherenkov = -1;
        @Nullable
        UUID lid;
        int lidTrailUntil;
        boolean stopped;

        Run(ServerLevel level, SteelVatBlockEntity controller, ChernobylOptions options, @Nullable Take take) {
            this.level = level;
            this.vat = controller.getBlockPos().immutable();
            this.shape = controller.getShape();
            this.options = options;
            this.random = level.random;
            this.lidY = vat.getY() + shape.height();
            this.core = Vec3.atBottomCenterOf(vat).add(0.0D, shape.height() / 2.0D + 0.5D, 0.0D);
            this.top = Vec3.atBottomCenterOf(vat).add(0.0D, shape.height() + 0.5D, 0.0D);
            this.steam = options.steamPower(shape.radius());
            this.blast = options.blastPower(shape.radius());
            this.az5 = ticks(options.delay);
            this.blast1 = az5 + ticks(options.surge);
            this.blast2 = blast1 + Math.max(1, ticks(options.gap));
            this.end = options.smoke < 0.0D ? Integer.MAX_VALUE : blast2 + ticks(options.smoke);
            this.take = take;
        }

        boolean finished() {
            return stopped || tick > end && debris.isEmpty() && tick > lidTrailUntil;
        }
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20.0D);
    }

    public static int start(ServerLevel level, SteelVatBlockEntity vat, ChernobylOptions options) {
        SteelVatBlockEntity controller = vat.getControllerBE();
        if (controller == null || controller.getShape() == null) {
            return 0;
        }
        BlockPos pos = controller.getBlockPos().immutable();
        for (Run run : RUNS) {
            if (run.level == level && run.vat.equals(pos) && run.tick <= run.blast2) {
                return -1;
            }
        }
        Take take = null;
        if (options.retake) {
            take = takeAt(level, pos);
            if (take == null || !take.dirty) {
                if (take != null) {
                    TAKES.remove(take);
                }
                take = new Take(level.dimension(), pos, ChernobylSet.capture(level, setBox(controller, options)));
                TAKES.addFirst(take);
            }
        }
        RUNS.add(new Run(level, controller, options, take));
        return 1;
    }

    private static BoundingBox setBox(SteelVatBlockEntity controller, ChernobylOptions options) {
        SteelVatStructure.Shape shape = controller.getShape();
        BlockPos centre = controller.getBlockPos();
        float blast = Math.max(options.blastPower(shape.radius()), options.steamPower(shape.radius()));
        int reach = shape.radius() + 1 + Math.max(16, Mth.ceil(blast * 2.2F));
        int up = shape.layers() + Math.max(24, Mth.ceil(blast * 2.5F));
        return new BoundingBox(centre.getX() - reach, centre.getY() - 8, centre.getZ() - reach,
                centre.getX() + reach, centre.getY() + up, centre.getZ() + reach);
    }

    @Nullable
    private static Take takeAt(ServerLevel level, BlockPos vat) {
        for (Take take : TAKES) {
            if (take.dimension == level.dimension() && take.vat.equals(vat)) {
                return take;
            }
        }
        return null;
    }

    public static int retake(ServerLevel level, Vec3 near) {
        Take best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Take take : TAKES) {
            if (take.dimension != level.dimension()) {
                continue;
            }
            double distance = Vec3.atCenterOf(take.vat).distanceToSqr(near);
            if (distance < bestDistance) {
                best = take;
                bestDistance = distance;
            }
        }
        if (best == null) {
            return -1;
        }
        for (Run run : RUNS) {
            if (run.take == best) {
                halt(run);
            }
        }
        RUNS.removeIf(run -> run.stopped);
        if (best.lid != null) {
            SableCompat.remove(level, best.lid);
            best.lid = null;
        }
        boolean previous = ReactorAccidents.breakBlocks();
        ReactorAccidents.setBreakBlocks(false);
        int changed;
        try {
            changed = best.set.restore(level);
        } finally {
            ReactorAccidents.setBreakBlocks(previous);
        }
        best.dirty = false;
        return changed;
    }

    public static int stop(MinecraftServer server) {
        int stopped = 0;
        for (Run run : RUNS) {
            halt(run);
            stopped++;
        }
        RUNS.clear();
        return stopped;
    }

    private static void halt(Run run) {
        run.stopped = true;
        if (run.cherenkov >= 0) {
            CherenkovEffects.stop(run.level.getServer(), run.cherenkov);
            run.cherenkov = -1;
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (RUNS.isEmpty()) {
            return;
        }
        for (Iterator<Run> it = RUNS.iterator(); it.hasNext(); ) {
            Run run = it.next();
            if (run.level.getServer() != event.getServer()) {
                continue;
            }
            tick(run);
            if (run.finished()) {
                it.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RUNS.clear();
        TAKES.clear();
    }

    private static void tick(Run run) {
        int t = run.tick;
        if (t == run.az5) {
            az5(run);
        }
        if (t >= run.az5 && t < run.blast1) {
            surge(run, (t - run.az5) / (float) Math.max(1, run.blast1 - run.az5));
        }
        if (t == run.blast1) {
            steamBlast(run);
        }
        if (t > run.blast1 && t < run.blast2) {
            venting(run, (t - run.blast1) / (float) Math.max(1, run.blast2 - run.blast1));
        }
        if (t == run.blast2) {
            mainBlast(run);
        }
        if (t > run.blast2 && t < run.end) {
            burning(run, t - run.blast2);
        }
        trails(run);
        run.tick++;
    }

    private static void sound(Run run, Vec3 at, SoundEvent sound, float volume, float pitch) {
        if (run.options.sound) {
            run.level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
        }
    }

    private static BlockPos randomInterior(Run run, int y) {
        int radius = run.shape.radius();
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = run.random.nextInt(2 * radius + 1) - radius;
            int dz = run.random.nextInt(2 * radius + 1) - radius;
            if (run.shape.isInterior(dx, dz)) {
                return new BlockPos(run.vat.getX() + dx, y, run.vat.getZ() + dz);
            }
        }
        return new BlockPos(run.vat.getX(), y, run.vat.getZ());
    }

    private static void az5(Run run) {
        if (run.options.scram && run.level.getBlockEntity(run.vat) instanceof SteelVatBlockEntity vat
                && vat.getShape() != null) {
            ReactorFaults.scram(run.level, vat);
        }
        if (run.options.glow) {
            CherenkovEffects.start(run.level, run.core, Float.NaN, Math.max(20, run.blast2 - run.az5 + 20))
                    .ifPresent(id -> run.cherenkov = id);
        }
        sound(run, run.core, StaSounds.REACTOR_STARTUP_RUMBLE.get(), 8.0F, 0.6F);
        sound(run, run.top, SoundEvents.PISTON_EXTEND, 2.0F, 0.5F);
    }

    private static void surge(Run run, float progress) {
        ServerLevel level = run.level;
        if (run.random.nextFloat() < 0.25F + progress) {
            BlockPos cell = randomInterior(run, run.lidY);
            double x = cell.getX() + 0.5D;
            double y = run.lidY + 1.0D;
            double z = cell.getZ() + 0.5D;
            if (run.random.nextFloat() < progress) {
                float reach = 2.0F + 6.0F * progress;
                MeltdownVisuals.send(level, new SteamJetOptions(reach, 0.6F + progress, Direction.UP.get3DDataValue(),
                        4000.0F + 12000.0F * progress, 560.0F, 32.0F), x, y, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
                SteamBurns.jet(level, x, y, z, Direction.UP, reach, 0.6D + progress, progress);
            }
            MeltdownVisuals.send(level, StaParticles.STEAM.get(), x, y, z, 6, 0.25D, 0.1D, 0.25D, 0.05D + 0.1D * progress);
        }
        int interval = Math.max(2, (int) (9 - 7 * progress));
        if (run.tick % interval == 0) {
            BlockPos cell = randomInterior(run, run.lidY);
            Vec3 at = Vec3.atCenterOf(cell).add(0.0D, 0.6D, 0.0D);
            sound(run, at, SoundEvents.ANVIL_LAND, 0.5F + progress, 0.45F + run.random.nextFloat() * 0.25F);
            MeltdownVisuals.send(level, ParticleTypes.CLOUD, at.x, at.y, at.z, 3, 0.2D, 0.05D, 0.2D, 0.04D);
        }
        if (run.tick % 20 == 0 && progress > 0.3F) {
            sound(run, run.core, SoundEvents.LAVA_EXTINGUISH, 2.0F + progress * 2.0F, 0.5F);
        }
    }

    private static void steamBlast(Run run) {
        ServerLevel level = run.level;
        if (run.cherenkov >= 0) {
            CherenkovEffects.stop(level.getServer(), run.cherenkov);
            run.cherenkov = -1;
        }
        Set<BlockPos> lid = LidLaunch.blocks(run.level, run.vat, run.shape);
        ChernobylOptions.Lid mode = run.options.lid;
        if (mode == ChernobylOptions.Lid.AUTO) {
            mode = SableCompat.loaded() ? ChernobylOptions.Lid.FLIP : ChernobylOptions.Lid.THROW;
        }
        double speed = run.options.lift;
        if (mode == ChernobylOptions.Lid.FLIP && !lid.isEmpty()) {
            UUID id = LidLaunch.fly(level, run.vat, lid, speed, run.options.spin, run.random);
            if (id != null) {
                run.lid = id;
                run.lidTrailUntil = run.tick + 100;
                if (run.take != null) {
                    run.take.lid = id;
                }
            } else {
                mode = ChernobylOptions.Lid.THROW;
            }
        }
        if (mode == ChernobylOptions.Lid.THROW) {
            for (BlockPos pos : lid) {
                BlockState state = level.getBlockState(pos);
                if (state.isAir()) {
                    continue;
                }
                double up = speed / 20.0D * (0.75D + run.random.nextDouble() * 0.4D);
                double side = speed / 20.0D * 0.18D;
                Vec3 velocity = new Vec3((run.random.nextDouble() - 0.5D) * side * 2.0D, up,
                        (run.random.nextDouble() - 0.5D) * side * 2.0D);
                launch(run, pos, state, velocity, null, false);
            }
        }
        level.explode(null, run.top.x, run.lidY - 0.5D, run.top.z, run.steam, false,
                Level.ExplosionInteraction.NONE);
        float width = 2 * run.shape.radius() + 1;
        MeltdownVisuals.steamBurst(level, run.top, run.steam, width, run.shape.height(), 820.0F, false);
        MeltdownVisuals.send(level, StaParticles.STEAM.get(), run.top.x, run.top.y + 1.0D, run.top.z, 260,
                width * 0.4D, 2.0D, width * 0.4D, 0.6D);
        SteamBurns.cloud(level, run.top, run.steam * 1.5D);
        sound(run, run.top, SoundEvents.GENERIC_EXPLODE.value(), 10.0F, 0.55F);
        sound(run, run.top, SoundEvents.ANVIL_LAND, 4.0F, 0.5F);
        sound(run, run.top, SoundEvents.LAVA_EXTINGUISH, 6.0F, 0.45F);
        sound(run, run.top, StaSounds.NUKE_BLAST_FAR.get(), 3.0F, 1.4F);
        if (run.take != null) {
            run.take.dirty = true;
        }
    }

    private static void venting(Run run, float progress) {
        ServerLevel level = run.level;
        for (int i = 0; i < 2; i++) {
            BlockPos cell = randomInterior(run, run.lidY);
            double x = cell.getX() + 0.5D;
            double z = cell.getZ() + 0.5D;
            MeltdownVisuals.send(level, new SteamJetOptions(9.0F, 1.6F, Direction.UP.get3DDataValue(), 9000.0F,
                    620.0F, 40.0F), x, run.lidY, z, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            SteamBurns.jet(level, x, run.lidY, z, Direction.UP, 9.0D, 1.6D, 1.0D);
        }
        if (run.random.nextFloat() < 0.5F) {
            BlockPos cell = randomInterior(run, run.lidY);
            MeltdownVisuals.send(level, new ReactorSmokeOptions(1.0F + run.shape.radius() * 0.3F, 0.5F * progress,
                    1.6F), cell.getX() + 0.5D, run.lidY + 0.5D, cell.getZ() + 0.5D, 1, 0.3D, 0.2D, 0.3D, 0.02D);
        }
        if (run.tick % 10 == 0) {
            sound(run, run.top, SoundEvents.LAVA_EXTINGUISH, 4.0F, 0.4F + progress * 0.2F);
        }
    }

    private static void mainBlast(Run run) {
        ServerLevel level = run.level;
        long now = level.getGameTime();
        List<BlockPos> rods = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -run.shape.radius(); dx <= run.shape.radius(); dx++) {
            for (int dz = -run.shape.radius(); dz <= run.shape.radius(); dz++) {
                if (!run.shape.isInterior(dx, dz)) {
                    continue;
                }
                for (int y = run.vat.getY() + 1; y < run.lidY; y++) {
                    cursor.set(run.vat.getX() + dx, y, run.vat.getZ() + dz);
                    if (level.getBlockState(cursor).getBlock() instanceof FuelRodBlock
                            && level.getBlockEntity(cursor) instanceof FuelRodBlockEntity) {
                        rods.add(cursor.immutable());
                    }
                }
            }
        }
        Collections.shuffle(rods, new java.util.Random(run.random.nextLong()));
        int ejected = (int) Math.round(rods.size() * run.options.eject);
        BlockState molten = CoriumBlock.molten(SplittheAtom.CORIUM.get());
        double shortLived = 0.0D;
        double longLived = 0.0D;
        double throwScale = run.options.throwScale;
        for (int i = 0; i < rods.size(); i++) {
            BlockPos pos = rods.get(i);
            FuelRodBlockEntity rod = (FuelRodBlockEntity) level.getBlockEntity(pos);
            if (rod == null) {
                continue;
            }
            Irradiation irradiation = strongest(rod.getIrradiation().decayed(now), now);
            boolean thrown = i < ejected;
            double fraction = thrown ? MeltdownTuning.EJECTED_RELEASE : MeltdownTuning.MELT_RELEASE;
            shortLived += irradiation.shortGray(now) * fraction;
            longLived += irradiation.longGray(now) * fraction;
            CoriumBlockEntity template = new CoriumBlockEntity(pos, molten);
            template.absorbRod(rod.thermal(), irradiation.scaled(1.0D - fraction), now);
            template.prime(1.0D, Math.max(template.getKelvin(), MeltdownTuning.CORIUM_LIQUIDUS_K + 400.0D),
                    ReactorTuning.ROD_POWER * CORIUM_DECAY_SHARE);
            if (thrown) {
                double angle = run.random.nextDouble() * Mth.TWO_PI;
                double out = (0.25D + run.random.nextDouble() * 0.65D) * throwScale;
                double up = (0.8D + run.random.nextDouble() * 0.8D) * throwScale;
                Vec3 velocity = new Vec3(Math.cos(angle) * out, up, Math.sin(angle) * out);
                level.setBlock(pos, molten, Block.UPDATE_CLIENTS);
                launch(run, pos, molten, velocity, template.saveWithoutMetadata(level.registryAccess()), true);
            } else if (run.options.corium) {
                level.setBlock(pos, molten, Block.UPDATE_ALL);
                if (level.getBlockEntity(pos) instanceof CoriumBlockEntity corium) {
                    corium.loadWithComponents(template.saveWithoutMetadata(level.registryAccess()),
                            level.registryAccess());
                    corium.setChanged();
                }
            }
        }
        if (run.options.fallout > 0.0D) {
            if (rods.isEmpty()) {
                int columns = Math.max(1, (2 * run.shape.radius() + 1) * (2 * run.shape.radius() + 1) / 2);
                shortLived = TYPICAL_CORE.shortGray(0L) * columns * run.shape.height() * MeltdownTuning.MELT_RELEASE;
                longLived = TYPICAL_CORE.longGray(0L) * columns * run.shape.height() * MeltdownTuning.MELT_RELEASE;
            }
            ReactorAccidents.release(level, run.top, shortLived * run.options.fallout, longLived * run.options.fallout);
            MeltdownVisuals.send(level, StaParticles.FALLOUT_DUST.get(), run.top.x, run.top.y + 2.0D, run.top.z, 200,
                    3.0D, 4.0D, 3.0D, 0.05D);
        }
        throwChunks(run);
        boolean previous = ReactorAccidents.breakBlocks();
        ReactorAccidents.setBreakBlocks(run.options.breakBlocks);
        try {
            ReactorAccidents.explode(level, run.top, run.blast, run.options.fire);
        } finally {
            ReactorAccidents.setBreakBlocks(previous);
        }
        float width = 2 * run.shape.radius() + 1;
        MeltdownVisuals.fireball(level, run.top, run.blast, true);
        MeltdownVisuals.steamBurst(level, run.top, run.blast, width, run.shape.height(), 1500.0F, true);
        MeltdownVisuals.embers(level, run.top, 260 + (int) (run.blast * 20.0F), width * 0.4D, 0.9D * throwScale);
        MeltdownVisuals.smoke(level, run.top.add(0.0D, 2.0D, 0.0D), 2.0F + run.blast * 0.2F, 1.0F,
                30 + (int) (run.blast * 3.0F), run.blast * 0.4D);
        SteamBurns.cloud(level, run.top, run.blast * 1.5D);
        if (run.options.fire) {
            fires(run);
        }
        sound(run, run.top, SoundEvents.GENERIC_EXPLODE.value(), 16.0F, 0.42F);
        sound(run, run.top, SoundEvents.LIGHTNING_BOLT_THUNDER, 12.0F, 0.55F);
        sound(run, run.top, StaSounds.NUKE_BLAST_FAR.get(), 5.0F, 1.15F);
        sound(run, run.top, StaSounds.NUKE_DEBRIS.get(), 3.0F, 1.0F);
    }

    private static Irradiation strongest(Irradiation irradiation, long now) {
        Irradiation typical = new Irradiation(TYPICAL_CORE.shortLived(), TYPICAL_CORE.longLived(), now);
        return irradiation.shortGray(now) + irradiation.longGray(now) >= typical.shortGray(now) + typical.longGray(now)
                ? irradiation : typical;
    }

    private static void throwChunks(Run run) {
        ServerLevel level = run.level;
        int wanted = run.options.chunks;
        if (wanted <= 0) {
            return;
        }
        double reach = Math.max(3.0D, run.blast * 0.8D);
        Set<BlockPos> picked = new HashSet<>();
        for (int attempt = 0; attempt < wanted * 40 && picked.size() < wanted; attempt++) {
            Vec3 offset = new Vec3(run.random.nextGaussian(), Math.abs(run.random.nextGaussian()) * 0.8D - 0.2D,
                    run.random.nextGaussian()).normalize().scale(reach * Math.sqrt(run.random.nextDouble()));
            BlockPos pos = BlockPos.containing(run.top.add(offset));
            if (picked.contains(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || state.getDestroySpeed(level, pos) < 0.0F || state.getBlock() instanceof CoriumBlock) {
                continue;
            }
            picked.add(pos);
        }
        double throwScale = run.options.throwScale;
        for (BlockPos pos : picked) {
            Vec3 away = Vec3.atCenterOf(pos).subtract(run.core);
            Vec3 flat = new Vec3(away.x, 0.0D, away.z);
            flat = flat.lengthSqr() < 1.0E-4D ? new Vec3(run.random.nextGaussian(), 0.0D, run.random.nextGaussian())
                    : flat;
            flat = flat.normalize().scale((0.35D + run.random.nextDouble() * 0.75D) * throwScale);
            Vec3 velocity = flat.add(0.0D, (0.6D + run.random.nextDouble() * 0.9D) * throwScale, 0.0D);
            launch(run, pos, level.getBlockState(pos), velocity, null, true);
        }
    }

    private static void launch(Run run, BlockPos pos, BlockState state, Vec3 velocity, @Nullable CompoundTag data,
            boolean burning) {
        FallingBlockEntity entity = FallingBlockEntity.fall(run.level, pos, state);
        entity.setDeltaMovement(velocity);
        entity.dropItem = false;
        entity.setHurtsEntities(2.0F, 40);
        if (data != null) {
            entity.blockData = data;
        }
        run.debris.add(new Debris(entity, burning));
    }

    private static void fires(Run run) {
        ServerLevel level = run.level;
        int count = 10 + (int) (run.blast * 3.0F);
        double reach = Math.max(6.0D, run.blast * 1.8D);
        for (int i = 0; i < count; i++) {
            double angle = run.random.nextDouble() * Mth.TWO_PI;
            double distance = reach * Math.sqrt(run.random.nextDouble());
            BlockPos column = BlockPos.containing(run.top.x + Math.cos(angle) * distance, run.top.y,
                    run.top.z + Math.sin(angle) * distance);
            ignite(run, level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column));
        }
    }

    private static void ignite(Run run, BlockPos pos) {
        ServerLevel level = run.level;
        if (!level.getBlockState(pos).isAir()) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, pos);
        if (fire.canSurvive(level, pos)) {
            level.setBlock(pos, fire, Block.UPDATE_ALL);
            if (run.take != null) {
                run.take.set.stray(pos);
            }
        }
    }

    private static void burning(Run run, int age) {
        ServerLevel level = run.level;
        float width = 2 * run.shape.radius() + 1;
        float fade = Math.min(1.0F, age / 40.0F);
        int puffs = 1 + (int) (width * 0.5F);
        for (int i = 0; i < puffs; i++) {
            BlockPos cell = randomInterior(run, run.lidY);
            MeltdownVisuals.send(level, new ReactorSmokeOptions(1.4F + run.shape.radius() * 0.35F, 0.95F, 1.7F),
                    cell.getX() + 0.5D, run.lidY + 0.3D, cell.getZ() + 0.5D, 1, 0.35D, 0.2D, 0.35D, 0.03D);
        }
        if (run.random.nextFloat() < 0.8F) {
            BlockPos cell = randomInterior(run, run.lidY);
            MeltdownVisuals.embers(level, Vec3.atBottomCenterOf(cell), 2 + run.random.nextInt(4), 0.4D, 0.35D);
        }
        if (run.options.beam) {
            double height = run.options.beamHeight;
            int glows = 3 + (int) (height / 30.0D);
            for (int i = 0; i < glows; i++) {
                double rise = height * Math.pow(run.random.nextDouble(), 1.6D);
                double spread = (0.25D + width * 0.18D) * (1.0D - 0.5D * rise / height);
                double x = run.top.x + run.random.nextGaussian() * spread;
                double z = run.top.z + run.random.nextGaussian() * spread;
                if (run.random.nextFloat() < fade) {
                    MeltdownVisuals.send(level, StaParticles.IONIZED_AIR.get(), x, run.lidY + rise, z, 0, 0.0D, 0.0D,
                            0.0D, 0.0D);
                }
            }
        }
        if (age % 200 == 100 && run.random.nextFloat() < 0.6F) {
            Vec3 at = Vec3.atBottomCenterOf(randomInterior(run, run.lidY));
            MeltdownVisuals.embers(level, at, 60, 0.6D, 0.6D);
            MeltdownVisuals.smoke(level, at, 1.6F, 1.0F, 8, 1.0D);
            sound(run, at, SoundEvents.FIRECHARGE_USE, 3.0F, 0.5F);
        }
        if (age % 40 == 0) {
            sound(run, run.top, SoundEvents.FIRE_AMBIENT, 4.0F, 0.6F);
        }
        if (age % 70 == 0) {
            sound(run, run.top, SoundEvents.LAVA_AMBIENT, 3.0F, 0.5F);
        }
    }

    private static void trails(Run run) {
        ServerLevel level = run.level;
        for (Iterator<Debris> it = run.debris.iterator(); it.hasNext(); ) {
            Debris debris = it.next();
            FallingBlockEntity entity = debris.entity();
            if (entity.isRemoved()) {
                BlockPos landed = entity.blockPosition();
                if (run.take != null) {
                    run.take.set.stray(landed);
                }
                if (debris.burning() && run.options.fire && run.random.nextFloat() < 0.5F) {
                    ignite(run, landed.above());
                }
                if (debris.burning()) {
                    MeltdownVisuals.embers(level, Vec3.atCenterOf(landed), 12, 0.3D, 0.25D);
                }
                it.remove();
                continue;
            }
            Vec3 at = entity.position().add(0.0D, 0.5D, 0.0D);
            if (debris.burning()) {
                MeltdownVisuals.send(level, new ReactorSmokeOptions(0.55F, 0.85F, 0.3F), at.x, at.y, at.z, 1, 0.1D,
                        0.1D, 0.1D, 0.0D);
                if (run.random.nextBoolean()) {
                    MeltdownVisuals.send(level, StaParticles.EMBER.get(), at.x, at.y, at.z, 1, 0.2D, 0.2D, 0.2D, 0.02D);
                }
            } else if (run.random.nextInt(3) == 0) {
                MeltdownVisuals.send(level, StaParticles.STEAM.get(), at.x, at.y, at.z, 2, 0.2D, 0.2D, 0.2D, 0.02D);
            }
        }
        if (run.lid != null && run.tick <= run.lidTrailUntil) {
            Vec3 at = SableCompat.position(level, run.lid);
            if (at != null) {
                MeltdownVisuals.send(level, StaParticles.STEAM.get(), at.x, at.y, at.z, 8, 1.0D, 0.6D, 1.0D, 0.05D);
                MeltdownVisuals.send(level, new ReactorSmokeOptions(0.9F, 0.2F, 0.4F), at.x, at.y, at.z, 1, 0.8D,
                        0.4D, 0.8D, 0.01D);
            }
        }
    }
}
