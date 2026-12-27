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

    private final java.util.List<CharcoalMounds.Sound> sounds = new java.util.ArrayList<>();
    private final java.util.Map<CharcoalMounds.Particle, Integer> particles = new java.util.HashMap<>();
    public void sound(Pos pos, CharcoalMounds.Sound sound, float volume, float pitch) { sounds.add(sound); }
    public void particles(CharcoalMounds.Particle kind, double x, double y, double z, int amount,
                          double width, double height, double speed) {
        particles.merge(kind, amount, Integer::sum);
    }

    @Test public void ignitionFeedbackAndSmokeFollowChargeState() {
        mound(4);
        blocks.put(opening, Material.SEAL);
        assertEquals(Probe.NEED_OPENING, data.ignite(this, start, opening, 0));
        assertTrue(sounds.isEmpty());
        assertTrue(particles.isEmpty());
        assertEquals("message.firstworks.charcoal.unsealed", Probe.UNSEALED.key());
        assertArrayEquals(new Object[]{PortSettings.active.charcoalMinLogs}, Probe.TOO_SMALL.arguments());
        blocks.remove(opening);
        assertEquals(Probe.LIT, data.ignite(this, start, opening, 0));
        assertEquals(Integer.valueOf(10), particles.get(CharcoalMounds.Particle.COSY));
        assertEquals(Integer.valueOf(6), particles.get(CharcoalMounds.Particle.FLAME));
        data.tick(this, 19);
        assertEquals(2, sounds.size());
        data.tick(this, 40);
        assertEquals(Integer.valueOf(13), particles.get(CharcoalMounds.Particle.COSY));
        assertEquals(CharcoalMounds.Sound.CRACKLE, sounds.get(2));
        blocks.put(opening, Material.SEAL);
        data.tick(this, 41);
        assertEquals(CharcoalMounds.Sound.SEAL, sounds.get(3));
        data.tick(this, 60);
        assertEquals(Integer.valueOf(1), particles.get(CharcoalMounds.Particle.SMOKE));
        blocks.remove(side);
        data.tick(this, 61);
        assertEquals(Integer.valueOf(12), particles.get(CharcoalMounds.Particle.SIGNAL));
        assertEquals(CharcoalMounds.Sound.BREAK, sounds.get(sounds.size() - 1));
        assertTrue(data.empty());
    }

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
        assertEquals("jade.firstworks.charcoal_mound.carbonizing.remaining", readout.lines.get(2)[0]);
        assertEquals("0:01", readout.lines.get(2)[1]);
        assertEquals(String.valueOf((int) (4 * PortSettings.active.charcoalNormalYield)), readout.lines.get(3)[1]);
        data.tick(this, 6001);
        assertNull(data.status(start, 6001));
    }

    @Test public void ordinaryLogsPassButOnlySingleOpeningAndBoundedMoundsIgnite() {
        blocks.put(start, Material.LOG);
        assertEquals(Probe.PASS, data.ignite(this, start, opening, 0));
        mound(3);
        assertEquals(Probe.TOO_SMALL, data.ignite(this, start, opening, 0));
        mound(65);
        assertEquals(Probe.TOO_LARGE, data.ignite(this, start, opening, 0));
        mound(64);
        blocks.remove(side);
        assertEquals(Probe.UNSEALED, data.ignite(this, start, opening, 0));
        blocks.put(side, Material.SEAL);
        assertEquals(Probe.LIT, data.ignite(this, start, opening, 0));
        assertEquals(Probe.ALREADY_LIT, data.ignite(this, start, opening, 1));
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
