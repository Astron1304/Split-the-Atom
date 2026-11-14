package net.multyfora.sta.turbine;

import java.util.List;

import org.jetbrains.annotations.Nullable;

import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaGoggles;
import net.multyfora.sta.heat.HeatTuning;
import net.multyfora.sta.heat.WaterPhysics;
import net.multyfora.sta.pipe.SteamVents;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class TurbineSteamChestBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation, TurbineComponent {

    private static final String KEY_PARTS = "Parts";
    private static final String KEY_CASING = "CasingUsed";
    private static final String KEY_STEAM = "Steam";
    private static final String KEY_VIEW = "View";

    private List<TurbinePart> parts = List.of();
    @Nullable
    private TurbineSize size;
    private int casingUsed;
    private final TurbineSteamPath steam = new TurbineSteamPath();
    private final TurbinePorts ports = new TurbinePorts();
    private int checkCooldown;
    private int syncCooldown;
    private int ventCooldown;
    private TurbineView view = TurbineView.EMPTY;

    public TurbineSteamChestBlockEntity(BlockPos pos, BlockState state) {
        this(SplittheAtom.TURBINE_STEAM_CHEST_ENTITY.get(), pos, state);
    }

    public TurbineSteamChestBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
    }

    public Direction flow() {
        return getBlockState().getValue(TurbinePartBlock.FACING);
    }

    @Nullable
    public TurbineSize size() {
        return size;
    }

    public boolean isAssembled() {
        return size != null;
    }

    @Nullable
    public TurbineLayout layout() {
        return size == null ? null : new TurbineLayout(worldPosition, flow(), parts);
    }

    public TurbineSteamPath steam() {
        return steam;
    }

    public TurbinePorts ports() {
        return ports;
    }

    public TurbineView view() {
        return view;
    }

    public void takeLayout(TurbineLayout layout, int casingUsed) {
        parts = layout.parts();
        size = layout.size();
        this.casingUsed = casingUsed;
        steam.clear();
        ports.forget();
        notifyUpdate();
    }

    public void disassemble() {
        TurbineLayout layout = layout();
        if (level == null || level.isClientSide() || layout == null) {
            return;
        }
        int held = steam.held();
        int casing = casingUsed;
        size = null;
        parts = List.of();
        casingUsed = 0;
        steam.clear();
        ports.forget();
        if (level.getBlockEntity(layout.hood()) instanceof TurbineGeneratorBlockEntity generator) {
            generator.reportShaftPower(0.0D);
        }
        view = TurbineView.EMPTY;
        TurbineStructure.disassemble(level, layout, held, casing);
    }

    private void ventExhaust() {
        List<SteamVents.Mouth> vents = ports.exhaustVents();
        if (vents.isEmpty() || steam.exhausted() <= 0 || !(level instanceof ServerLevel server)) {
            ventCooldown = 0;
            return;
        }
        if (++ventCooldown < HeatTuning.STEAM_JET_INTERVAL) {
            return;
        }
        ventCooldown = 0;
        double flow = steam.exhausted() / (double) vents.size();
        double kelvin = WaterPhysics.boilingPointKelvin(Math.max(steam.hoodPressure(), HeatTuning.AMBIENT_PRESSURE));
        for (SteamVents.Mouth vent : vents) {
            SteamVents.exhaustJet(server, vent, steam.hoodPressure(), kelvin, flow);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || size == null) {
            return;
        }
        TurbineLayout layout = layout();
        if (--checkCooldown <= 0) {
            checkCooldown = TurbineTuning.STRUCTURE_CHECK_INTERVAL;
            if (!intact(layout)) {
                disassemble();
                return;
            }
        }

        ports.tick(level, layout);
        steam.tick(size, ports.supply(level), ports.exhaust());
        ventExhaust();

        TurbineGeneratorBlockEntity generator = level.isLoaded(layout.hood())
                && level.getBlockEntity(layout.hood()) instanceof TurbineGeneratorBlockEntity g ? g : null;
        if (generator != null) {
            generator.reportShaftPower(steam.shaftKw());
        }
        setChanged();

        if (--syncCooldown <= 0) {
            syncCooldown = TurbineTuning.SYNC_INTERVAL;
            TurbineView next = TurbineView.of(size, steam, ports, generator);
            if (!next.equals(view)) {
                view = next;
                sendData();
            }
        }
    }

    private boolean intact(TurbineLayout layout) {
        for (int i = 0; i < layout.length(); i++) {
            BlockPos pos = layout.axial(i);
            if (!level.isLoaded(pos)) {
                continue;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TurbinePartBlock part) || part.part() != layout.partAt(i)
                    || !state.getValue(TurbinePartBlock.ASSEMBLED) || state.getValue(TurbinePartBlock.FACING) != layout.flow()) {
                return false;
            }
        }
        for (TurbineLayout.CasingCell cell : layout.casingCells()) {
            if (level.isLoaded(cell.pos()) && !(level.getBlockState(cell.pos()).getBlock() instanceof TurbineCasingBlock)) {
                return false;
            }
        }
        return portStands(layout.inletPort(), TurbinePortBlock.Role.INLET)
                && portStands(layout.exhaustPort(), TurbinePortBlock.Role.EXHAUST);
    }

    private boolean portStands(BlockPos pos, TurbinePortBlock.Role role) {
        return !level.isLoaded(pos) || level.getBlockState(pos).getBlock() instanceof TurbinePortBlock port
                && port.role() == role;
    }

    public int fillFromInlet(int amount, boolean execute) {
        if (size == null) {
            return 0;
        }
        return steam.fillChest(size, amount, ports.supplyPressure(), ports.supplyTemperature(), execute);
    }

    public int drainFromExhaust(int amount, boolean execute) {
        return size == null ? 0 : steam.drainHood(amount, execute);
    }

    @Override
    public void joinTurbine(BlockPos controller) {
    }

    @Override
    public void leaveTurbine() {
    }

    @Override
    @Nullable
    public BlockPos controllerPos() {
        return size == null ? null : worldPosition;
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        if (size == null) {
            return false;
        }
        TurbineView v = view;
        StaGoggles.header(tooltip, "turbine", size.hpStages(), size.lpStages());
        StaGoggles.stat(tooltip, "turbine_vanes", size.vaned() < size.stages() ? ChatFormatting.GOLD : ChatFormatting.GRAY,
                "turbine_vanes_of", size.vaned(), size.stages());
        StaGoggles.stat(tooltip, "turbine_output", ChatFormatting.AQUA, "turbine_output_of",
                StaGoggles.whole(v.kilowatts()), StaGoggles.whole(v.kilowatts() * TurbineTuning.SU_PER_KW),
                StaGoggles.whole(v.rpm()), StaGoggles.whole(size.ratedRpm()));
        StaGoggles.stat(tooltip, "turbine_inlet", StaGoggles.pressureColor(v.inletPressure(), HeatTuning.TANK_MAX_PRESSURE),
                "turbine_state_of", StaGoggles.whole(v.inletPressure()), StaGoggles.celsius(v.inletKelvin()));
        if (size.hpStages() > 0) {
            StaGoggles.stat(tooltip, "turbine_hp", ChatFormatting.GRAY, "turbine_section_of",
                    StaGoggles.whole(v.hpFlow()), StaGoggles.whole(v.hpKw()));
        }
        if (size.hpStages() > 0 && size.lpStages() > 0) {
            StaGoggles.stat(tooltip, "turbine_crossover", ChatFormatting.GRAY, "turbine_crossover_of",
                    StaGoggles.whole(v.crossoverPressure()), StaGoggles.percent(v.crossoverQuality()));
        }
        if (size.lpStages() > 0) {
            StaGoggles.stat(tooltip, "turbine_lp", ChatFormatting.GRAY, "turbine_section_of",
                    StaGoggles.whole(v.lpFlow()), StaGoggles.whole(v.lpKw()));
        }
        StaGoggles.stat(tooltip, "turbine_exhaust", ChatFormatting.GRAY, "turbine_exhaust_of",
                StaGoggles.number(v.hoodPressure()), StaGoggles.whole(v.exhausted()));
        String problem = v.problem();
        if (problem != null) {
            StaGoggles.note(tooltip, problem.endsWith("blocked") || problem.startsWith("no_") ? ChatFormatting.RED
                    : ChatFormatting.YELLOW, "turbine_" + problem);
        }
        return true;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        if (size != null) {
            tag.put(KEY_PARTS, layout().writeParts());
            tag.putInt(KEY_CASING, casingUsed);
        }
        tag.put(KEY_STEAM, steam.write());
        if (clientPacket) {
            tag.put(KEY_VIEW, view.write());
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        parts = tag.contains(KEY_PARTS) ? TurbineLayout.readParts(tag.getByteArray(KEY_PARTS)) : List.of();
        size = parts.size() >= 3 ? TurbineSize.of(parts) : null;
        casingUsed = tag.getInt(KEY_CASING);
        steam.read(tag.getCompound(KEY_STEAM));
        if (clientPacket) {
            view = TurbineView.read(tag.getCompound(KEY_VIEW));
        }
    }
}
