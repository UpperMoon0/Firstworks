package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.content.SpinningRecipe;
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

public final class SpinningRecipeCategory implements IRecipeCategory<SpinningRecipe> {
    private final IDrawable icon;
    private final IDrawable arrow;

    public SpinningRecipeCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemLike(ModItems.HAND_SPINDLE.get());
        arrow = guiHelper.getRecipeArrow();
    }

    @Override public mezz.jei.api.recipe.RecipeType<SpinningRecipe> getRecipeType() {
        return FirstworksJeiPlugin.SPINDLE_SPINNING;
    }
    @Override public Component getTitle() { return Component.translatable("jei.firstworks.spindle_spinning"); }
    @Override public int getWidth() { return 132; }
    @Override public int getHeight() { return 48; }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, SpinningRecipe recipe, IFocusGroup focuses) {
        builder.addSlot(RecipeIngredientRole.CATALYST, 4, 5)
                .setStandardSlotBackground().addItemStacks(ModItems.ITEMS.getEntries().stream()
                        .filter(item -> item.get() instanceof com.nstut.firstworks.content.HandSpindleItem)
                        .map(item -> item.get().getDefaultInstance()).toList());
        var inputs = Arrays.stream(recipe.ingredient().getItems())
                .map(stack -> stack.copyWithCount(recipe.inputCount()))
                .toList();
        builder.addSlot(RecipeIngredientRole.INPUT, 27, 5)
                .setStandardSlotBackground().addItemStacks(inputs);
        builder.addSlot(RecipeIngredientRole.OUTPUT, 108, 5)
                .setStandardSlotBackground().addItemStack(recipe.result());
    }

    @Override
    public void draw(SpinningRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        arrow.draw(graphics, 66, 5);
        Component time = Component.translatable("jei.firstworks.spinning_time",
                String.format(java.util.Locale.ROOT, "%.1f", recipe.duration() / 20.0F));
        int ticks = Math.max(1, Math.round(recipe.duration() * 0.75F));
        Component copper = Component.translatable("jei.firstworks.spinning_copper_time",
                String.format(java.util.Locale.ROOT, "%.1f", ticks / 20.0F));
        graphics.drawString(Minecraft.getInstance().font, time, 4, 25, 0xFF606060, false);
        graphics.drawString(Minecraft.getInstance().font, copper, 4, 36, 0xFF606060, false);
    }
}
