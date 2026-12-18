package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class ResinSupportTest {
    private boolean tree(int start, int leaf) {
        return ResinSupport.living(start, new Integer[]{1, -1}, Integer::sum,
                pos -> pos >= 0 && pos < leaf, pos -> pos == leaf);
    }

    @Test public void traversalHandlesCyclesAndStopsAt512Logs() {
        assertTrue(tree(0, 512));
        assertFalse(tree(0, 513));
        assertFalse(tree(-1, 3));
        assertFalse(ResinSupport.living(0, new Integer[]{1, -1}, Integer::sum,
                pos -> pos == 0 || pos == 1 || pos == 3, pos -> pos == 4));
    }
}
