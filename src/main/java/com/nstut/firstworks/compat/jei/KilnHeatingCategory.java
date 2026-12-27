package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.RecipeSymbol;

import com.nstut.firstworks.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** A heating use, with no recipe output: the loaded stack itself becomes hot. */
public final class KilnHeatingCategory implements IRecipeCategory<ItemStack> {
    private final IDrawable icon;
    public KilnHeatingCategory(IGuiHelper helper) { icon = helper.createDrawableItemLike(ModItems.KILN.get()); }
    @Override public RecipeType<ItemStack> getRecipeType() { return WorkshopJeiPlugin.KILN_HEATING; }
    @Override public Component getTitle() { return Component.translatable("block.firstworks.kiln"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 170; }
    @Override public int getHeight() { return 110; }
    @Override public void setRecipe(IRecipeLayoutBuilder builder, ItemStack item, IFocusGroup focus) {
        builder.addSlot(RecipeIngredientRole.INPUT, 35, 5).setStandardSlotBackground().addItemStack(item.copyWithCount(1));
        builder.addSlot(RecipeIngredientRole.INPUT, 35, 45).setStandardSlotBackground()
                .setSlotName("fuel")
                .addItemStacks(WorkshopRecipeCategory.furnaceFuels())
                .addRichTooltipCallback((slot, lines) -> lines.add(Component.translatable("jei.firstworks.workshop.fuel")));
        WorkshopRecipeCategory.addIgniterSlot(builder, 91, 45);
    }
    @Override public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder builder,
            ItemStack item, IRecipeSlotsView slots, IFocusGroup focuses) {
        WorkshopRecipeCategory.addProcessDisplay(builder, getHeight(), graphics -> drawProcess(item, graphics));
    }
    private void drawProcess(ItemStack item, GuiGraphics graphics) {
        WorkshopRecipeCategory.drawFuelFlame(graphics);
        var unit = com.nstut.firstworks.FirstworksClientConfig.HEAT_UNIT.get();
        var font = Minecraft.getInstance().font;
        WorkshopRecipeCategory.drawSlotLabel(graphics, "fuel", 43, 65);
        WorkshopRecipeCategory.drawSlotLabel(graphics, "igniter", 99, 65);
        RecipeMetric.draw(graphics, RecipeSymbol.HEAT, Component.translatable("jei.firstworks.kiln.maximum",
                unit.format(com.nstut.firstworks.content.workshop.HeatTemperature.maximum(item))), getWidth(), 81);
        RecipeMetric.draw(graphics, RecipeSymbol.TIME, Component.translatable("jei.firstworks.kiln.heat_time",
                unit.format(com.nstut.firstworks.content.workshop.ThermalModel.AMBIENT),
                WorkshopRecipeCategory.seconds(com.nstut.firstworks.FirstworksConfig.KILN_HEATING_TICKS.get())), getWidth(), 93);
    }
}
