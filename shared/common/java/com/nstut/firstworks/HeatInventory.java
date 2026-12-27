package com.nstut.firstworks;

import com.nstut.firstworks.content.workshop.ThermalModel;

/** Server-side default copper processing, with stack persistence supplied by the loader. */
abstract class HeatInventory<S> extends ProcessingSlots<S> {
    enum Station { KILN, CRUCIBLE_FURNACE, STONE_ANVIL }
    private final S empty;
    S mold;
    S fuel;
    int burn, boost, progress;
    boolean cancelled;
    double temperature = ThermalModel.AMBIENT;
    long lastBlow = Long.MIN_VALUE;
    long lastStrike = Long.MIN_VALUE;

    HeatInventory(S empty) {
        super(empty);
        this.empty = mold = fuel = empty;
    }

    abstract int duration(S stack);
    abstract S remainder(S stack);
    abstract void drop(S stack);
    abstract double heat(S stack, long now);
    abstract void heat(S stack, double temperature, long now);
    abstract int maximum(S stack);
    abstract void copyHeat(S source, S target, long now);
    abstract int worked(S stack);
    abstract void remember(S stack, ManualRecipe recipe, int steps);

    static double cooled(double initial, long start, long now, int maximum) {
        return cooled(initial, start, now, maximum, 3600);
    }

    static double cooled(double initial, long start, long now, int maximum, int capacity) {
        return cooled(initial, start, now, maximum, capacity, 1, ThermalModel.AMBIENT);
    }

    static double cooled(double initial, long start, long now, int maximum, int capacity, double rate, double endpoint) {
        if (!Double.isFinite(initial)) return ThermalModel.AMBIENT;
        if (!Double.isFinite(rate) || rate <= 0 || rate > 200) rate = 1;
        if (!Double.isFinite(endpoint) || endpoint < 20 || endpoint > 5000) endpoint = ThermalModel.AMBIENT;
        double temperature = Math.max(ThermalModel.AMBIENT, Math.min(maximum, initial));
        double cooled = ThermalModel.cool(temperature, now - start,
                (maximum - ThermalModel.AMBIENT) / validCapacity(capacity) * rate);
        return Math.min(temperature, Math.max(endpoint, cooled));
    }

    static int validCapacity(int ticks) {
        return ticks > 0 && ticks <= 72000 ? ticks : 3600;
    }

    int capacity(S stack) {
        ManualRecipe recipe = recipe("stone_anvil", id(stack));
        return recipe == null ? (Foundry.melting(id(stack)) != null && !Foundry.directGoldInput(id(stack)) ? 3600 : 0) : recipe.heatTicks;
    }

    ManualRecipe recipe(String station, String item) {
        // Defaults for pre-datapack Minecraft and standalone tests.
        ManualRecipe recipe;
        if (station.equals("crucible_furnace") && item.equals(HeatData.RAW)) {
            recipe = new ManualRecipe(station, item, HeatData.BATCH, "firstworks:cast_copper_billet", 1, 0, HeatData.WORK);
            recipe.catalyst = "firstworks:casting_mold";
            recipe.minimum = HeatData.MINIMUM;
        } else if (station.equals("stone_anvil") && (item.equals(HeatData.INGOT)
                || item.equals("firstworks:annealed_copper_billet") || item.equals("firstworks:copper_plate"))) {
            boolean billet = item.equals("firstworks:annealed_copper_billet");
            boolean plate = item.equals("firstworks:copper_plate");
            String result = billet ? HeatData.INGOT : plate ? "firstworks:copper_fasteners" : "firstworks:copper_plate";
            recipe = new ManualRecipe(station, item, 1, result, plate ? HeatData.FASTENERS : 1, 0, 1);
            recipe.shape = ForgeShape.BILLET;
            recipe.actions = billet ? HeatData.INGOT_ACTIONS : plate ? HeatData.FASTENER_ACTIONS : HeatData.PLATE_ACTIONS;
            recipe.minimum = 500;
            recipe.heatTicks = 3600;
        } else return null;
        return recipe;
    }

    boolean matchesCondition(S stack, ProcessIngredient condition) { return false; }

    boolean hasCatalyst(ManualRecipe recipe) {
        return recipe.acceptsCatalyst(count(mold) == 0 ? "" : id(mold), count(mold),
                condition -> matchesCondition(mold, condition));
    }

    boolean offeredCatalyst(String station, S stack) { return catalyst(station, id(stack)); }
    ManualRecipe smallest(String station, S stack) { return offered(station, stack); }
    ManualRecipe offered(String station, S stack) { return recipe(station, id(stack)); }

    boolean catalyst(String station, String item) {
        return station.equals("crucible_furnace") && item.equals("firstworks:casting_mold");
    }

    ManualRecipe castingRecipe(S stack) { return recipe("crucible_furnace", id(stack)); }

    int batchLimit(S stack) {
        ManualRecipe recipe = recipe("stone_anvil", id(stack));
        return recipe == null ? 0 : recipe.required;
    }

    ManualRecipe previewForge(S stack) { return offered("stone_anvil", stack); }

    ManualRecipe anvilRecipe(S stack) {
        return recipe("stone_anvil", id(stack));
    }

    static double restoredTemperature(double value) {
        return Double.isFinite(value) ? Math.max(ThermalModel.AMBIENT, Math.min(5000, value)) : ThermalModel.AMBIENT;
    }

    static String signature(ManualRecipe recipe) {
        return recipe.recipeId + "/" + recipe.required + "/" + String.join(",", recipe.actions);
    }

    /** One forged payload is one recipe batch, even if matching batches were merged. */
    static int workpieceCount(String signature, int available) {
        if (available <= 0) return 0;
        if (signature.isEmpty()) return 1;
        int suffix = signature.lastIndexOf('/');
        int batch = suffix < 0 ? -1 : signature.lastIndexOf('/', suffix - 1);
        if (batch <= 0 || suffix <= batch + 1 || suffix == signature.length() - 1) return 0;
        try {
            int required = Integer.parseInt(signature.substring(batch + 1, suffix));
            return required > 0 && required <= 64 && required <= available ? required : 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    boolean matchesProgress(S stack, ManualRecipe recipe) {
        return recipe != null && recipe.actions != null && count(stack) == recipe.required && worked(stack) > 0
                && worked(stack) < recipe.actions.length;
    }

    abstract void eraseHeat(S stack, boolean cold);
    boolean pendingTreatment(S stack) { return false; }
    long gameTime() { return 0; }
    int window(S stack) { return capacity(stack); }
    void combinedHeat(S stack, double degrees, int window) { heat(stack, degrees, gameTime()); }

    int space(Station station, S stack) {
        if (count(stack) == 0 || count(output) > 0) return 0;
        boolean kiln = station == Station.KILN;
        if (kiln && capacity(stack) <= 0) return 0;
        if (worked(stack) != 0) {
            return count(input) == 0 && count(stack) <= limit(stack)
                    && matchesProgress(stack, offered("stone_anvil", stack)) ? count(stack) : 0;
        }
        int max = kiln ? 1 : Math.min(batchLimit(stack), limit(stack));
        if (count(input) == 0) return max;
        if (kiln || progress > 0 || count(input) >= max || worked(input) != 0) return 0;
        S stored = copy(input, 1), incoming = copy(stack, 1);
        boolean cold = heat(input, gameTime()) <= ThermalModel.AMBIENT || heat(stack, gameTime()) <= ThermalModel.AMBIENT;
        eraseHeat(stored, cold);
        eraseHeat(incoming, cold);
        return same(stored, incoming) ? max - count(input) : 0;
    }

    int place(Station station, S stack, int requested, boolean simulate) {
        int accepted = Math.min(Math.min(requested, count(stack)), space(station, stack));
        if (accepted <= 0 || worked(stack) != 0 && accepted != count(stack)) return 0;
        if (simulate) return accepted;
        cancelled = false;
        if (count(input) == 0) input = copy(stack, accepted);
        else {
            S combined = copy(input, count(input) + accepted);
            double lower = Math.min(heat(input, gameTime()), heat(stack, gameTime()));
            // Pending treatments still require one server observation, even at ambient temperature.
            if (lower <= ThermalModel.AMBIENT && !pendingTreatment(combined)) eraseHeat(combined, true);
            else combinedHeat(combined, lower, Math.min(window(input), window(stack)));
            input = combined;
        }
        return accepted;
    }

    /** Bypass fuel/catalyst selection for a carried forged batch; consume only after a full fit. */
    boolean insertCarried(Station station, S held, boolean forged) {
        int amount = count(held);
        if (!forged) return amount == 1 && insert(station, held, false, false);
        if (amount <= 0 || worked(held) <= 0 || station == Station.CRUCIBLE_FURNACE
                || count(input) > 0 || count(output) > 0 || place(station, held, amount, true) != amount) return false;
        if (place(station, held, amount, false) != amount) return false;
        consume(held, amount);
        return true;
    }

    boolean insert(Station station, S held, boolean creative) {
        return insert(station, held, creative, false);
    }

    boolean insert(Station station, S held, boolean creative, boolean preferFuel) {
        if (count(held) == 0) return false;
        boolean cast = station == Station.CRUCIBLE_FURNACE && count(output) == 0;
        if (preferFuel && station != Station.STONE_ANVIL && duration(held) > 0 && fits(fuel, held)) {
            fuel = copy(held, count(fuel) + 1);
        } else if (cast && fits(input, held) && offered("crucible_furnace", held) != null) {
            if (count(input) > 0 && count(mold) == 0 && offeredCatalyst("crucible_furnace", held)
                    && prefersMold(held)) mold = copy(held, 1);
            else input = copy(held, count(input) + 1);
        } else if (cast && count(mold) == 0 && offeredCatalyst("crucible_furnace", held)) {
            mold = copy(held, 1);
        } else if (station != Station.CRUCIBLE_FURNACE && space(station, held) > 0) {
            int accepted = place(station, held, worked(held) == 0 ? 1 : count(held), false);
            if (accepted == 0) return false;
            if (!creative) consume(held, accepted);
            return true;
        } else if (station == Station.STONE_ANVIL && canInsertAnvilCatalyst(held)) {
            mold = copy(held, count(mold) + 1);
        } else if (station != Station.STONE_ANVIL && duration(held) > 0 && fits(fuel, held)) {
            fuel = copy(held, count(fuel) + 1);
        } else return false;
        cancelled = false;
        if (!creative) consume(held, 1);
        return true;
    }

    boolean prefersMold(S held) {
        ManualRecipe recipe = offered("crucible_furnace", held);
        return recipe != null && count(input) >= recipe.required && recipe.acceptsCatalyst(id(held), 1,
                condition -> matchesCondition(held, condition));
    }

    private boolean fits(S stack, S held) {
        return count(stack) == 0 || same(stack, held) && count(stack) < limit(stack);
    }

    boolean ignite() {
        if (!consumeFuel()) return false;
        cue(StationCue.IGNITE);
        return true;
    }

    private boolean consumeFuel() {
        if (burn != 0 || count(fuel) == 0 || duration(fuel) <= 0) return false;
        burn = duration(fuel);
        S container = remainder(fuel);
        consume(fuel, 1);
        if (count(fuel) == 0) fuel = container;
        else if (count(container) > 0) drop(container);
        return true;
    }

    boolean blow(long now) {
        if (burn <= 0 || boost >= PortSettings.active.bellowsHoldTicks + PortSettings.active.bellowsDecayTicks || lastBlow != Long.MIN_VALUE && now - lastBlow < PortSettings.active.bellowsCooldownTicks) return false;
        boost = PortSettings.active.bellowsHoldTicks + PortSettings.active.bellowsDecayTicks;
        cancelled = false;
        lastBlow = now;
        return true;
    }

    void tick(Station station, long now) {
        boolean burning = burn > 0;
        if (burning && --burn == 0) consumeFuel();
        if (station == Station.KILN && burning && count(input) > 0) {
            int window = capacity(input);
            if (window <= 0) return;
            int maximum = PortSettings.active.maximum(id(input));
            double range = maximum - ThermalModel.AMBIENT;
            double rise = range / (PortSettings.active.kilnHeatingTicks * (double) count(input));
            if (heat(input, now) > ThermalModel.AMBIENT) rise += range / window;
            heat(input, ThermalModel.approach(heat(input, now), maximum, rise), now);
        }
        if (station != Station.CRUCIBLE_FURNACE) return;
        if (boost > 0) --boost;
        double ceiling = ThermalModel.boostedCeiling(PortSettings.active.crucibleBaseTemperature,
                PortSettings.active.crucibleBoostTemperature, boost, PortSettings.active.bellowsDecayTicks);
        temperature = burning ? ThermalModel.approach(temperature, ceiling, PortSettings.active.crucibleHeatingRate)
                : ThermalModel.cool(Math.min(temperature, ceiling), 1, PortSettings.active.stationCoolingRate);
        ManualRecipe recipe = count(input) == 0 ? null : castingRecipe(input);
        if (changedRecipe(recipe)) {
            progress = 0;
            cancelled = false;
        }
        if (recipe == null || count(input) < recipe.required || count(output) != 0
                || !hasCatalyst(recipe)) {
            progress = 0;
            cancelled = false;
        } else if (!cancelled && burning && temperature >= recipe.minimum) {
            if (progress == 0 && event("workshopProcessing", true, recipe.recipeId, copy(input, recipe.required),
                    result(recipe, recipe.yieldCount), mold)) {
                cancelled = true;
                return;
            }
            if (progress == 0) cue(StationCue.CAST);
            if (++progress < recipe.work) return;
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            output = result(recipe, recipe.yieldCount);
            if (recipe.stationHeat) heat(output, temperature, now);
            finish(recipe, consumed);
            progress = 0;
        }
    }

    private void finish(ManualRecipe recipe, S consumed) {
        S extra = copy(mold, count(mold));
        if (recipe.consumeCatalyst) consume(mold, recipe.catalystCount);
        if (count(mold) == 0) mold = empty;
        event("workshopProcessing", false, recipe.recipeId, consumed, output, extra);
        cue(StationCue.COMPLETE);
    }

    /** Consult the same server recipe, catalyst and saved sequence used by strike(). */
    <T> T anvilHint(String action, boolean hammer, long now, boolean locked,
                    java.util.function.ToIntFunction<ManualRecipe> seconds,
                    java.util.function.BiFunction<String, Object[], T> text) {
        Object[] none = {};
        if (count(output) > 0) return text.apply("hint.firstworks.collect", none);
        if (count(input) == 0) return text.apply("jade.firstworks.workshop.empty", none);
        ManualRecipe recipe = anvilRecipe(input);
        if (recipe == null) recipe = smallest("stone_anvil", input);
        if (recipe == null) return text.apply("hint.firstworks.unsupported", none);
        if (!validAnvilCount(recipe))
            return text.apply("hint.firstworks.input_count", new Object[]{count(input), recipe.required});
        if (!hasCatalyst(recipe))
            return text.apply("hint.firstworks.catalyst", new Object[]{recipe.catalystCount});
        if (worked(input) != 0 && !matchesProgress(input, recipe))
            return text.apply("hint.firstworks.unsupported", none);
        if (!hammer) return text.apply("hint.firstworks.anvil.hammer", none);
        if (cancelled) return text.apply("hint.firstworks.cancelled", none);
        if (recipe.actions == null) return text.apply("hint.firstworks.anvil.smash", none);
        if (recipe.heatTicks > 0 && heat(input, now) < recipe.minimum)
            return text.apply(locked ? "hint.firstworks.anvil.locked" : "hint.firstworks.anvil.reheat", none);
        T aimed = text.apply("action.firstworks." + action, none);
        T next = text.apply("action.firstworks." + recipe.actions[worked(input)], none);
        int remaining = recipe.heatTicks == 0 ? -1 : seconds.applyAsInt(recipe);
        return remaining < 0 ? text.apply("hint.firstworks.anvil.action_cold", new Object[]{aimed, next})
                : text.apply("hint.firstworks.anvil.action", new Object[]{aimed, next, remaining});
    }

    private boolean validAnvilCount(ManualRecipe recipe) {
        return recipe.actions == null ? count(input) >= recipe.required : count(input) == recipe.required;
    }

    boolean strike(String action, long now) {
        if (lastStrike == now || count(output) > 0 || count(input) == 0) return false;
        ManualRecipe recipe = anvilRecipe(input);
        if (recipe == null || !validAnvilCount(recipe)
                || !hasCatalyst(recipe)
                || worked(input) != 0 && !matchesProgress(input, recipe)
                || (recipe.heatTicks > 0 && heat(input, now) < recipe.minimum)) return false;
        String[] actions = recipe.actions;
        if (changedRecipe(recipe)) {
            progress = 0;
        }
        int step = actions == null ? progress : worked(input);
        int required = actions == null ? recipe.work : actions.length;
        if (step < 0 || step >= required || actions != null && !actions[step].equals(action)) return false;
        // A new manual strike is an explicit retry, unlike a furnace tick.
        cancelled = false;
        if (step == 0 && event("workshopProcessing", true, recipe.recipeId, copy(input, recipe.required),
                result(recipe, recipe.yieldCount), mold)) {
            cancelled = true;
            return false;
        }
        lastStrike = now;
        cue(actions == null ? StationCue.SMASH : StationCue.strike(action));
        if (++step == required) {
            progress = 0;
            output = result(recipe, recipe.yieldCount);
            copyHeat(input, output, now);
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            if (count(input) == 0) input = empty;
            finish(recipe, consumed);
        } else if (actions == null) progress = step;
        else remember(input, recipe, step);
        return true;
    }

    int anvilCatalystLimit(S held) {
        if (count(output) > 0 || progress > 0 || worked(held) > 0 || !fits(mold, held)
                || !offeredCatalyst("stone_anvil", held)) return 0;
        if (count(input) == 0 || worked(input) == 0) return limit(held);
        ManualRecipe recipe = offered("stone_anvil", input);
        if (!matchesProgress(input, recipe) || recipe.catalyst == null
                || !recipe.acceptsCatalyst(id(held), recipe.catalystCount,
                        condition -> matchesCondition(held, condition))) return 0;
        return Math.min(limit(held), recipe.catalystCount);
    }

    private boolean canInsertAnvilCatalyst(S held) {
        return anvilCatalystLimit(held) > count(mold);
    }

    boolean sneakUse(Station station, S held, boolean protectedOffhand, boolean hammer, boolean offhandHammer) {
        if (station == null) return false;
        if (count(held) == 0 && protectedOffhand) return true;
        if (station == Station.STONE_ANVIL) return hammer || offhandHammer && useOffhandHammer(held);
        return count(held) > 0 && duration(held) > 0 && fits(fuel, held);
    }

    boolean useOffhandHammer(S held) {
        return count(output) == 0 && (count(held) == 0
                || space(Station.STONE_ANVIL, held) == 0 && !canInsertAnvilCatalyst(held));
    }

    enum Use { INSERTED, IGNITE_MAIN, IGNITE_OFF, COLLECT, PASS }

    // Main-hand ignition and explicit sneak-loading retain priority. Empty-hand
    // fallback still lets an offhand igniter take precedence over collection.
    Use use(Station station, S held, boolean creative, boolean sneak, boolean mainIgniter, boolean offIgniter) {
        if (station != Station.STONE_ANVIL && mainIgniter) return Use.IGNITE_MAIN;
        if (!sneak && count(held) > 0 && count(output) > 0) return Use.COLLECT;
        if (insert(station, held, creative, sneak)) return Use.INSERTED;
        if (station != Station.STONE_ANVIL && offIgniter) return Use.IGNITE_OFF;
        return canCollect(station, sneak) && count(next()) > 0 ? Use.COLLECT : Use.PASS;
    }

    boolean canCollect(Station station, boolean sneak) {
        return count(output) > 0 || sneak || station == Station.KILN;
    }

    int sourceLimit(Station station, S source, S result) {
        if (source == input) {
            if (station == Station.KILN) return worked(result) > 0 ? Math.min(limit(result), count(result)) : 1;
            if (station == Station.STONE_ANVIL) {
                if (worked(result) > 0) return count(result);
                int batch = batchLimit(result);
                if (batch > 0) return batch;
            }
        }
        if (source == mold && station == Station.CRUCIBLE_FURNACE) return 1;
        return limit(result);
    }

    S next() {
        if (count(output) > 0) return output;
        if (count(mold) > 0) return mold;
        return count(input) > 0 ? input : fuel;
    }

    S take() {
        S stack = next();
        if (stack == output) output = empty;
        else if (stack == mold) mold = empty;
        else if (stack == input) input = empty;
        else fuel = empty;
        if (count(input) == 0 || count(mold) == 0) progress = 0;
        cancelled = false;
        return stack;
    }

    int light(Station station, long now) {
        if (station == Station.CRUCIBLE_FURNACE) return 0;
        return Math.max(burn > 0 ? 8 : 0, Math.max(glow(input, now), glow(output, now)));
    }

    private int glow(S stack, long now) {
        if (count(stack) == 0) return 0;
        return (int) Math.round(12 * (heat(stack, now) - 20) / (maximum(stack) - 20));
    }

    static String action(String facing, double x, double y, double z) {
        double u = x * 16, v = z * 16;
        if ("east".equals(facing)) { u = z * 16; v = 16 - x * 16; }
        if ("south".equals(facing)) { u = 16 - u; v = 16 - v; }
        if ("west".equals(facing)) { u = 16 - z * 16; v = x * 16; }
        return AnvilZones.action(u, y, v);
    }
}
