package com.nstut.firstworks;

import java.util.function.Supplier;
import java.util.function.ToIntFunction;

/** Slot layout and insertion constraints shared by both automation APIs. */
final class StationSlots<S> {
    interface Departure<S> {
        S prepare(S source, ToIntFunction<S> limit);
    }

    private final Departure<S> departure;
    private final ProcessingSlots<S> slots;
    private final Supplier<String> station;
    private final Runnable changed;
    private final HeatInventory<S> heat;

    StationSlots(ProcessingSlots<S> slots, Supplier<String> station, Runnable changed) {
        this(slots, station, changed, (source, limit) -> source);
    }

    StationSlots(ProcessingSlots<S> slots, Supplier<String> station, Runnable changed, Departure<S> departure) {
        this.departure = departure;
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

    int resourceLimit(int slot, S stack) {
        if (slot == 0 && slots instanceof ManualInventory) {
            String name = station.get();
            if ("quern".equals(name) || "brick_mold".equals(name))
                return ((ManualInventory<S>) slots).inputLimit(name, stack);
        }
        return Math.min(slotLimit(slot), slots.limit(stack));
    }

    int slotLimit(int slot) {
        if (heat == null) return 64;
        String name = station.get();
        if (slot == 0 && "kiln".equals(name))
            return slots.count(slots.input) == 0 ? 1 : heat.sourceLimit(HeatInventory.Station.KILN, slots.input, slots.input);
        return slot == 1 && "crucible_furnace".equals(name) ? 1 : 64;
    }

    S drop(S source, HeatInventory.Station kind) {
        if (slots.count(source) == 0) return source;
        return departure.prepare(source, result -> heat.sourceLimit(kind, source, result));
    }

    S drop(S source, String name) {
        if (!"pottery_wheel".equals(name) || slots.count(source) == 0) return source;
        return departure.prepare(source, slots::limit);
    }

    // NeoForge probes the resource and amount separately. Both must describe
    // the same treated batch that a subsequent extraction will split.
    S preview(int slot) {
        S source = get(slot);
        String name = station.get();
        if (name == null || slots.count(source) == 0) return source;
        if (slot != size() - 1 && !(slot == 0 && ("kiln".equals(name) || "stone_anvil".equals(name)))) return source;
        if (heat == null) return drop(source, name);
        return drop(source, HeatInventory.Station.valueOf(name.toUpperCase(java.util.Locale.ROOT)));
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
        if (slots instanceof LoomInventory) {
            LoomInventory<S> loom = (LoomInventory<S>) slots;
            return !loom.started && loom.packing == 0 && loom.forStack(stack) != null ? limit : 0;
        }
        if (slot == 2)
            return heat != null && !"stone_anvil".equals(name) && heat.duration(stack) > 0 ? limit : 0;
        if (slots.count(slots.output) > 0) return 0;
        if (slots instanceof ManualInventory) {
            ManualInventory<S> manual = (ManualInventory<S>) slots;
            if (manual.progress > 0) return 0;
            if (slot == 1) return manual.offeredCatalyst(stack) ? limit : 0;
            return Math.min(64, manual.inputLimit(name, stack));
        }
        if (slot == 1) {
            if ("stone_anvil".equals(name)) return Math.min(limit, heat.anvilCatalystLimit(stack));
            if ("kiln".equals(name) || !heat.offeredCatalyst(name, stack)) return 0;
            return "crucible_furnace".equals(name) ? 1 : limit;
        }
        if ("crucible_furnace".equals(name)) return heat.offered(name, stack) != null ? limit : 0;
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
        if (!simulate) {
            set(slot, slots.copy(stack, count + accepted));
            if (heat != null) heat.cancelled = false;
            if (slots instanceof ManualInventory) ((ManualInventory<S>) slots).cancelled = false;
            if (slots instanceof LoomInventory) ((LoomInventory<S>) slots).cancelled = false;
        }
        return accepted;
    }

    int extract(int slot, int requested, boolean top, boolean simulate) {
        return extract(slot, requested, top, simulate, preview(slot));
    }

    int extract(int slot, int requested, boolean top, boolean simulate, S batch) {
        String name = station.get();
        if (name == null || requested <= 0 || top && name.equals("quern")) return 0;
        boolean workpiece = slot == 0 && (name.equals("kiln") || name.equals("stone_anvil"));
        if (slot != size() - 1 && !workpiece) return 0;
        S source = get(slot);
        if (heat != null && requested < slots.count(source)
                && (heat.worked(source) != 0 || workpiece && heat.progress != 0)) return 0;
        int count = slots.count(batch);
        int taken = Math.min(requested, count);
        if (!simulate && taken > 0) {
            set(slot, slots.copy(batch, count - taken));
            if (workpiece) heat.progress = 0;
            if (heat != null) heat.cancelled = false;
        }
        return taken;
    }

    Runnable snapshot() {
        S input = slots.input, output = slots.output;
        S catalyst = wheel() ? ((ManualInventory<S>) slots).catalyst : null;
        S mold = heat == null ? null : heat.mold;
        S fuel = heat == null ? null : heat.fuel;
        int progress = heat == null ? 0 : heat.progress;
        ManualInventory<S> manual = slots instanceof ManualInventory ? (ManualInventory<S>) slots : null;
        LoomInventory<S> loom = slots instanceof LoomInventory ? (LoomInventory<S>) slots : null;
        boolean cancelled = heat != null ? heat.cancelled : manual != null ? manual.cancelled : loom != null && loom.cancelled;
        return () -> {
            slots.input = input;
            slots.output = output;
            if (manual != null) manual.cancelled = cancelled;
            if (loom != null) loom.cancelled = cancelled;
            if (catalyst != null) manual.catalyst = catalyst;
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
