package com.nstut.firstworks;

/** Convert the active processing recipe to one browser entry per matching item. */
final class ProcessDisplay {
    static final String[] STATIONS = {"barrel", "loom", "hand_spindle", "brick_mold", "mortar_and_pestle",
            "quern", "pottery_wheel", "stone_anvil", "crucible_furnace"};
    final String station, input, output, extra, detail, instruction;
    final int count, yieldCount, extraCount;
    final StackPatch components;

    static final String COOLING = "cooling_treatment";

    static String[] categories() {
        String[] result = java.util.Arrays.copyOf(STATIONS, STATIONS.length + 1);
        result[STATIONS.length] = COOLING;
        return result;
    }

    static String[] catalysts(String station) {
        if (station.equals(COOLING)) return new String[]{"primitive_tongs"};
        if (station.equals("barrel")) return BarrelData.BLOCKS;
        if (station.equals("loom")) return LoomData.BLOCKS;
        return new String[]{station};
    }

    ProcessDisplay(ProcessSpec spec, String item) {
        this(spec, item, spec.manual == null ? null : spec.manual.catalyst);
    }

    ProcessDisplay(ProcessSpec spec, String item, String catalystItem) {
        components = spec.manual != null ? spec.manual.components : spec.barrel != null ? spec.barrel.components : null;
        input = item;
        extraCount = spec.manual == null ? 1 : spec.manual.catalystCount;
        CoolingRule cooling = spec.cooling;
        if (cooling != null) {
            station = COOLING;
            count = cooling.count;
            output = cooling.result == null ? input : cooling.result;
            yieldCount = cooling.amount;
            extra = null;
            HeatReadout.Unit unit = PortSettings.active.heatTemperatureUnit;
            detail = ">= " + unit.format(cooling.minimum) + " -> " + unit.format(cooling.completion);
            instruction = cooling.medium + (cooling.locked ? " (locked)" : "");
            return;
        }
        BarrelRule barrel = spec.barrel;
        if (barrel != null) {
            station = "barrel";
            count = barrel.count;
            extra = barrel.fluid.startsWith("#") ? null : barrel.fluid + "_bucket";
            output = barrel.hasItem ? barrel.result : barrel.outputFluid + "_bucket";
            yieldCount = barrel.hasItem ? barrel.yield : 1;
            detail = barrel.fluidCost + " mB " + barrel.fluid + " / " + barrel.ticks + " ticks";
            instruction = (barrel.sealed ? "Seal the barrel" : "Leave open")
                    + (barrel.produced == 0 ? "" : " / " + barrel.produced + " mB " + barrel.outputFluid);
            return;
        }
        ManualRecipe recipe = spec.manual;
        station = recipe.station;
        count = recipe.required;
        output = recipe.result;
        yieldCount = recipe.yieldCount;
        extra = catalystItem;
        if (recipe.actions != null) {
            detail = recipe.heatTicks == 0 ? "Cold forging" : recipe.minimum + " \u00b0C minimum";
            instruction = String.join(" > ", recipe.actions);
        } else if (station.equals("mortar_and_pestle")) {
            detail = "Crush x" + recipe.crushes;
            instruction = "Grind x" + recipe.work;
        } else {
            detail = recipe.work + (station.equals("hand_spindle") || station.equals("crucible_furnace")
                    ? " ticks" : station.equals("loom") ? " strokes" : " work");
            instruction = recipe.minimum > 0 ? recipe.minimum + " \u00b0C minimum" : "";
        }
    }
}
