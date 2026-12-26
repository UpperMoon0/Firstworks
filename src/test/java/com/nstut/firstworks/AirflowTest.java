package com.nstut.firstworks;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AirflowTest {
    @Test void lowestReserveWinsThenNearestAndEachNodeIsReadOnce() {
        var seen = new HashSet<Integer>();
        var outlets = Airflow.outlets(0, (p, side) -> side == 0 ? p + 1 : side == 1 ? p - 1 : p + 10, p -> {
            assertTrue(seen.add(p), "Repeated query for " + p);
            if (p >= 0 && p <= 3) return Airflow.PIPE;
            if (p == 10 || p == 11) return 200;
            if (p == 12) return 20;
            if (p == 13) return Integer.MAX_VALUE;
            return Airflow.CLOSED;
        });
        assertEquals(List.of(12, 10, 11, 13), outlets);
    }

    @Test void largeNetworksAreBoundedAndDirectConnectionsStillWork() {
        var seen = new HashSet<Integer>();
        assertTrue(Airflow.outlets(0, (p, side) -> p * 6 + side + 1, p -> {
            seen.add(p);
            return Airflow.PIPE;
        }).isEmpty());
        assertEquals(1 + 256 * 6, seen.size());
        assertEquals(List.of(0), Airflow.outlets(0, (p, side) -> fail("Traversed a furnace"), p -> 0));
    }
}
