package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.logging.Logger;

final class CoolingProfiles {
    static final String PATH = "firstworks/cooling_profiles";
    static final String AIR = "air", SNOW = "firstworks:snow", ICE = "firstworks:ice", WATER = "minecraft:water";
    private static final Gson GSON = new Gson();
    private static final Profile DEFAULT_AIR = new Profile("firstworks:air", AIR, 1, 20, 0);
    private static final Profile DEFAULT_WATER = new Profile("firstworks:water", WATER, 10, 20, 0);
    private static final Profile DEFAULT_ICE = new Profile(ICE, ICE, 10, 20, 0);
    private static final Profile DEFAULT_SNOW = new Profile(SNOW, SNOW, 10, 20, 0);
    static volatile CoolingProfiles active = new CoolingProfiles();
    private final List<Profile> rules = new ArrayList<>();

    static final class Profile {
        final String id, medium;
        final double multiplier, endpoint;
        final int priority;

        Profile(String id, String medium, double multiplier, double endpoint, int priority) {
            if (!medium.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+") || !Double.isFinite(multiplier)
                    || multiplier < .01 || multiplier > 100 || !Double.isFinite(endpoint)
                    || endpoint < 20 || endpoint > 5000) throw new IllegalArgumentException(id);
            this.id = id;
            this.medium = medium;
            this.multiplier = multiplier;
            this.endpoint = endpoint;
            this.priority = priority;
        }

        double cool(double previous, double biome, int maximum) {
            return cool(previous, biome, maximum, 3600);
        }

        double cool(double previous, double biome, int maximum, int capacity) {
            double rate = multiplier * (medium.equals(AIR) ? Exposure.multiplier(false, biome) : 1);
            return Math.min(previous, Math.max(endpoint, Exposure.cool(previous, rate, maximum, capacity)));
        }
    }

    // ResourceManager.listResources returns physical resource paths. Recipes refer to
    // the logical IDs that the reference SimpleJsonResourceReloadListener exposes.
    static String profileId(String name) {
        if (!name.endsWith(".json")) return name;
        int colon = name.indexOf(':');
        String namespace = colon < 0 ? "firstworks" : name.substring(0, colon);
        String path = name.substring(colon + 1, name.length() - 5);
        if (path.startsWith(PATH + "/")) path = path.substring(PATH.length() + 1);
        return namespace + ":" + path;
    }

    void read(String name, ProfileSource source) {
        try (Reader reader = source.open()) {
            JsonObject json = GSON.fromJson(reader, JsonObject.class);
            if (!json.getAsJsonPrimitive("medium").isString() || !json.getAsJsonPrimitive("multiplier").isNumber()
                    || json.has("endpoint") && !json.getAsJsonPrimitive("endpoint").isNumber()
                    || json.has("priority") && !json.getAsJsonPrimitive("priority").isNumber())
                throw new IllegalArgumentException(name);
            rules.add(new Profile(profileId(name), json.get("medium").getAsString(), json.get("multiplier").getAsDouble(),
                    json.has("endpoint") ? json.get("endpoint").getAsDouble() : 20,
                    json.has("priority") ? json.get("priority").getAsBigDecimal().intValueExact() : 0));
            rules.sort(Comparator.comparingInt((Profile rule) -> rule.priority).reversed().thenComparing(rule -> rule.id));
        } catch (RuntimeException | IOException e) {
            Logger.getLogger("firstworks").warning("Ignoring cooling profile " + name + " due to " + e);
        }
    }

    Profile medium(String medium) {
        for (Profile rule : rules) if (rule.medium.equals(medium)) return rule;
        if (ICE.equals(medium)) return DEFAULT_ICE;
        if (SNOW.equals(medium)) return DEFAULT_SNOW;
        return WATER.equals(medium) ? DEFAULT_WATER : DEFAULT_AIR;
    }

    Profile fluid(boolean lava, boolean water, Predicate<String> matches) {
        if (!lava) {
            for (Profile rule : rules) {
                if (!AIR.equals(rule.medium) && !ICE.equals(rule.medium) && !SNOW.equals(rule.medium)
                        && matches.test(rule.medium)) return rule;
            }
            if (water) return DEFAULT_WATER;
        }
        return medium(AIR);
    }
}
