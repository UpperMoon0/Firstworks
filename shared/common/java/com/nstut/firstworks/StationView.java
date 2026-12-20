package com.nstut.firstworks;

/** Only public display information crosses the network. Item tags, fuel and inventories stay on the server. */
final class StationView {
    static final String[] PARTS = {"pottery_wheel_head", "quern_runner", "pestle", "kiln_embers"};

    static final StationView EMPTY = new StationView("", "", 0, 0, 0);
    final String station, item;
    final int step, total, glow, grindingStart;

    StationView(String station, String item, int step, int total, int glow) {
        this(station, item, step, total, glow, 0);
    }

    StationView(String station, String item, int step, int total, int glow, int grindingStart) {
        this.grindingStart = grindingStart;
        this.station = station;
        this.item = item;
        this.step = Math.max(0, step);
        this.total = Math.max(1, total);
        this.glow = Math.min(15, Math.max(0, glow));
    }

    static <S> StationView manual(String station, ManualInventory<S> slots) {
        if (slots.count(slots.output) > 0) return new StationView(station, slots.id(slots.output), 1, 1, 0);
        if (slots.count(slots.input) == 0) return EMPTY;
        String id = slots.id(slots.input);
        ManualRecipe recipe = slots.active(station, id, slots.count(slots.input));
        int work = recipe == null ? 1 : recipe.work + recipe.crushes;
        if (recipe != null && "pottery_wheel".equals(station)) id = recipe.result;
        return new StationView(station, id, slots.progress, work, 0, recipe == null ? 0 : recipe.crushes);
    }

    static <S> StationView thermal(HeatInventory.Station kind, HeatInventory<S> slots, long now) {
        if (kind == null) return EMPTY;
        boolean complete = slots.count(slots.output) > 0;
        S stack = complete ? slots.output : slots.input;
        if (slots.count(stack) == 0) return EMPTY;
        boolean forge = kind == HeatInventory.Station.STONE_ANVIL;
        ManualRecipe recipe = complete || !forge ? null : slots.anvilRecipe(stack);
        int steps = recipe == null || recipe.actions == null ? 1 : recipe.actions.length;
        int step = complete ? steps : forge ? slots.worked(stack) : 0;
        int glow = Math.max(0, Math.min(15, (int) ((slots.heat(stack, now) - 400) / 45)));
        return new StationView(kind.name().toLowerCase(java.util.Locale.ROOT), slots.id(stack), step, steps, glow);
    }

    boolean same(StationView other) {
        return station.equals(other.station) && item.equals(other.item)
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
                return new Pose(.42F, .5F, .35F, .35F, .35F, turn, true);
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
        final float x, y, z, rotation, tilt;
        final boolean emissive;

        Part(String model, float x, float y, float z, float rotation, float tilt, boolean emissive) {
            this.model = model;
            this.x = x;
            this.y = y;
            this.z = z;
            this.rotation = rotation;
            this.tilt = tilt;
            this.emissive = emissive;
        }
    }

    Part part(String kind, float facing, float elapsed) {
        switch (kind) {
            case "kiln": return new Part("kiln_embers", .5F, .5F, .5F, facing, 0, true);
            case "quern":
            case "pottery_wheel":
                return new Part(kind.equals("quern") ? "quern_runner" : "pottery_wheel_head",
                        .5F, .5F, .5F, facing + pose(elapsed).rotation, 0, false);
            case "mortar_and_pestle":
                float age = Math.max(0, Math.min(1, elapsed / 5F));
                float pulse = step == 0 ? 0 : (float) Math.sin(Math.PI * age);
                boolean crush = step > 0 && step <= total && age < 1 && grindingStart >= step;
                double phase = (step + age) * .35;
                float radius = crush ? 0 : .055F * pulse;
                return new Part("pestle", .5F + (float) Math.cos(phase) * radius,
                        .54F + (crush ? pulse * .13F : 0), .5F + (float) Math.sin(phase) * radius,
                        facing, crush ? 0 : 27 + pulse * 6, false);
            default: return null;
        }
    }

    static final class Pose {
        final float y, z, width, height, depth, rotation;
        final boolean flat;
        Pose(float y, float z, float width, float height, float depth, float rotation, boolean flat) {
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
