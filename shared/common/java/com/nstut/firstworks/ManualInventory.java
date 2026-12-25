package com.nstut.firstworks;

import java.util.function.Consumer;

abstract class ManualInventory<S> extends ProcessingSlots<S> {
    final S empty;
    S catalyst;
    boolean acceptsCatalyst(String item) { return false; }
    ManualRecipe active(String station, String item, int available) {
        ManualRecipe recipe = select(station, item, available);
        return recipe != null && recipe.acceptsCatalyst(count(catalyst) == 0 ? "" : id(catalyst), count(catalyst))
                ? recipe : null;
    }
    ManualRecipe smallest(String station, S stack) { return offered(station, stack); }
    // Querns and brick molds can accumulate a recipe batch across multiple stacks.
    int selectionLimit(String station, S stack) {
        return station.equals("pottery_wheel") ? limit(stack) : 64;
    }
    ManualRecipe offered(String station, S stack) { return select(station, id(stack), selectionLimit(station, stack)); }
    int inputLimit(String station, S stack) {
        ManualRecipe recipe = offered(station, stack);
        if (recipe == null) return 0;
        if (station.equals("pottery_wheel")) return limit(stack);
        if (station.equals("mortar_and_pestle")) return Math.min(limit(stack), recipe.required);
        return Math.min(64, recipe.required);
    }

    ManualRecipe readyRecipe(String station) {
        if (count(input) == 0) return null;
        // The quern and mold choose one recipe before checking the batch size.
        if (station.equals("quern") || station.equals("brick_mold")) {
            ManualRecipe selected = offered(station, input);
            return selected != null && count(input) >= selected.required ? selected : null;
        }
        return active(station, id(input), count(input));
    }

    private String wheelRecipe() {
        ManualRecipe recipe = count(input) == 0 ? null : active("pottery_wheel", id(input), count(input));
        return recipe == null ? null : recipe.recipeId;
    }

    void coolWheel(java.util.function.UnaryOperator<S> cool) {
        boolean processing = progress > 0 || cancelled;
        String before = processing ? wheelRecipe() : null;
        input = cool.apply(input);
        catalyst = cool.apply(catalyst);
        output = cool.apply(output);
        if (processing && !java.util.Objects.equals(before, wheelRecipe())) {
            progress = 0;
            cancelled = false;
        }
    }

    boolean prefersCatalyst(S held) {
        ManualRecipe recipe = offered("pottery_wheel", held);
        return recipe != null && count(input) >= recipe.required && count(catalyst) < recipe.catalystCount
                && recipe.catalyst != null && recipe.acceptsCatalyst(id(held), recipe.catalystCount);
    }

    boolean offeredCatalyst(S stack) { return acceptsCatalyst(id(stack)); }

    int progress;
    // Runner travel survives collection and the progress reset at the end of a batch.
    int rotationSteps;
    boolean cancelled;
    private long lastWork = Long.MIN_VALUE;
    private long lastCrush = Long.MIN_VALUE;

    boolean grinding(long now) {
        return progress > 0 && lastWork != Long.MIN_VALUE && lastWork != lastCrush
                && now >= lastWork && now - lastWork <= 1;
    }

    ManualInventory(S empty) {
        super(empty);
        this.empty = catalyst = empty;
    }

    ManualRecipe select(String station, String item, int count) {
        return ManualRecipe.select(station, item, count);
    }

    <T> T mortarHint(Action action, java.util.function.BiFunction<String, Object[], T> text) {
        Object[] none = {};
        if (count(output) > 0) return text.apply("hint.firstworks.collect", none);
        if (count(input) == 0) return null;
        ManualRecipe recipe = active("mortar_and_pestle", id(input), count(input));
        if (recipe == null) recipe = smallest("mortar_and_pestle", input);
        if (recipe == null) return text.apply("hint.firstworks.unsupported", none);
        if (count(input) < recipe.required)
            return text.apply("hint.firstworks.input_count", new Object[]{count(input), recipe.required});
        if (cancelled) return text.apply("hint.firstworks.cancelled", none);
        Action required = recipe.crushing(progress) ? Action.CRUSH : Action.GRIND;
        String name = required == Action.CRUSH ? "crush" : "grind";
        if (action != required)
            return text.apply("hint.firstworks.mortar.requires", new Object[]{text.apply("action.firstworks." + name, none)});
        return text.apply("hint.firstworks.mortar." + name, none);
    }

    enum Action { NONE, CRUSH, GRIND, LOAD_ONE, LOAD_TWO, LOAD_THREE }

    static Action action(String station, boolean top, double x, double z) {
        if (!top || !"pottery_wheel".equals(station)) return action(top, x, z);
        double dx = x - .5, dz = z - .5;
        double radiusSq = dx * dx + dz * dz;
        return radiusSq <= .18 * .18 ? Action.LOAD_ONE
                : radiusSq <= .36 * .36 ? Action.LOAD_TWO : Action.LOAD_THREE;
    }

    static Action action(boolean top, double x, double z) {
        if (!top) return Action.NONE;
        x -= 0.5;
        z -= 0.5;
        return x * x + z * z <= 0.13 * 0.13 ? Action.CRUSH : Action.GRIND;
    }

    /** Loading a carried payload never triggers a shaping gesture or splits a forged batch. */
    boolean insertCarriedWheel(S held) {
        int amount = count(held);
        if (amount <= 0 || count(output) > 0) return false;
        int capacity = inputLimit("pottery_wheel", held);
        boolean permitsCatalyst = offeredCatalyst(held) && (count(catalyst) == 0 || same(catalyst, held))
                && count(catalyst) + amount <= limit(held);
        if (count(input) + amount <= capacity && (count(input) == 0 || same(input, held))
                && !(permitsCatalyst && count(input) > 0 && prefersCatalyst(held))) {
            input = copy(held, count(input) + amount);
        } else if (permitsCatalyst) catalyst = copy(held, count(catalyst) + amount);
        else return false;
        consume(held, amount);
        progress = 0;
        cancelled = false;
        return true;
    }

    boolean interact(String station, S held, boolean creative, boolean sneak, Action action, long time, Consumer<S> give) {
        return interactChecked(station, held, creative, sneak, action, time, stack -> {
            give.accept(stack);
            return true;
        });
    }

    boolean interactChecked(String station, S held, boolean creative, boolean sneak, Action action, long time,
                            java.util.function.Predicate<S> collect) {
        return interactAmountChecked(station, held, creative, sneak, action, time, stack -> {
            int available = count(stack);
            return collect.test(stack) ? available : 0;
        });
    }

    /** Amount-based collection preserves the uncollected tail of a hot stack. */
    boolean interactAmountChecked(String station, S held, boolean creative, boolean sneak, Action action, long time,
                                  java.util.function.ToIntFunction<S> collect) {
        boolean bare = count(held) == 0;
        if (count(output) > 0 || (bare && sneak && (count(input) > 0 || count(catalyst) > 0))) {
            if (!bare && !station.equals("pottery_wheel") && !station.equals("quern")) return false;
            boolean resultTaken = count(output) > 0;
            boolean catalystTaken = !resultTaken && count(catalyst) > 0;
            S source = resultTaken ? output : catalystTaken ? catalyst : input;
            int available = count(source);
            int taken = collect.applyAsInt(source);
            if (taken <= 0 || taken > available) return false;
            if (taken == available) {
                if (resultTaken) output = empty;
                else if (catalystTaken) catalyst = empty;
                else input = empty;
            } else consume(source, taken);
            progress = 0;
            cancelled = false;
            if (station.equals("brick_mold")) cue(resultTaken ? StationCue.MOLD_TAKE : StationCue.WITHDRAW);
            if (station.equals("mortar_and_pestle")) cue(resultTaken ? StationCue.MORTAR_TAKE : StationCue.WITHDRAW);
            return true;
        }
        ManualRecipe recipe = readyRecipe(station);
        if (changedRecipe(recipe)) {
            progress = 0;
            cancelled = false;
            lastWork = lastCrush = Long.MIN_VALUE;
        }
        if (station.equals("mortar_and_pestle") && (bare ? cancelled : progress > 0)) return false;
        if (!bare && !(station.equals("brick_mold") && recipe != null)) {
            int offered = 1;
            boolean batchLoad = false;
            if (sneak && count(input) == 0 && station.equals("pottery_wheel")) {
                int batch = action == Action.LOAD_THREE ? 3 : action == Action.LOAD_TWO ? 2 : 1;
                if (creative || count(held) >= batch) {
                    offered = batch;
                    batchLoad = action == Action.LOAD_ONE || action == Action.LOAD_TWO || action == Action.LOAD_THREE;
                }
            }
            int capacity = inputLimit(station, held);
            boolean canAddCatalyst = station.equals("pottery_wheel") && offeredCatalyst(held)
                    && (count(catalyst) == 0 || same(catalyst, held)) && count(catalyst) < limit(held);
            if (count(input) < capacity && (count(input) == 0 || same(input, held))
                    && !(canAddCatalyst && count(input) > 0 && prefersCatalyst(held))) {
                offered = Math.min(offered, capacity - count(input));
                input = copy(held, count(input) + offered);
                if (batchLoad) cue(offered == 3 ? StationCue.BATCH_THREE
                        : offered == 2 ? StationCue.BATCH_TWO : StationCue.BATCH_ONE);
                if (station.equals("brick_mold")) cue(StationCue.MOLD_LOAD);
                if (station.equals("mortar_and_pestle")) cue(StationCue.MORTAR_LOAD);
            } else if (canAddCatalyst) {
                offered = 1;
                catalyst = copy(held, count(catalyst) + 1);
            } else {
                // Only the wheel and quern pass non-insertable stacks to default block use.
                if (!station.equals("pottery_wheel") && !station.equals("quern")) return false;
                return interactAmountChecked(station, empty, creative, sneak, action, time, collect);
            }
            cancelled = false;
            if (!creative) consume(held, offered);
            progress = 0;
            return true;
        }
        if (recipe == null) return false;
        if (station.equals("mortar_and_pestle")) {
            boolean crush = recipe.crushing(progress);
            if (action != (crush ? Action.CRUSH : Action.GRIND) || lastWork == time) return false;
            if (crush && lastCrush != Long.MIN_VALUE && time - lastCrush < 4) return false;
            lastWork = time;
            if (crush) lastCrush = time;
        }
        String eventName = station.equals("mortar_and_pestle") ? "mortarGrinding" : station.equals("quern")
                ? "quernGrinding" : station.equals("brick_mold") ? "brickMolding" : "workshopProcessing";
        // A wheel click is an explicit retry. A mortar veto stays latched until its contents change.
        if (station.equals("pottery_wheel")) cancelled = false;
        if (progress == 0 && event(eventName, true, recipe.recipeId, copy(input, recipe.required),
                result(recipe, recipe.yieldCount), catalyst)) {
            cancelled = station.equals("mortar_and_pestle") || station.equals("pottery_wheel");
            return cancelled;
        }
        int work = station.equals("quern") ? PortSettings.active.quernManualWorkPerCrank : 1;
        if (station.equals("quern")) rotationSteps += work;
        progress += work;
        if (station.equals("quern")) cue(StationCue.CRANK);
        if (station.equals("brick_mold")) cue(StationCue.PRESS);
        if (station.equals("pottery_wheel")) cue(StationCue.SHAPE);
        if (station.equals("mortar_and_pestle")) {
            if (action == Action.CRUSH) cue(StationCue.CRUSH);
            else if (time % 10 == 0) cue(StationCue.GRIND);
        }
        if (progress >= recipe.crushes + recipe.work) {
            output = result(recipe, recipe.yieldCount);
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            S extra = copy(catalyst, count(catalyst));
            if (recipe.consumeCatalyst) consume(catalyst, recipe.catalystCount);
            if (count(catalyst) == 0) catalyst = empty;
            event(eventName, false, recipe.recipeId, consumed, output, extra);
            if (station.equals("pottery_wheel")) cue(StationCue.COMPLETE);
            if (station.equals("quern")) cue(StationCue.QUERN_DONE);
            if (count(input) == 0) input = empty;
            progress = 0;
        }
        return true;
    }
}
