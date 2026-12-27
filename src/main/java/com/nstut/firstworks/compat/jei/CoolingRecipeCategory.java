package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.RecipeSymbol;

import com.nstut.firstworks.content.workshop.CoolingRecipe;
import com.nstut.firstworks.FirstworksClientConfig;
import com.nstut.firstworks.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.*;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.Arrays;

public final class CoolingRecipeCategory implements IRecipeCategory<CoolingRecipe> {
    private static final int MEDIUM_X = 32, MEDIUM_Y = 8, MEDIUM_WIDTH = 116;
    private final IDrawable icon;
    public CoolingRecipeCategory(IGuiHelper helper) { icon=helper.createDrawableItemLike(ModItems.PRIMITIVE_TONGS.get()); }
    @Override public RecipeType<CoolingRecipe> getRecipeType() { return WorkshopJeiPlugin.COOLING; }
    @Override public Component getTitle() { return Component.translatable("jei.firstworks.cooling"); }
    @Override public IDrawable getIcon() { return icon; }
    @Override public int getWidth() { return 180; }
    @Override public int getHeight() { return 66; }
    @Override public void setRecipe(IRecipeLayoutBuilder builder,CoolingRecipe recipe,IFocusGroup focus) {
        builder.addSlot(RecipeIngredientRole.INPUT,10,4).setStandardSlotBackground()
                .addItemStacks(Arrays.stream(recipe.ingredient().getItems()).map(s->s.copyWithCount(recipe.count())).toList())
                .addRichTooltipCallback((slot, tooltip) -> CoolingDisplay.effects(recipe).forEach(tooltip::add));
        recipe.result().ifPresent(s->builder.addSlot(RecipeIngredientRole.OUTPUT,150,4).setStandardSlotBackground().addItemStack(s));
    }
    @Override public void createRecipeExtras(mezz.jei.api.gui.widgets.IRecipeExtrasBuilder builder,CoolingRecipe recipe,IRecipeSlotsView slots,IFocusGroup focus) {
        WorkshopRecipeCategory.addProcessDisplay(builder, getHeight(), graphics -> drawInfo(recipe, graphics));
    }
    @Override public void getTooltip(ITooltipBuilder tooltip, CoolingRecipe recipe, IRecipeSlotsView slots,
                                     double mouseX, double mouseY) {
        if (mouseY >= 25) CoolingDisplay.effects(recipe).forEach(tooltip::add);
        if (mouseX >= MEDIUM_X && mouseX < MEDIUM_X + MEDIUM_WIDTH
                && mouseY >= MEDIUM_Y - 2 && mouseY < MEDIUM_Y + 11) {
            tooltip.add(Component.literal(recipe.medium()));
        }
    }

    private void drawThreshold(GuiGraphics graphics, Component line, int y) {
        RecipeMetric.draw(graphics, y == 27 ? RecipeSymbol.HEAT : RecipeSymbol.COOL, line, getWidth(), y);
    }

    private void drawInfo(CoolingRecipe recipe, GuiGraphics graphics) {
        var font = Minecraft.getInstance().font;
        var unit = FirstworksClientConfig.HEAT_UNIT.get();
        String id = recipe.medium();
        String fallback = id.substring(id.indexOf(':') + 1).replace('_', ' ').replace('/', ' ');
        var medium = Component.translatableWithFallback("jei.firstworks.cooling.medium." + id.replace(':', '.'), fallback);
        var symbol = RecipeSymbol.medium(id);
        int offset = symbol == null ? 0 : 13;
        if (symbol != null) symbol.draw(graphics::fill, MEDIUM_X, MEDIUM_Y);
        graphics.drawString(font, font.plainSubstrByWidth(medium.getString(), MEDIUM_WIDTH - offset),
                MEDIUM_X + offset, MEDIUM_Y, 0xFF404040, false);
        drawThreshold(graphics, Component.translatable("jei.firstworks.cooling.entry", unit.formatThreshold(recipe.minimumEntry())), 27);
        drawThreshold(graphics, Component.translatable("jei.firstworks.cooling.finish", unit.formatThreshold(recipe.completion())), 39);
        if (recipe.blockReheating()) {
            RecipeMetric.draw(graphics, RecipeSymbol.LOCKED, Component.translatable("jei.firstworks.cooling.lock"), getWidth(), 51);
        } else {
            boolean keep = recipe.result().isEmpty() || recipe.preserveForgeProgress();
            RecipeMetric.draw(graphics, RecipeSymbol.HAMMER, Component.translatable(
                    keep ? "jei.firstworks.cooling.preserve" : "jei.firstworks.cooling.unworked"), getWidth(), 51);
        }
    }
}
