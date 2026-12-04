package net.multyfora.sta.radiation;

import net.multyfora.sta.StaSounds;
import net.multyfora.sta.particle.StaParticles;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import org.joml.Vector3f;

public final class RadiationSpills {

    private static final double REFERENCE_PER_INTENSITY = 50.0D;
    private static final double BASE_RADIUS = 8.0D;
    private static final double MAX_RADIUS = 48.0D;
    private static final DustParticleOptions DUST =
            new DustParticleOptions(new Vector3f(0.5F, 0.53F, 0.36F), 3.0F);

    private RadiationSpills() {
    }

    public static boolean rupture(ServerLevel level, Vec3 at, ItemStack stack) {
        Emission emission = RadiationSources.stack(stack, level.getGameTime());
        if (emission.isEmpty() || !emission.contaminates()) {
            return false;
        }
        double radius = Math.min(MAX_RADIUS, BASE_RADIUS + 2.0D * Math.sqrt(stack.getCount()));
        Fallout.spill(level, at, emission.total() * REFERENCE_PER_INTENSITY, radius,
                Math.max(1.0D, emission.halfLifeDays()));
        int puffs = 12 + Math.min(48, stack.getCount() * 6);
        level.sendParticles(DUST, at.x, at.y + 0.6D, at.z, puffs * 3, 1.0D, 0.7D, 1.0D, 0.02D);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 0.3D, at.z, puffs / 6, 0.4D, 0.2D, 0.4D, 0.01D);
        level.sendParticles(StaParticles.FALLOUT_DUST.get(), at.x, at.y + 0.5D, at.z, puffs * 2, 2.0D, 0.8D, 2.0D,
                0.005D);
        level.playSound(null, at.x, at.y, at.z, StaSounds.WASTE_RUPTURE.get(), SoundSource.BLOCKS, 1.0F,
                0.9F + level.random.nextFloat() * 0.2F);
        return true;
    }
}
