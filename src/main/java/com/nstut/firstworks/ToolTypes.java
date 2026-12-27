package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Startup-only item definitions. Models, names and recipes belong to the pack. */
public final class ToolTypes {
    public static final class Tool {
        public final String id, kind;
        public final int durability;
        public final float scale;
        Tool(String id, String kind, int durability, float scale) {
            this.id = id;
            this.kind = kind;
            this.durability = durability;
            this.scale = scale;
        }
        public boolean spindle() { return kind.equals("spindle"); }
    }

    private static Map<String,Tool> configured = Collections.emptyMap();
    private ToolTypes() {}

    public static Collection<Tool> all() { return configured.values(); }
    public static boolean matches(String id, String kind) {
        Tool tool = configured.get(id);
        return tool != null && tool.kind.equals(kind);
    }
    public static List<String> animated() {
        List<String> ids = new ArrayList<>(Arrays.asList("hand_spindle", "copper_spindle", "mortar_and_pestle"));
        for (Tool t : all()) if (t.spindle()) ids.add(t.id);
        return ids;
    }

    public static void load(Path directory) {
        Path path = directory.resolve("firstworks/tools.json");
        if (Files.notExists(path)) return;
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            configured = parse(reader);
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid " + path + " (" + e.getMessage() + ")", e);
        }
    }

    static Map<String,Tool> parse(Reader reader) {
        Map<String,Tool> definitions = new LinkedHashMap<>();
        for (JsonElement entry : new JsonParser().parse(reader).getAsJsonArray()) {
            JsonObject json = entry.getAsJsonObject();
            String id = json.get("id").getAsString();
            String kind = json.get("kind").getAsString();
            for (Map.Entry<String,JsonElement> field : json.entrySet())
                if (!Arrays.asList("id","kind","durability","duration_scale").contains(field.getKey()))
                    throw new IllegalArgumentException(id + " unknown field " + field.getKey());
            if (!id.matches("[a-z][a-z0-9_]{0,62}") || !Arrays.asList("spindle","hammer","tongs").contains(kind))
                throw new IllegalArgumentException("Invalid tool id or kind " + id + " / " + kind);
            int durability = json.get("durability").getAsBigDecimal().intValueExact();
            float scale = json.has("duration_scale") ? json.get("duration_scale").getAsFloat() : 1F;
            if (durability < 2 || durability > 32767 || !(scale >= .1F && scale <= 100F)
                    || (!kind.equals("spindle") && json.has("duration_scale")))
                throw new IllegalArgumentException("Invalid durability or duration_scale for " + id);
            if (definitions.put("firstworks:" + id, new Tool(id, kind, durability, scale)) != null)
                throw new IllegalArgumentException("Duplicate tool " + id);
        }
        return Collections.unmodifiableMap(definitions);
    }
}
