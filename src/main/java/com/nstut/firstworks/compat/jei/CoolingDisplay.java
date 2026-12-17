package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.content.workshop.CoolingRecipe;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public final class CoolingDisplay {
    private CoolingDisplay() {}

    public static List<Component> effects(CoolingRecipe recipe) {
        var lines = new ArrayList<Component>();
        if (recipe.blockReheating()) {
            lines.add(Component.translatable("jei.firstworks.cooling.lock").withStyle(ChatFormatting.DARK_RED));
        }
        if (recipe.result().isEmpty()) lines.add(Component.translatable("jei.firstworks.cooling.keep"));
        recipe.marker().ifPresent(id -> lines.add(Component.translatable("jei.firstworks.cooling.marker", id)));
        recipe.excludedMarker().ifPresent(id -> lines.add(Component.translatable("jei.firstworks.cooling.exclude", id)));
        lines.add(Component.translatable(recipe.result().isEmpty() || recipe.preserveForgeProgress()
                ? "jei.firstworks.cooling.preserve" : "jei.firstworks.cooling.unworked"));
        return lines;
    }
}
