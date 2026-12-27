package com.nstut.firstworks;

import java.util.*;
import java.util.function.*;

/** All amounts are mB. Only individual blocks own air, never the network snapshot. */
public final class Airflow {
    private Airflow() {}
    public static final int MAX_PIPES = 256;

    public static final class Tank {
        public Object journal; // Loader-owned transaction state, never persisted.
        public int amount;
        // Unpaid twentieths of a mB survive shutdown, cooling and reload.
        public int fraction;
        public long lastPump = Long.MIN_VALUE, swept = Long.MIN_VALUE;
        public Runnable changed = () -> {};

        public void restore(int stored, int remainder, int capacity) {
            amount = Math.max(0, Math.min(stored, capacity));
            fraction = Math.max(0, Math.min(19, remainder));
        }

        public void set(int value) {
            if (amount == value) return;
            amount = value;
            changed.run();
        }

        public boolean canSupply(int perSecond) {
            return amount > 0 && (fraction + perSecond) / 20 <= amount;
        }

        public void consume(int perSecond) {
            if (perSecond <= 0 || !canSupply(perSecond)) return;
            int units = fraction + perSecond;
            fraction = units % 20;
            set(Math.max(0, amount - units / 20));
        }
    }

    public static int demand(double heat, double base, double max, int low, int medium, int high) {
        if (heat < base || max <= base) return 0;
        return heat < 950 ? low : heat < 1050 ? medium : high;
    }

    public static int seconds(double heat, double target, double rise) {
        return rise > 0 ? (int)Math.ceil(Math.max(0, target - heat) / (rise * 20)) : 0;
    }

    /** Adapter for one physical tank or a loaded pipe component. No speculative writes. */
    public static final class Port {
        public final boolean input, output;
        private final int limit;
        private final Supplier<Grid> network;
        public Port(boolean input, boolean output, int limit, Supplier<List<Tank>> tanks) {
            this(limit, () -> {
                Grid local = new Grid();
                local.pipes.addAll(tanks.get());
                return local;
            }, input, output);
        }
        public Port(int limit, Supplier<Grid> network) {
            this(limit, network, true, true);
        }
        private Port(int limit, Supplier<Grid> network, boolean input, boolean output) {
            this.input = input;
            this.output = output;
            this.limit = limit;
            this.network = network;
        }
        public int capacity() { return limit * network.get().pipes.size(); }
        public int stored() { return network.get().available(limit); }
        public int transfer(boolean fill, int requested, BiConsumer<Tank, Integer> write) {
            if (requested <= 0 || !(fill ? input : output)) return 0;
            Grid grid = network.get();
            int available = grid.available(limit);
            int allowed = Math.min(requested, fill ? limit * grid.pipes.size() - available : available);
            int left = allowed;
            // A connected nozzle backs the pipe reserve even without a lit Smelter.
            // Never push into an output-only Bellows or expose more than the pipe capacity.
            if (!fill) {
                for (Tank tank : grid.sources) {
                    int moved = Math.min(left, tank.amount);
                    if (write != null && moved > 0) write.accept(tank, tank.amount - moved);
                    left -= moved;
                    if (left == 0) break;
                }
            }
            for (Tank tank : grid.pipes) {
                int moved = Math.min(left, fill ? Math.max(0, limit - tank.amount) : tank.amount);
                if (write != null && moved > 0) write.accept(tank, tank.amount + (fill ? moved : -moved));
                left -= moved;
                if (left == 0) break;
            }
            return allowed - left;
        }
    }

    public static final class Grid {
        public final List<Tank> pipes = new ArrayList<>(), sources = new ArrayList<>(), sinks = new ArrayList<>();
        public int demand;
        public int stored() { return total(pipes) + total(sources); }
        public int available(int limit) { return Math.min(stored(), limit * pipes.size()); }
        private static int total(List<Tank> tanks) {
            int n = 0;
            for (Tank tank : tanks) n += tank.amount;
            return n;
        }

        // Raise the lowest reserves together. Rotate odd millibuckets between tied consumers.
        private int share(List<Tank> tanks, int capacity, int supply, long now) {
            if (supply <= 0 || tanks.isEmpty()) return 0;
            int lo = 0, hi = capacity;
            while (lo < hi) {
                int mid = (hi + lo + 1) / 2;
                int need = 0;
                for (Tank t : tanks) need += Math.max(0, mid - t.amount);
                if (need > supply) hi = mid - 1;
                else lo = mid;
            }
            int left = supply;
            for (Tank t : tanks) {
                int add = Math.max(0, lo - t.amount);
                t.set(t.amount + add);
                left -= add;
            }
            if (lo < capacity) {
                int start = (int)Math.floorMod(now / 10, (long)tanks.size());
                for (int i = 0; i < tanks.size() && left > 0; i++) {
                    Tank t = tanks.get((start + i) % tanks.size());
                    if (t.amount == lo) { t.set(lo + 1); left--; }
                }
            }
            return supply - left;
        }

        private int take(List<Tank> tanks, int amount) {
            for (Tank tank : tanks) {
                if (amount == 0) break;
                int n = Math.min(tank.amount, amount);
                tank.set(tank.amount - n);
                amount -= n;
            }
            return amount;
        }

        public void distribute(long now, int pipeCap, int sinkCap) {
            for (Tank t : pipes) t.swept = now;
            int sent = share(sinks, sinkCap, stored(), now);
            take(pipes, take(sources, sent));
            take(sources, share(pipes, pipeCap, total(sources), now));
        }

        public boolean pump(Tank source, long now, int cooldown, int production, int sourceCap, int pipeCap, int sinkCap) {
            if (source.lastPump != Long.MIN_VALUE && now >= source.lastPump && now - source.lastPump < cooldown) return false;
            if (!sources.contains(source)) sources.add(source);
            distribute(now, pipeCap, sinkCap);
            int room = Math.max(0, sourceCap - source.amount);
            for (Tank t : pipes) room += Math.max(0, pipeCap - t.amount);
            for (Tank t : sinks) room += Math.max(0, sinkCap - t.amount);
            int made = Math.min(room, production);
            if (made <= 0) return false;
            source.lastPump = now;
            int left = made - share(sinks, sinkCap, made, now);
            left -= share(pipes, pipeCap, left, now);
            source.set(source.amount + left);
            source.changed.run();
            return true;
        }
    }

    /** Traverse a bounded loaded component. Only pipes relay air, endpoints never bridge lines. */
    public interface Access<P> {
        P next(P from, int side);
        Tank pipe(P pos);
        Tank source(P pos, P nozzle);
        Tank sink(P pos);
        int demand(P pos);
    }

    public static <P> Grid scan(Access<P> access, P start) {
        Grid grid = new Grid();
        ArrayDeque<P> queue = new ArrayDeque<>();
        Set<P> seen = new HashSet<>();
        queue.add(start);
        seen.add(start);
        while (!queue.isEmpty()) {
            P pos = queue.remove();
            Tank pipe = access.pipe(pos);
            if (pipe == null) {
                Tank sink = access.sink(pos);
                if (sink != null) {
                    grid.sinks.add(sink);
                    grid.demand += access.demand(pos);
                }
                continue;
            }
            if (grid.pipes.size() >= MAX_PIPES) continue;
            grid.pipes.add(pipe);
            for (int i = 0; i < 6; i++) {
                P next = access.next(pos, i);
                // A nozzle may face a different side of an already visited junction.
                Tank source = access.source(next, pos);
                if (source != null) {
                    if (!grid.sources.contains(source)) grid.sources.add(source);
                } else if (seen.add(next)) queue.add(next);
            }
        }
        return grid;
    }
}
