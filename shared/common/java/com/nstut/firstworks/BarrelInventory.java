package com.nstut.firstworks;

import java.util.function.Consumer;

/** Shared server-side rules. Real stacks are saved by each loader, never reduced to IDs on disk. */
abstract class BarrelInventory<S> extends ProcessingSlots<S> {
    final BarrelProcess process = new BarrelProcess();

    S byproduct;

    BarrelInventory(S empty) { super(empty); byproduct = empty; }

    boolean hasOutput() { return count(output) > 0 || count(byproduct) > 0; }

    float roll() { return java.util.concurrent.ThreadLocalRandom.current().nextFloat(); }

    String appearance(S stack) { return ""; }

    BarrelRule find(String item) { return BarrelRule.find(item); }

    BarrelRule matching(S stack, java.util.function.Predicate<BarrelRule> test) {
        BarrelRule rule = find(id(stack));
        return rule != null && test.test(rule) ? rule : null;
    }

    int space(BarrelRule rule) {
        if (!rule.hasItem) return 0;
        int max = limit(decorate(create(rule.result, 1), rule.components));
        if (rule.byproduct == null) return max;
        S bonus = create(rule.byproduct, 1);
        return count(bonus) == 0 ? 0 : Math.min(max, limit(bonus) / rule.bonusCount * rule.yield);
    }

    BarrelRule current(boolean sealed) {
        if (count(input) == 0) return null;
        return matching(input, rule -> process.batches(sealed, rule, count(input), space(rule)) > 0);
    }

    int accept(S stack, int requested, boolean simulate) {
        if (requested <= 0 || count(stack) == 0 || matching(stack, rule -> true) == null) return 0;
        if (count(input) > 0 && !same(input, stack)) return 0;
        int amount = Math.min(requested, Math.min(limit(stack), 64) - count(input));
        if (amount <= 0) return 0;
        if (!simulate) {
            input = copy(stack, count(input) + amount);
            process.cancelled = false;
            process.progress = 0;
        }
        return amount;
    }

    boolean insert(S held, boolean creative) {
        if (accept(held, 1, false) == 0) return false;
        if (!creative) consume(held, 1);
        return true;
    }

    enum Use { OPEN, CLOSE, INSERT, POUR, FILL, BOTTLE, COLLECT, NATIVE, IGNORED, EMPTY, INCOMPATIBLE, CAPACITY, REFUSED }

    Use rejected(String fluid, int volume, Object data) {
        if (volume <= 0) return process.freeSpace() == BarrelProcess.CAPACITY ? Use.EMPTY : Use.REFUSED;
        if (process.amount(false) > 0 && (!process.fluid(false).equals(fluid)
                || !java.util.Objects.equals(process.inputData, data))) return Use.INCOMPATIBLE;
        return volume > process.freeSpace() ? Use.CAPACITY : Use.REFUSED;
    }

    Use use(S held, boolean sealed, boolean sneak, boolean creative, boolean waterBottle, boolean bucket,
            Consumer<S> give, java.util.function.Supplier<Use> transfer) {
        if (sealed) return Use.OPEN;
        if (count(held) == 0) return collect(sneak, give) ? Use.COLLECT : Use.CLOSE;
        if (sneak && insert(held, creative)) return Use.INSERT;
        if (waterBottle) {
            if (!process.fill(250)) return rejected(BarrelRule.WATER, 250, null);
            if (!creative) {
                consume(held, 1);
                give.accept(create("minecraft:glass_bottle", 1));
            }
            return Use.BOTTLE;
        }
        if (bucket) {
            String item = id(held);
            boolean drain = item.equals("minecraft:bucket") || item.equals("firstworks:clay_bucket");
            if (!transferBucket(held, creative, give))
                return rejected(item.contains("tannin") ? BarrelRule.TANNIN : BarrelRule.WATER, drain ? 0 : 1000, null);
            return drain ? Use.FILL : Use.POUR;
        }
        Use result = transfer.get();
        if (result != Use.IGNORED) return result;
        if (!sneak && hasOutput() && collect(false, give)) return Use.COLLECT;
        return insert(held, creative) ? Use.INSERT : Use.IGNORED;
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
        boolean outputTank = !fill && process.brewed > 0;
        String fluid = process.fluid(outputTank);
        if (!fill && !BarrelRule.WATER.equals(fluid) && !BarrelRule.TANNIN.equals(fluid)) return false;
        boolean solution = fill ? item.equals(tannin) : BarrelRule.TANNIN.equals(fluid);
        String full = solution ? tannin : water;
        if (fill) {
            if (!(solution ? process.fillTannin(1000) : process.fill(1000))) return false;
        } else if (process.amount(outputTank) < 1000
                || process.transfer(outputTank, fluid, false, 1000, true) != 1000) return false;
        if (!creative) consume(held, 1);
        if (!creative || !fill) give.accept(create(fill ? empty : full, 1));
        return true;
    }

    boolean collect(boolean sneaking, Consumer<S> give) {
        if (sneaking && count(input) > 0) {
            give.accept(copy(input, count(input)));
            consume(input, count(input));
        } else if (hasOutput()) {
            if (count(output) > 0) {
                give.accept(copy(output, count(output)));
                consume(output, count(output));
            }
            if (count(byproduct) > 0) {
                give.accept(copy(byproduct, count(byproduct)));
                consume(byproduct, count(byproduct));
            }
        } else return false;
        process.progress = 0;
        return true;
    }

    abstract S wash(S fleece, int amount);

    private S batchResult(BarrelRule rule, int batches) {
        int amount = batches * rule.yield;
        S result = WorkshopCraft.CLEAN.equals(rule.result) && WorkshopCraft.RAW.equals(id(input))
                ? wash(input, amount) : create(rule.result, amount);
        return decorate(result, rule.components);
    }

    // Completion drains the last portion before posting the event. Preserve its identity for that callback.
    String eventFluid;
    Object eventFluidData;

    private boolean barrelEvent(boolean start, BarrelRule rule, S consumed, S result, String fluid, Object data) {
        eventFluid = fluid;
        eventFluidData = data;
        try {
            return event("barrelProcess", start, rule.recipeId, consumed, result, copy(consumed, 0));
        } finally {
            eventFluid = null;
            eventFluidData = null;
        }
    }

    void lidChanged() {
        process.cancelled = false;
        process.progress = 0;
        process.activeRecipe = "";
    }

    boolean tick(boolean sealed) {
        if (process.cancelled) return false;
        BarrelRule rule = !hasOutput() && process.amount(false) > 0 ? current(sealed) : null;
        if (rule == null) {
            boolean changed = process.progress != 0;
            process.progress = 0;
            return changed;
        }
        if (rule.recipeId != null && !process.activeRecipe.equals(rule.recipeId)) {
            if (!process.activeRecipe.isEmpty()) process.progress = 0;
            process.activeRecipe = rule.recipeId;
        }
        String fluid = process.fluid(false);
        Object data = process.inputData;
        int space = space(rule);
        if (process.progress == 0) {
            int size = process.batches(sealed, rule, count(input), space);
            if (size > 0 && barrelEvent(true, rule, copy(input, size * rule.count),
                    rule.hasItem ? batchResult(rule, size) : output, fluid, data)) {
                process.cancelled = true;
                return true;
            }
        }
        int previous = process.progress;
        int batches = process.tick(sealed, rule, count(input), space);
        if (batches > 0) {
            if (rule.hasItem) output = batchResult(rule, batches);
            if (rule.byproduct != null) {
                int amount = 0;
                for (int i = 0; i < batches; i++)
                    if (roll() < rule.bonusChance) amount += rule.bonusCount;
                if (amount > 0) byproduct = create(rule.byproduct, amount);
            }
            S consumed = copy(input, batches * rule.count);
            consume(input, batches * rule.count);
            barrelEvent(false, rule, consumed, output, fluid, data);
            return true;
        }
        return process.progress != previous && process.progress % 200 == 0;
    }
}
