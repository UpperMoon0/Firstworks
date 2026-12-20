package com.nstut.firstworks;

import java.util.function.Supplier;

/** Slot layout and insertion constraints shared by both automation APIs. */
final class StationSlots<S> {
    private final ProcessingSlots<S> slots;
    private final Supplier<String> station;
    private final Runnable changed;
    private final HeatInventory<S> heat;

    StationSlots(ProcessingSlots<S> slots, Supplier<String> station, Runnable changed) {
        this.slots = slots;
        this.station = station;
        this.changed = changed;
        heat = slots instanceof HeatInventory ? (HeatInventory<S>) slots : null;
    }

    private boolean wheel() { return slots instanceof ManualInventory && "pottery_wheel".equals(station.get()); }

    int size() { return heat == null && !wheel() ? 2 : 4; }

    S get(int slot) {
        if (slot == 0) return slots.input;
        if (slot == size() - 1) return slots.output;
        if (wheel() && slot == 1) return ((ManualInventory<S>) slots).catalyst;
        if (wheel() && slot == 2) return ((ManualInventory<S>) slots).empty;
        if (heat != null && slot == 1) return heat.mold;
        if (heat != null && slot == 2) return heat.fuel;
        throw new IndexOutOfBoundsException(Integer.toString(slot));
    }

    private void set(int slot, S stack) {
        if (slot == 0) slots.input = stack;
        else if (slot == size() - 1) slots.output = stack;
        else if (slot == 1 && wheel()) ((ManualInventory<S>) slots).catalyst = stack;
        else if (slot == 1) heat.mold = stack;
        else heat.fuel = stack;
    }

    private int capacity(int slot, S stack, String name) {
        if (slot < 0 || slot >= size() - 1 || slots.count(stack) <= 0) return 0;
        S current = get(slot);
        if (slots.count(current) > 0 && !slots.same(stack, current)) return 0;
        int limit = Math.min(64, slots.limit(stack));
        String id = slots.id(stack);
        if (slots instanceof LoomInventory) {
            LoomInventory<S> loom = (LoomInventory<S>) slots;
            return !loom.started && !loom.cancelled && loom.packing == 0 && loom.recipe(id) != null ? limit : 0;
        }
        if (slot == 2)
            return heat != null && !"stone_anvil".equals(name) && heat.duration(stack) > 0 ? limit : 0;
        if (slots.count(slots.output) > 0) return 0;
        if (slots instanceof ManualInventory) {
            ManualInventory<S> manual = (ManualInventory<S>) slots;
            if (manual.cancelled || manual.progress > 0) return 0;
            if (slot == 1) return manual.acceptsCatalyst(id) ? limit : 0;
            ManualRecipe recipe = manual.select(name, id, limit);
            return recipe == null ? 0 : recipe.required;
        }
        if (slot == 1) {
            if ("kiln".equals(name) || !heat.catalyst(name, id)) return 0;
            if ("stone_anvil".equals(name) && (heat.progress > 0 || heat.worked(heat.input) > 0)) return 0;
            return "crucible_furnace".equals(name) ? 1 : limit;
        }
        if ("crucible_furnace".equals(name)) return heat.recipe(name, id) != null ? limit : 0;
        return 0;
    }

    int insert(int slot, S stack, int requested, boolean bottom, boolean simulate) {
        String name = station.get();
        if (name == null || requested <= 0 || bottom && name.equals("quern")) return 0;
        if (slot == 0 && heat != null && ("kiln".equals(name) || "stone_anvil".equals(name)))
            return heat.place("kiln".equals(name) ? HeatInventory.Station.KILN : HeatInventory.Station.STONE_ANVIL,
                    stack, requested, simulate);
        int capacity = capacity(slot, stack, name);
        if (capacity <= 0) return 0;
        int count = slots.count(get(slot));
        int accepted = Math.min(requested, capacity - count);
        if (accepted <= 0) return 0;
        if (!simulate) set(slot, slots.copy(stack, count + accepted));
        return accepted;
    }

    int extract(int slot, int requested, boolean top, boolean simulate) {
        String name = station.get();
        if (name == null || requested <= 0 || top && name.equals("quern")) return 0;
        boolean workpiece = slot == 0 && (name.equals("kiln") || name.equals("stone_anvil"));
        if (slot != size() - 1 && !workpiece) return 0;
        S stack = get(slot);
        int count = slots.count(stack);
        if (workpiece && requested < count && (heat.worked(stack) != 0 || heat.progress != 0)) return 0;
        if (!simulate && workpiece && count > 0) {
            heat.progress = 0;
            heat.cancelled = false;
        }
        int taken = Math.min(requested, count);
        if (!simulate && taken > 0) set(slot, slots.copy(stack, count - taken));
        return taken;
    }

    Runnable snapshot() {
        S input = slots.input, output = slots.output;
        S catalyst = wheel() ? ((ManualInventory<S>) slots).catalyst : null;
        S mold = heat == null ? null : heat.mold;
        S fuel = heat == null ? null : heat.fuel;
        int progress = heat == null ? 0 : heat.progress;
        boolean cancelled = heat != null && heat.cancelled;
        return () -> {
            slots.input = input;
            slots.output = output;
            if (catalyst != null) ((ManualInventory<S>) slots).catalyst = catalyst;
            if (heat != null) {
                heat.mold = mold;
                heat.fuel = fuel;
                heat.progress = progress;
                heat.cancelled = cancelled;
            }
        };
    }

    void commit() { changed.run(); }
}
