package net.multyfora.sta.radiation.client;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.multyfora.sta.SplittheAtom;
import net.multyfora.sta.radiation.MedicalMotion;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

public final class MedicalClips {

    private static final Map<MedicalMotion, Clip> CLIPS = new EnumMap<>(MedicalMotion.class);
    private static final Clip EMPTY = new Clip(new Track(new float[0][]), new Track(new float[0][]), Map.of(),
            new Track(new float[0][]), new Track(new float[0][]), new Track(new float[0][]), new float[7], Map.of());

    private MedicalClips() {
    }

    public static void register(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new Loader());
    }

    public static Clip get(MedicalMotion motion) {
        return CLIPS.getOrDefault(motion, EMPTY);
    }

    public record Clip(Track main, Track off, Map<String, Track> tracks, Track thirdMain, Track thirdOff,
            Track head, float[] grip, Map<String, float[]> attach) {

        public float value(String name, float t) {
            Track track = tracks.get(name);
            return track == null ? 0.0F : track.sample(t, 0);
        }

        public boolean has(String name) {
            return tracks.containsKey(name);
        }
    }

    public static final class Track {

        private final float[][] keys;
        private final boolean[] holds;

        Track(float[][] keys) {
            this(keys, new boolean[keys.length]);
        }

        Track(float[][] keys, boolean[] holds) {
            this.keys = keys;
            this.holds = holds;
        }

        public boolean empty() {
            return keys.length == 0;
        }

        public int width() {
            return keys.length == 0 ? 0 : keys[0].length - 1;
        }

        public float sample(float t, int channel) {
            int n = keys.length;
            if (n == 0) {
                return 0.0F;
            }
            int c = channel + 1;
            if (n == 1 || t <= keys[0][0]) {
                return keys[0][c];
            }
            if (t >= keys[n - 1][0]) {
                return keys[n - 1][c];
            }
            int i = 0;
            while (i < n - 2 && t >= keys[i + 1][0]) {
                i++;
            }
            float t0 = keys[i][0];
            float t1 = keys[i + 1][0];
            float h = t1 - t0;
            if (h <= 1.0E-4F) {
                return keys[i + 1][c];
            }
            float u = (t - t0) / h;
            float p0 = keys[i][c];
            float p1 = keys[i + 1][c];
            float m0 = tangent(i, c) * h;
            float m1 = tangent(i + 1, c) * h;
            float u2 = u * u;
            float u3 = u2 * u;
            return (2.0F * u3 - 3.0F * u2 + 1.0F) * p0 + (u3 - 2.0F * u2 + u) * m0 + (-2.0F * u3 + 3.0F * u2) * p1
                    + (u3 - u2) * m1;
        }

        public void sample(float t, float[] out) {
            for (int c = 0; c < out.length && c < width(); c++) {
                out[c] = sample(t, c);
            }
        }

        private float tangent(int i, int c) {
            int n = keys.length;
            if (i == 0 || i == n - 1 || holds[i]) {
                return 0.0F;
            }
            float dt = keys[i + 1][0] - keys[i - 1][0];
            if (dt <= 1.0E-4F) {
                return 0.0F;
            }
            float prev = keys[i][c] - keys[i - 1][c];
            float next = keys[i + 1][c] - keys[i][c];
            if (prev * next <= 0.0F) {
                return 0.0F;
            }
            return (keys[i + 1][c] - keys[i - 1][c]) / dt;
        }
    }

    private static Track track(JsonElement element, int width) {
        if (element == null || !element.isJsonArray()) {
            return new Track(new float[0][]);
        }
        JsonArray rows = element.getAsJsonArray();
        float[][] keys = new float[rows.size()][];
        boolean[] holds = new boolean[rows.size()];
        for (int i = 0; i < rows.size(); i++) {
            JsonArray row = rows.get(i).getAsJsonArray();
            keys[i] = new float[width + 1];
            for (int c = 0; c <= width && c < row.size(); c++) {
                keys[i][c] = row.get(c).getAsFloat();
            }
            holds[i] = row.size() > width + 1 && row.get(width + 1).getAsFloat() != 0.0F;
        }
        return new Track(keys, holds);
    }

    private static float[] grip(JsonElement element) {
        float[] out = {0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 1.0F};
        if (element != null && element.isJsonArray()) {
            JsonArray row = element.getAsJsonArray();
            for (int i = 0; i < out.length && i < row.size(); i++) {
                out[i] = row.get(i).getAsFloat();
            }
        }
        return out;
    }

    private static Clip parse(JsonObject json) {
        Map<String, Track> tracks = new HashMap<>();
        if (json.has("tracks")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("tracks").entrySet()) {
                tracks.put(entry.getKey(), track(entry.getValue(), 1));
            }
        }
        Map<String, float[]> attach = new HashMap<>();
        if (json.has("attach")) {
            for (Map.Entry<String, JsonElement> entry : json.getAsJsonObject("attach").entrySet()) {
                attach.put(entry.getKey(), grip(entry.getValue()));
            }
        }
        JsonObject third = json.has("third") ? json.getAsJsonObject("third") : new JsonObject();
        return new Clip(track(json.get("main"), 6), track(json.get("off"), 6), tracks, track(third.get("main"), 3),
                track(third.get("off"), 3), track(third.get("head"), 1), grip(json.get("grip")), attach);
    }

    private static final class Loader extends SimpleJsonResourceReloadListener {

        private Loader() {
            super(new Gson(), "medical_animations");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
            CLIPS.clear();
            for (MedicalMotion motion : MedicalMotion.values()) {
                JsonElement json = files.get(ResourceLocation.fromNamespaceAndPath(SplittheAtom.MODID, motion.id()));
                if (json != null && json.isJsonObject()) {
                    try {
                        CLIPS.put(motion, parse(json.getAsJsonObject()));
                    } catch (RuntimeException e) {
                        SplittheAtom.LOGGER.error("Bad medical animation {}", motion.id(), e);
                    }
                }
            }
        }
    }
}
