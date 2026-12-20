package com.nstut.firstworks;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;

/** Resolve tags at match time, including inside nested alternatives and exclusions. */
final class ProcessIngredient {
    final String first;
    final boolean dynamic;
    private final List<ProcessIngredient> children = new ArrayList<>();
    private final String operation;
    private JsonObject required;
    boolean strict;
    StackPatch patch;
    private JsonObject nativeJson;
    NativeIngredient nativeIngredient;

    void bind(java.util.function.Function<JsonObject, StackPatch> decode,
              java.util.function.Function<JsonObject, NativeIngredient> loader) {
        if (nativeJson != null) nativeIngredient = loader.apply(nativeJson);
        if (required != null) patch = decode.apply(required);
        for (ProcessIngredient child : children) child.bind(decode, loader);
    }

    ProcessIngredient(JsonElement value) {
        if (value == null) throw new JsonParseException("Missing ingredient");
        if (value.isJsonPrimitive()) {
            String id = value.getAsString();
            JsonObject leaf = new JsonObject();
            leaf.addProperty(id.startsWith("#") ? "tag" : "item", id.startsWith("#") ? id.substring(1) : id);
            value = leaf;
        }
        JsonObject object = value.isJsonObject() ? value.getAsJsonObject() : null;
        if (object != null && !object.has("type") && !object.has("neoforge:ingredient_type")) {
            if (object.has("tag") == object.has("item") || object.entrySet().size() != 1)
                throw new JsonParseException("Expected one item or tag");
            dynamic = object.has("tag");
            operation = dynamic ? "tag" : "item";
            first = ProcessSpec.id(object, operation);
            return;
        }
        dynamic = true;
        if (object == null) {
            operation = "any";
            for (JsonElement child : value.getAsJsonArray()) children.add(new ProcessIngredient(child));
        } else {
            String type = object.get(object.has("type") ? "type" : "neoforge:ingredient_type").getAsString();
            if (!type.matches("(neoforge|forge):(intersection|compound|difference|components)")) {
                if (!type.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")) throw new JsonParseException("Invalid ingredient type");
                operation = "native";
                nativeJson = object;
                first = type;
                return;
            }
            operation = type.substring(type.indexOf(':') + 1);
            if (operation.equals("components")) {
                required = object.get("components").getAsJsonObject();
                strict = object.has("strict") && object.get("strict").getAsBoolean();
                children.add(new ProcessIngredient(object.get("items")));
            } else if (operation.equals("difference")) {
                children.add(new ProcessIngredient(object.get("base")));
                children.add(new ProcessIngredient(object.get("subtracted")));
            } else {
                for (JsonElement child : object.getAsJsonArray("children")) children.add(new ProcessIngredient(child));
            }
        }
        if (children.isEmpty()) throw new JsonParseException("Empty ingredient");
        first = children.get(0).first;
    }

    boolean checksStackData() {
        if (operation.equals("native") || operation.equals("components")) return true;
        for (ProcessIngredient child : children) if (child.checksStackData()) return true;
        return false;
    }

    // Exclusions must be tested on the finished stack. A name alone cannot
    // distinguish plain and annotated variants of the same registry item.
    boolean candidate(String item, BiPredicate<String, String> tags) {
        if (operation.equals("difference") || operation.equals("components"))
            return children.get(0).candidate(item, tags);
        if (operation.equals("any") || operation.equals("compound"))
            return children.stream().anyMatch(child -> child.candidate(item, tags));
        if (operation.equals("intersection"))
            return children.stream().allMatch(child -> child.candidate(item, tags));
        return matches(item, tags);
    }

    <S> List<S> previews(String item, BiPredicate<String, String> tags, S plain,
                         java.util.function.Function<NativeIngredient, List<S>> examples,
                         java.util.function.BiFunction<S, StackPatch, S> apply,
                         BiPredicate<S, ProcessIngredient> test) {
        List<S> results = new ArrayList<>();
        if (!candidate(item, tags)) return results;
        expand(item, tags, plain, examples, apply, results);
        results.removeIf(stack -> !matches(item, tags, part -> test.test(stack, part)));
        return results;
    }

    private <S> void expand(String item, BiPredicate<String, String> tags, S seed,
                            java.util.function.Function<NativeIngredient, List<S>> examples,
                            java.util.function.BiFunction<S, StackPatch, S> apply, List<S> results) {
        switch (operation) {
            case "native": results.addAll(examples.apply(nativeIngredient)); break;
            case "components":
                List<S> bases = new ArrayList<>();
                children.get(0).expand(item, tags, seed, examples, apply, bases);
                for (S base : bases) results.add(apply.apply(base, patch));
                break;
            case "difference": children.get(0).expand(item, tags, seed, examples, apply, results); break;
            case "intersection":
                List<S> current = java.util.Collections.singletonList(seed);
                for (ProcessIngredient child : children) {
                    List<S> next = new ArrayList<>();
                    for (S base : current) child.expand(item, tags, base, examples, apply, next);
                    current = next;
                }
                results.addAll(current);
                break;
            case "any": case "compound":
                for (ProcessIngredient child : children)
                    if (child.candidate(item, tags)) child.expand(item, tags, seed, examples, apply, results);
                break;
            default: results.add(seed);
        }
    }

    boolean matches(String item, BiPredicate<String, String> tags) {
        return matches(item, tags, null);
    }

    boolean matches(String item, BiPredicate<String, String> tags, java.util.function.Predicate<ProcessIngredient> test) {
        switch (operation) {
            case "native": return nativeIngredient != null && (test == null ? nativeIngredient.candidate(item) : test.test(this));
            case "components": return children.get(0).matches(item, tags, test) && (test == null || test.test(this));
            case "item": return first.equals(item);
            case "tag": return tags.test(first, item);
            case "difference": return children.get(0).matches(item, tags, test) && !children.get(1).matches(item, tags, test);
            case "intersection":
                for (ProcessIngredient child : children) if (!child.matches(item, tags, test)) return false;
                return true;
            default:
                for (ProcessIngredient child : children) if (child.matches(item, tags, test)) return true;
                return false;
        }
    }
}
