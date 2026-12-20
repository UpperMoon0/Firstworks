package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

final class CoolingRule {
    String id;
    final List<String> items = new ArrayList<>(), tags = new ArrayList<>();
    final String medium, result, marker, excluded;
    final double minimum, completion;
    final int count, amount, priority, stackLimit;
    final boolean locked, preserve;

    final JsonObject components;

    CoolingRule(JsonObject data) {
        this(data, false);
    }

    CoolingRule(JsonObject data, boolean nativeComponents) {
        JsonElement ingredient = data.get("ingredient");
        if (ingredient.isJsonArray()) for (JsonElement member : ingredient.getAsJsonArray()) add(member);
        else add(ingredient);
        medium = data.get("medium").getAsString();
        minimum = data.get("minimum_entry_temperature").getAsDouble();
        completion = data.get("completion_temperature").getAsDouble();
        count = ProcessSpec.number(data, "input_count", 1, 64);
        priority = data.has("priority") ? data.get("priority").getAsBigDecimal().intValueExact() : 0;
        marker = data.has("marker") ? data.get("marker").getAsString() : null;
        excluded = data.has("excluded_marker") ? data.get("excluded_marker").getAsString() : null;
        locked = data.has("block_reheating") && data.get("block_reheating").getAsBoolean();
        preserve = data.has("preserve_forge_progress") && data.get("preserve_forge_progress").getAsBoolean();
        JsonObject output = data.getAsJsonObject("result");
        result = output == null ? null : ProcessSpec.id(output, "id");
        amount = output == null ? count : ProcessSpec.number(output, "count", 1, 64);
        components = output == null ? null : output.getAsJsonObject("components");
        if (!nativeComponents && components != null && components.entrySet().stream().anyMatch(e -> !e.getKey().equals("minecraft:max_stack_size")))
            throw new JsonParseException("Unsupported cooling result component");
        stackLimit = components == null || !components.has("minecraft:max_stack_size") ? 0 : ProcessSpec.number(components, "minecraft:max_stack_size", 64, 99);
        if (items.isEmpty() && tags.isEmpty() || medium.trim().isEmpty()
                || !Double.isFinite(minimum) || !Double.isFinite(completion)
                || minimum <= completion || minimum > 5000 || completion < 20)
            throw new JsonParseException("Invalid cooling treatment");
    }

    private void add(JsonElement entry) {
        JsonObject ingredient = entry.getAsJsonObject();
        if (ingredient.has("item") == ingredient.has("tag")) throw new JsonParseException("Expected one item or tag");
        if (ingredient.has("tag")) tags.add(ProcessSpec.id(ingredient, "tag"));
        else items.add(ProcessSpec.id(ingredient, "item"));
    }

    boolean accepts(String item, BiPredicate<String, String> matchesTag) {
        if (items.contains(item)) return true;
        for (String tag : tags) if (matchesTag.test(tag, item)) return true;
        return false;
    }

    int resultCount(int size, String currentMarker) {
        if (size <= 0 || size % count != 0 || excluded != null && excluded.equals(currentMarker)) return 0;
        long total = (long) amount * (size / count);
        return total > Integer.MAX_VALUE ? 0 : (int) total;
    }

    static final class State {
        String medium = "", recipe = "";
        double completion;
        boolean finished;

        // Choose once on entry. Completion always checks the original ID, even after a reload.
        CoolingRule advance(Iterable<CoolingRule> rules, CoolingProfiles.Profile contact, double entry, double degrees,
                            Predicate<CoolingRule> valid) {
            if (finished) return null;
            if (recipe.isEmpty() && entry > 20 && !medium.equals(contact.id)) {
                medium = contact.id;
                CoolingRule best = null;
                for (CoolingRule rule : rules) {
                    if (!medium.equals(rule.medium) || entry < rule.minimum || rule.completion < contact.endpoint
                            || !valid.test(rule)) continue;
                    if (best == null || rule.priority > best.priority
                            || rule.priority == best.priority && rule.id.compareTo(best.id) < 0) best = rule;
                }
                if (best != null) {
                    recipe = best.id;
                    completion = best.completion;
                }
            }
            if (!recipe.isEmpty() && degrees <= completion) {
                finished = true;
                for (CoolingRule rule : rules)
                    if (rule.id.equals(recipe) && rule.medium.equals(medium) && valid.test(rule)) return rule;
            }
            return null;
        }
    }
}
