package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import java.util.logging.Logger;

final class AnimalProfiles {
    static final String PATH = "firstworks/animal_materials";
    private static final Gson GSON = new Gson();
    private static final Logger LOG = Logger.getLogger("firstworks");
    static volatile AnimalProfiles active = new AnimalProfiles();
    private final Map<String, Profile> profiles = new HashMap<>();

    interface Source { Reader open() throws IOException; }

    void read(String name, Source source) {
        try (Reader reader = source.open()) {
            JsonObject json = GSON.fromJson(reader, JsonObject.class);
            String id = json.get("entity").getAsString();
            if (!id.contains(":")) id = "minecraft:" + id;
            if (!id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException(id);
            profiles.put(id, new Profile(json));
        } catch (RuntimeException | IOException e) {
            LOG.warning("Ignoring animal profile " + name + " due to " + e);
        }
    }

    private static final Profile EMPTY = new Profile(new JsonObject());
    Profile get(String id) { return profiles.getOrDefault(id, EMPTY); }

    static final class Profile {
        final Range hide, bones;

        Profile(JsonObject json) {
            hide = json.has("hide") ? new Range(json.getAsJsonObject("hide")) : null;
            bones = json.has("bones") ? new Range(json.getAsJsonObject("bones")) : null;
        }
    }

    static final class Range {
        final int min, max, bonus;

        Range(JsonObject json) {
            min = value(json, "min");
            max = value(json, "max");
            bonus = json.has("looting_bonus") ? value(json, "looting_bonus") : 1;
            if (max < min) throw new IllegalArgumentException("max < min");
        }

        private static int value(JsonObject json, String key) {
            if (!json.has(key) || !json.getAsJsonPrimitive(key).isNumber())
                throw new IllegalArgumentException(key);
            int value = json.get(key).getAsBigDecimal().intValueExact();
            if (value < 0) throw new IllegalArgumentException(key);
            return value;
        }

        int roll(IntUnaryOperator next, int looting) {
            long base = min + (max > min ? next.applyAsInt((int) Math.min(Integer.MAX_VALUE, (long) max - min + 1)) : 0L);
            long extra = (long) Math.max(0, looting) * bonus;
            if (extra > 0) base += next.applyAsInt((int) Math.min(Integer.MAX_VALUE, extra + 1));
            return (int) Math.min(Integer.MAX_VALUE, base);
        }
    }
}
