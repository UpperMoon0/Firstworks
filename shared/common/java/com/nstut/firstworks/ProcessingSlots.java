package com.nstut.firstworks;

abstract class ProcessingSlots<S> {
    S input;
    S output;
    String activeRecipe = "";

    // Server recipe managers replace recipe objects during reload. Track their stable IDs instead.
    boolean changedRecipe(ManualRecipe recipe) {
        String next = recipe == null ? "" : java.util.Objects.toString(recipe.recipeId, "");
        boolean changed = !activeRecipe.equals(next);
        activeRecipe = next;
        return changed;
    }

    ProcessingSlots(S empty) {
        input = output = empty;
    }

    void cue(StationCue cue) {}

    boolean event(String action, boolean starting, String id, S input, S result, S catalyst) { return false; }

    S decorate(S stack, StackPatch components) {
        if (components != null) throw new UnsupportedOperationException("Stack patch adapter required");
        return stack;
    }

    S result(ManualRecipe recipe, int amount) {
        return decorate(create(recipe.result, amount), recipe.components);
    }

    abstract int count(S stack);
    abstract int limit(S stack);
    abstract S copy(S stack, int count);
    abstract String id(S stack);
    abstract boolean same(S a, S b);
    abstract S create(String item, int count);
    abstract void consume(S stack, int count);
}
