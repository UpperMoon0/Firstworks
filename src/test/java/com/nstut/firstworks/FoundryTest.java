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

    @Test void crucibleSocketSpansExactlyTheWallInset() throws Exception {
        var assets = Path.of("src/main/resources/assets/firstworks");
        var models = assets.resolve("models/block");
        var socket = com.google.gson.JsonParser.parseString(Files.readString(models.resolve("foundry_socket.json")))
                .getAsJsonObject().getAsJsonArray("elements");
        var wall = com.google.gson.JsonParser.parseString(Files.readString(models.resolve("foundry_crucible.json")))
                .getAsJsonObject().getAsJsonArray("elements").get(1).getAsJsonObject().getAsJsonArray("from");
        int y = 5;
        for (var part : socket) {
            var lo = part.getAsJsonObject().getAsJsonArray("from");
            var hi = part.getAsJsonObject().getAsJsonArray("to");
            assertEquals(5, lo.get(0).getAsInt());
            assertEquals(11, hi.get(0).getAsInt());
            assertEquals(y, lo.get(1).getAsInt());
            y = hi.get(1).getAsInt();
            assertEquals(0, lo.get(2).getAsDouble());
            assertEquals(wall.get(2).getAsDouble(), hi.get(2).getAsDouble());
            var faces = part.getAsJsonObject().getAsJsonObject("faces");
            assertFalse(faces.has("north") || faces.has("south"), "Hidden contact faces can flicker");
        }
        assertEquals(10, y);
    }

    @Test void connectedSpoutHasAClosedBackAndContinuousChannelFloor() throws Exception {
        var models = Path.of("src/main/resources/assets/firstworks/models/block");
        boolean[][][] solid = new boolean[16][16][16];
        for (String model : new String[]{"foundry_pouring_spout", "foundry_spout_bridge"}) {
            var json = com.google.gson.JsonParser.parseString(Files.readString(models.resolve(model + ".json")));
            for (var element : json.getAsJsonObject().getAsJsonArray("elements")) {
                var lo = element.getAsJsonObject().getAsJsonArray("from");
                var hi = element.getAsJsonObject().getAsJsonArray("to");
                for (int x = lo.get(0).getAsInt(); x < hi.get(0).getAsInt(); x++)
                    for (int y = lo.get(1).getAsInt(); y < hi.get(1).getAsInt(); y++)
                        for (int z = lo.get(2).getAsInt(); z < hi.get(2).getAsInt(); z++) {
                            assertFalse(solid[x][y][z], "Overlapping ceramic elements");
                            solid[x][y][z] = true;
                        }
            }
        }
        for (int x = 6; x < 10; x++) {
            for (int y = 2; y < 7; y++) assertTrue(solid[x][y][8], "Hole under lip");
            for (int z = 0; z < 8; z++) {
                assertTrue(solid[x][1][z], "Missing trough floor");
                int surface = z < 6 ? 4 : 9;
                for (int y = 2; y < surface; y++) {
                    assertFalse(solid[x][y][z], "Obstructed fluid path");
                    assertTrue(solid[5][y][z] && solid[10][y][z], "Missing sidewall");
                }
            }
        }
    }

    @Test void airRecipesHaveDedicatedCardsAndNoPhantomInput() {
        var pages = Foundry.displayPages("minecraft:raw_copper", "minecraft:copper_ingot", 250, 800, 1150, 4, 6, 10, 1);
        assertEquals(1, pages.stream().filter(Page::compression).count());
        assertEquals(3, pages.stream().filter(Page::airHeating).count());
        for (Page page : pages) {
            if (!page.compression() && !page.airHeating()) continue;
            assertFalse(page.smelting());
            assertEquals("firstworks:compressed_air", page.fluid);
            assertEquals(page.airHeating(), page.fluidIn);
            assertArrayEquals(new String[]{page.compression() ? "bellows" : "crucible_furnace"}, page.stations());
            var labels = new java.util.ArrayList<String>();
            FoundryDisplay.draw(page, 1, page.compression() ? "Use once with an empty hand" : "1150°C",
                    s -> 6 * s.length(), (s, x, y) -> {
                        assertTrue(x >= 0 && x + 6 * s.length() <= 168 && y + 9 <= 46);
                        labels.add(s);
                    }, (x, y, right, bottom, color) -> assertTrue(x >= 0 && x < right && right <= 168 && y >= 0 && y < bottom && bottom <= 46));
            if (page.compression()) {
                assertEquals(250, page.amount);
                assertEquals(java.util.List.of("Use once with an empty hand"), labels);
                assertTrue(FoundryDisplay.stationX(page, 1, 0) < FoundryDisplay.fluidX(page));
            } else assertTrue(labels.contains(page.amount + " mB/s"));
        }
    }

    @Test void jeiSeparatesHeatingFromPouringAndKeepsAllMeasurementsInsideTheCard() {
        var actions = new java.util.HashSet<String>();
        for (Page page : Foundry.pages("minecraft:raw_copper", "minecraft:copper_ingot")) {
            actions.add(page.action);
            assertEquals(java.util.Set.of("smelt", "melt").contains(page.action), page.smelting());
            var catalysts = java.util.Arrays.asList(page.smelting() ? FoundryDisplay.SMELTING : FoundryDisplay.CASTING);
            assertTrue(catalysts.containsAll(java.util.Arrays.asList(page.stations())));
            var labels = new java.util.ArrayList<String>();
            FoundryDisplay.draw(page, page.stations().length, "1125°C", s -> 6 * s.length(), (s, x, y) -> {
                assertTrue(x >= 0 && x + 6 * s.length() <= 168 && y + 9 <= 46);
                labels.add(s);
            }, (x, y, right, bottom, color) -> {
                assertTrue(x >= 0 && x < right && right <= 168 && y >= 0 && y < bottom && bottom <= 46);
            });
            assertEquals(page.smelting(), labels.contains("1125°C"));
            assertTrue(labels.stream().noneMatch(label -> label.contains("mB")));
            boolean transfer = page.action.equals("empty") || page.action.equals("fill");
            assertEquals(transfer, labels.isEmpty());
            assertEquals(transfer ? 15 : 6, FoundryDisplay.slotY(page));
            assertEquals(page.action.equals("cast"), labels.stream().anyMatch(label -> label.endsWith(" s")));
            if (page.fluidIn && page.input != null) assertTrue(FoundryDisplay.fluidX(page) >= 28);
            if (!page.fluidIn && page.output != null && page.fluid != null) assertTrue(FoundryDisplay.fluidX(page) <= 120);
        }
        assertEquals(java.util.Set.of("smelt", "melt", "cast", "fill", "empty"), actions);
    }

    @Test void ochreSmeltsAsOneCompleteCharge() {
        assertEquals(8, chargeSize(OCHRE));
        assertEquals(1, chargeSize("firstworks:washed_iron"));
        assertTrue(Foundry.pages("minecraft:raw_copper", "minecraft:copper_ingot").stream()
                .anyMatch(row -> OCHRE.equals(row.input) && row.count == 8 && "firstworks:cast_iron_billet".equals(row.output)));
        Rig r = new Rig();
        r.values.put(0, 3);
        r.tank(0).item = OCHRE;
        r.heat = SMELT - 1;
        for (int j = 0; j < 5; j++) r.tick(0);
        assertEquals(OCHRE, r.tank(0).item);
        assertEquals(0, afterTaking(OCHRE, 3));
        r.heat = SMELT;
        for (int j = 0; j < 5; j++) r.tick(0);
        assertEquals("firstworks:cast_iron_billet", r.tank(0).item);
        assertEquals(1, units(r.values.get(0)));
    }

    @Test void washingIronRemovesTheAirRequirementForBillets() {
        var rows = Foundry.pages("minecraft:raw_copper", "minecraft:copper_ingot");
        for (String input : new String[]{"minecraft:raw_iron", "minecraft:iron_ore", "minecraft:deepslate_iron_ore",
                "firstworks:washed_iron", OCHRE}) {
            int target = input.startsWith("minecraft:") ? 850 : 750;
            var page = rows.stream().filter(row -> input.equals(row.input)).findFirst().orElseThrow();
            assertEquals(target, page.temperature);
            assertFalse(java.util.Arrays.asList(page.stations(900)).contains("bellows"));
            assertTrue(java.util.Arrays.asList(page.stations(700)).contains("bellows"));
            assertEquals(target > 800, java.util.Arrays.asList(page.stations()).contains("bellows"));
            Rig r = new Rig();
            r.values.put(0, 3);
            r.tank(0).item = input;
            r.heat = target - 1;
            for (int i = 0; i < 5; i++) r.tick(0);
            assertEquals(input, r.tank(0).item);
            r.heat = target;
            for (int i = 0; i < 5; i++) r.tick(0);
            assertEquals("firstworks:cast_iron_billet", r.tank(0).item);
        }
    }

    @Test void ironAndGoldHaveCompleteCastingRoutesAndViewerRows() {
        var rows = Foundry.pages("minecraft:raw_copper", "minecraft:copper_ingot");
        for (String metal : new String[]{"iron", "gold"}) {
            Rig r = new Rig();
            String ore = "minecraft:raw_" + metal;
            String fluid = "firstworks:molten_" + metal;
            boolean gold = metal.equals("gold");
            r.values.put(0, gold ? SOLID : 3);
            r.tank(0).item = ore;
            r.heat = gold ? SMELT : 850;
            for (int j = 0; j < 5; j++) r.tick(0);
            if (gold) {
                assertEquals(ore, r.tank(0).item);
                assertEquals(0, r.tank(0).amount);
                assertTrue(oreBillet(ore).isEmpty());
                assertFalse(rows.stream().anyMatch(row -> OLD_GOLD_BILLET.equals(row.input) || OLD_GOLD_BILLET.equals(row.output)));
                for (String input : new String[]{ore, "minecraft:gold_ore", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore"}) {
                    assertSame(casting(GOLD), melting(input));
                    assertTrue(rows.stream().anyMatch(row -> input.equals(row.input) && "melt".equals(row.action)
                            && GOLD.equals(row.fluid) && row.amount == 144 && row.temperature == 1064));
                }
            } else {
                assertEquals(oreBillet(ore), r.tank(0).item);
                assertTrue(rows.stream().anyMatch(row -> ore.equals(row.input) && row.count == 1 && row.output.equals(oreBillet(ore))));
            }
            Recipe recipe = melting(r.tank(0).item);
            assertTrue(recipe.temperature > 800 && recipe.temperature <= 1150);
            r.heat = recipe.temperature;
            r.tick(0);
            assertEquals(fluid, r.tank(0).fluid);
            assertTrue(r.tank(0).canRemelt(recipe, r.heat));
            assertFalse(r.tank(0).canRemelt(casting(COPPER), 1150));
            assertFalse(r.tank(0).canRemelt(recipe, 800));
            r.signal = true;
            r.tick(0);
            assertEquals("minecraft:" + metal + "_ingot", r.tank(1002).item);
            assertEquals(0, r.tank(0).amount);
            assertEquals(gold ? 7 : 4, rows.stream().filter(row -> fluid.equals(row.fluid)).count());
            assertTrue(vanillaCooking(metal + "_ingot_from_smelting_raw_" + metal));
            assertTrue(vanillaCooking(metal + "_ingot_from_blasting_deepslate_" + metal + "_ore"));
            assertFalse(vanillaCooking(metal + "_ingot_from_nuggets"));
        }
    }

    @Test void oldGoldChargesNeverBecomeCopperOrDuplicateOre() {
        assertSame(casting(GOLD), melting(OLD_GOLD_BILLET));
        for (int state = 3; state < SOLID; state++) {
            Rig r = new Rig();
            r.values.put(0, state);
            r.tank(0).item = "minecraft:gold_ore";
            assertEquals(0, afterTaking(r.tank(0).item, state));
            r.heat = 1063;
            r.tick(0);
            assertEquals(SOLID, r.value(0));
            assertEquals("minecraft:gold_ore", r.tank(0).item);
            r.heat = 1064;
            r.tick(0);
            assertEquals(GOLD, r.tank(0).fluid);
            assertEquals(144, r.tank(0).amount);
        }
        assertEquals(SOLID + 2, afterTaking("minecraft:gold_ore", SOLID + 3));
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

    @Test void reservedSmeltingInputsCannotShadowBilletRecipes(@TempDir Path dir) throws Exception {
        Path path = Files.createDirectories(dir.resolve("firstworks")).resolve("foundry.json");
        for (String input : new String[]{"minecraft:raw_iron", "firstworks:washed_iron", "firstworks:ground_ochre",
                "minecraft:copper_ore", "pack:copper"}) {
            Files.writeString(path, """
                    [{"fluid":"firstworks:molten_iron","amount":144,"input":"%s","result":"minecraft:iron_ingot"}]
                    """.formatted(input));
            var error = org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                    () -> Foundry.load(dir, "pack:copper"));
            assertTrue(error.getMessage().contains(input));
            assertNotNull(Foundry.melting("firstworks:cast_iron_billet"));
        }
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
            r.parts.put(1021, MOLD);
            r.tank(0).fill("minecraft:water", 1750);
            assertEquals(0, r.tank(0).accept(COPPER, 144));
            r.values.put(0, LIQUID);
            r.signal = true;
            r.tick(0);
            assertEquals(250, r.tank(0).amount);
            assertEquals("minecraft:water", r.tank(1001).fluid);
            assertEquals(750, r.tank(1002).amount);
            assertEquals(750, r.tank(1021).amount);
            assertEquals("minecraft:ice", r.tank(1021).item);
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

    private Rig fork(int amount) {
        Rig r = new Rig();
        r.parts.put(1021, CHANNEL);
        r.parts.put(1022, MOLD);
        r.tank(0).fill(COPPER, amount);
        r.values.put(0, r.tank(0).level());
        r.signal = true;
        r.heat = MELT;
        return r;
    }

    @Test void onePourFillsBothBranchesAndKeepsTheRemainder() {
        Rig r = fork(300);
        r.tick(0);
        assertEquals(12, r.tank(0).amount);
        assertEquals(6, r.tank(1001).visibleLinks(CHANNEL, 31));
        assertEquals(3, r.tank(1021).visibleLinks(CHANNEL, 31));
        for (int mold : new int[]{1002, 1022}) {
            assertEquals(144, r.tank(mold).amount);
            assertEquals(8, r.tank(mold).visibleLinks(MOLD, 15));
            assertEquals(1, r.value(mold));
            assertTrue(r.tank(mold).remaining > 0);
        }
        r.tick(1001);
        assertEquals(0, r.tank(1001).amount);
        r.tick(0);
        assertEquals(12, r.tank(0).amount);
    }

    @Test void aLoopCannotChargeTwiceForTheSameMold() {
        Rig r = fork(432);
        r.parts.put(1002, CHANNEL);
        r.tick(0);
        assertEquals(288, r.tank(0).amount);
        assertEquals(144, r.tank(1022).amount);
        assertEquals(0, r.tank(1021).amount);
    }

    @Test void shortPourUsesNearestThenSkipsOccupiedMold() {
        Rig r = fork(200);
        r.tick(0);
        assertEquals(56, r.tank(0).amount);
        assertEquals(2, r.tank(1001).visibleLinks(CHANNEL, 31));
        assertEquals(144, r.tank(1002).amount);
        assertEquals(0, r.tank(1022).amount);
        r.tick(1001);
        r.tank(0).fill(COPPER, 88);
        r.tick(0);
        assertEquals(4, r.tank(1001).visibleLinks(CHANNEL, 31));
        assertEquals(144, r.tank(1022).amount);
        assertEquals(0, r.tank(1001).visibleLinks(CHANNEL, 2));
    }

    @Test void dryOutletsSlopeToTheFloorWithoutStretchingOrCrossingTheBoundary() {
        Tank tank = new Tank();
        for (int part : new int[]{CHANNEL, MOLD}) for (int i = 0; i < 4; i++) {
            int mask = 1 << i;
            tank.flow = 0;
            var vertices = new java.util.ArrayList<float[]>();
            draw(part, 144, tank.renderLinks(part, mask), (x,y,z,u,v) -> vertices.add(new float[]{x,y,z,u,v}));
            assertEquals(8, vertices.size());
            float[] tip = vertices.get(0), top = vertices.get(1);
            assertEquals(2.02, tip[1] * 16, .001);
            assertEquals(4, top[1] * 16);
            for (float coordinate : tip) assertTrue(coordinate > 0 && coordinate < 1);
            assertEquals(Math.hypot(Math.hypot(tip[0]-top[0], tip[2]-top[2]), tip[1]-top[1]),
                    Math.hypot(tip[3]-top[3], tip[4]-top[4]), .00001);
            tank.flow = mask;
            assertEquals(mask, tank.renderLinks(part, mask));
            assertEquals(0, tank.renderLinks(part, 0));
        }
    }

    @Test void forwardOutletTakesPriorityAndNeverSpillsThroughABlockedBranch() {
        Rig r = new Rig();
        // The lower mold sits under the spout, away from the front channel's drain.
        r.parts.remove(1002);
        r.parts.put(1001, MOLD);
        r.parts.put(2, CHANNEL);
        r.parts.put(3, MOLD);
        r.values.put(0, SOLID + 2);
        r.tank(0).item = BILLET;
        r.heat = MELT;
        r.signal = true;
        r.tick(0);
        assertEquals(144, r.tank(3).amount);
        assertEquals(144, r.tank(2).amount);
        r.tick(0);
        assertEquals(288, r.tank(0).amount);
        assertEquals(0, r.tank(1001).amount);
        r.parts.remove(2);
        r.tanks.remove(2);
        r.values.remove(2);
        r.tick(0);
        assertEquals(144, r.tank(1001).amount);
        r.parts.put(2, MOLD);
        r.tick(0);
        assertEquals(144, r.tank(2).amount);
        assertEquals(0, r.tank(0).amount);
    }

    @Test void streamTextureUsesOneTilePerBlockWithoutLeavingTheAtlasSprite() {
        for (int facing = 0; facing < 4; facing++) {
            for (boolean connected : new boolean[]{true, false}) {
                int links = (facing << 5) | (connected ? 1 << facing : 0);
                var vertices = new java.util.ArrayList<float[]>();
                draw(SPOUT, 144, links, (x, y, z, u, v) -> vertices.add(new float[]{x, y, z, u, v}));
                int vertical = 0;
                for (int i = 0; i < vertices.size(); i += 4) {
                    for (int j = 0; j < 4; j++) {
                        float[] a = vertices.get(i + j), b = vertices.get(i + (j + 1) % 4);
                        assertTrue(a[3] >= 0 && a[3] <= 1 && a[4] >= 0 && a[4] <= 1);
                        float length = Math.abs(a[0]-b[0]) + Math.abs(a[1]-b[1]) + Math.abs(a[2]-b[2]);
                        assertEquals(length, Math.abs(a[3]-b[3]) + Math.abs(a[4]-b[4]), .00001F);
                    }
                    if (vertices.get(i)[1] != vertices.get(i + 2)[1]) vertical++;
                }
                assertEquals(connected ? 4 : 8, vertical);
            }
        }
    }

    @Test void streamClearsTheFloorInAllFourOrientations() {
        for (int facing = 0; facing < 4; facing++) {
            int direction = facing << 5;
            float[][] fall = geometry(SPOUT, 144, direction);
            assertEquals(2, fall.length);
            int axis = facing % 2 == 0 ? 2 : 0;
            if (facing == 0 || facing == 3) assertTrue(fall[1][axis + 3] < 8);
            else assertTrue(fall[1][axis] > 8);
            assertEquals(-12F, fall[1][1]);
            float[][] run = geometry(SPOUT, 144, direction | 1 << facing);
            assertEquals(3, run.length);
            assertEquals(4F, run[1][1]);
            assertEquals(facing == 0 || facing == 3 ? 0F : 16F,
                    run[2][axis + (facing == 0 || facing == 3 ? 0 : 3)]);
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
