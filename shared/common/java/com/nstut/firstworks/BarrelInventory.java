package com.nstut.firstworks;

import java.util.function.Consumer;

/** Shared server-side rules. Real stacks are saved by each loader, never reduced to IDs on disk. */
abstract class BarrelInventory<S> {
    final BarrelProcess process = new BarrelProcess();
    S input;
    S output;

    BarrelInventory(S empty) {
        input = output = empty;
    }

    abstract int count(S stack);
    abstract int limit(S stack);
    abstract S copy(S stack, int count);
    abstract String id(S stack);
    abstract boolean same(S a, S b);
    abstract S create(String item, int count);
    abstract void consume(S stack, int count);

    boolean insert(S held, boolean creative) {
        if (count(held) == 0 || WaterRecipe.find(id(held)) == null) return false;
        if (count(input) > 0 && !same(input, held)) return false;
        if (count(input) >= limit(held)) return false;
        input = copy(held, count(input) + 1);
        if (!creative) consume(held, 1);
        process.progress = 0;
        return true;
    }

    boolean transferBucket(S held, boolean creative, Consumer<S> give) {
        if (count(held) == 0) return false;
        String item = id(held);
        boolean clay = item.equals("firstworks:clay_bucket") || item.equals("firstworks:water_clay_bucket");
        String full = clay ? "firstworks:water_clay_bucket" : "minecraft:water_bucket";
        String empty = clay ? "firstworks:clay_bucket" : "minecraft:bucket";
        boolean fill = item.equals(full);
        if (!fill && !item.equals(empty)) return false;
        if (!(fill ? process.fill(1000) : process.drain(1000))) return false;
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

    boolean tick(boolean sealed) {
        if (!sealed || count(input) == 0 || count(output) != 0 || process.water == 0) {
            boolean changed = process.progress != 0;
            process.progress = 0;
            return changed;
        }
        WaterRecipe rule = WaterRecipe.find(id(input));
        if (rule == null) return false;
        int previous = process.progress;
        int batches = process.tick(true, rule, count(input), limit(create(rule.result, 1)));
        if (batches > 0) {
            output = create(rule.result, batches * rule.yield);
            consume(input, batches * rule.count);
            return true;
        }
        return process.progress != previous && process.progress % 200 == 0;
    }
}
