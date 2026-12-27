package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;

/** Server-derived station information. Translations are resolved by the receiving client. */
final class StationReadout {
    final List<String[]> lines = new ArrayList<>();
    private boolean outputShown;

    static boolean storageMeter(String key) {
        return key.equals("jade.firstworks.barrel.input_tank") || key.equals("jade.firstworks.barrel.output_tank")
                || key.equals("jade.firstworks.barrel.fluid_capacity") || key.equals("jade.firstworks.bellows.air_reserve");
    }

    static float progress(String[] fields) {
        String key = fields[0];
        try {
            if (fields.length == 4 && key.endsWith("_tank"))
                return fraction(Float.parseFloat(fields[2]), Float.parseFloat(fields[3]));
            if (fields.length == 3 && (key.endsWith(".remaining") || key.endsWith(".processing")))
                return fraction(Float.parseFloat(fields[2]), 1);
            if (fields.length == 3 && (key.endsWith(".progress") || key.endsWith(".stroke")
                    || key.endsWith(".loaded") || key.endsWith(".loading") || key.endsWith(".filling") || key.endsWith(".input_count")
                    || key.endsWith(".bellows.air_reserve") || key.endsWith(".fluid_capacity")))
                return fraction(Float.parseFloat(fields[1]), Float.parseFloat(fields[2]));
            if (fields.length == 3 && key.endsWith(".temperature")
                    && fields[1].startsWith("temp@") && fields[2].startsWith("temp@"))
                return fraction(Float.parseFloat(fields[1].substring(5)), Float.parseFloat(fields[2].substring(5)));
            if (fields.length == 6 && key.endsWith(".mortar.stage"))
                return fraction(Float.parseFloat(fields[4]), Float.parseFloat(fields[5]));
            if (fields.length == 2 && key.endsWith("quern.progress"))
                return fraction(Float.parseFloat(fields[1]), 100);
        } catch (NumberFormatException invalid) {
            return -1;
        }
        return -1;
    }

    static String icon(String[] fields) {
        String key = fields[0];
        if (key.endsWith("_fluid") || key.endsWith(".drain_hint")) return "minecraft:bucket";
        if (key.endsWith(".remaining") || key.endsWith(".processing")) return "";
        for (int i = 1; i < fields.length; i++) {
            if (fields[i].startsWith("fluid@")) return "minecraft:bucket";
            if (fields[i].matches("[a-z0-9_.-]+:[a-z0-9_/.-]+")) return fields[i];
        }
        if (key.endsWith(".anvil.target")) return "firstworks:stone_hammer";
        if (key.endsWith(".workshop.fuel_reserve") || key.endsWith(".workshop.needs_fuel")) return "minecraft:campfire";
        if (key.endsWith(".heat_protection")) return "firstworks:primitive_tongs";
        if (key.endsWith(".bellows.connected")) return "firstworks:crucible_furnace";
        if (key.endsWith(".bellows.disconnected")) return "firstworks:crucible_furnace";
        if (key.endsWith(".charcoal_mound.logs")) return "minecraft:oak_log";
        if (key.endsWith(".charcoal_mound.expected_yield")) return "minecraft:charcoal";
        if (key.endsWith(".charcoal_pile.stored")) return "minecraft:charcoal";
        if (key.endsWith(".air.heating")) return "minecraft:clock";
        if (key.endsWith(".air.demand")) return "firstworks:crucible_furnace";
        if (key.endsWith(".air.use")) return "firstworks:tuyere";
        if (key.endsWith(".air.production")) return "firstworks:bellows";
        if (key.endsWith(".workshop.air_reserve")) return "firstworks:bellows";
        if (key.endsWith(".bellows.air_reserve")) return "firstworks:bellows";
        return "";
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

    private void hint(String key, Object... values) {
        add("hint.firstworks." + key, values);
    }

    private void line(String key, Object... values) {
        add("jade.firstworks." + key, values);
    }

    private void add(String key, Object... values) {
        String[] parts = new String[values.length + 1];
        parts[0] = key;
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
        int total = BarrelProcess.CAPACITY - tank.freeSpace();
        int stores = (tank.other > 0 ? 1 : 0) + (tank.water > 0 ? 1 : 0)
                + (tank.tannin > 0 ? 1 : 0) + (tank.brewed > 0 ? 1 : 0);
        if (stores == 1) {
            String fluid = tank.brewed > 0 ? tank.outputId : tank.other > 0 ? tank.otherId
                    : tank.water > 0 ? "minecraft:water" : "firstworks:tannin_solution";
            line(tank.brewed > 0 ? "barrel.output_tank" : "barrel.input_tank",
                    "fluid@" + fluid, total, BarrelProcess.CAPACITY);
        } else {
            line("barrel.fluid_capacity", total, BarrelProcess.CAPACITY);
            if (tank.other > 0) line("barrel.input_fluid", tank.otherId, tank.other);
            if (tank.water > 0) line("barrel.input_fluid", "minecraft:water", tank.water);
            if (tank.tannin > 0) line("barrel.input_fluid", "firstworks:tannin_solution", tank.tannin);
            if (tank.brewed > 0) line("barrel.output_fluid", tank.outputId, tank.brewed);
            if (!sealed && tank.brewed > 0) line("barrel.drain_hint");
        }
        boolean loaded = items(slots);
        if (slots.count(slots.byproduct) > 0) {
            line("workshop.ready", slots.count(slots.byproduct), slots.id(slots.byproduct));
            return;
        }
        if (slots.count(slots.output) > 0) return;
        if (tank.cancelled) {
            line("barrel.cancelled");
            return;
        }
        BarrelRule rule = loaded && tank.amount(false) > 0 ? slots.current(sealed) : null;
        if (rule == null) {
            line(sealed ? "barrel.waiting" : "barrel.open");
            return;
        }
        if (rule.hasItem && rule.produced > 0) line("barrel.making_both", rule.result, "fluid@" + rule.outputFluid);
        else line("barrel.making", rule.hasItem ? rule.result : "fluid@" + rule.outputFluid);
        int remaining = seconds(rule.ticks - tank.progress);
        String time = remaining >= 60 ? String.format(java.util.Locale.ROOT, "%d:%02d", remaining / 60, remaining % 60)
                : remaining + " s";
        line("barrel.processing", time, fraction(tank.progress, rule.ticks));
    }

    <S> void loom(LoomInventory<S> slots) {
        int loaded = slots.count(slots.input);
        if (slots.count(slots.output) > 0) {
            line("workshop.collect", slots.count(slots.output), slots.id(slots.output));
            if (loaded == 0) return;
        }
        ManualRecipe recipe = loaded == 0 ? null : slots.forStack(slots.input);
        if (slots.cancelled) line("loom.cancelled");
        else if (recipe == null) line("loom.empty");
        else if (loaded < recipe.required) line("loom.loading", loaded, recipe.required);
        else {
            // Local +X points left when viewed from the working side.
            line(slots.passes % 2 == 0 ? "loom.guide_left" : "loom.guide_right");
            line("loom.weaving", recipe.result);
            line("loom.stroke", slots.passes, recipe.work);
        }
    }

    <S> void manual(ManualInventory<S> slots, String station, long now) {
        boolean mortar = station.equals("mortar_and_pestle");
        boolean brick = station.equals("brick_mold");
        boolean quern = station.equals("quern");
        if (slots.count(slots.output) > 0) {
            if (!outputShown) line("workshop.collect", slots.count(slots.output), slots.id(slots.output));
            return;
        }
        if (slots.cancelled) {
            hint("cancelled");
            return;
        }
        if (slots.count(slots.catalyst) > 0)
            line("workshop.catalyst", slots.count(slots.catalyst), slots.id(slots.catalyst));
        int count = slots.count(slots.input);
        ManualRecipe recipe = slots.readyRecipe(station);
        if (count == 0) {
            line(mortar ? "mortar.empty" : brick ? "brick_mold.empty" : quern ? "quern.empty"
                    : station.equals("pottery_wheel") ? "workshop.batch" : "workshop.empty");
        } else if (recipe == null) {
            ManualRecipe offered = mortar ? slots.smallest(station, slots.input) : slots.offered(station, slots.input);
            if (brick && offered != null) line("brick_mold.filling", count, offered.required);
            else if (quern && offered != null) line("quern.loaded", count, offered.required);
            else if (mortar && offered != null) hint("input_count", count, offered.required);
            else if (mortar || brick) hint("unsupported");
            else line("workshop.incomplete");
        } else if (brick) {
            line("brick_mold.molding", recipe.result);
            line("brick_mold.progress", slots.progress, recipe.work);
            if (slots.progress == 0) line("brick_mold.press");
        } else if (mortar) {
            line("mortar.making", recipe.result);
            mortar(recipe, slots.progress, slots.grinding(now));
        } else {
            line("workshop.making", recipe.result);
            if (quern) line("quern.progress", 100L * slots.progress / Math.max(1, recipe.work));
            else line("workshop.progress", slots.progress, recipe.work);
        }
        if (station.equals("pottery_wheel") && recipe != null && count > 0) line("workshop.pottery_action");
    }

    void mortar(ManualRecipe recipe, int progress, boolean grinding) {
        int[] stages = recipe.mortarStages;
        if (stages == null) stages = recipe.crushes == 0 ? new int[]{-recipe.work}
                : recipe.work == 0 ? new int[]{recipe.crushes} : new int[]{recipe.crushes, -recipe.work};
        for (int index = 0; index < stages.length; index++) {
            int work = Math.abs(stages[index]);
            if (progress < work) {
                String action = stages[index] > 0 ? "crush" : "grind";
                hint("mortar.stage", index + 1, stages.length, "action.firstworks." + action, progress, work);
                hint("mortar." + action);
                hint(grinding && stages[index] < 0 ? "mortar.active" : "mortar.paused");
                return;
            }
            progress -= work;
        }
        hint("unsupported");
    }

    void mound(CharcoalMounds.Status status) {
        if (status == null) return;
        mound(status.sealed, status.count, status.remaining, status.expected);
    }

    void mound(boolean sealed, int count, long ticks, int expected) {
        line("charcoal_mound.title");
        line("charcoal_mound.logs", count);
        long seconds = (ticks + 19) / 20;
        line(sealed ? "charcoal_mound.carbonizing.remaining" : "charcoal_mound.seal.remaining", String.format(java.util.Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60),
                1 - fraction(ticks, sealed ? PortSettings.active.charcoalCarbonizeDuration : PortSettings.active.charcoalSealWindow));
        if (sealed) line("charcoal_mound.expected_yield", expected);
    }

    void network(Airflow.Grid grid, Airflow.Tank pump, boolean external) {
        PortSettings settings = PortSettings.active;
        if (pump == null) {
            line("bellows.air_reserve", grid.available(settings.airPipeCapacity), grid.pipes.size() * settings.airPipeCapacity);
            if (grid.demand > 0) line("air.demand", grid.demand);
        } else {
            line("bellows.air_reserve", pump.amount, settings.bellowsCapacity);
            if (grid.pipes.isEmpty() && grid.sinks.isEmpty() && !external) line("bellows.disconnected");
            else line("air.production", settings.bellowsProduction);
        }
    }

    private int seconds(int ticks) { return (int) Math.ceil(Math.max(0, ticks) / 20.0); }

    <S> void heat(HeatInventory<S> slots, HeatInventory.Station station, long now,
                  boolean protectedPlayer, boolean locked, boolean savedHeat, int choices) {
        boolean kiln = station == HeatInventory.Station.KILN;
        boolean forge = station == HeatInventory.Station.STONE_ANVIL;
        boolean output = slots.count(slots.output) > 0;
        S stack = output ? slots.output : slots.input;
        boolean loaded = slots.count(stack) > 0;
        boolean capacity = loaded && slots.capacity(stack) > 0;
        boolean heatable = capacity || savedHeat;
        double degrees = loaded ? slots.heat(stack, now) : 20;
        boolean blocked = kiln && loaded && (locked || !capacity);
        PortSettings settings = PortSettings.active;
        if (kiln && loaded && !blocked) line("kiln.temperature", "temp@" + degrees, "temp@" + slots.maximum(stack));
        if (!forge && !kiln) {
            double limit = slots.ceiling();
            line("workshop.temperature", "temp@" + slots.temperature, "temp@" + limit);
            line("bellows.air_reserve", slots.air.amount, settings.smelterAirCapacity);
            if (slots.burn > 0) {
                if (slots.air.canSupply(slots.airDemand()) && slots.airDemand() > 0) line("air.use", slots.airDemand());
                int seconds = Airflow.seconds(slots.temperature, limit, settings.crucibleHeatingRate);
                if (seconds > 0) line("air.heating", seconds);
            }
        }
        if (!forge) {
            int fuel = slots.count(slots.fuel);
            long queued = fuel == 0 ? 0 : (long) fuel * Math.max(0, slots.duration(slots.fuel));
            long remaining = (slots.burn + queued + 19) / 20;
            if (remaining > 0) line("workshop.fuel_reserve", remaining);
            if (fuel > 0 && queued == 0) line("workshop.remainder");
            else if (!blocked && slots.burn == 0) {
                if (queued > 0) hint("workshop.ignite");
                else line("workshop.needs_fuel");
            }
        }
        ManualRecipe anvil = forge && loaded && !output ? slots.anvilRecipe(stack) : null;
        S next = slots.next();
        double pickup = slots.count(next) == 0 ? 20 : slots.heat(next, now);
        ManualRecipe thermal = heatable && anvil == null ? slots.previewForge(stack) : anvil;
        boolean separate = pickup(slots, stack, next, degrees, pickup, thermal, heatable, locked,
                protectedPlayer, output || kiln || forge, kiln && !blocked);
        if (output) {
            if (!outputShown) line("workshop.collect", slots.count(slots.output), slots.id(slots.output));
            return;
        }
        if (slots.cancelled) hint("cancelled");
        if (!loaded) {
            if (!separate && slots.count(slots.mold) > 0)
                line("workshop.catalyst", slots.count(slots.mold), slots.id(slots.mold));
            if (kiln || forge) line("workshop.empty");
            return;
        }
        if (kiln) {
            if (blocked) line("kiln.retrieve");
            else if (slots.burn > 0) line("kiln.heating");
            return;
        }
        ManualRecipe recipe = forge ? anvil : slots.castingRecipe(stack);
        if (recipe == null || recipe.required > slots.count(stack)
                || !slots.hasCatalyst(recipe)) {
            line("workshop.incomplete");
            return;
        }
        if (forge) {
            if (choices > 1 && slots.worked(stack) == 0 && recipe.actions != null) {
                java.util.List<ManualRecipe> openings = new java.util.ArrayList<>();
                for (String action : new String[]{"flatten", "draw", "bend"}) {
                    ManualRecipe option = slots.anvilRecipe(stack, action);
                    if (option != null && option.actions != null && action.equals(option.actions[0]))
                        openings.add(option);
                }
                if (openings.size() > 1) {
                    for (ManualRecipe option : openings)
                        line("anvil.opening", "action.firstworks." + option.actions[0], option.result);
                    return;
                }
            }
            if (choices > 1) line("anvil.auto_selected", recipe.result, choices);
            else line("anvil.recipe", recipe.result);
            if (recipe.actions != null) {
                sequence(recipe.actions, slots.worked(stack));
                return;
            }
        } else {
            line("workshop.making", recipe.result);
            if (slots.temperature < recipe.minimum) line("workshop.required_temperature", "temp@" + recipe.minimum);
        }
        line("workshop.progress", slots.progress, recipe.work);
    }

    <S> void pottery(ManualInventory<S> slots, boolean protectedPlayer, boolean locked, boolean heatable,
                     ManualRecipe thermal, java.util.function.ToDoubleFunction<S> temperature) {
        boolean output = slots.count(slots.output) > 0;
        S visible = output ? slots.output : slots.input;
        S next = !output && slots.count(slots.catalyst) > 0 ? slots.catalyst : visible;
        pickup(slots, visible, next, temperature.applyAsDouble(visible), temperature.applyAsDouble(next),
                thermal, heatable, locked, protectedPlayer, output, false);
    }

    private <S> boolean pickup(ProcessingSlots<S> slots, S stack, S next, double degrees, double pickup,
                               ManualRecipe thermal, boolean heatable, boolean locked, boolean protectedPlayer,
                               boolean showSafe, boolean kilnMeter) {
        if (heatable) {
            String state = new HeatReadout(slots.id(stack), thermal, degrees, 0, 20).state;
            outputShown = slots.count(slots.output) > 0;
            if (outputShown && kilnMeter) line("kiln.output", slots.count(stack), slots.id(stack), "heat.firstworks.status." + state);
            else if (outputShown) line("workshop.hot_result", slots.count(stack), slots.id(stack), "temp@" + degrees, "heat.firstworks.status." + state);
            else if (kilnMeter) line("kiln.item", slots.id(stack), "heat.firstworks.status." + state);
            else line("workshop.item_temperature", slots.id(stack), "temp@" + degrees, "heat.firstworks.status." + state);
        }
        if (locked) add("heat.firstworks.locked");
        PortSettings settings = PortSettings.active;
        boolean hot = slots.count(next) > 0 && settings.requireHeatProtection && settings.requireTongsForPickup && pickup >= settings.hotHandlingThresholdCelsius;
        boolean separate = next != stack && slots.count(next) > 0 && (hot || heatable);
        if (separate) line("workshop.collect_next", slots.id(next), "temp@" + pickup);
        if (hot && protectedPlayer && outputShown) line("workshop.protected_collect");
        else if (hot) line(protectedPlayer ? "workshop.protected" : "heat_protection");
        else if (heatable && showSafe) line("workshop.safe");
        return separate;
    }

    void sequence(String[] actions, int step) {
        for (int start = 0; start < actions.length; start += 4) {
            String[] row = new String[1 + Math.min(4, actions.length - start)];
            row[0] = "jade.firstworks.anvil.sequence";
            for (int i = 1; i < row.length; i++) {
                int index = start + i - 1;
                row[i] = (index < step ? "+" : index == step ? "=" : "-") + actions[index];
            }
            lines.add(row);
        }
    }
}
