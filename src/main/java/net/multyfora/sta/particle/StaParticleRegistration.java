package net.multyfora.sta.particle;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

@OnlyIn(Dist.CLIENT)
public final class StaParticleRegistration {

    private StaParticleRegistration() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(StaParticles.STEAM.get(), RisingSteamParticle.Provider::new);
        event.registerSpriteSet(StaParticles.CONDENSE.get(), CondenseDropletParticle.Provider::new);
        event.registerSpecial(StaParticles.BURST.get(), new BurstParticle.Provider());
        event.registerSpecial(StaParticles.BURST_GLOW.get(), new BurstGlowParticle.Provider());
        event.registerSpecial(StaParticles.STEAM_JET.get(), new SteamJetParticle.Provider());
    }
}
