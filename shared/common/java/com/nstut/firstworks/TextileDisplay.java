package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Display-only shaped examples for the two dynamic textile recipes. */
final class TextileDisplay {
    final boolean bed;
    final int color;

    private TextileDisplay(boolean bed, int color) {
        this.bed = bed;
        this.color = color;
    }

    static List<TextileDisplay> active(Predicate<String> hasRecipe) {
        List<TextileDisplay> displays = new ArrayList<>();
        for (WorkshopCraft craft : new WorkshopCraft[]{WorkshopCraft.WOOL, WorkshopCraft.BED}) {
            if (!hasRecipe.test("firstworks:" + craft.recipeId())) continue;
            for (int color = 0; color < 16; color++) displays.add(new TextileDisplay(craft == WorkshopCraft.BED, color));
        }
        return displays;
    }

    String id(String dyeName) {
        return "firstworks:jei/" + (bed ? WorkshopCraft.BED : WorkshopCraft.WOOL).recipeId() + "_" + dyeName;
    }

    int width() { return bed ? 3 : 2; }

    String[] pattern() { return bed ? new String[]{"CCC", "WWW", "PPP"} : new String[]{"WW", "WW"}; }

    <I> void fill(List<I> grid, I cloth, I fleece, I planks) {
        for (String row : pattern())
            for (int i = 0; i < row.length(); i++)
                grid.add(row.charAt(i) == 'W' ? fleece : row.charAt(i) == 'C' ? cloth : planks);
    }
}
