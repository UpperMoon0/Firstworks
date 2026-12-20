package com.nstut.firstworks;

import java.util.function.Consumer;

/** Shared server-side rules. Real stacks are saved by each loader, never reduced to IDs on disk. */
abstract class BarrelInventory<S> extends ProcessingSlots<S> {
    boolean cancelled;
    final BarrelProcess process = new BarrelProcess();

    BarrelInventory(S empty) { super(empty); }

    String appearance(S stack) { return ""; }

    BarrelRule find(String item) { return BarrelRule.find(item); }

    int accept(S stack, int requested, boolean simulate) {
        if (requested <= 0 || count(stack) == 0 || find(id(stack)) == null) return 0;
        if (count(input) > 0 && !same(input, stack)) return 0;
        int amount = Math.min(requested, Math.min(limit(stack), 64) - count(input));
        if (amount <= 0) return 0;
        if (!simulate) {
            input = copy(stack, count(input) + amount);
            process.progress = 0;
        }
        return amount;
    }

    boolean insert(S held, boolean creative) {
        if (accept(held, 1, false) == 0) return false;
        if (!creative) consume(held, 1);
        return true;
    }

    boolean transferBucket(S held, boolean creative, Consumer<S> give) {
        if (count(held) == 0) return false;
        String item = id(held);
        boolean clay = item.equals("firstworks:clay_bucket") || item.equals("firstworks:water_clay_bucket")
                || item.equals("firstworks:tannin_clay_bucket");
        String water = clay ? "firstworks:water_clay_bucket" : "minecraft:water_bucket";
        String tannin = clay ? "firstworks:tannin_clay_bucket" : "firstworks:tannin_solution_bucket";
        String empty = clay ? "firstworks:clay_bucket" : "minecraft:bucket";
        boolean fill = item.equals(water) || item.equals(tannin);
        if (!fill && !item.equals(empty)) return false;
        boolean solution = fill ? item.equals(tannin) : process.brewed > 0 || process.tannin > 0;
        String full = solution ? tannin : water;
        if (fill) {
            if (!(solution ? process.fillTannin(1000) : process.fill(1000))) return false;
        } else if (!(solution ? process.drainTannin(1000) : process.drain(1000))) return false;
        if (!creative) consume(held, 1);
        if (!creative || !fill) give.accept(create(fill ? empty : full, 1));
        return true;
    }

    boolean collect(boolean sneaking, Consumer<S> give) {
        if (sneaking && count(input) > 0) {
            give.accept(copy(input, count(input)));
            consume(input, count(input));
        } else if (count(output) > 0) {
            give.accept(copy(output, count(output)));
            consume(output, count(output));
        } else return false;
        process.progress = 0;
        return true;
    }

    abstract S wash(S fleece, int amount);

    boolean tick(boolean sealed) {
        if (!sealed || count(input) == 0 || count(output) != 0 || (process.water == 0 && process.tannin == 0)) {
            boolean changed = process.progress != 0 || cancelled;
            cancelled = false;
            process.progress = 0;
            return changed;
        }
        BarrelRule rule = find(id(input));
        if (rule == null || cancelled) return false;
        int space = rule.brewsTannin ? BarrelProcess.CAPACITY - process.brewed : limit(create(rule.result, 1));
        if (process.progress == 0) {
            int size = rule.batches(count(input), rule.needsTannin ? process.tannin : process.water, space);
            if (size > 0 && event("barrelProcess", true, rule.recipeId, copy(input, size * rule.count),
                    rule.brewsTannin ? output : create(rule.result, size * rule.yield), copy(input, 0))) {
                cancelled = true;
                return true;
            }
        }
        int previous = process.progress;
        int batches = process.tick(true, rule, count(input), space);
        if (batches > 0) {
            int amount = batches * rule.yield;
            if (!rule.brewsTannin) {
                output = WorkshopCraft.CLEAN.equals(rule.result) ? wash(input, amount) : create(rule.result, amount);
            }
            S consumed = copy(input, batches * rule.count);
            consume(input, batches * rule.count);
            event("barrelProcess", false, rule.recipeId, consumed, output, copy(consumed, 0));
            return true;
        }
        return process.progress != previous && process.progress % 200 == 0;
    }
}
