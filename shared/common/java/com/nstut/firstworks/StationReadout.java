package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;

/** Server-derived station information. Translations are resolved by the receiving client. */
final class StationReadout {
    final List<String[]> lines = new ArrayList<>();

    static float progress(String[] fields) {
        String key = fields[0];
        try {
            if (fields.length == 3 && (key.endsWith(".remaining") || key.endsWith(".processing")))
                return fraction(Float.parseFloat(fields[2]), 1);
            if (fields.length == 3 && (key.endsWith(".progress") || key.endsWith(".stroke")))
                return fraction(Float.parseFloat(fields[1]), Float.parseFloat(fields[2]));
            if (fields.length == 2 && key.endsWith("quern.progress"))
                return fraction(Float.parseFloat(fields[1]), 100);
        } catch (NumberFormatException invalid) {
            return -1;
        }
        return -1;
    }

    private static float fraction(float work, float total) {
        if (!Float.isFinite(work) || !Float.isFinite(total) || total <= 0) return -1;
        return Math.max(0, Math.min(1, work / total));
    }

    // The wire format carries registry IDs. Only the client knows the user's locale and units.
    static Object[] arguments(String[] fields, java.util.function.Function<String, Object> item,
                              java.util.function.Function<String, Object> fluid) {
        Object[] args = java.util.Arrays.copyOfRange(fields, 1,
                fields.length == 3 && (fields[0].endsWith(".remaining") || fields[0].endsWith(".processing"))
                        ? 2 : fields.length, Object[].class);
        for (int i = 0; i < args.length; i++) {
            String value = fields[i + 1];
            boolean liquid = fields[0].endsWith("_fluid") || value.startsWith("fluid@");
            if (value.startsWith("fluid@")) value = value.substring(6);
            if (!fields[0].endsWith(".remaining") && value.matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")) {
                Object name = (liquid ? fluid : item).apply(value);
                args[i] = name == null ? value : name;
            } else if (value.startsWith("temp@")) {
                try {
                    args[i] = PortSettings.active.heatTemperatureUnit.format(Double.parseDouble(value.substring(5)));
                } catch (NumberFormatException invalid) {
                    args[i] = "?";
                }
            }
        }
        return args;
    }

    private void line(String key, Object... values) {
        String[] parts = new String[values.length + 1];
        parts[0] = "jade.firstworks." + key;
        for (int i = 0; i < values.length; i++) parts[i + 1] = String.valueOf(values[i]);
        lines.add(parts);
    }

    private <S> boolean items(ProcessingSlots<S> slots) {
        if (slots.count(slots.output) > 0) {
            line("workshop.ready", slots.count(slots.output), slots.id(slots.output));
            return false;
        }
        if (slots.count(slots.input) == 0) return false;
        line("workshop.input", slots.count(slots.input), slots.id(slots.input));
        return true;
    }

    <S> void barrel(BarrelInventory<S> slots, boolean sealed) {
        BarrelProcess tank = slots.process;
        line("barrel.fluid_capacity", BarrelProcess.CAPACITY - tank.freeSpace(), BarrelProcess.CAPACITY);
        if (tank.other > 0) line("barrel.input_fluid", tank.otherId, tank.other);
        if (tank.water > 0) line("barrel.input_fluid", "minecraft:water", tank.water);
        if (tank.tannin > 0) line("barrel.input_fluid", "firstworks:tannin_solution", tank.tannin);
        if (tank.brewed > 0) line("barrel.output_fluid", tank.outputId, tank.brewed);
        if (!sealed) line("barrel.drain_hint");
        boolean loaded = items(slots);
        if (slots.cancelled) line("barrel.cancelled");
        else if (!sealed && tank.progress == 0) line("barrel.open");
        else if (loaded) {
            BarrelRule rule = slots.current(sealed);
            if (rule == null || tank.progress == 0) line("barrel.waiting");
            else {
                if (rule.hasItem && rule.produced > 0) line("barrel.making_both", rule.result, "fluid@" + rule.outputFluid);
                else line("barrel.making", rule.hasItem ? rule.result : "fluid@" + rule.outputFluid);
                line("barrel.processing", seconds(rule.ticks - tank.progress) + " s", fraction(tank.progress, rule.ticks));
            }
        }
    }

    <S> void loom(LoomInventory<S> slots) {
        if (!items(slots)) {
            if (slots.count(slots.output) == 0) line("loom.empty");
            return;
        }
        ManualRecipe recipe = slots.forStack(slots.input);
        if (slots.cancelled) line("loom.cancelled");
        else if (recipe != null) {
            line("loom.loading", slots.count(slots.input), recipe.required);
            if (slots.started) {
                line("loom.weaving", recipe.result);
                line("loom.stroke", slots.passes, recipe.work);
            }
        }
    }

    <S> void manual(ManualInventory<S> slots, String station) {
        if (!items(slots)) {
            if (slots.count(slots.output) == 0) line("workshop.empty");
            return;
        }
        if (slots.count(slots.catalyst) > 0)
            line("workshop.catalyst", slots.count(slots.catalyst), slots.id(slots.catalyst));
        if (slots.cancelled) line("barrel.cancelled");
        else {
            ManualRecipe recipe = slots.active(station, slots.id(slots.input), slots.count(slots.input));
            if (recipe == null) line("workshop.incomplete");
            else {
                int total = recipe.crushes + recipe.work;
                if (station.equals("brick_mold")) {
                    line("brick_mold.molding", recipe.result);
                    line("brick_mold.progress", slots.progress, total);
                    if (slots.progress == 0) line("brick_mold.press");
                } else if (station.equals("quern")) {
                    line("workshop.making", recipe.result);
                    line("quern.progress", 100L * slots.progress / Math.max(1, total));
                } else {
                    line(station.equals("mortar_and_pestle") ? "mortar.making" : "workshop.making", recipe.result);
                    line("workshop.progress", slots.progress, total);
                    if (station.equals("pottery_wheel")) line("workshop.pottery_action");
                    if (station.equals("mortar_and_pestle") && slots.progress == 0) line("mortar.prompt_grind");
                }
            }
        }
    }

    void mound(CharcoalMounds.Status status) {
        if (status == null) return;
        mound(status.sealed, status.count, status.remaining, status.expected);
    }

    void mound(boolean sealed, int count, long ticks, int expected) {
        line("charcoal_mound.title");
        line("charcoal_mound.logs", count);
        line(sealed ? "charcoal_mound.carbonizing" : "charcoal_mound.waiting_seal");
        long seconds = (ticks + 19) / 20;
        line("charcoal_mound.remaining", String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60),
                1 - fraction(ticks, sealed ? PortSettings.active.charcoalCarbonizeDuration : PortSettings.active.charcoalSealWindow));
        if (sealed) line("charcoal_mound.expected_yield", expected);
    }

    void bellows(HeatInventory<?> furnace) {
        if (furnace == null) {
            line("bellows.disconnected");
        } else {
            line("bellows.connected");
            line("bellows.air_reserve", seconds(furnace.boost));
        }
    }

    private int seconds(int ticks) { return (int) Math.ceil(Math.max(0, ticks) / 20.0); }

    <S> void heat(HeatInventory<S> slots, HeatInventory.Station station, long now) {
        boolean loaded = items(slots);
        if (slots.count(slots.mold) > 0) line("workshop.catalyst", slots.count(slots.mold), slots.id(slots.mold));
        if (slots.burn > 0) line("workshop.burn_time", seconds(slots.burn));
        if (slots.boost > 0) line("workshop.air_reserve", seconds(slots.boost));
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE) {
            PortSettings settings = PortSettings.active;
            double limit = com.nstut.firstworks.content.workshop.ThermalModel.boostedCeiling(
                    settings.crucibleBaseTemperature, settings.crucibleBoostTemperature, slots.boost, settings.bellowsDecayTicks);
            line("workshop.temperature", "temp@" + slots.temperature, "temp@" + limit);
        }
        if (slots.cancelled) line("barrel.cancelled");
        S stack = loaded ? slots.input : slots.output;
        if (slots.count(stack) > 0 && slots.heat(stack, now) > 20)
            line("workshop.item_temperature", slots.id(stack), "temp@" + slots.heat(stack, now), "temp@" + slots.maximum(stack));
        if (loaded && station == HeatInventory.Station.KILN) {
            if (slots.capacity(stack) <= 0) line("kiln.retrieve");
            else if (slots.burn > 0) line("kiln.heating");
            else if (slots.count(slots.fuel) == 0) line("workshop.needs_fuel");
        }
        if (loaded && station != HeatInventory.Station.KILN) {
            boolean forge = station == HeatInventory.Station.STONE_ANVIL;
            ManualRecipe recipe = forge ? slots.anvilRecipe(slots.input) : slots.castingRecipe(slots.input);
            if (recipe == null || recipe.required > slots.count(slots.input)) {
                line("workshop.incomplete");
                return;
            }
            if (forge) line("workshop.anvil_action");
            else {
                if (slots.burn == 0 && slots.count(slots.fuel) == 0) line("workshop.needs_fuel");
                if (slots.temperature < recipe.minimum) line("workshop.required_temperature", "temp@" + recipe.minimum);
            }
            line("workshop.making", recipe.result);
            if (forge && recipe.actions != null) line("workshop.progress", slots.worked(slots.input), recipe.actions.length);
            else line("workshop.progress", slots.progress, recipe.work);
        }
    }
}
