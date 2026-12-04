package net.multyfora.sta.siren;

import java.util.ArrayList;
import java.util.List;

import net.multyfora.sta.StaSounds;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class SirenClientHooks {

    public static final double HEARING_RANGE = 192.0D;
    private static final double STOP_RANGE = HEARING_RANGE + 32.0D;
    private static final int MAX_VOICES = 6;
    private static final List<Wail> PLAYING = new ArrayList<>();

    private SirenClientHooks() {
    }

    static Object keepSounding(SirenBlockEntity siren, Object current) {
        if (current instanceof Wail wail && !wail.isStopped()) {
            return wail;
        }
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return null;
        }
        Vec3 at = Vec3.atCenterOf(siren.getBlockPos()).add(0.0D, 0.5D, 0.0D);
        double distance = player.position().distanceTo(at);
        if (distance > HEARING_RANGE) {
            return null;
        }
        PLAYING.removeIf(Wail::isStopped);
        if (PLAYING.size() >= MAX_VOICES) {
            Wail farthest = null;
            for (Wail other : PLAYING) {
                if (farthest == null || other.distanceTo(player) > farthest.distanceTo(player)) {
                    farthest = other;
                }
            }
            if (farthest == null || farthest.distanceTo(player) <= distance) {
                return null;
            }
            farthest.silence();
            PLAYING.remove(farthest);
        }
        Wail wail = new Wail(siren, at);
        PLAYING.add(wail);
        Minecraft.getInstance().getSoundManager().play(wail);
        return wail;
    }

    private static final class Wail extends AbstractTickableSoundInstance {

        private final SirenBlockEntity siren;
        private final float tune;

        Wail(SirenBlockEntity siren, Vec3 at) {
            super(StaSounds.SIREN_WAIL.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.siren = siren;
            this.tune = 1.0F + 0.04F * (Mth.murmurHash3Mixer((int) siren.getBlockPos().asLong()) % 100) / 100.0F;
            looping = true;
            delay = 0;
            attenuation = Attenuation.LINEAR;
            x = at.x;
            y = at.y;
            z = at.z;
            update();
        }

        double distanceTo(Player player) {
            return player.position().distanceTo(new Vec3(x, y, z));
        }

        void silence() {
            stop();
        }

        private void update() {
            float spin = siren.spin();
            volume = Math.max(0.001F, Mth.sqrt(spin));
            pitch = (0.5F + 0.5F * spin * spin * (3.0F - 2.0F * spin)) * tune;
        }

        @Override
        public void tick() {
            Player player = Minecraft.getInstance().player;
            if (siren.isRemoved() || siren.spin() <= 0.0F || player == null || distanceTo(player) > STOP_RANGE) {
                stop();
                return;
            }
            update();
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }
}
