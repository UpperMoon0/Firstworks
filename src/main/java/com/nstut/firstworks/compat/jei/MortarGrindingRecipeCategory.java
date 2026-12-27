package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.RecipeSymbol;

import com.nstut.firstworks.content.MortarGrindingRecipe;
import com.nstut.firstworks.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.Arrays;

public final class MortarGrindingRecipeCategory implements IRecipeCategory<MortarGrindingRecipe> {
    private final IDrawable icon;
    private final IDrawable arrow;

    public MortarGrindingRecipeCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemLike(ModItems.MORTAR_AND_PESTLE.get());
        arrow = guiHelper.getRecipeArrow();
    }
    @Override public mezz.jei.api.recipe.RecipeType<MortarGrindingRecipe> getRecipeType() {
        return FirstworksJeiPlugin.MORTAR_GRINDING;
    }
    @Override public Component getTitle() { return Component.translatable("jei.firstworks.mortar_grinding"); }
    @Override public int getWidth() { return 164; }
    @Override public int getHeight() { return 52; }
    @Override public IDrawable getIcon() { return icon; }
    @Override public void setRecipe(IRecipeLayoutBuilder builder, MortarGrindingRecipe recipe, IFocusGroup focuses) {
        var inputs = Arrays.stream(recipe.ingredient().getItems())
                .map(stack -> stack.copyWithCount(recipe.inputCount())).toList();
        builder.addSlot(RecipeIngredientRole.INPUT, 28, 5).setStandardSlotBackground().addItemStacks(inputs);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 120, 5).setStandardSlotBackground().addItemStack(recipe.result());
    }
    @Override public void draw(MortarGrindingRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        arrow.draw(graphics, 70, 5);
        var font = Minecraft.getInstance().font;
        int shown = recipe.stages().size() > 4 ? 3 : recipe.stages().size();
        for (int i = 0; i < shown; i++) {
            var stage = recipe.stages().get(i);
            graphics.pose().pushPose();
            graphics.pose().translate((i % 2) * 82, 0, 0);
            RecipeMetric.draw(graphics, stage.action().equals("crush") ? RecipeSymbol.PRESS : RecipeSymbol.TURN,
                    stageDescription(stage), 82, 28 + i / 2 * 12);
            graphics.pose().popPose();
        }
        if (shown < recipe.stages().size()) {
            graphics.drawString(font, Component.translatable("jei.firstworks.mortar.more",
                    recipe.stages().size() - shown), 86, 40, 0xff404040, false);
        }
    }

    private static Component stageDescription(com.nstut.firstworks.content.mortar.MortarStage stage) {
        return stage.action().equals("crush")
                ? Component.translatable("hint.firstworks.mortar.recipe_crush", stage.count())
                : Component.translatable("hint.firstworks.mortar.recipe_grind", WorkshopRecipeCategory.seconds(stage.duration()));
    }

    @Override public void getTooltip(mezz.jei.api.gui.builder.ITooltipBuilder tooltip, MortarGrindingRecipe recipe,
            IRecipeSlotsView slots, double mouseX, double mouseY) {
        boolean arrow = mouseX >= 70 && mouseX < 94 && mouseY >= 5 && mouseY < 21;
        if (!arrow && !(recipe.stages().size() > 4 && mouseX >= 82 && mouseY >= 39)) return;
        tooltip.add(Component.translatable("jei.firstworks.mortar.hands"));
        tooltip.add(Component.translatable("jei.firstworks.mortar.use"));
        if (recipe.stages().size() > 4)
            for (var stage : recipe.stages()) tooltip.add(stageDescription(stage));
    }
}
