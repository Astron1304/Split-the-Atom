package net.multyfora.sta.ponder;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;

import net.multyfora.sta.PlantBuilder;
import net.multyfora.sta.SplittheAtom;

import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;

public final class PonderExport {

    public record Step(int delay, Consumer<PlantBuilder> action) {
    }

    public record Layout(String name, int sizeX, int sizeY, int sizeZ, List<Step> steps, boolean plate,
            List<int[]> keep, Vec3i shift) {

        int extentX() {
            return sizeX + shift.getX() + Math.max(0, shift.getX());
        }

        int extentZ() {
            return sizeZ + shift.getZ() + Math.max(0, shift.getZ());
        }

        int reach() {
            return Math.max(extentX(), extentZ());
        }
    }

    public static final class LayoutBuilder {
        private final String name;
        private final int sizeX;
        private final int sizeY;
        private final int sizeZ;
        private final List<Step> steps = new ArrayList<>();
        private boolean plate = true;
        private final List<int[]> keep = new ArrayList<>();
        private Consumer<PlantBuilder> finish = builder -> {
        };

        LayoutBuilder(String name, int sizeX, int sizeY, int sizeZ) {
            this.name = name;
            this.sizeX = sizeX;
            this.sizeY = sizeY;
            this.sizeZ = sizeZ;
        }

        public LayoutBuilder noPlate() {
            plate = false;
            return this;
        }

        public LayoutBuilder keep(int x0, int z0, int x1, int z1) {
            keep.add(new int[] {x0, z0, x1, z1});
            return this;
        }

        public LayoutBuilder build(Consumer<PlantBuilder> action) {
            return then(0, action);
        }

        public LayoutBuilder then(int wait, Consumer<PlantBuilder> action) {
            steps.add(new Step(wait, action));
            return this;
        }

        public LayoutBuilder finish(Consumer<PlantBuilder> action) {
            finish = action;
            return this;
        }

        public LayoutBuilder settle(int wait) {
            return then(wait, builder -> {
            });
        }

        void register() {
            List<Step> all = new ArrayList<>();
            Layout layout = new Layout(name, sizeX, sizeY, sizeZ, all, plate, List.copyOf(keep),
                    PonderLayouts.shift(name));
            if (plate) {
                all.add(new Step(0, builder -> basePlate(builder, layout.extentX(), layout.extentZ())));
            }
            all.addAll(steps);
            all.add(new Step(40, finish));
            LAYOUTS.put(name, layout);
        }
    }

    private static final Map<String, Layout> LAYOUTS = new LinkedHashMap<>();
    private static final BlockPos ORIGIN = BlockPos.ZERO;
    private static final int MARGIN = 4;

    private record Job(Layout layout, int step, int countdown, CommandSourceStack source) {
    }

    private static final Deque<Job> JOBS = new ArrayDeque<>();
    private static Job current;

    private PonderExport() {
    }

    public static LayoutBuilder layout(String name, int sizeX, int sizeY, int sizeZ) {
        return new LayoutBuilder(name, sizeX, sizeY, sizeZ);
    }

    static void add(LayoutBuilder builder) {
        builder.register();
    }

    public static LiteralArgumentBuilder<CommandSourceStack> node() {
        return Commands.literal("ponder")
                .then(Commands.literal("export")
                        .executes(context -> exportAll(context))
                        .then(Commands.argument("name", StringArgumentType.greedyString())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(layouts().keySet(),
                                        suggestions))
                                .executes(context -> export(context, StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("lang").executes(PonderExport::lang));
    }

    private static Map<String, Layout> layouts() {
        if (LAYOUTS.isEmpty()) {
            PonderLayouts.registerAll();
        }
        return LAYOUTS;
    }

    private static int exportAll(CommandContext<CommandSourceStack> context) {
        for (Layout layout : layouts().values()) {
            JOBS.add(new Job(layout, 0, 0, context.getSource()));
        }
        context.getSource().sendSuccess(() -> Component.literal("Queued " + JOBS.size() + " ponder layouts"), false);
        return JOBS.size();
    }

    private static int export(CommandContext<CommandSourceStack> context, String names) {
        int queued = 0;
        for (String name : names.split(" ")) {
            Layout layout = layouts().get(name);
            if (layout == null) {
                context.getSource().sendFailure(Component.literal("No ponder layout " + name));
                continue;
            }
            JOBS.add(new Job(layout, 0, 0, context.getSource()));
            queued++;
        }
        return queued;
    }

    private static int lang(CommandContext<CommandSourceStack> context) {
        if (!FMLEnvironment.dist.isClient()) {
            context.getSource().sendFailure(Component.literal("Ponder lang can only be written from a client"));
            return 0;
        }
        Map<String, String> entries = new TreeMap<>();
        PonderIndex.getLangAccess().provideLang(SplittheAtom.MODID, entries::put);
        JsonObject json = new JsonObject();
        entries.forEach(json::addProperty);
        Path out = exportDir().resolve("ponder_lang.json");
        try {
            Files.createDirectories(out.getParent());
            Files.writeString(out, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json));
        } catch (IOException e) {
            context.getSource().sendFailure(Component.literal("Could not write " + out + ": " + e.getMessage()));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Wrote " + entries.size() + " entries to " + out),
                false);
        return entries.size();
    }

    private static Path exportDir() {
        return FMLPaths.GAMEDIR.get().resolve("ponder_export");
    }

    public static void tick(ServerLevel level) {
        if (current == null) {
            current = JOBS.poll();
            if (current == null) {
                return;
            }
            prepare(level, current.layout());
        }
        if (current.countdown() > 0) {
            current = new Job(current.layout(), current.step(), current.countdown() - 1, current.source());
            return;
        }
        Layout layout = current.layout();
        if (current.step() < layout.steps().size()) {
            Step step = layout.steps().get(current.step());
            BlockPos origin = current.step() == 0 && layout.plate() ? ORIGIN : ORIGIN.offset(layout.shift());
            step.action().accept(new PlantBuilder(level, origin));
            int wait = current.step() + 1 < layout.steps().size() ? layout.steps().get(current.step() + 1).delay() : 0;
            current = new Job(layout, current.step() + 1, wait, current.source());
            return;
        }
        save(level, layout, current.source());
        current = null;
    }

    private static void prepare(ServerLevel level, Layout layout) {
        int reach = layout.reach() + MARGIN;
        for (int cx = (ORIGIN.getX() - MARGIN) >> 4; cx <= (ORIGIN.getX() + reach) >> 4; cx++) {
            for (int cz = (ORIGIN.getZ() - MARGIN) >> 4; cz <= (ORIGIN.getZ() + reach) >> 4; cz++) {
                level.setChunkForced(cx, cz, true);
            }
        }
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState floor = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int y = layout.sizeY() + MARGIN; y >= -1; y--) {
            for (int x = -MARGIN; x < reach; x++) {
                for (int z = -MARGIN; z < reach; z++) {
                    cursor.set(ORIGIN.getX() + x, ORIGIN.getY() + y, ORIGIN.getZ() + z);
                    BlockState wanted = y < 0 ? floor : air;
                    if (level.getBlockState(cursor) != wanted) {
                        level.removeBlockEntity(cursor);
                        level.setBlock(cursor, wanted, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
            }
        }
    }

    private static void save(ServerLevel level, Layout layout, CommandSourceStack source) {
        int sizeX = layout.extentX();
        int sizeZ = layout.extentZ();
        if (layout.plate()) {
            int end = squarePlate(level, layout, source);
            sizeX = Math.max(sizeX, end);
            sizeZ = Math.max(sizeZ, end);
        }
        StructureTemplate template = new StructureTemplate();
        template.fillFromWorld(level, ORIGIN, new Vec3i(sizeX, layout.sizeY(), sizeZ), false, null);
        CompoundTag tag = template.save(new CompoundTag());
        Path out = exportDir().resolve(layout.name() + ".nbt");
        try {
            Files.createDirectories(out.getParent());
            NbtIo.writeCompressed(tag, out);
            source.sendSuccess(() -> Component.literal("Saved ponder layout " + layout.name()), false);
        } catch (IOException e) {
            source.sendFailure(Component.literal("Could not write " + out + ": " + e.getMessage()));
        }
        if (JOBS.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Ponder export finished"), false);
        }
    }

    private static boolean isPlate(BlockState state) {
        return state.is(Blocks.WHITE_CONCRETE) || state.is(Blocks.SNOW_BLOCK);
    }

    private static int squarePlate(ServerLevel level, Layout layout, CommandSourceStack source) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        int reach = layout.reach();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = 0; x < reach; x++) {
            for (int z = 0; z < reach; z++) {
                for (int y = 0; y < layout.sizeY(); y++) {
                    BlockState state = level.getBlockState(cursor.set(ORIGIN.getX() + x, ORIGIN.getY() + y,
                            ORIGIN.getZ() + z));
                    if (state.isAir() || y == 0 && isPlate(state)) {
                        continue;
                    }
                    minX = Math.min(minX, x);
                    minZ = Math.min(minZ, z);
                    maxX = Math.max(maxX, x);
                    maxZ = Math.max(maxZ, z);
                    break;
                }
            }
        }
        for (int[] box : layout.keep()) {
            minX = Math.min(minX, box[0] + layout.shift().getX());
            minZ = Math.min(minZ, box[1] + layout.shift().getZ());
            maxX = Math.max(maxX, box[2] + layout.shift().getX());
            maxZ = Math.max(maxZ, box[3] + layout.shift().getZ());
        }
        if (minX > maxX) {
            return 0;
        }
        int width = maxX - minX + 1;
        int depth = maxZ - minZ + 1;
        int size = Math.max(width, depth) + 2;
        int idealX = 1 + (size - 2 - width) / 2;
        int idealZ = 1 + (size - 2 - depth) / 2;
        int plateX = minX - idealX;
        int plateZ = minZ - idealZ;
        if (plateX != 0 || plateZ != 0) {
            int fixX = layout.shift().getX() - plateX;
            int fixZ = layout.shift().getZ() - plateZ;
            source.sendFailure(Component.literal(layout.name() + " is off centre: shift it by " + fixX + ", "
                    + fixZ));
        }
        plateX = Math.max(0, plateX);
        plateZ = Math.max(0, plateZ);
        int end = Math.max(plateX, plateZ) + size;
        for (int x = 0; x < Math.max(reach, end); x++) {
            for (int z = 0; z < Math.max(reach, end); z++) {
                boolean inside = x >= plateX && x < plateX + size && z >= plateZ && z < plateZ + size;
                cursor.set(ORIGIN.getX() + x, ORIGIN.getY(), ORIGIN.getZ() + z);
                BlockState state = level.getBlockState(cursor);
                if (inside && state.isAir()) {
                    level.setBlock(cursor, plateBlock(x, z), Block.UPDATE_CLIENTS);
                } else if (!inside && isPlate(state)) {
                    level.setBlock(cursor, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        return end;
    }

    private static BlockState plateBlock(int x, int z) {
        return ((x + z) & 1) == 0 ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.SNOW_BLOCK.defaultBlockState();
    }

    static void basePlate(PlantBuilder builder, int sizeX, int sizeZ) {
        for (int x = 0; x < sizeX; x++) {
            for (int z = 0; z < sizeZ; z++) {
                builder.set(x, 0, z, plateBlock(x, z));
            }
        }
    }
}
