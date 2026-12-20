package com.nstut.firstworks;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntFunction;

/** Per-player cooldowns are independent of the station that produced the message. */
final class PlayerFeedback {
    static final PlayerFeedback HEAT = new PlayerFeedback(40);
    static final PlayerFeedback BARREL = new PlayerFeedback(20);
    private final Map<Object, Long> last = new WeakHashMap<>();
    private final int delay;

    PlayerFeedback(int delay) { this.delay = delay; }

    synchronized boolean due(Object player, long now) {
        Long previous = last.get(player);
        if (previous != null && now >= previous && now - previous < delay) return false;
        last.put(player, now);
        return true;
    }

    static <S> boolean fits(ProcessingSlots<S> slots, S stack, IntFunction<S> inventory, S offhand) {
        int remaining = slots.count(stack);
        int limit = Math.min(64, slots.limit(stack));
        // 9 hotbar and 27 backpack slots. An empty offhand is never a destination.
        for (int i = 0; i < 36; i++) {
            S slot = inventory.apply(i);
            if (slots.count(slot) == 0) remaining -= limit;
            else if (slots.same(slot, stack)) remaining -= Math.max(0, limit - slots.count(slot));
            if (remaining <= 0) return true;
        }
        return slots.count(offhand) > 0 && slots.same(offhand, stack) && remaining <= limit - slots.count(offhand);
    }
}
