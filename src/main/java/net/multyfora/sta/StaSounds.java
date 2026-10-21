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
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_SEISMIC = register("nuke.seismic");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_BLAST = register("nuke.blast");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_BLAST_FAR = register("nuke.blast_far");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_ROAR = register("nuke.roar");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_WIND = register("nuke.wind");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_AFTERWIND = register("nuke.afterwind");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_DEBRIS = register("nuke.debris");
    public static final DeferredHolder<SoundEvent, SoundEvent> NUKE_TINNITUS = register("nuke.tinnitus");

    private StaSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, name)));
    }
}
