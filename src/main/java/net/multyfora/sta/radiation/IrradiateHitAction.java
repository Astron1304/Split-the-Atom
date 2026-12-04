package net.multyfora.sta.radiation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.simibubi.create.api.equipment.potatoCannon.PotatoProjectileEntityHitAction;
import com.simibubi.create.api.registry.CreateRegistries;

import net.multyfora.sta.SplittheAtom;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

public record IrradiateHitAction(double gray, double skinGray, boolean recoverable)
        implements PotatoProjectileEntityHitAction {

    public static final MapCodec<IrradiateHitAction> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.DOUBLE.fieldOf("gray").forGetter(IrradiateHitAction::gray),
            Codec.DOUBLE.optionalFieldOf("skin_gray", 0.0D).forGetter(IrradiateHitAction::skinGray),
            Codec.BOOL.optionalFieldOf("recoverable", false).forGetter(IrradiateHitAction::recoverable)
    ).apply(instance, IrradiateHitAction::new));

    private static final DeferredRegister<MapCodec<? extends PotatoProjectileEntityHitAction>> ACTIONS =
            DeferredRegister.create(CreateRegistries.POTATO_PROJECTILE_ENTITY_HIT_ACTION, SplittheAtom.MODID);

    static {
        ACTIONS.register("irradiate", () -> CODEC);
    }

    public static void register(IEventBus modEventBus) {
        ACTIONS.register(modEventBus);
    }

    @Override
    public boolean execute(ItemStack projectile, EntityHitResult ray, Type type) {
        if (type != Type.ON_HIT) {
            return false;
        }
        if (ray.getEntity() instanceof ServerPlayer player && !RadiationProcessor.exempt(player)) {
            RadiationRegistry.data(player).addAcuteDose(gray, Math.max(gray, skinGray));
            RadiationProcessor.process(player, 1L);
        }
        return !recoverable;
    }

    @Override
    public MapCodec<? extends PotatoProjectileEntityHitAction> codec() {
        return CODEC;
    }
}
