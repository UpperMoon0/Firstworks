package com.nstut.firstworks;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Predicate;

final class ResinSupport {
    private ResinSupport() {}

    static <P, D> boolean living(P origin, D[] directions, BiFunction<P, D, P> move,
                                 Predicate<P> log, Predicate<P> naturalLeaf) {
        if (!log.test(origin)) return false;
        ArrayDeque<P> queue = new ArrayDeque<>();
        Set<P> seen = new HashSet<>();
        queue.add(origin);
        while (!queue.isEmpty() && seen.size() < 512) {
            P current = queue.removeFirst();
            if (!seen.add(current)) continue;
            for (D direction : directions) {
                P next = move.apply(current, direction);
                if (naturalLeaf.test(next)) return true;
                if (!seen.contains(next) && log.test(next)) queue.addLast(next);
            }
        }
        return false;
    }
}
