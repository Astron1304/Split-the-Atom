package net.multyfora.sta.particle;

import net.multyfora.sta.radiation.client.FalloutParticle;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;
import net.neoforged.neoforge.common.NeoForge;

@OnlyIn(Dist.CLIENT)
public final class StaParticleRegistration {

    private StaParticleRegistration() {
    }

    public static void registerClientHooks(IEventBus modEventBus) {
        modEventBus.addListener(StaParticleRegistration::register);
        modEventBus.addListener(BurstRenderTypes::onRegisterShaders);
        modEventBus.addListener(AirSealRenderer::onRegisterShaders);
        NeoForge.EVENT_BUS.addListener(AirSealRenderer::onRenderStage);
        NeoForge.EVENT_BUS.addListener(StaCameraAndAudioEffects::onClientTick);
        NeoForge.EVENT_BUS.addListener(StaCameraAndAudioEffects::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(StaCameraAndAudioEffects::onComputeFov);
        NeoForge.EVENT_BUS.addListener(StaCameraAndAudioEffects::onRenderGuiPost);
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(StaParticles.STEAM.get(), RisingSteamParticle.Provider::new);
        event.registerSpriteSet(StaParticles.CONDENSE.get(), CondenseDropletParticle.Provider::new);
        event.registerSpriteSet(StaParticles.AIR_OUT.get(), AirDraftParticle.OutProvider::new);
        event.registerSpriteSet(StaParticles.AIR_IN.get(), AirDraftParticle.InProvider::new);
        event.registerSpriteSet(StaParticles.FALLOUT_DUST.get(), FalloutParticle.DustProvider::new);
        event.registerSpriteSet(StaParticles.FALLOUT_ASH.get(), FalloutParticle.AshProvider::new);
        event.registerSpecial(StaParticles.BURST.get(), new BurstParticle.Provider());
        event.registerSpecial(StaParticles.BURST_GLOW.get(), new BurstGlowParticle.Provider());
        event.registerSpecial(StaParticles.STEAM_JET.get(), new SteamJetParticle.Provider());
        event.registerSpecial(StaParticles.ELECTRIC_ARC.get(), new ElectricArcParticle.Provider());
        event.registerSpecial(StaParticles.ELECTRIC_SPARK.get(), new ElectricSparkParticle.Provider());
        event.registerSpriteSet(StaParticles.REACTOR_SMOKE.get(), ReactorSmokeParticle.Provider::new);
        event.registerSpecial(StaParticles.EMBER.get(), new EmberParticle.Provider());
        event.registerSpriteSet(StaParticles.IONIZED_AIR.get(), IonizedAirParticle.Provider::new);
    }
}
