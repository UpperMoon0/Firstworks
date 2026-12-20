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
    enum Probe {
        PASS, LIT, TOO_SMALL, TOO_LARGE, ALREADY_LIT, NEED_OPENING, UNSEALED;

        String key() { return "message.firstworks.charcoal." + name().toLowerCase(java.util.Locale.ROOT); }
        Object[] arguments() {
            if (this == TOO_SMALL) return new Object[]{PortSettings.active.charcoalMinLogs};
            if (this == TOO_LARGE) return new Object[]{PortSettings.active.charcoalMaxLogs};
            return new Object[0];
        }
    }
    enum Sound { IGNITE, FIRE, SEAL, GRAVEL, EXTINGUISH, BREAK, CRACKLE }
    enum Particle { COSY, FLAME, SMALL_FLAME, SIGNAL, SMOKE, ASH }
    enum Material { UNLOADED, LOG, SEAL, OTHER }
    interface World {
        Material read(Pos pos);
        void remove(Pos pos);
        void pile(Pos pos, int amount);
        default void sound(Pos pos, Sound sound, float volume, float pitch) {}
        default void particles(Particle kind, double x, double y, double z, int amount,
                               double width, double height, double speed) {}
        default void burst(Pos pos, Particle kind, double y, int amount, double width, double height, double speed) {
            particles(kind, pos.x + .5, pos.y + y, pos.z + .5, amount, width, height, speed);
        }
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
        boolean overlaps = false;
        for (Charge charge : charges) if (!Collections.disjoint(logs, charge.logs)) overlaps = true;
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
        if (!overlaps && 2 * sealed < faces) return Probe.PASS;
        if (logs.size() < PortSettings.active.charcoalMinLogs) return Probe.TOO_SMALL;
        if (logs.size() > PortSettings.active.charcoalMaxLogs) return Probe.TOO_LARGE;
        if (overlaps) return Probe.ALREADY_LIT;
        if (!start.adjacent().contains(opening) || world.read(opening) != Material.OTHER) return Probe.NEED_OPENING;
        if (leak) return Probe.UNSEALED;
        charges.add(new Charge(logs, opening, now + PortSettings.active.charcoalSealWindow, false));
        world.sound(opening, Sound.IGNITE, .85F, .7F);
        world.sound(opening, Sound.FIRE, .7F, .9F);
        world.burst(opening, Particle.COSY, .5, 10, .15, .15, .02);
        world.burst(opening, Particle.FLAME, .35, 6, .12, .12, .015);
        return Probe.LIT;
    }

    private static void smoke(World world, Charge charge, long now) {
        if (now % 20 != 0) return;
        if (!charge.sealed) {
            world.burst(charge.opening, Particle.COSY, .6, 3, .12, .1, .01);
            world.burst(charge.opening, Particle.SMALL_FLAME, .35, 1, .08, .08, .005);
            if (now % 40 == 0) world.sound(charge.opening, Sound.CRACKLE, .35F, .9F);
            return;
        }
        java.util.concurrent.ThreadLocalRandom random = java.util.concurrent.ThreadLocalRandom.current();
        List<Pos> logs = new ArrayList<>(charge.logs);
        int points = Math.min(3, 1 + logs.size() / 32);
        for (int i = 0; i < points; i++) {
            Pos top = logs.get(random.nextInt(logs.size()));
            do { top = new Pos(top.x, top.y + 1, top.z); } while (charge.logs.contains(top));
            world.particles(Particle.SMOKE, top.x + .2 + random.nextDouble() * .6, top.y + 1.02,
                    top.z + .2 + random.nextDouble() * .6, 1, .02, .02, .005);
        }
        if (now % 60 == 0) world.sound(charge.opening, Sound.CRACKLE, .12F, .6F);
    }

    boolean tick(World world, long now) {
        boolean changed = false;
        Iterator<Charge> iterator = charges.iterator();
        while (iterator.hasNext()) {
            Charge charge = iterator.next();
            boolean unloaded = false, closed = false;
            Pos breach = null;
            for (Pos p : charge.logs) {
                Material state = world.read(p);
                unloaded |= state == Material.UNLOADED;
                if (state != Material.LOG) breach = p;
            }
            for (Pos p : charge.shell) {
                Material state = world.read(p);
                unloaded |= state == Material.UNLOADED;
                if (p.equals(charge.opening)) closed = state == Material.SEAL;
                else if (state != Material.SEAL) breach = p;
            }
            if (unloaded) continue;
            if (!charge.sealed) {
                if (breach == null && closed && now <= charge.deadline) {
                    world.sound(charge.opening, Sound.SEAL, .75F, .6F);
                    world.sound(charge.opening, Sound.GRAVEL, .8F, .65F);
                    charge.sealed = true;
                    charge.deadline = now + PortSettings.active.charcoalCarbonizeDuration;
                    changed = true;
                    continue;
                }
                if (breach == null && now < charge.deadline) {
                    smoke(world, charge, now);
                    continue;
                }
            } else {
                if (!closed) breach = charge.opening;
                if (now < charge.deadline) {
                    if (breach == null) {
                        smoke(world, charge, now);
                        continue;
                    }
                    world.sound(breach, Sound.EXTINGUISH, 1F, .5F);
                    world.sound(breach, Sound.SEAL, .8F, .6F);
                    world.burst(breach, Particle.SIGNAL, .8, 12, .25, .25, .04);
                    world.burst(breach, Particle.SMOKE, .5, 16, .35, .35, .02);
                }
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
            world.burst(pos, Particle.ASH, .4, 3, .2, .2, .01);
            amount -= size;
        }
        world.sound(charge.opening, Sound.EXTINGUISH, .7F, .8F);
        world.sound(charge.opening, Sound.BREAK, .8F, .75F);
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
