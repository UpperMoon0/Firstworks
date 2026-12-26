package com.nstut.firstworks;

import static org.junit.jupiter.api.Assertions.*;
import static com.nstut.firstworks.Foundry.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FoundryTest {
    static final class Rig extends Foundry.World<Integer> {
        final Map<Integer,Integer> parts = new HashMap<>(), values = new HashMap<>();
        final Map<Integer,Tank> tanks = new HashMap<>();
        double heat = 20;
        boolean signal;
        Rig() {
            parts.put(0, CRUCIBLE);
            parts.put(1, SPOUT);
            values.put(1, 1);
            parts.put(1001, CHANNEL);
            parts.put(1002, MOLD);
        }
        Integer step(Integer p, int d) { return p + new int[]{-20, 1, 20, -1, 1000}[d]; }
        int part(Integer p) { return parts.getOrDefault(p, BLOCKED); }
        int value(Integer p) { return values.getOrDefault(p, 0); }
        double temperature(Integer p) { return heat; }
        boolean powered(Integer p) { return signal; }
        boolean replace(Integer p, int v) { values.put(p, v); return true; }
        void schedule(Integer p, int ticks) { assertTrue(ticks > 0); }
        void sound(Integer p, boolean pour) {}
        Tank tank(Integer p) { return tanks.computeIfAbsent(p, k -> new Tank()); }
        void sync(Integer p) { tanks.put(p, Tank.read(tank(p).save())); }
        boolean valid(String fluid, String item) { return true; }
    }

    @Test void coldMetalAndBlockedPathsNeverWasteCopper() {
        Rig r = new Rig();
        r.values.put(0, SOLID + 1);
        r.tank(0).item = BILLET;
        r.heat = MELT;
        r.tick(0);
        assertEquals(288, r.tank(0).amount);
        r.signal = true;
        r.heat = FREEZE - 1;
        r.tick(0);
        assertTrue(r.tank(0).frozen);
        r.heat = MELT - 1;
        r.tick(0);
        assertEquals(288, r.tank(0).amount);
        r.heat = MELT;
        r.tick(0);
        r.tick(0);
        assertEquals(144, r.tank(0).amount);
        assertEquals(144, r.tank(1002).amount);
        r.parts.put(1021, CHANNEL);
        r.parts.put(1022, CHANNEL);
        r.parts.put(2022, MOLD);
        r.tick(0);
        assertEquals(144, r.tank(2022).amount);
        assertEquals(0, r.tank(0).amount);
        r.tick(1001);
        assertEquals(0, r.tank(1001).amount);
    }

    @Test void customWaterCastingUsesExactVolumeAndOwnGlow(@TempDir Path dir) throws Exception {
        Path path = Files.createDirectories(dir.resolve("firstworks")).resolve("foundry.json");
        Files.writeString(path, """
                [{"fluid":"minecraft:water","amount":750,"coolingTicks":27,"result":"minecraft:ice"}]
                """);
        try {
            Foundry.load(dir);
            assertFalse(glowing("minecraft:water"));
            assertTrue(glowing(COPPER));
            Rig r = new Rig();
            r.tank(0).fill("minecraft:water", 1000);
            assertEquals(0, r.tank(0).accept(COPPER, 144));
            r.values.put(0, LIQUID);
            r.signal = true;
            r.tick(0);
            assertEquals(250, r.tank(0).amount);
            assertEquals("minecraft:water", r.tank(1001).fluid);
            assertEquals("minecraft:ice", r.tank(1002).item);
            r.tick(1002);
            assertNotEquals(READY, r.value(1002));
            r.tick(1002);
            assertEquals(READY, r.value(1002));
        } finally {
            Files.delete(path);
            Foundry.load(dir);
        }
    }

    @Test void noUphillOrDisjointTransfer() {
        Rig r = new Rig();
        r.parts.remove(1002);
        r.parts.put(2, MOLD);
        r.parts.put(1021, CHANNEL);
        r.parts.put(1022, CHANNEL);
        r.parts.put(1002, CHANNEL);
        assertTrue(route(1001, r::step, r::part).isEmpty());
        assertEquals(6, geometry(CHANNEL, 144, 31).length);
        assertEquals(1, geometry(CHANNEL, 144, 0).length);
    }
}
