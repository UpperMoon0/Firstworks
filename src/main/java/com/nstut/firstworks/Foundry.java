package com.nstut.firstworks;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.ToIntFunction;

/** The source and mold own the fluid. Channel and spout contents are visual only. */
public final class Foundry {
    public static final int CRUCIBLE = 0, MOLD = 1, CHANNEL = 2, SPOUT = 3;
    public static final int VOLUME = 144, SMELT = 750, MELT = 1085, FREEZE = 1030;
    public static final int SOLID = 8, LIQUID = 12, READY = 5;
    public static final int BLOCKED = -1;
    private Foundry() {}

    // Crucible metadata 0..2 incomplete, 3..7 smelting, 8..11 solid, 12..15 liquid.
    public static int units(int state) { return state < SOLID ? Math.min(3, state) : 1 + (state - SOLID) % 4; }
    public static int add(int state, boolean raw) {
        if (raw) return state < 3 ? state + 1 : state;
        if (state == 0) return SOLID;
        if (state >= SOLID && state < LIQUID - 1) return state + 1;
        return state;
    }

    public static int remove(int state) {
        if (units(state) <= 1) return 0;
        return state < SOLID ? units(state) - 1 : state - 1;
    }

    /** Shortest loaded path from below the spout. Sides 0..3 are horizontal, side 4 is down. */
    public static <P> List<P> route(P start, BiFunction<P, Integer, P> step, ToIntFunction<P> kind) {
        List<List<P>> paths = routes(start, step, kind, 1);
        return paths.isEmpty() ? Collections.emptyList() : paths.get(0);
    }

    // One bounded breadth-first search per pour. Each mold has one parent even on loops.
    private static <P> List<List<P>> routes(P start, BiFunction<P, Integer, P> step,
                                            ToIntFunction<P> kind, int limit) {
        List<List<P>> paths = new ArrayList<>();
        Map<P, P> parent = new HashMap<>();
        ArrayDeque<P> queue = new ArrayDeque<>();
        queue.add(start);
        parent.put(start, null);
        int pipes = 0;
        while (!queue.isEmpty()) {
            P p = queue.remove();
            int part = kind.applyAsInt(p);
            if (part == MOLD) {
                List<P> path = new ArrayList<>();
                for (; p != null; p = parent.get(p)) path.add(p);
                Collections.reverse(path);
                paths.add(path);
                if (paths.size() == limit) break;
                continue;
            }
            if (part != CHANNEL || pipes++ >= 256) continue;
            for (int i = 0; i <= 4; i++) {
                P next = step.apply(p, i);
                if (!parent.containsKey(next)) {
                    parent.put(next, p);
                    queue.add(next);
                }
            }
        }
        return paths;
    }


    public static final String COPPER = "firstworks:molten_copper";
    public static final String BILLET = "firstworks:cast_copper_billet";
    public static final String IRON = "firstworks:molten_iron", GOLD = "firstworks:molten_gold";

    // Keep the old item loadable for existing saves, but never produce another gold billet.
    public static final String OLD_GOLD_BILLET = "firstworks:cast_gold_billet";
    private static final java.util.List<String> GOLD_ORES = java.util.Arrays.asList(
            "minecraft:gold_ore", "minecraft:raw_gold", "minecraft:deepslate_gold_ore", "minecraft:nether_gold_ore");

    public static int afterTaking(String item, int state) {
        // Legacy pending gold and iron use a smelting progress state for a single ore.
        if (state < SOLID && (GOLD_ORES.contains(item) || !oreBillet(item).isEmpty())) return 0;
        return remove(state);
    }

    public static final String OCHRE = "firstworks:ground_ochre";

    /** A powder charge occupies the same progress states as a single iron ore. */
    public static int chargeSize(String id) {
        return OCHRE.equals(id) ? 8 : 1;
    }

    public static int smeltTemperature(String id) {
        return "minecraft:raw_iron".equals(id) || "minecraft:iron_ore".equals(id)
                || "minecraft:deepslate_iron_ore".equals(id) ? 850 : SMELT;
    }

    public static String oreBillet(String id) {
        if (OCHRE.equals(id) || id.equals("firstworks:washed_iron") || id.equals("minecraft:raw_iron") || id.equals("minecraft:iron_ore") || id.equals("minecraft:deepslate_iron_ore"))
            return "firstworks:cast_iron_billet";
        return "";
    }

    private static final java.util.regex.Pattern VANILLA_COOKING = java.util.regex.Pattern.compile(
                "(iron_ingot_from_(smelting|blasting)_(raw_iron|iron_ore|deepslate_iron_ore)"
                + "|gold_ingot_from_(smelting|blasting)_(raw_gold|gold_ore|deepslate_gold_ore|nether_gold_ore)"
                + "|(iron|gold)_ingot(_from_blasting)?)");

    public static boolean vanillaCooking(String path) {
        return VANILLA_COOKING.matcher(path).matches();
    }

    public static boolean hotFluid(String fluid) {
        Recipe r = casting(fluid);
        return metal(fluid) || "minecraft:lava".equals(fluid) || r != null && r.temperature > 100;
    }

    public static int solidLimit(String item) {
        Recipe r = melting(item);
        return r == null ? MELT - 1 : r.temperature - 1;
    }

    public static boolean metal(String fluid) {
        return COPPER.equals(fluid) || IRON.equals(fluid) || GOLD.equals(fluid);
    }

    public static java.util.Collection<Recipe> recipes() {
        return Collections.unmodifiableCollection(fluids.values());
    }

    public static final int CAPACITY = 4000;
    private static final Gson JSON = new Gson();

    /** Viewer rows are derived from the same charge, melt and casting rules used by World. */
    public static final class Page {
        public final String action, input, output, fluid;
        public final int count, amount, temperature, ticks;
        public final boolean fluidIn;
        private Page(String action, String input, int count, String output, String fluid, int amount,
                     boolean fluidIn, int temperature, int ticks) {
            this.action = action;
            this.input = input;
            this.count = count;
            this.output = output;
            this.fluid = fluid;
            this.amount = amount;
            this.fluidIn = fluidIn;
            this.temperature = temperature;
            this.ticks = ticks;
        }

        public boolean smelting() {
            return action.equals("smelt") || action.equals("melt");
        }

        public boolean compression() { return action.equals("compress"); }
        public boolean airHeating() { return action.equals("blast_air"); }

        public String[] stations() { return stations(800); }

        public String[] stations(int fuelCeiling) {
            if (action.equals("compress")) return new String[]{"bellows"};
            if (action.equals("blast_air")) return new String[]{"crucible_furnace"};
            if (smelting()) return temperature > fuelCeiling
                    ? new String[]{"crucible_furnace", "crucible", "bellows"}
                    : new String[]{"crucible_furnace", "crucible"};
            if (action.equals("cast")) return new String[]{"crucible", "pouring_spout", "casting_mold"};
            return new String[]{"crucible"};
        }
    }

    public static List<Page> displayPages(String rawCopper, String copperIngot, int stroke, int base,
                                          int ceiling, int low, int medium, int high, double rise) {
        List<Page> rows = new ArrayList<>(pages(rawCopper, copperIngot));
        String gas = "firstworks:compressed_air";
        rows.add(new Page("compress", null, 0, null, gas, stroke, false, 0, 0));
        int[] stops = {base, 950, 1050, Math.max(base, ceiling)};
        int[] rates = {low, medium, high};
        for (int i = 0; i < rates.length; i++) {
            int start = Math.max(base, stops[i]), end = Math.min(ceiling, stops[i + 1]);
            if (end > start) rows.add(new Page("blast_air", null, 0, null, gas, rates[i], true,
                    end, Airflow.seconds(start, end, rise) * 20));
        }
        return rows;
    }

    public static List<Page> pages(String rawCopper, String copperIngot) {
        List<Page> pages = new ArrayList<>();
        for (String ore : new String[]{rawCopper, "minecraft:copper_ore", "minecraft:deepslate_copper_ore",
                "firstworks:copper_ore", OCHRE, "firstworks:washed_iron", "minecraft:raw_iron", "minecraft:iron_ore", "minecraft:deepslate_iron_ore"}) {
            String billet = oreBillet(ore);
            pages.add(new Page("smelt", ore, billet.isEmpty() ? 3 : chargeSize(ore), billet.isEmpty() ? BILLET : billet,
                    null, 0, false, smeltTemperature(ore), 0));
        }
        for (Recipe r : recipes()) {
            if (r.input != null) {
                for (String input : r == directGold ? GOLD_ORES : Collections.singletonList(r.input)) {
                    if (melting(input) == r)
                        pages.add(new Page("melt", input, 1, null, r.fluid, r.amount, false, r.temperature, 0));
                }
            }
            String output = "minecraft:copper_ingot".equals(r.result) ? copperIngot : r.result;
            pages.add(new Page("cast", null, 0, output, r.fluid, r.amount, true, 0, r.coolingTicks));
            if (metal(r.fluid)) {
                pages.add(new Page("fill", "minecraft:bucket", 1, r.fluid + "_bucket", r.fluid, 1000, true, 0, 0));
                pages.add(new Page("empty", r.fluid + "_bucket", 1, "minecraft:bucket", r.fluid, 1000, false, 0, 0));
            }
        }
        return pages;
    }

    public static final class Recipe {
        public String fluid, input, result;
        public int amount, temperature, freeze, coolingTicks;
        public boolean glow;
        Recipe(String fluid, String input, String result, int amount, int temperature, int freeze, int coolingTicks, boolean glow) {
            this.fluid = fluid;
            this.input = input;
            this.result = result;
            this.amount = amount;
            this.temperature = temperature;
            this.freeze = freeze;
            this.coolingTicks = coolingTicks;
            this.glow = glow;
        }
    }

    private static final Map<String, Recipe> fluids = new LinkedHashMap<>(), inputs = new HashMap<>();
    private static Recipe directGold;
    static { defaults(); }
    private static void defaults() {
        fluids.clear();
        inputs.clear();
        // Gameplay thresholds fit the existing 800 / 1150 degree smelter.
        define(new Recipe(IRON, "firstworks:cast_iron_billet", "minecraft:iron_ingot", VOLUME, 1125, 1070, 100, true));
        directGold = new Recipe(GOLD, "minecraft:gold_ore", "minecraft:gold_ingot", VOLUME, 1064, 1010, 80, true);
        define(directGold);
        define(new Recipe(COPPER, BILLET, "minecraft:copper_ingot", VOLUME, MELT, FREEZE, 80, true));
    }
    private static void define(Recipe r) {
        if (r.fluid == null || !r.fluid.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || r.result == null || !r.result.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || r.input != null && !r.input.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
                || r.amount < 1 || r.amount > CAPACITY || r.temperature < 0 || r.freeze < 0 || r.freeze > r.temperature
                || r.coolingTicks < 1 || r.coolingTicks > 72000)
            throw new IllegalArgumentException("Invalid casting recipe for " + r.fluid);
        Recipe old = fluids.put(r.fluid, r);
        if (old != null && old.input != null) inputs.remove(old.input);
        if (r.input != null && inputs.put(r.input, r) != null)
            throw new IllegalArgumentException("Duplicate melting input " + r.input);
    }

    public static void load(Path config) {
        load(config, "minecraft:raw_copper");
    }

    static void load(Path config, String rawCopper) {
        Path path = config.resolve("firstworks/foundry.json");
        defaults();
        if (Files.notExists(path)) return;
        try (java.io.Reader file = Files.newBufferedReader(path)) {
            for (JsonElement e : new JsonParser().parse(file).getAsJsonArray()) {
                JsonObject j = e.getAsJsonObject();
                Recipe recipe = JSON.fromJson(j, Recipe.class);
                if (!j.has("coolingTicks")) recipe.coolingTicks = 80;
                String input = recipe.input;
                if (input != null && (!oreBillet(input).isEmpty() || input.equals(rawCopper)
                        || input.equals("minecraft:copper_ore") || input.equals("minecraft:deepslate_copper_ore")
                        || input.equals("firstworks:copper_ore")))
                    throw new IllegalArgumentException("Reserved smelting input " + input + ". Use the finished billet instead.");
                define(recipe);
            }
        } catch (Exception ex) {
            defaults();
            throw new IllegalArgumentException("Invalid " + path + ": " + ex.getMessage(), ex);
        }
    }
    public static Recipe melting(String item) {
        Recipe explicit = inputs.get(item);
        if (explicit != null) return explicit;
        if (casting(GOLD) == directGold && (OLD_GOLD_BILLET.equals(item) || GOLD_ORES.contains(item)))
            return directGold;
        return null;
    }

    public static boolean directGoldInput(String item) { return melting(item) == directGold; }
    public static Recipe casting(String fluid) { return fluids.get(fluid); }
    public static boolean glowing(String fluid) {
        Recipe r = casting(fluid);
        return r != null && r.glow;
    }

    public static final class Tank {
        public String fluid = "", item = "";
        public int amount, remaining;
        // Low four bits point along the active path, bit 4 drains downward.
        public int flow;

        public int visibleLinks(int part, int connected) {
            return part == CHANNEL || part == MOLD ? connected & flow : connected;
        }
        // The upper four bits describe open, dry outlets for the renderer only.
        public int renderLinks(int part, int connected) {
            int active = visibleLinks(part, connected);
            if (part != CHANNEL && part != MOLD) return active;
            return active | ((connected & ~active & 15) << 8);
        }

        public boolean frozen, glow;

        public boolean canRemelt(Recipe recipe, double heat) {
            return recipe != null && amount > 0 && !frozen && heat >= recipe.temperature
                    && accept(recipe.fluid, recipe.amount) == recipe.amount;
        }

        public int accept(String id, int offered) {
            if (id.isEmpty() || offered <= 0 || !item.isEmpty() || amount > 0 && !fluid.equals(id)) return 0;
            return Math.min(CAPACITY - amount, offered);
        }
        public void fill(String id, int count) {
            if (count <= 0 || accept(id, count) != count) throw new IllegalArgumentException("Invalid fill");
            fluid = id;
            glow = glowing(id);
            amount += count;
        }
        public void drain(int count) {
            if (count <= 0 || count > amount) throw new IllegalArgumentException("Invalid drain");
            amount -= count;
            if (amount == 0) { fluid = ""; flow = 0; frozen = glow = false; }
        }
        public int level() { return amount == 0 ? 0 : LIQUID + Math.min(3, (amount - 1) / VOLUME); }
        public String save() { return JSON.toJson(this); }
        public static Tank read(String value) {
            if (value.isEmpty()) return new Tank();
            Tank t = JSON.fromJson(value, Tank.class);
            if (t == null || t.fluid == null || t.item == null || t.amount < 0 || t.amount > CAPACITY
                    || (t.amount == 0) != t.fluid.isEmpty()) throw new IllegalArgumentException("Invalid foundry tank");
            return t;
        }
    }

    /** Fluid volumes in sixteenths of a block. Never render a stream through a closed wall. */
    public static float[][] geometry(int part, int amount, int links) {
        if (part == CRUCIBLE) return new float[][] {{3, 2, 3, 13, 3 + Math.min(9, amount / 64F), 13}};
        if (part == MOLD) {
            List<float[]> pool = new ArrayList<>();
            pool.add(new float[] {3, 2, 4, 13, 4, 12});
            if ((links & 1) != 0) pool.add(new float[] {6, 2, 0, 10, 4, 4});
            if ((links & 2) != 0) pool.add(new float[] {13, 2, 6, 16, 4, 10});
            if ((links & 4) != 0) pool.add(new float[] {6, 2, 12, 10, 4, 16});
            if ((links & 8) != 0) pool.add(new float[] {0, 2, 6, 3, 4, 10});
            return pool.toArray(new float[pool.size()][]);
        }
        if (part == SPOUT) {
            int facing = (links >> 5) & 3;
            boolean bridge = (links & (1 << facing)) != 0;
            // Local north. The trough ends at z=8. Its stream falls just beyond that edge.
            float[][] flow = bridge
                    ? new float[][] {{6, 7, 7.98F, 10, 9, 12}, {6, 4, 6, 10, 9, 7.98F}, {6, 2, 0, 10, 4, 6}}
                    : new float[][] {{6, 7, 7.98F, 10, 9, 12}, {6, -12, 6, 10, 9, 7.98F}};
            for (float[] box : flow) for (int turn = 0; turn < facing; turn++) {
                float x = box[0], right = box[3];
                box[0] = 16 - box[5];
                box[3] = 16 - box[2];
                box[2] = x;
                box[5] = right;
            }
            return flow;
        }
        List<float[]> boxes = new ArrayList<>();
        boxes.add(new float[] {6, 2, 6, 10, 4, 10});
        if ((links & 1) != 0) boxes.add(new float[] {6, 2, 0, 10, 4, 6});
        if ((links & 2) != 0) boxes.add(new float[] {10, 2, 6, 16, 4, 10});
        if ((links & 4) != 0) boxes.add(new float[] {6, 2, 10, 10, 4, 16});
        if ((links & 8) != 0) boxes.add(new float[] {0, 2, 6, 6, 4, 10});
        if ((links & 16) != 0) boxes.add(new float[] {7, -12, 7, 9, 2, 9});
        return boxes.toArray(new float[boxes.size()][]);
    }

    public interface Vertex { void at(float x, float y, float z, float u, float v); }

    public static void draw(int part, int amount, int links, Vertex vertex) {
        if (part == CHANNEL || part == MOLD) {
            for (int side = 0; side < 4; side++) {
                if ((links & (256 << side)) == 0) continue;
                int edge = part == CHANNEL ? 6 : (side % 2 == 0 ? 4 : 3);
                dryEdge(vertex, side, edge);
            }
        }
        for (float[] box : geometry(part, amount, links)) {
            float x = box[0] / 16, y = box[1] / 16, z = box[2] / 16;
            float a = box[3] / 16, b = box[4] / 16, c = box[5] / 16;
            if (y < 0 || part == SPOUT && box[1] == 4) {
                side(vertex, x, z, a, z, y, b);
                side(vertex, a, z, a, c, y, b);
                side(vertex, a, c, x, c, y, b);
                side(vertex, x, c, x, z, y, b);
            }
            if (part == SPOUT || y >= 0) {
                vertex.at(x, b, z, x, z);
                vertex.at(x, b, c, x, c);
                vertex.at(a, b, c, a, c);
                vertex.at(a, b, z, a, z);
            }
        }
    }

    // Let the surface meet the trough floor at unused branches. The far edge
    // is inset from the next block and the sloping face uses its true length for V.
    private static void dryEdge(Vertex vertex, int side, int edge) {
        float run = Math.min(4, edge - 1);
        float drop = 1.98F;
        float length = (float) Math.sqrt(run * run + drop * drop);
        for (int corner = 0; corner < 4; corner++) {
            boolean tip = corner == 0 || corner == 3;
            float x = corner < 2 ? 6 : 10;
            float z = edge - (tip ? run : 0);
            float u = x, v = edge - (tip ? length : 0);
            for (int i = 0; i < side; i++) {
                float oldX = x, oldU = u;
                x = 16 - z;
                z = oldX;
                u = 16 - v;
                v = oldU;
            }
            vertex.at(x / 16, (tip ? 4 - drop : 4) / 16, z / 16, u / 16, v / 16);
        }
    }

    private static void side(Vertex vertex, float x, float z, float a, float c, float y, float b) {
        // Use the same block-space UV scale as a horizontal surface. Split at block
        // boundaries so V always stays inside this sprite on the texture atlas.
        float u0 = x == a ? z : x;
        float u1 = x == a ? c : a;
        while (b > y) {
            float tileTop = (float) Math.ceil(b);
            float bottom = Math.max(y, tileTop - 1);
            vertex.at(x, b, z, u0, tileTop - b);
            vertex.at(a, b, c, u1, tileTop - b);
            vertex.at(a, bottom, c, u1, tileTop - bottom);
            vertex.at(x, bottom, z, u0, tileTop - bottom);
            b = bottom;
        }
    }

    public abstract static class World<P> {
        abstract P step(P p, int direction);
        abstract int part(P p);
        abstract int value(P p);
        abstract double temperature(P vessel);
        abstract boolean powered(P p);
        abstract boolean replace(P p, int value);
        abstract void schedule(P p, int ticks);
        abstract void sound(P p, boolean pour);
        abstract Tank tank(P p);
        abstract void sync(P p);
        abstract boolean valid(String fluid, String item);

        private int direction(P origin, P adjacent) {
            for (int i = 0; i < 5; i++) if (step(origin, i).equals(adjacent)) return 1 << i;
            return 0; // arriving from above
        }

        private int destination(P p, String fluid) {
            int type = part(p);
            if (type == CHANNEL) {
                Tank stream = tank(p);
                if (stream == null || stream.amount > 0 && !fluid.equals(stream.fluid)) return BLOCKED;
            }
            if (type == MOLD) {
                Tank mold = tank(p);
                if (value(p) != 0 || mold == null || mold.amount > 0 || !mold.item.isEmpty()) return BLOCKED;
            }
            return type;
        }

        private boolean pour(P vessel, Tank source, P tap) {
            Recipe recipe = casting(source.fluid);
            if (recipe == null || source.amount < recipe.amount || !valid(source.fluid, recipe.result)) return false;
            P front = step(tap, value(tap) % 4);
            // A connected outlet owns the flow, even if its mold fills or its path is blocked.
            int receiver = part(front);
            P start = receiver == MOLD || receiver == CHANNEL ? front : step(tap, 4);
            List<List<P>> paths = routes(start, this::step, pos -> destination(pos, recipe.fluid),
                    source.amount / recipe.amount);
            if (paths.isEmpty()) return false;

            Map<P, Integer> branches = new LinkedHashMap<>();
            Map<P, Integer> molds = new LinkedHashMap<>();
            for (List<P> path : paths) {
                int last = path.size() - 1;
                P mold = path.get(last);
                if (tank(mold).accept(recipe.fluid, recipe.amount) != recipe.amount) return false;
                molds.put(mold, direction(mold, last == 0 ? tap : path.get(last - 1)));
                for (int j = 0; j < last; j++) {
                    P channel = path.get(j);
                    int inlet = direction(channel, j == 0 ? tap : path.get(j - 1));
                    int outlet = direction(channel, path.get(j + 1));
                    branches.merge(channel, inlet | outlet, (left, right) -> left | right);
                }
            }

            // Commit every tank before any block update can notify a neighbor.
            source.drain(recipe.amount * molds.size());
            molds.forEach((mold, inlet) -> {
                Tank target = tank(mold);
                target.fill(recipe.fluid, recipe.amount);
                target.flow = inlet;
                target.item = recipe.result;
                target.remaining = recipe.coolingTicks;
            });
            replace(vessel, source.level());
            sync(vessel);
            for (P mold : molds.keySet()) {
                replace(mold, 1);
                sync(mold);
                schedule(mold, Math.min(20, recipe.coolingTicks));
            }
            branches.forEach((channel, flow) -> display(channel, recipe, 1, flow));
            display(tap, recipe, value(tap) % 8 + 8, 0);
            sound(tap, true);
            return true;
        }

        private void display(P p, Recipe r, int stage, int flow) {
            Tank visual = tank(p);
            if (visual != null) {
                visual.fluid = r.fluid;
                visual.amount = r.amount;
                visual.glow = r.glow;
                visual.flow = flow;
                replace(p, stage);
                sync(p);
                schedule(p, 12);
            }
        }

        public void tick(P p) {
            int state = value(p);
            Tank t = tank(p);
            if (t == null) return;
            switch (part(p)) {
                case CHANNEL:
                case SPOUT:
                    if (t.amount > 0) {
                        t.drain(t.amount);
                        replace(p, part(p) == CHANNEL ? 0 : state % 8);
                        sync(p);
                    }
                    break;
                case MOLD:
                    if (state > 0 && state < READY) {
                        t.remaining = Math.max(0, t.remaining - 20);
                        if (t.remaining > 0) schedule(p, Math.min(20, t.remaining));
                        else {
                            replace(p, READY);
                            sound(p, false);
                        }
                        sync(p);
                    }
                    break;
                case CRUCIBLE:
                    if (state < 3 && t.amount == 0) return;
                    double celsius = temperature(p);
                    if (state >= 3 && state < SOLID && GOLD_ORES.contains(t.item)) {
                        // A pre-update smelt in progress still represents one gold ore.
                        state = SOLID;
                        replace(p, state);
                        sync(p);
                    }
                    if (state >= 3 && state < SOLID && celsius >= smeltTemperature(t.item)) {
                        state++;
                        if (state == SOLID) {
                            String metal = oreBillet(t.item);
                            t.item = metal.isEmpty() ? BILLET : metal;
                            sound(p, false);
                        }
                        replace(p, state);
                        sync(p);
                    } else if (state >= SOLID && state < LIQUID) {
                        Recipe r = melting(t.item);
                        if (r != null && celsius >= r.temperature && units(state) * r.amount <= CAPACITY
                                && valid(r.fluid, r.result)) {
                            t.item = "";
                            t.fill(r.fluid, units(state) * r.amount);
                            replace(p, t.level());
                            sync(p);
                            sound(p, true);
                        }
                    }
                    t = tank(p);
                    if (t != null && t.amount > 0) {
                        Recipe r = casting(t.fluid);
                        boolean frozen = r != null && celsius < (t.frozen ? r.temperature : r.freeze);
                        if (t.frozen != frozen) { t.frozen = frozen; sync(p); t = tank(p); }
                        if (!frozen && t != null) for (int i = 0; i < 4; i++) {
                            P tap = step(p, i);
                            if (part(tap) != SPOUT) continue;
                            int mode = value(tap);
                            if (mode % 4 == i && (mode % 8 >= 4 || powered(tap)) && pour(p, t, tap)) break;
                        }
                    }
                    if (value(p) >= 3) schedule(p, state >= SOLID ? 20 : 48);
                    break;
                default: break;
            }
        }
    }
}
