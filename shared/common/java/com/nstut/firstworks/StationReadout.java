package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;

/** Server-derived station information. Translations are resolved by the receiving client. */
final class StationReadout {
    final List<String[]> lines = new ArrayList<>();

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
        boolean loaded = items(slots);
        if (slots.cancelled) line("barrel.cancelled");
        else if (!sealed && tank.progress == 0) line("barrel.open");
        else if (loaded) {
            BarrelRule rule = slots.current(sealed);
            if (rule == null || tank.progress == 0) line("barrel.waiting");
            else {
                line("barrel.making", rule.result);
                line("barrel.processing", seconds(rule.ticks - tank.progress) + " s");
            }
        }
    }

    <S> void loom(LoomInventory<S> slots) {
        if (!items(slots)) {
            if (slots.count(slots.output) == 0) line("loom.empty");
            return;
        }
        ManualRecipe recipe = slots.recipe(slots.id(slots.input));
        if (slots.cancelled) line("loom.cancelled");
        else if (recipe != null) {
            line("loom.loading", slots.count(slots.input), recipe.required);
            if (slots.started) line("loom.stroke", slots.passes, recipe.work);
        }
    }

    <S> void manual(ManualInventory<S> slots, String station) {
        if (!items(slots)) {
            if (slots.count(slots.output) == 0) line("workshop.empty");
            return;
        }
        if (slots.cancelled) line("barrel.cancelled");
        else {
            ManualRecipe recipe = slots.active(station, slots.id(slots.input), slots.count(slots.input));
            if (recipe == null) line("workshop.incomplete");
            else {
                line("workshop.making", recipe.result);
                line("workshop.progress", slots.progress, recipe.crushes + recipe.work);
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
        line("charcoal_mound.remaining", String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60));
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
        if (slots.burn > 0) line("workshop.burn_time", seconds(slots.burn));
        if (slots.boost > 0) line("workshop.air_reserve", seconds(slots.boost));
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE) {
            PortSettings settings = PortSettings.active;
            double limit = com.nstut.firstworks.content.workshop.ThermalModel.boostedCeiling(
                    settings.crucibleBaseTemperature, settings.crucibleBoostTemperature, slots.boost, settings.bellowsDecayTicks);
            line("workshop.temperature", Math.round(slots.temperature) + " \u00b0C", Math.round(limit) + " \u00b0C");
        }
        if (slots.cancelled) line("barrel.cancelled");
        S stack = loaded ? slots.input : slots.output;
        if (slots.count(stack) > 0 && slots.heat(stack, now) > 20)
            line("workshop.item_temperature", slots.id(stack), Math.round(slots.heat(stack, now)) + " \u00b0C", slots.maximum(stack) + " \u00b0C");
        if (loaded && station != HeatInventory.Station.KILN) {
            boolean forge = station == HeatInventory.Station.STONE_ANVIL;
            ManualRecipe recipe = forge ? slots.anvilRecipe(slots.input) : slots.recipe("crucible_furnace", slots.id(slots.input));
            if (recipe == null) return;
            line("workshop.making", recipe.result);
            if (forge && recipe.actions != null) line("workshop.progress", slots.worked(slots.input), recipe.actions.length);
            else line("workshop.progress", slots.progress, recipe.work);
        }
    }
}
