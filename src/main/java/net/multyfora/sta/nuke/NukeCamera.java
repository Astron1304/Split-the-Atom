package net.multyfora.sta.nuke;

import net.multyfora.sta.StaClientConfig;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.event.ViewportEvent;

@OnlyIn(Dist.CLIENT)
final class NukeCamera {

    static float jolt;

    private NukeCamera() {
    }

    static double intensity(double n) {
        return 1.5D / (1.0D + Math.pow(n / 4.0D, 1.25D));
    }

    static void onComputeCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        jolt = 0.0F;
        Minecraft mc = Minecraft.getInstance();
        if (NukeClient.isEmpty() || mc.level == null || !StaClientConfig.cameraShake() || mc.isPaused()) {
            return;
        }
        float screen = mc.options.screenEffectScale().get().floatValue();
        if (screen <= 0.01F) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        double now = NukeClient.frameTime((float) event.getPartialTick());
        double pitch = 0.0D;
        double yaw = 0.0D;
        double roll = 0.0D;
        for (NukeClient.Blast blast : NukeClient.blasts()) {
            double age = blast.age(now);
            double distance = camera.distanceTo(blast.pos);
            double strength = intensity(NukeAudio.nearness(blast, camera));
            if (strength < 0.01D) {
                continue;
            }
            double seed = blast.seed * 13.0D;
            double seismic = age - distance / NukeScale.SEISMIC_SPEED;
            double hit = age - NukeScale.shockArrival(blast.power, distance);
            if (seismic > 0.0D && hit < 0.0D) {
                double grow = Math.min(1.0D, seismic / Math.max(0.4D, -hit + seismic));
                double amp = 0.55D * strength * grow;
                pitch += amp * noise(age * 7.0D, seed);
                yaw += amp * noise(age * 6.0D, seed + 3.1D);
                roll += amp * 0.6D * noise(age * 5.0D, seed + 7.3D);
            }
            if (hit >= 0.0D) {
                double kick = hit < 0.04D ? hit / 0.04D : Math.exp(-(hit - 0.04D) / 0.12D);
                Vec3 away = camera.subtract(blast.pos).normalize();
                float yRot = event.getYaw() * Mth.DEG_TO_RAD;
                double side = -away.x * Math.cos(yRot) - away.z * Math.sin(yRot);
                pitch -= 9.0D * strength * kick;
                yaw += 6.0D * strength * kick * side;
                roll += 5.0D * strength * kick * side;
                jolt = (float) Math.max(jolt, Math.min(1.0D, strength * kick));
                double violent = 3.6D * strength * Math.exp(-hit / 1.1D) * Math.min(1.0D, hit / 0.03D);
                pitch += violent * (noise(hit * 19.0D, seed + 11.0D) + 0.5D * noise(hit * 41.0D, seed + 2.0D));
                yaw += violent * (noise(hit * 17.0D, seed + 23.0D) + 0.5D * noise(hit * 37.0D, seed + 5.0D));
                roll += violent * 0.8D * noise(hit * 13.0D, seed + 31.0D);
                double tremble = 0.7D * strength * Math.exp(-hit / 9.0D) * (0.7D + 0.3D * noise(hit * 0.5D, seed + 41.0D));
                pitch += tremble * noise(hit * 4.3D, seed + 47.0D);
                yaw += tremble * noise(hit * 3.7D, seed + 53.0D);
                roll += tremble * 0.5D * noise(hit * 2.9D, seed + 59.0D);
                jolt = (float) Math.max(jolt, Math.min(1.0D, violent / 5.0D));
            }
        }
        jolt *= screen;
        event.setPitch(event.getPitch() + (float) Mth.clamp(pitch * screen, -16.0D, 16.0D));
        event.setYaw(event.getYaw() + (float) Mth.clamp(yaw * screen, -16.0D, 16.0D));
        event.setRoll(event.getRoll() + (float) Mth.clamp(roll * screen, -12.0D, 12.0D));
    }

    static void onComputeFov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (NukeClient.isEmpty() || mc.level == null || !StaClientConfig.cameraShake() || mc.isPaused()) {
            return;
        }
        float scale = Math.min(mc.options.fovEffectScale().get().floatValue(),
                mc.options.screenEffectScale().get().floatValue());
        if (scale <= 0.01F) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        double now = NukeClient.frameTime((float) event.getPartialTick());
        double delta = 0.0D;
        for (NukeClient.Blast blast : NukeClient.blasts()) {
            double hit = blast.age(now) - NukeScale.shockArrival(blast.power, camera.distanceTo(blast.pos));
            if (hit < 0.0D || hit > 3.0D) {
                continue;
            }
            double strength = intensity(NukeAudio.nearness(blast, camera));
            double punch = hit < 0.06D ? -hit / 0.06D : -Math.exp(-(hit - 0.06D) / 0.35D) * Math.cos((hit - 0.06D) * 7.0D);
            delta += 9.0D * strength * punch;
        }
        if (Math.abs(delta) > 0.01D) {
            event.setFOV(event.getFOV() + Mth.clamp(delta * scale, -14.0D, 8.0D));
        }
    }

    private static double noise(double x, double seed) {
        double i = Math.floor(x);
        double f = x - i;
        double u = f * f * (3.0D - 2.0D * f);
        return Mth.lerp(u, lattice(i, seed), lattice(i + 1.0D, seed));
    }

    private static double lattice(double i, double seed) {
        double h = Math.sin(i * 127.1D + seed * 311.7D) * 43758.5453D;
        return (h - Math.floor(h)) * 2.0D - 1.0D;
    }
}
