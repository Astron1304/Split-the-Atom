package net.multyfora.sta;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class StaSounds {

    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, SplittheAtom.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> CENTRIFUGE_SEAL = register("block.centrifuge.seal");
    public static final DeferredHolder<SoundEvent, SoundEvent> CENTRIFUGE_UNSEAL = register("block.centrifuge.unseal");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_ZAP = register("block.cable.zap");
    public static final DeferredHolder<SoundEvent, SoundEvent> TURBINE_RUN = register("block.turbine.run");
    public static final DeferredHolder<SoundEvent, SoundEvent> REACTOR_STARTUP = register("block.reactor.startup");
    public static final DeferredHolder<SoundEvent, SoundEvent> REACTOR_STARTUP_RUMBLE =
            register("block.reactor.startup_rumble");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOMB_ARMED = register("block.nuclear_bomb.armed");
    public static final DeferredHolder<SoundEvent, SoundEvent> BOMB_BEEP = register("block.nuclear_bomb.beep");
    public static final DeferredHolder<SoundEvent, SoundEvent> SIREN_WAIL = register("block.siren.wail");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_SEISMIC = register("nuke.seismic");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_BLAST = register("nuke.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_BLAST_FAR = register("nuke.blast_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_ROAR = register("nuke.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_WIND = register("nuke.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_AFTERWIND = register("nuke.afterwind");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_DEBRIS = register("nuke.debris");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_TINNITUS = register("nuke.tinnitus");

    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CLICK = register("item.geiger.click");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_ALARM = register("item.geiger.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_LOW = register("item.geiger.crackle_low");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_MID = register("item.geiger.crackle_mid");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_HIGH = register("item.geiger.crackle_high");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_ROAR = register("item.geiger.crackle_roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_SWITCH = register("item.geiger.switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CLICK_MUFFLED = register("item.geiger.click_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_ALARM_MUFFLED = register("item.geiger.alarm_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_LOW_MUFFLED = register("item.geiger.crackle_low_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_MID_MUFFLED = register("item.geiger.crackle_mid_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_HIGH_MUFFLED = register("item.geiger.crackle_high_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> GEIGER_CRACKLE_ROAR_MUFFLED = register("item.geiger.crackle_roar_muffled");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOSIMETER_ALARM = register("item.dosimeter.alarm");
    public static final DeferredHolder<SoundEvent, SoundEvent> KIT_READOUT = register("item.medical.readout");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_PILLS = register("item.medical.pills");
    public static final DeferredHolder<SoundEvent, SoundEvent> HAZMAT_EQUIP = register("item.hazmat.equip");
    public static final DeferredHolder<SoundEvent, SoundEvent> DOSIMETER_BEEP = register("item.dosimeter.beep");
    public static final DeferredHolder<SoundEvent, SoundEvent> FLASHLIGHT_CRANK = register("item.flashlight.crank");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_SCRUB = register("item.medical.scrub");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_SWALLOW = register("item.medical.swallow");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_CAP_TWIST = register("item.medical.cap_twist");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_CAP_OFF = register("item.medical.cap_off");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_CAP_ON = register("item.medical.cap_on");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_PILL_DROP = register("item.medical.pill_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_FOIL = register("item.medical.foil");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_SYRINGE_CAP = register("item.medical.syringe_cap");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_FLICK = register("item.medical.flick");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_GUARD = register("item.medical.guard");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_LANCET = register("item.medical.lancet");
    public static final DeferredHolder<SoundEvent, SoundEvent> MEDICAL_BEEP = register("item.medical.beep");
    public static final DeferredHolder<SoundEvent, SoundEvent> WASTE_RUPTURE = register("block.waste.rupture");
    public static final DeferredHolder<SoundEvent, SoundEvent> SICK_RETCH = register("player.sick.retch");
    public static final DeferredHolder<SoundEvent, SoundEvent> SICK_HEARTBEAT = register("player.sick.heartbeat");
    public static final DeferredHolder<SoundEvent, SoundEvent> SICK_BREATH = register("player.sick.breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSIC_DISC_GEIGER = register("music_disc.geiger");

    private StaSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name)));
    }
}
