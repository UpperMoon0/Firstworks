package com.nstut.firstworks;

/** Only public display information crosses the network. Item tags, fuel and inventories stay on the server. */
class StationView {
    static final String[] PARTS = LoomView.models(new String[] {"pottery_wheel_head", "quern_runner", "pestle", "kiln_embers",
            "bellows_bag", "bellows_top", "crucible_furnace_contents", "furnace_casting_mold", "furnace_casting_metal",
            "barrel_water", "barrel_tannin", "forge_billet", "anvil_flatten", "anvil_draw", "anvil_bend"});
    static final Part[] NONE = {};
    private static final int EMBERS = 1, MOLD = 2, MOLTEN = 4, POURED = 8;
    private static final int BURNING = 16, STOKED = 32, HIGH_AIR = 64;
    final int features;
    final String secondary;

    static final StationView EMPTY = new StationView("", "", 0, 0, 0);
    final String station, item;
    final int step, total, glow, grindingStart;

    StationView(String station, String item, int step, int total, int glow) {
        this(station, item, step, total, glow, 0);
    }

    StationView(String station, String item, int step, int total, int glow, int grindingStart) {
        this(station, item, step, total, glow, grindingStart, 0, "");
    }

    StationView(String station, String item, int step, int total, int glow, int grindingStart,
                int features, String secondary) {
        this.features = features;
        this.secondary = secondary;
        this.grindingStart = grindingStart;
        this.station = station;
        this.item = item;
        this.step = Math.max(0, step);
        this.total = Math.max(1, total);
        this.glow = Math.min(15, Math.max(0, glow));
    }

    static <S> StationView manual(String station, ManualInventory<S> slots) {
        if (station.equals("quern")) {
            S shown = slots.count(slots.output) > 0 ? slots.output : slots.input;
            return new StationView(station, slots.count(shown) == 0 ? "" : slots.id(shown), slots.progress,
                    1, 0, PortSettings.active.quernManualWorkPerCrank, slots.rotationSteps, "");
        }
        if (slots.count(slots.output) > 0) return new StationView(station, slots.id(slots.output), 1, 1, 0);
        if (slots.count(slots.input) == 0) return EMPTY;
        String id = slots.id(slots.input);
        ManualRecipe recipe = slots.active(station, id, slots.count(slots.input));
        int work = recipe == null ? 1 : recipe.work + recipe.crushes;
        if (recipe != null && "pottery_wheel".equals(station)) id = recipe.result;
        return new StationView(station, id, slots.progress, work, 0, recipe == null ? 0 : recipe.mortarStages == null ? recipe.crushes
                : recipe.crushing(slots.progress - 1) ? slots.progress : 0);
    }

    static <S> StationView thermal(HeatInventory.Station kind, HeatInventory<S> slots, long now) {
        if (kind == null) return EMPTY;
        boolean complete = slots.count(slots.output) > 0;
        S stack = complete ? slots.output : slots.input;
        boolean present = slots.count(stack) > 0;
        String item = present ? slots.id(stack) : "";
        String catalyst = "";
        int flags = 0;
        if (kind == HeatInventory.Station.KILN && slots.burn > 0) flags |= EMBERS;
        if (kind == HeatInventory.Station.CRUCIBLE_FURNACE) {
            if (slots.count(slots.mold) > 0) catalyst = slots.id(slots.mold);
            if ("firstworks:casting_mold".equals(catalyst)) {
                flags |= MOLD;
                catalyst = "";
                if (complete && "firstworks:cast_copper_billet".equals(item)) {
                    flags |= POURED;
                    item = "";
                }
            }
            if (present && !complete && slots.burn > 0 && slots.progress > 0 && !slots.cancelled) {
                ManualRecipe cast = slots.castingRecipe(stack);
                if (cast != null && slots.temperature >= cast.minimum) {
                    flags |= MOLTEN;
                    item = "";
                    if ((flags & MOLD) != 0 && slots.progress > cast.work / 2) flags |= POURED;
                }
            }
        }
        if (kind == HeatInventory.Station.CRUCIBLE_FURNACE && slots.burn > 0)
            flags |= slots.boost >= 320 ? HIGH_AIR : slots.boost > 0 ? STOKED : BURNING;
        if (!present && flags == 0 && catalyst.isEmpty()) return EMPTY;
        boolean forge = kind == HeatInventory.Station.STONE_ANVIL;
        ManualRecipe recipe = complete || !forge ? null : slots.anvilRecipe(stack);
        int steps = recipe == null ? 1 : recipe.actions == null ? recipe.work : recipe.actions.length;
        int step = complete ? steps : recipe == null ? 0 : recipe.actions == null ? slots.progress : slots.worked(stack);
        if (recipe != null && recipe.shape != null) {
            flags = recipe.shape.pack(recipe.actions, step);
            item = "";
        }
        int glow = item.isEmpty() && !(forge && flags != 0) ? 0 : (int) ((slots.heat(stack, now) - 400) / 45);
        if (recipe != null && !recipe.stage(step).isEmpty())
            return new ForgeStage(item, step, steps, glow, catalyst, recipe.stage(step));
        return new StationView(kind.name().toLowerCase(java.util.Locale.ROOT), item, step, steps, glow, 0, flags, catalyst);
    }

    boolean smoking() { return station.equals("kiln") && (features & EMBERS) != 0; }

    int flameChance() {
        if (!station.equals("crucible_furnace") || (features & (BURNING | STOKED | HIGH_AIR)) == 0) return 0;
        return (features & HIGH_AIR) != 0 ? 1 : 2;
    }

    int sparkChance() {
        if (!station.equals("crucible_furnace") || (features & (STOKED | HIGH_AIR)) == 0) return 0;
        return (features & HIGH_AIR) != 0 ? 2 : 3;
    }

    String appearance(boolean second) { return ""; }

    boolean same(StationView other) {
        if (!appearance(false).equals(other.appearance(false)) || !appearance(true).equals(other.appearance(true))) return false;
        return station.equals(other.station) && item.equals(other.item)
                && features == other.features && secondary.equals(other.secondary)
                && grindingStart == other.grindingStart && step == other.step && total == other.total && glow == other.glow;
    }

    Pose pose(float elapsed) {
        float fraction = Math.min(1F, step / (float) total);
        float age = Math.max(0F, Math.min(1F, elapsed / 5F));
        float pulse = step == 0 ? 0 : (float) Math.sin(Math.PI * age);
        float turn = (step % 5 - (step == 0 ? 0 : (1 - age) * (1 - age))) * 72F;
        switch (station) {
            case "pottery_wheel":
                float shape = Math.max(.15F, fraction);
                return new Pose(.56F + shape * .035F, .5F, .25F + shape * .17F,
                        .18F + shape * .28F, .25F + shape * .17F, turn, false);
            case "brick_mold":
                float size = fraction == 1 ? .40F : .42F * (1 - .65F * fraction);
                return new Pose(.20F - .04F * fraction - pulse * .02F, .5F, size, size, size, 0, true);
            case "mortar_and_pestle":
                return new Pose(.24F - pulse * .025F, .5F, .29F, .29F, .29F, turn, true);
            case "quern":
                return new Pose(.42F, .5F, .35F, .35F, .35F, 0, false);
            case "stone_anvil":
                float width = .4F + fraction * .13F;
                return new Pose(.71F + pulse * .025F, .5F, width, width,
                        .24F - fraction * .055F - pulse * .025F, 90F, true);
            case "kiln":
                return new Pose(.36F, .39F, .28F, .28F, .28F, 0, true);
            default:
                return new Pose(fraction == 1 ? .85F : .66F, fraction == 1 ? .82F : .44F,
                        .28F, .28F, .28F, 0, true);
        }
    }

    static final class Part {
        final String model;
        final float x, y, z, rotation, tilt, scaleY, scaleX, offsetX, scaleZ;
        final boolean emissive;
        boolean highlighted;

        boolean woodenLoomPart() {
            return model.equals("loom_beater") || model.equals("loom_shuttle");
        }

        Part(String model, float x, float y, float z, float rotation, float tilt, boolean emissive) {
            this(model, x, y, z, rotation, tilt, emissive, 1F);
        }

        Part(String model, float x, float y, float z, float rotation, float tilt, boolean emissive, float scaleY) {
            this(model, x, y, z, rotation, tilt, emissive, scaleY, 1, 0);
        }

        Part(String model, float x, float y, float z, float rotation, float tilt, boolean emissive,
             float scaleY, float scaleX, float offsetX) {
            this(model, x, y, z, rotation, tilt, emissive, scaleY, scaleX, offsetX, 1);
        }

        Part(String model, float x, float y, float z, float rotation, float tilt, boolean emissive,
             float scaleY, float scaleX, float offsetX, float scaleZ) {
            this.scaleZ = scaleZ;
            this.scaleX = scaleX;
            this.offsetX = offsetX;
            this.scaleY = scaleY;
            this.model = model;
            this.x = x;
            this.y = y;
            this.z = z;
            this.rotation = rotation;
            this.tilt = tilt;
            this.emissive = emissive;
        }
    }

    Part[] parts(float facing, float elapsed) {
        if ("bellows".equals(station)) {
            float compression = step == 0 || elapsed < 0 || elapsed >= 10 ? 0 : (float) Math.sin(Math.PI * elapsed / 10);
            float scale = 1F - .42F * compression;
            return new Part[] {
                new Part("bellows_bag", .5F, .19F + .31F * scale, .5F, facing, 0, false, scale),
                new Part("bellows_top", .5F, .5F - .20F * compression, .5F, facing, 0, false)
            };
        }
        if (features == 0) return NONE;
        if ("stone_anvil".equals(station)) return ForgeShape.parts(features, facing, glow > 0);
        Part[] result = new Part[Integer.bitCount(features & (EMBERS | MOLD | MOLTEN | POURED))];
        int i = 0;
        if ((features & EMBERS) != 0) result[i++] = new Part("kiln_embers", .5F, .5F, .5F, facing, 0, true);
        boolean hot = (features & MOLTEN) != 0;
        if (hot) result[i++] = new Part("crucible_furnace_contents", .5F, .5F, .5F, facing, 0, true);
        if ((features & MOLD) != 0) result[i++] = new Part("furnace_casting_mold", .5F, .5F, .5F, facing, 0, false);
        if ((features & POURED) != 0) result[i] = new Part("furnace_casting_metal", .5F, .5F, .5F, facing, 0, hot);
        return result;
    }

    static Part[] withHint(Part[] parts, Part[] hint) {
        if (hint.length == 0) return parts;
        Part[] combined = java.util.Arrays.copyOf(parts, parts.length + 1);
        combined[parts.length] = hint[0];
        return combined;
    }

    Pose secondaryPose() { return new Pose(.82F, .82F, .28F, .28F, .28F, 0, true); }

    static StationView restore(String station, String item, int step, int total, int glow, int grindingStart,
                               int features, String secondary) {
        return restore(station, item, step, total, glow, grindingStart, features, secondary, "", "");
    }

    static StationView restore(String station, String item, int step, int total, int glow, int grindingStart,
                               int features, String secondary, String firstLook, String secondLook) {
        return restore(station, item, step, total, glow, grindingStart, features, secondary, firstLook, secondLook, "");
    }

    static StationView restore(String station, String item, int step, int total, int glow, int grindingStart,
                               int features, String secondary, String firstLook, String secondLook, String fluid) {
        return restore(station, item, step, total, glow, grindingStart, features, secondary, firstLook, secondLook, fluid, step, null);
    }

    static StationView restore(String station, String item, int step, int total, int glow, int grindingStart,
                               int features, String secondary, String firstLook, String secondLook,
                               String fluid, int surfaceAmount, Object surfaceData) {
        if ("stone_anvil".equals(station) && ForgeStage.valid(firstLook))
            return new ForgeStage(item, step, total, glow, secondary, firstLook);
        if ("loom".equals(station)) return new LoomView(step, total, features, grindingStart, secondary);
        if ("barrel".equals(station)) return new BarrelView(item, secondary, step, features != 0, firstLook, secondLook, fluid, surfaceAmount, surfaceData);
        return new StationView(station, item, step, total, glow, grindingStart, features, secondary);
    }

    Part part(String kind, float facing, float elapsed) {
        return part(kind, facing, elapsed, elapsed, (features & 7) * 45F);
    }

    Part part(String kind, float facing, float elapsed, double clock, float runner) {
        switch (kind) {
            case "quern":
                return new Part("quern_runner", .5F, .5F, .5F, runner, 0, false);
            case "pottery_wheel":
                return new Part("pottery_wheel_head",
                        .5F, .5F, .5F, facing + pose(elapsed).rotation, 0, false);
            case "mortar_and_pestle":
                float age = Math.max(0, Math.min(1, elapsed / 5F));
                float pulse = step == 0 ? 0 : (float) Math.sin(Math.PI * age);
                boolean crush = step > 0 && step <= total && age < 1 && grindingStart >= step;
                boolean grinding = step > grindingStart && elapsed >= 0 && elapsed < 7;
                double phase = clock * .35;
                float radius = grinding ? .055F : 0;
                float stroke = grinding ? (float) Math.sin(clock * .72) : 0;
                return new Part("pestle", .5F + (float) Math.cos(phase) * radius,
                        .54F + (crush ? pulse * .13F : 0), .5F + (float) Math.sin(phase) * radius,
                        facing, crush && pulse > 0 ? 0 : 27 + stroke * 6, false);
            default: return null;
        }
    }

    static final class Pose {
        final float x, y, z, width, height, depth, rotation;
        final boolean flat;
        Pose(float y, float z, float width, float height, float depth, float rotation, boolean flat) {
            this(.5F, y, z, width, height, depth, rotation, flat);
        }

        Pose(float x, float y, float z, float width, float height, float depth, float rotation, boolean flat) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.rotation = rotation;
            this.flat = flat;
        }
    }
}
