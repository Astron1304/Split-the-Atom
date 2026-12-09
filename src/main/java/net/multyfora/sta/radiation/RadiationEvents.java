package net.multyfora.sta.radiation;

import com.simibubi.create.content.equipment.potatoCannon.PotatoProjectileEntity;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.StaAdvancements;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = SplittheAtom.MODID)
public final class RadiationEvents {

    private static final int PRUNE_INTERVAL = 200;
    private static final double FOOD_CONTAMINATION_PER_RATE = 0.02D;
    private static final double MAX_FOOD_CONTAMINATION = 1.0D;
    private static final double MIN_FOOD_RATE = 0.01D;
    private static final double CANNON_WITNESS_RADIUS = 32.0D;
    private static final double FOOD_UPTAKE = 0.5D;

    private RadiationEvents() {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!RadiationConfig.enabled() || !player.isAlive()) {
            return;
        }
        boolean exempt = RadiationProcessor.exempt(player);
        PlayerRadiation data = RadiationRegistry.data(player);
        int interval = RadiationConfig.interval();
        if ((player.tickCount + player.getId()) % interval == 0 || (!exempt && data.lastGame < 0L)) {
            if (exempt) {
                if (GeigerCounterItem.holding(player)) {
                    RadiationProcessor.sample(player, data);
                }
            } else {
                RadiationProcessor.tick(player);
                DosimeterItem.record(player, data);
            }
            GeigerCounterItem.update(player, data);
            RadiationNetwork.status(player, data, exempt);
        }
    }

    @SubscribeEvent
    public static void onEntityTick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide
                && (mob.tickCount + mob.getId()) % RadiationConfig.mobInterval() == 0) {
            MobRadiationProcessor.tick(mob);
        }
    }

    @SubscribeEvent
    public static void onMobDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide) {
            MobRadiationProcessor.contaminateDrops(mob, event.getDrops());
        }
    }

    @SubscribeEvent
    public static void onBreed(BabyEntitySpawnEvent event) {
        if (event.getParentA().level().isClientSide) {
            return;
        }
        if (MobRadiationProcessor.sterile(event.getParentA())
                || (event.getParentB() != null && MobRadiationProcessor.sterile(event.getParentB()))) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        FalloutSavedData fallout = FalloutSavedData.get(level);
        if (level.getGameTime() % PRUNE_INTERVAL == 0L) {
            fallout.prune(level.getGameTime());
        }
        if (fallout.takeChanged()) {
            RadiationNetwork.fallout(level);
        }
    }

    @SubscribeEvent
    public static void onLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RadiationNetwork.fallout(player);
        }
    }

    @SubscribeEvent
    public static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            RadiationNetwork.fallout(player);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        RadiationExposure.forget(event.getEntity().getUUID());
        DosimeterItem.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        RadiationExposure.forget(event.getEntity().getUUID());
        DosimeterItem.forget(event.getEntity().getUUID());
        if (event.getEntity() instanceof ServerPlayer player) {
            RadiationNetwork.fallout(player);
            RadiationNetwork.status(player, RadiationRegistry.data(player), RadiationProcessor.exempt(player));
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        RadiationExposure.forgetAll();
        SourceCache.clear();
        ContraptionSources.clear();
    }

    @SubscribeEvent
    public static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !RadiationProcessor.exempt(player)) {
            RadiationProcessor.tick(player);
        }
    }

    @SubscribeEvent
    public static void onHeal(LivingHealEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !RadiationProcessor.exempt(player)) {
            double factor = RadiationSymptoms.healFactor(RadiationRegistry.data(player));
            if (factor < 1.0D) {
                event.setAmount((float) (event.getAmount() * Math.max(factor, 0.05D)));
            }
        } else if (event.getEntity() instanceof Mob mob && MobRadiationProcessor.tracked(mob)
                && !MobRadiationProcessor.exempt(mob)) {
            double factor = RadiationSymptoms.healFactor(RadiationRegistry.mobData(mob).body);
            if (factor < 1.0D) {
                event.setAmount((float) (event.getAmount() * Math.max(factor, 0.05D)));
            }
        }
    }

    @SubscribeEvent
    public static void onDamaged(LivingDamageEvent.Post event) {
        if (!(event.getSource().getDirectEntity() instanceof PotatoProjectileEntity shot)
                || !shot.getItem().is(SplittheAtom.YELLOWCAKE.get())
                || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (shot.getOwner() instanceof ServerPlayer shooter) {
            StaAdvancements.award(shooter, StaAdvancements.CAKE_SHOT);
            return;
        }
        double reach = CANNON_WITNESS_RADIUS * CANNON_WITNESS_RADIUS;
        for (ServerPlayer player : level.players()) {
            if (player != event.getEntity() && !player.isSpectator()
                    && player.distanceToSqr(shot) <= reach) {
                StaAdvancements.award(player, StaAdvancements.CAKE_SHOT);
            }
        }
    }

    @SubscribeEvent
    public static void onDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Mob mob && MobRadiationProcessor.tracked(mob)
                && !MobRadiationProcessor.exempt(mob) && !event.getSource().is(RadiationRegistry.RADIATION_DAMAGE)) {
            event.setAmount((float) (event.getAmount()
                    * RadiationSymptoms.damageFactor(RadiationRegistry.mobData(mob).body)));
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || RadiationProcessor.exempt(player)
                || event.getSource().is(RadiationRegistry.RADIATION_DAMAGE)) {
            return;
        }
        PlayerRadiation data = RadiationRegistry.data(player);
        event.setAmount((float) (event.getAmount() * RadiationSymptoms.damageFactor(data)));
        RadiationSymptoms.onDamaged(player, data, event.getAmount());
    }

    @SubscribeEvent
    public static void onUseFinish(LivingEntityUseItemEvent.Finish event) {
        if (event.getEntity() instanceof ServerPlayer player && !RadiationProcessor.exempt(player)) {
            float contamination = Contamination.get(event.getItem());
            if (contamination > 0.0F && event.getItem().has(DataComponents.FOOD)) {
                PlayerRadiation data = RadiationRegistry.data(player);
                data.internal += contamination * FOOD_UPTAKE;
            }
        }
    }

    @SubscribeEvent
    public static void onCauldron(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        if (!Contamination.has(stack) || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!state.is(Blocks.WATER_CAULDRON) || event.getEntity().isSecondaryUseActive()) {
            return;
        }
        if (!event.getLevel().isClientSide) {
            Contamination.set(stack, 0.0D);
            LayeredCauldronBlock.lowerFillLevel(state, event.getLevel(), event.getPos());
            event.getLevel().playSound(null, event.getPos(), SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.4F, 1.2F);
        }
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        if (!RadiationConfig.enabled() || !RadiationConfig.falloutEnabled()) {
            return;
        }
        BlockState state = event.getState();
        if (!(state.is(BlockTags.CROPS) || state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)
                || state.is(Blocks.SUGAR_CANE) || state.getBlock() instanceof SweetBerryBushBlock)) {
            return;
        }
        ServerLevel level = event.getLevel();
        BlockPos pos = event.getPos();
        double rate = FalloutSavedData.get(level).rateAt(level, pos);
        if (rate < MIN_FOOD_RATE) {
            return;
        }
        double amount = Math.min(MAX_FOOD_CONTAMINATION, rate * FOOD_CONTAMINATION_PER_RATE);
        for (ItemEntity drop : event.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.has(DataComponents.FOOD)) {
                Contamination.add(stack, amount);
            }
        }
    }
}
