package com.nstut.firstworks;

import java.util.function.BooleanSupplier;
import java.util.function.Function;

final class WorkshopProbe {
    private WorkshopProbe() {}

    static <S> void creative(Iterable<S> stacks, Function<S, String> identifier,
                             Function<S, String> appearance, boolean scripted) {
        java.util.Set<String> found = new java.util.HashSet<>();
        for (S stack : stacks) {
            String id = identifier.apply(stack);
            if (!id.startsWith("firstworks:") && !id.contains(":smoked_oak_")) continue;
            if (!found.add(id + "/" + appearance.apply(stack)))
                throw new AssertionError("Duplicate creative variant " + id);
        }
        for (String id : new String[]{"firstworks:tree_bark", WorkshopCraft.RAW, WorkshopCraft.CLEAN,
                "firstworks:barrel", "firstworks:loom", "firstworks:hand_spindle", "firstworks:stone_hammer"})
            CreativeEntries.appearances(id, value -> {
                if (!found.contains(id + "/" + value)) throw new AssertionError("Missing creative entry " + id + "/" + value);
            });
        if (scripted || Boolean.getBoolean("firstworks.testConfiguredWood")) {
            String prefix = Boolean.getBoolean("firstworks.testConfiguredWood") ? "packtest:" : "kubejs:";
            if (!found.contains(prefix + "smoked_oak_barrel/") || !found.contains(prefix + "smoked_oak_loom/"))
                throw new AssertionError("Missing custom wood family in creative inventory");
            if (!FirstworksJei.catalysts("barrel").contains(prefix + "smoked_oak_barrel")
                    || !FirstworksJei.catalysts("loom").contains(prefix + "smoked_oak_loom"))
                throw new AssertionError("Missing custom wood family in JEI catalysts");
        }
    }

    static void barrel(BarrelInventory<?> slots, Runnable pulse, BooleanSupplier sealed, Runnable useOffhand) {
        // The falling edge must leave the lid open until a second rising edge.
        pulse.run();
        if (sealed.getAsBoolean()) throw new AssertionError("barrel did not stay open after pulse");
        useOffhand.run();
        if (slots.process.water != 1000)
            throw new AssertionError("offhand bucket did not supply exactly one bucket");
        slots.process.restore(0, 0);
        pulse.run();
        if (!sealed.getAsBoolean()) throw new AssertionError("second pulse did not reseal barrel");
    }
}
