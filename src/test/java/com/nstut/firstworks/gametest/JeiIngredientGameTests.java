package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.compat.jei.JeiIngredientStacks;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class JeiIngredientGameTests {
    @GameTest(template = "empty")
    public static void coolingEffectsExplainMarkerOnlyAndPermanentChanges(GameTestHelper h) {
        var recipe = new com.nstut.firstworks.content.workshop.CoolingRecipe(Ingredient.of(ItemTags.LOGS), 1,
                "firstworks:water", 900, 400, java.util.Optional.empty(), java.util.Optional.of("hardened"), true,
                false, java.util.Optional.of("treated"), 0);
        var effects = com.nstut.firstworks.compat.jei.CoolingDisplay.effects(recipe);
        var keys = effects.stream().map(line -> ((net.minecraft.network.chat.contents.TranslatableContents)
                line.getContents()).getKey().replace("jei.firstworks.cooling.", "")).toList();
        h.assertTrue(keys.equals(java.util.List.of("lock", "keep", "marker", "exclude", "preserve"))
                && effects.getFirst().getStyle().getColor() != null, "Missing treatment consequences");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void tagAlternativesKeepConfiguredInputCount(GameTestHelper helper) {
        var stacks = JeiIngredientStacks.withCount(Ingredient.of(ItemTags.LOGS), 7);

        helper.assertTrue(!stacks.isEmpty(), "Vanilla log tag resolved to no JEI alternatives");
        helper.assertTrue(stacks.stream().allMatch(stack -> stack.getCount() == 7),
                "A tag alternative lost the configured barrel input_count");
        helper.assertTrue(stacks.stream().allMatch(stack -> stack.is(ItemTags.LOGS)),
                "JEI count expansion changed the ingredient alternatives");
        helper.succeed();
    }
}
