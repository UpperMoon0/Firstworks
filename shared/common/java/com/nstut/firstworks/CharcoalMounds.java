package com.nstut.firstworks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Per-dimension charcoal charges. Never request a chunk load to inspect a shell. */
final class CharcoalMounds {
    enum Probe { PASS, INVALID, LIT }
    enum Material { UNLOADED, LOG, SEAL, OTHER }
    interface World {
        Material read(Pos pos);
        void remove(Pos pos);
        void pile(Pos pos, int amount);
    }

    static final class Pos {
        final int x, y, z;

        Pos(int x, int y, int z) { this.x = x; this.y = y; this.z = z; }

        @Override public boolean equals(Object o) {
            if (!(o instanceof Pos)) return false;
            Pos p = (Pos) o;
            return x == p.x && y == p.y && z == p.z;
        }

        @Override public int hashCode() { return (x * 31 + y) * 31 + z; }

        List<Pos> adjacent() {
            return java.util.Arrays.asList(new Pos(x - 1, y, z), new Pos(x + 1, y, z),
                    new Pos(x, y - 1, z), new Pos(x, y + 1, z), new Pos(x, y, z - 1), new Pos(x, y, z + 1));
        }
    }

    private static final class Charge {
        final Set<Pos> logs, shell = new HashSet<>();
        final Pos opening;
        boolean sealed;
        long deadline;

        Charge(Set<Pos> logs, Pos opening, long deadline, boolean sealed) {
            this.logs = logs;
            this.opening = opening;
            this.deadline = deadline;
            this.sealed = sealed;
            for (Pos p : logs) shell.addAll(p.adjacent());
            shell.removeAll(logs);
        }
    }

    private final List<Charge> charges = new ArrayList<>();

    static final class Status {
        final boolean sealed;
        final int count, expected;
        final long remaining;

        private Status(Charge charge, long now) {
            sealed = charge.sealed;
            count = charge.logs.size();
            expected = (int) (count * (float) PortSettings.active.charcoalNormalYield);
            remaining = Math.max(0L, charge.deadline - now);
        }
    }

    Status status(Pos pos, long now) {
        for (Charge charge : charges) if (charge.logs.contains(pos)) return new Status(charge, now);
        for (Charge charge : charges) if (charge.shell.contains(pos)) return new Status(charge, now);
        return null;
    }

    boolean empty() { return charges.isEmpty(); }

    Probe ignite(World world, Pos start, Pos opening, long now) {
        if (world.read(start) != Material.LOG) return Probe.PASS;
        Set<Pos> logs = new LinkedHashSet<>();
        ArrayDeque<Pos> pending = new ArrayDeque<>();
        pending.add(start);
        while (!pending.isEmpty() && logs.size() <= PortSettings.active.charcoalMaxLogs) {
            Pos pos = pending.removeFirst();
            if (!logs.contains(pos) && world.read(pos) == Material.LOG) {
                logs.add(pos);
                pending.addAll(pos.adjacent());
            }
        }
        for (Charge charge : charges) if (!Collections.disjoint(logs, charge.logs)) return Probe.INVALID;
        int faces = 0, sealed = 0;
        boolean leak = false;
        for (Pos pos : logs) {
            for (Pos neighbor : pos.adjacent()) {
                if (logs.contains(neighbor)) continue;
                faces++;
                if (world.read(neighbor) == Material.SEAL) sealed++;
                else if (!neighbor.equals(opening)) leak = true;
            }
        }
        if (2 * sealed < faces) return Probe.PASS;
        if (logs.size() < PortSettings.active.charcoalMinLogs || logs.size() > PortSettings.active.charcoalMaxLogs || leak || !start.adjacent().contains(opening)
                || world.read(opening) != Material.OTHER) return Probe.INVALID;
        charges.add(new Charge(logs, opening, now + PortSettings.active.charcoalSealWindow, false));
        return Probe.LIT;
    }

    boolean tick(World world, long now) {
        boolean changed = false;
        Iterator<Charge> iterator = charges.iterator();
        while (iterator.hasNext()) {
            Charge charge = iterator.next();
            boolean unloaded = false, damaged = false, closed = false;
            for (Pos p : charge.logs) {
                Material state = world.read(p);
                unloaded |= state == Material.UNLOADED;
                damaged |= state != Material.LOG;
            }
            for (Pos p : charge.shell) {
                Material state = world.read(p);
                unloaded |= state == Material.UNLOADED;
                if (p.equals(charge.opening)) closed = state == Material.SEAL;
                else damaged |= state != Material.SEAL;
            }
            if (unloaded) continue;
            if (!charge.sealed) {
                if (!damaged && closed && now <= charge.deadline) {
                    charge.sealed = true;
                    charge.deadline = now + PortSettings.active.charcoalCarbonizeDuration;
                    changed = true;
                    continue;
                }
                if (!damaged && now < charge.deadline) continue;
            } else {
                if (!damaged && closed && now < charge.deadline) continue;
                materialize(world, charge, now >= charge.deadline
                        ? PortSettings.active.charcoalNormalYield : PortSettings.active.charcoalBreachedYield);
            }
            iterator.remove();
            changed = true;
        }
        return changed;
    }

    private static void materialize(World world, Charge charge, double multiplier) {
        List<Pos> remaining = new ArrayList<>();
        for (Pos pos : charge.logs) if (world.read(pos) == Material.LOG) remaining.add(pos);
        remaining.sort(Comparator.comparingInt((Pos p) -> p.y).thenComparingInt(p -> p.x).thenComparingInt(p -> p.z));
        for (Pos pos : remaining) world.remove(pos);
        int amount = (int) (remaining.size() * (float) multiplier);
        for (Pos pos : remaining) {
            if (amount == 0) break;
            int size = Math.min(4, amount);
            world.pile(pos, size);
            amount -= size;
        }
    }

    private static void write(List<Integer> data, Pos p) {
        data.add(p.x);
        data.add(p.y);
        data.add(p.z);
    }

    // All supported NBT versions have int arrays. Each charge carries its own bounded position count.
    int[] save() {
        List<Integer> data = new ArrayList<>();
        for (Charge charge : charges) {
            data.add(charge.logs.size());
            data.add(charge.sealed ? 1 : 0);
            data.add((int) (charge.deadline >>> 32));
            data.add((int) charge.deadline);
            write(data, charge.opening);
            for (Pos pos : charge.logs) write(data, pos);
        }
        return data.stream().mapToInt(Integer::intValue).toArray();
    }

    private static Pos read(int[] data, int i) { return new Pos(data[i], data[i + 1], data[i + 2]); }

    void load(int[] data) {
        charges.clear();
        int i = 0;
        while (i + 7 <= data.length) {
            int count = data[i++];
            if (count < 4 || count > 256 || data.length - i < 6 + count * 3) return;
            boolean sealed = data[i++] == 1;
            long deadline = ((long) data[i++] << 32) | (data[i++] & 0xffffffffL);
            Pos opening = read(data, i);
            i += 3;
            Set<Pos> logs = new LinkedHashSet<>();
            for (int j = 0; j < count; j++, i += 3) logs.add(read(data, i));
            Charge charge = new Charge(logs, opening, deadline, sealed);
            if (logs.size() == count && charge.shell.contains(opening)) charges.add(charge);
        }
    }
}
