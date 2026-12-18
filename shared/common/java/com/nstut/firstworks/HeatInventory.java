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
    private long lastStrike = Long.MIN_VALUE;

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
    abstract void worked(S stack, int steps);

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
        return recipe == null ? ("firstworks:cast_copper_billet".equals(id(stack)) ? 3600 : 0) : recipe.heatTicks;
    }

    ManualRecipe recipe(String station, String item) {
        // Defaults for pre-datapack Minecraft and standalone tests.
        ManualRecipe recipe;
        if (station.equals("crucible_furnace") && item.equals(HeatData.RAW)) {
            recipe = new ManualRecipe(station, item, HeatData.BATCH, "firstworks:cast_copper_billet", 1, 0, HeatData.WORK);
            recipe.catalyst = "firstworks:casting_mold";
            recipe.minimum = HeatData.MINIMUM;
        } else if (station.equals("stone_anvil") && (item.equals(HeatData.INGOT) || item.equals("firstworks:annealed_copper_billet"))) {
            boolean billet = !item.equals(HeatData.INGOT);
            recipe = new ManualRecipe(station, item, 1, billet ? HeatData.INGOT : "firstworks:copper_fasteners",
                    billet ? 1 : HeatData.FASTENERS, 0, 1);
            recipe.actions = billet ? HeatData.INGOT_ACTIONS : HeatData.FASTENER_ACTIONS;
            recipe.minimum = 500;
            recipe.heatTicks = 3600;
        } else return null;
        return recipe;
    }

    boolean catalyst(String item) { return item.equals("firstworks:casting_mold"); }

    boolean insert(Station station, S held, boolean creative) {
        if (count(held) == 0) return false;
        String key = id(held);
        boolean cast = station == Station.CRUCIBLE_FURNACE;
        if (cast && catalyst(key) && count(mold) == 0) {
            mold = copy(held, 1);
        } else if (cast && recipe("crucible_furnace", key) != null && fits(input, held)) {
            input = copy(held, count(input) + 1);
        } else if (!cast && count(input) == 0 && (station == Station.KILN
                ? capacity(held) > 0 : recipe("stone_anvil", key) != null)) {
            if (worked(held) != 0 && count(held) != 1) return false;
            input = copy(held, 1);
        } else if (station != Station.STONE_ANVIL && duration(held) > 0 && fits(fuel, held)) {
            fuel = copy(held, count(fuel) + 1);
        } else return false;
        if (!creative) consume(held, 1);
        return true;
    }

    private boolean fits(S stack, S held) {
        return count(stack) == 0 || same(stack, held) && count(stack) < limit(stack);
    }

    boolean ignite() {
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
        lastBlow = now;
        return true;
    }

    void tick(Station station, long now) {
        boolean burning = burn > 0;
        if (burning && --burn == 0) ignite();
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
        ManualRecipe recipe = count(input) == 0 ? null : recipe("crucible_furnace", id(input));
        if (recipe == null || count(input) < recipe.required || count(mold) != 1 || count(output) != 0
                || !recipe.catalyst.equals(id(mold))) {
            progress = 0;
        } else if (!cancelled && burning && temperature >= recipe.minimum) {
            if (progress == 0 && event("workshopProcessing", true, recipe.recipeId, copy(input, recipe.required),
                    create(recipe.result, recipe.yieldCount), mold)) {
                cancelled = true;
                return;
            }
            if (++progress < recipe.work) return;
            S consumed = copy(input, recipe.required);
            consume(input, recipe.required);
            output = create(recipe.result, recipe.yieldCount);
            heat(output, temperature, now);
            event("workshopProcessing", false, recipe.recipeId, consumed, output, mold);
            progress = 0;
        }
    }

    boolean strike(String action, long now) {
        if (lastStrike == now || count(output) > 0 || count(input) != 1) return false;
        ManualRecipe recipe = recipe("stone_anvil", id(input));
        if (recipe == null || (recipe.heatTicks > 0 && heat(input, now) < recipe.minimum)) return false;
        String[] actions = recipe.actions;
        int step = worked(input);
        if (step < 0 || step >= actions.length || !actions[step].equals(action)) return false;
        if (cancelled) return false;
        if (step == 0 && event("workshopProcessing", true, recipe.recipeId, input,
                create(recipe.result, recipe.yieldCount), empty)) {
            cancelled = true;
            return false;
        }
        lastStrike = now;
        if (++step == actions.length) {
            output = create(recipe.result, recipe.yieldCount);
            copyHeat(input, output, now);
            event("workshopProcessing", false, recipe.recipeId, input, output, empty);
            input = empty;
        } else worked(input, step);
        return true;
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
        if (count(input) == 0 || count(mold) == 0) {
            progress = 0;
            cancelled = false;
        }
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
        if (Math.abs(y - 10.6 / 16) < 0.0001 && u >= 2 && u < 14 && v >= 3 && v < 13)
            return u >= 6 && u < 10 && v >= 6 && v < 10 ? "flatten" : "draw";
        if (Math.abs(y - 9.7 / 16) < 0.0001 && (u >= 6 && u < 10 && v >= 0.5 && v < 1.5
                || u >= 5 && u < 11 && v >= 1.5 && v < 3)) return "bend";
        return "none";
    }
}
