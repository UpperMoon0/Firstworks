package com.nstut.firstworks;

import org.junit.Test;
import static org.junit.Assert.*;

public class BarrelAutomationTest {
    @Test public void inputAndOutputShareCapacityWithoutMixing() {
        BarrelProcess p = new BarrelProcess();
        p.restoreTannin(0, 3000);
        p.progress = 14;
        assertEquals(1000, p.transfer(false, false, true, Integer.MAX_VALUE, false));
        assertEquals(14, p.progress);
        assertEquals(0, p.water);
        assertEquals(1000, p.transfer(false, false, true, 2000, true));
        assertEquals(0, p.progress);
        assertEquals(0, p.transfer(true, true, true, 1, true));
        assertEquals(0, p.transfer(true, false, false, 700, true));
        assertEquals(700, p.transfer(true, true, false, 700, true));
        assertEquals(0, p.transfer(false, true, true, 700, true));
        assertEquals(2300, p.brewed);
        assertEquals(1000, p.water);
    }

    @Test public void sameFluidCanBeDrainedIndependentlyFromEitherTank() {
        BarrelProcess p = new BarrelProcess();
        p.restoreTannin(500, 750);
        assertEquals(500, p.transfer(false, true, false, 1000, true));
        assertEquals(750, p.brewed);
        assertEquals(750, p.transfer(true, true, false, 1000, true));
        assertEquals(4000, p.freeSpace());
        assertEquals(0, p.transfer(false, false, true, -1, true));
    }
}
