package com.nstut.firstworks;

/** A warp has up to twelve strands. The shed and shuttle direction are independent. */
final class LoomView extends StationView {
    static String[] models(String[] base) {
        java.util.List<String> names = new java.util.ArrayList<>(java.util.Arrays.asList(base));
        for (int n = 1; n <= 12; n++) {
            names.add("warp_a_" + n);
            names.add("warp_b_" + n);
        }
        names.add("woven_cloth");
        names.add("loose_weft");
        names.add("shuttle_thread");
        names.add("loom_shuttle");
        names.add("loom_beater");
        return names.toArray(new String[0]);
    }

    static <S> StationView snapshot(LoomInventory<S> slots) {
        int count = slots.count(slots.input);
        if (count <= 0) return slots.count(slots.output) == 0 ? EMPTY
                : new LoomView(0, 1, 0, 0, "");
        ManualRecipe recipe = slots.forStack(slots.input);
        if (recipe == null) return new LoomView(0, 1, 0, 0, "");
        int strands = (int) Math.ceil(Math.min(1D, (double) count / recipe.required) * 12);
        if (count >= recipe.required && !slots.cancelled) strands |= GRABBABLE;
        int shuttle = Math.round(slots.shuttle * 4096);
        // Low four bits carry the strand count, bit four the raised shed.
        if ((slots.started || slots.passes > 0) && recipe.pattern.charAt(slots.passes % recipe.pattern.length()) == 'B')
            strands |= 16;
        return new LoomView(slots.passes, recipe.work, strands, (shuttle << 3) | slots.packing, recipe.result);
    }

    // Woven fabric exposes the bottom of a centered, aspect-correct sprite crop.
    // A scaled loose weft samples only its physical width, except on the end caps.
    static float textureU(Part part, float u, boolean endCap) {
        if (part == null) return u;
        if ("woven_cloth".equals(part.model)) return u < .5F ? 0F : 1F;
        if ("loose_weft".equals(part.model) && !endCap)
            return .5F + (u < .5F ? -.5F : .5F) * part.scaleX;
        return u;
    }

    static float textureV(Part part, float v) {
        if (part == null || !"woven_cloth".equals(part.model)) return v;
        final float span = 4.75F / 8.5F;
        return .5F + span * (.5F - (v < .5F ? part.scaleY : 0F));
    }

    static boolean usesWood(Part part, boolean empty) {
        return part.woodenLoomPart() || empty && "shuttle_thread".equals(part.model);
    }

    private static final int GRABBABLE = 32;

    boolean canGrab() { return (features & GRABBABLE) != 0; }

    static final int GOLD = 0xffffdf85;
    private float previous;

    LoomView(int passes, int required, int strands, int motion, String fabric) {
        super("loom", "", passes, required, 0, motion, strands, fabric);
        previous = center();
    }

    float center() {
        return .3F + .4F * (grindingStart >> 3) / 4096F;
    }

    void transition(StationView old) {
        if (!(old instanceof LoomView) || (features & 15) == 0) return;
        LoomView before = (LoomView) old;
        // A block state update can repeat the entity packet in the same tick.
        // Keep that tick's starting position, but never replay travel on a packing tick.
        previous = before.grindingStart == grindingStart && before.step == step ? before.previous : before.center();
    }

    boolean targets(float facing, double x, double y, double z) {
        double across = facing == -90 ? z : facing == 90 ? 1 - z : facing == 180 ? 1 - x : x;
        double depth = facing == -90 ? 1 - x : facing == 90 ? x : facing == 180 ? 1 - z : z;
        return Math.abs(across - center()) <= 3.6 / 16 && y >= .5 && y <= .625 && depth >= 0 && depth <= .4;
    }

    private float packingProgress(float elapsed) {
        int remaining = grindingStart & 7;
        return remaining == 0 ? 0 : Math.min(1, (6 - remaining + Math.max(0, elapsed)) / 6F);
    }

    Part[] render(float facing, float elapsed, boolean hover) {
        float x = previous + (center() - previous) * Math.max(0, Math.min(1, elapsed));
        Part[] threads = threads(facing, elapsed, x);
        int i = threads.length;
        Part[] all = java.util.Arrays.copyOf(threads, i + 3);
        float beat = (float) Math.sin(Math.PI * packingProgress(elapsed)) / 16F;
        float dx = facing == -90 ? beat : facing == 90 ? -beat : 0;
        float dz = facing == 180 ? beat : facing == 0 ? -beat : 0;
        all[i++] = new Part("loom_beater", .5F + dx, .5F, .5F + dz, facing, 0, false);
        all[i++] = new Part("loom_shuttle", .5F, .5F, .5F, facing, 0, false, 1, 1, x - .5F);
        all[i] = new Part("shuttle_thread", .5F, .5F, .5F, facing, 0, false, 1, 1, x - .5F);
        if (hover) {
            all[i].highlighted = true;
            if (threads.length > 0 && threads[threads.length - 1].model.equals("loose_weft"))
                threads[threads.length - 1].highlighted = true;
        }
        return all;
    }

    @Override Part[] parts(float facing, float elapsed) {
        return threads(facing, elapsed, center());
    }

    private Part[] threads(float facing, float elapsed, float end) {
        if ((features & 15) == 0) return NONE;
        boolean right = step % 2 != 0;
        float start = right ? .7F : .3F;
        int packing = grindingStart & 7;
        float width = Math.abs(end - start);
        boolean loose = width > .001F;
        Part[] result = new Part[1 + (step > 0 ? 1 : 0) + (loose ? 1 : 0)];
        result[0] = new Part(((features & 16) != 0 ? "warp_b_" : "warp_a_") + (features & 15), .5F, .5F, .5F, facing, 0, false);
        if (step > 0) {
            float fraction = Math.min(1F, step / (float) total);
            result[1] = new Part("woven_cloth", .5F, (6.75F + 2.375F * fraction) / 16F,
                    .5F, facing, 0, false, fraction);
        }
        if (loose) {
            float row = 9F;
            if (packing > 0) {
                float target = 6.75F + 4.75F * (step + 1F) / total;
                row += (target - row) * packingProgress(elapsed);
            }
            result[result.length - 1] = new Part("loose_weft", .5F, row / 16F, .5F, facing, 0, false,
                    1F, width, (start + end) / 2F - .5F);
        }
        return result;
    }
}
