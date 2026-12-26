package com.nstut.firstworks;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

/** Discover loaded outlets on demand. No ticking pipes, cached topology or chunk tickets. */
public final class Airflow {
    public static final int PIPE = -2;
    public static final int CLOSED = -1;
    private static final int MAX_PIPES = 256;

    private Airflow() {}

    /** Reserve in ticks orders outlets, with breadth-first distance breaking ties. */
    public static <P> List<P> outlets(P nozzle, BiFunction<P, Integer, P> neighbor, ToIntFunction<P> reserve) {
        ArrayDeque<P> pending = new ArrayDeque<>();
        HashSet<P> seen = new HashSet<>();
        List<P> targets = new ArrayList<>();
        java.util.Map<P, Integer> scores = new java.util.HashMap<>();
        pending.add(nozzle);
        seen.add(nozzle);
        int pipes = 0;
        while (!pending.isEmpty()) {
            P pos = pending.remove();
            int score = reserve.applyAsInt(pos);
            if (score >= 0) {
                targets.add(pos);
                scores.put(pos, score);
            } else if (score == PIPE && pipes++ < MAX_PIPES) {
                for (int side = 0; side < 6; side++) {
                    P next = neighbor.apply(pos, side);
                    if (seen.add(next)) pending.add(next);
                }
            }
        }
        targets.sort(Comparator.comparingInt(scores::get));
        return targets;
    }
}
