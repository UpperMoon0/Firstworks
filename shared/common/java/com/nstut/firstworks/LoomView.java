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
        return names.toArray(new String[0]);
    }

    static <S> StationView snapshot(LoomInventory<S> slots) {
        int count = slots.count(slots.input);
        if (count <= 0) return EMPTY;
        ManualRecipe recipe = slots.recipe(slots.id(slots.input));
        if (recipe == null) return EMPTY;
        int strands = (int) Math.ceil(Math.min(1D, (double) count / recipe.required) * 12);
        int shuttle = Math.round(slots.shuttle * 4096);
        // Low four bits carry the strand count, bit four the raised shed.
        if ((slots.started || slots.passes > 0) && recipe.pattern.charAt(slots.passes % recipe.pattern.length()) == 'B')
            strands |= 16;
        return new LoomView(slots.passes, recipe.work, strands, (shuttle << 3) | slots.packing, recipe.result);
    }

    LoomView(int passes, int required, int strands, int motion, String fabric) {
        super("loom", "", passes, required, 0, motion, strands, fabric);
    }

    @Override Part[] parts(float facing, float elapsed) {
        boolean right = step % 2 != 0;
        float start = right ? .7F : .3F;
        float end = .3F + .4F * (grindingStart >> 3) / 4096F;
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
                row += (target - row) * Math.min(1F, (6F - packing + Math.max(0, elapsed)) / 6F);
            }
            result[result.length - 1] = new Part("loose_weft", .5F, row / 16F, .5F, facing, 0, false,
                    1F, width, (start + end) / 2F - .5F);
        }
        return result;
    }
}
