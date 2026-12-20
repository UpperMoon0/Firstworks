package com.nstut.firstworks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;

/** The two halves share a pivot on the anvil face. Only their dimensions need synchronization. */
final class ForgeShape {
    static final ForgeShape BILLET = new ForgeShape(new JsonObject());
    private final float length, width, height;

    ForgeShape(JsonObject visual) {
        String profile = visual.has("initial_profile") ? visual.get("initial_profile").getAsString() : "billet";
        if (!"plate".equals(profile) && !"billet".equals(profile)) throw new JsonParseException("Invalid initial profile");
        length = read(visual, "length", .32F, .05F, .6F);
        width = read(visual, "width", .16F, .05F, .4F);
        height = read(visual, "height", .12F, .02F, .3F) * ("plate".equals(profile) ? .5F : 1);
    }

    private static float read(JsonObject data, String key, float fallback, float min, float max) {
        float value = data.has(key) ? data.get(key).getAsFloat() : fallback;
        if (!(value >= min && value <= max)) throw new JsonParseException("Invalid workpiece " + key);
        return value;
    }

    int pack(String[] actions, int progress) {
        float l = length, w = width, h = height;
        int bend = 0;
        for (int i = 0; i < Math.min(progress, actions.length); i++) {
            switch (actions[i]) {
                case "flatten": h *= .75F; w *= 1.2F; break;
                case "draw": l *= 1.2F; w *= .9F; break;
                case "bend": bend = Math.min(60, bend + 25); break;
            }
        }
        // Three unsigned dimensions in 1/400 blocks and one angle in degrees.
        return Math.round(400 * Math.min(.6F, l)) | Math.max(1, Math.round(400 * Math.min(.45F, w))) << 8
                | Math.round(400 * Math.max(.025F, h)) << 16 | bend << 24;
    }

    static StationView.Part[] parts(int packed, float facing, boolean hot) {
        float half = (packed & 255) / 800F;
        float width = (packed >>> 8 & 255) / 400F;
        float height = (packed >>> 16 & 255) / 400F;
        StationView.Part[] result = new StationView.Part[2];
        for (int i = 0; i < 2; i++)
            result[i] = new StationView.Part("forge_billet", .5F, 10.62F / 16F, .5F, facing - 90,
                    i == 0 ? 0 : packed >>> 24, hot, height * 2, half, i == 0 ? -half / 2 : half / 2, width);
        return result;
    }
}
