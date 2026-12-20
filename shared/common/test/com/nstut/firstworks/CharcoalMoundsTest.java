package com.nstut.firstworks;

import com.nstut.firstworks.CharcoalMounds.Material;
import com.nstut.firstworks.CharcoalMounds.Pos;
import com.nstut.firstworks.CharcoalMounds.Probe;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class CharcoalMoundsTest implements CharcoalMounds.World {
    private final CharcoalMounds data = new CharcoalMounds();
    private final Map<Pos, Material> blocks = new HashMap<>();
    private final Map<Pos, Integer> piles = new HashMap<>();
    private final Pos start = new Pos(-1, 10, 7);
    private final Pos opening = new Pos(-1, 11, 7);
    private final Pos side = new Pos(-2, 10, 7);

    public Material read(Pos pos) { return blocks.getOrDefault(pos, Material.OTHER); }
    public void remove(Pos pos) { assertEquals(Material.LOG, blocks.remove(pos)); }
    public void pile(Pos pos, int amount) { assertNull(piles.put(pos, amount)); }

    private void mound(int n) {
        blocks.clear();
        for (int i = 0; i < n; i++) {
            Pos log = new Pos(i - 1, 10, 7);
            blocks.put(log, Material.LOG);
            for (Pos pos : log.adjacent()) blocks.putIfAbsent(pos, Material.SEAL);
        }
        blocks.remove(opening);
    }

    @Test public void moundReadoutUsesShellAndHidesExpiredCharges() {
        mound(4);
        assertNull(data.status(start, 0));
        assertEquals(Probe.LIT, data.ignite(this, start, opening, 0));
        assertNull(data.status(new Pos(-3, 10, 7), 1));
        assertFalse(data.status(opening, 1).sealed);
        assertEquals(4, data.status(side, 1).count);
        blocks.put(opening, Material.SEAL);
        data.tick(this, 1);
        StationReadout readout = new StationReadout();
        readout.mound(data.status(start, 6000));
        assertEquals("jade.firstworks.charcoal_mound.carbonizing", readout.lines.get(2)[0]);
        assertEquals("0:01", readout.lines.get(3)[1]);
        assertEquals(String.valueOf((int) (4 * PortSettings.active.charcoalNormalYield)), readout.lines.get(4)[1]);
        data.tick(this, 6001);
        assertNull(data.status(start, 6001));
    }

    @Test public void ordinaryLogsPassButOnlySingleOpeningAndBoundedMoundsIgnite() {
        blocks.put(start, Material.LOG);
        assertEquals(Probe.PASS, data.ignite(this, start, opening, 0));
        mound(3);
        assertEquals(Probe.INVALID, data.ignite(this, start, opening, 0));
        mound(65);
        assertEquals(Probe.INVALID, data.ignite(this, start, opening, 0));
        mound(64);
        blocks.remove(side);
        assertEquals(Probe.INVALID, data.ignite(this, start, opening, 0));
        blocks.put(side, Material.SEAL);
        assertEquals(Probe.LIT, data.ignite(this, start, opening, 0));
        assertEquals(Probe.INVALID, data.ignite(this, start, opening, 1));
    }

    @Test public void largerSavedChargeSurvivesReturnToDefaultLimits() {
        PortSettings original = PortSettings.active;
        try {
            java.util.Properties p = new java.util.Properties();
            p.setProperty("charcoalMaxLogs", "256");
            p.setProperty("charcoalCarbonizeDuration", "20");
            PortSettings.active = new PortSettings(p);
            mound(256);
            assertEquals(Probe.LIT, data.ignite(this, start, opening, 0));
            blocks.put(opening, Material.SEAL);
            data.tick(this, 1);
        } finally {
            PortSettings.active = original;
        }
        CharcoalMounds restored = new CharcoalMounds();
        restored.load(data.save());
        assertArrayEquals(data.save(), restored.save());
        assertFalse(restored.tick(this, 20));
        assertTrue(restored.tick(this, 21));
        assertEquals(192, piles.values().stream().mapToInt(Integer::intValue).sum());
    }

    @Test public void expiredOrDamagedUnsealedMoundsLeaveLogs() {
        mound(4);
        data.ignite(this, start, opening, 0);
        assertFalse(data.tick(this, 1199));
        assertTrue(data.tick(this, 1200));
        assertTrue(data.empty());
        assertEquals(Material.LOG, read(start));
        data.ignite(this, start, opening, 1300);
        blocks.remove(side);
        assertTrue(data.tick(this, 1301));
        assertEquals(Material.LOG, read(start));
        assertTrue(piles.isEmpty());
    }

    @Test public void deadlineSurvivesReloadAndUnloadedNeighborDefersConversion() {
        long now = 1L << 34;
        mound(8);
        data.ignite(this, start, opening, now);
        blocks.put(opening, Material.SEAL);
        data.tick(this, now + 1200);
        CharcoalMounds restored = new CharcoalMounds();
        restored.load(data.save());
        assertArrayEquals(data.save(), restored.save());
        assertFalse(restored.tick(this, now + 7199));
        blocks.put(side, Material.UNLOADED);
        assertFalse(restored.tick(this, now + 7200));
        assertEquals(Material.LOG, read(start));
        blocks.remove(side);
        assertTrue(restored.tick(this, now + 7201));
        assertEquals(Integer.valueOf(4), piles.get(start));
        assertEquals(Integer.valueOf(2), piles.get(new Pos(0, 10, 7)));
        assertTrue(restored.empty());
    }

    @Test public void earlyBreachCountsOnlyLogsStillPresent() {
        mound(8);
        data.ignite(this, start, opening, 0);
        blocks.put(opening, Material.SEAL);
        data.tick(this, 1);
        blocks.remove(start);
        assertTrue(data.tick(this, 6000));
        assertEquals(1, piles.size());
        assertEquals(Integer.valueOf(1), piles.get(new Pos(0, 10, 7)));
        assertFalse(data.tick(this, 6001));
    }

    @Test public void breachAtDeadlineGetsNormalYield() {
        mound(4);
        data.ignite(this, start, opening, 0);
        blocks.put(opening, Material.SEAL);
        data.tick(this, 1);
        blocks.remove(opening);
        assertTrue(data.tick(this, 6001));
        assertEquals(Integer.valueOf(3), piles.get(start));
    }
}
