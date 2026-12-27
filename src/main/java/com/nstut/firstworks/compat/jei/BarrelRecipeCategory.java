package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.RecipeSymbol;

import com.nstut.firstworks.content.barrel.BarrelRecipe;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

public final class BarrelRecipeCategory implements IRecipeCategory<BarrelRecipe> {
    private final IDrawable icon;
    private final IDrawable arrow;

    public BarrelRecipeCategory(IGuiHelper guiHelper) {
        this.icon = guiHelper.createDrawableItemLike(ModBlocks.BARREL.get());
        this.arrow = guiHelper.getRecipeArrow();
    }

    @Override
    public mezz.jei.api.recipe.RecipeType<BarrelRecipe> getRecipeType() {
        return FirstworksJeiPlugin.BARREL_PROCESSING;
    }

    @Override
    public Component getTitle() {
        return Component.translatable("jei.firstworks.barrel_processing");
    }

    @Override public int getWidth() { return 150; }
    @Override public int getHeight() { return 58; }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BarrelRecipe recipe, IFocusGroup focuses) {
        boolean washingFleece = recipe.ingredient().test(new ItemStack(ModItems.RAW_FLEECE.get()))
                && recipe.result().is(ModItems.CLEAN_WOOL.get());
        boolean isTreeBark = recipe.ingredient().test(new ItemStack(ModItems.TREE_BARK.get()));
        IRecipeSlotBuilder inputItem = builder.addSlot(RecipeIngredientRole.INPUT, 4, 5)
                .setStandardSlotBackground();
        if (washingFleece) {
            inputItem.addItemStacks(FirstworksJeiPlugin.fleeceVariants(ModItems.RAW_FLEECE.get(), recipe.inputCount()));
        } else if (isTreeBark) {
            inputItem.addItemStacks(FirstworksJeiPlugin.treeBarkVariants(ModItems.TREE_BARK.get(), recipe.inputCount()));
        } else {
            inputItem.addItemStacks(JeiIngredientStacks.withCount(recipe.ingredient(), recipe.inputCount()));
        }

        IRecipeSlotBuilder fluidSlot = builder.addSlot(RecipeIngredientRole.INPUT, 27, 5)
                .setStandardSlotBackground()
                .setFluidRenderer(Math.max(1000, recipe.fluidAmount()), true, 16, 16);

        recipe.fluid().target().ifLeft(loc -> {
            Fluid inputFluid = BuiltInRegistries.FLUID.get(loc);
            fluidSlot.addFluidStack(inputFluid, recipe.fluidAmount());
        }).ifRight(tag -> {
            var tagLookup = BuiltInRegistries.FLUID.getTag(tag);
            if (tagLookup.isPresent()) {
                tagLookup.get().stream()
                        .forEach(holder -> fluidSlot.addFluidStack(holder.value(), recipe.fluidAmount()));
            }
        });

        boolean hasOutputFluid = !recipe.outputFluid().equals(BarrelRecipe.NO_FLUID)
                && recipe.outputFluidAmount() > 0;
        if (hasOutputFluid) {
            Fluid outputFluid = BuiltInRegistries.FLUID.get(recipe.outputFluid());
            builder.addSlot(RecipeIngredientRole.OUTPUT, 85, 5)
                    .setStandardSlotBackground()
                    .setFluidRenderer(Math.max(1000, recipe.outputFluidAmount()), true, 16, 16)
                    .addFluidStack(outputFluid, recipe.outputFluidAmount());
        }
        if (!recipe.byproduct().isEmpty()) {
            builder.addSlot(RecipeIngredientRole.OUTPUT, hasOutputFluid ? 131 : 108, 5)
                    .setStandardSlotBackground().addItemStack(recipe.byproduct())
                    .addRichTooltipCallback((slot, tooltip) -> tooltip.add(Component.literal(chance(recipe))));
        }
        if (!recipe.result().isEmpty()) {
            IRecipeSlotBuilder outputItem = builder.addSlot(RecipeIngredientRole.OUTPUT, hasOutputFluid ? 108 : 85, 5)
                    .setStandardSlotBackground();
            if (washingFleece) {
                outputItem.addItemStacks(FirstworksJeiPlugin.fleeceVariants(
                        ModItems.CLEAN_WOOL.get(), recipe.result().getCount()));
                builder.createFocusLink(inputItem, outputItem);
            } else {
                outputItem.addItemStack(recipe.result());
            }
        }
    }

    private static String chance(BarrelRecipe recipe) {
        return new java.math.BigDecimal(Float.toString(recipe.byproductChance()))
                .movePointRight(2).stripTrailingZeros().toPlainString() + "%";
    }

    @Override
    public void draw(BarrelRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        if (!recipe.byproduct().isEmpty()) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            String chance = chance(recipe);
            graphics.drawString(font, chance, (recipe.outputFluidAmount() > 0 ? 139 : 116) - font.width(chance) / 2, 28, 0xff404040, false);
        }
        arrow.draw(graphics, 55, 5);
        Component time = Component.translatable("jei.firstworks.duration", WorkshopRecipeCategory.seconds(recipe.duration()));
        RecipeMetric.draw(graphics, RecipeSymbol.TIME, time, recipe.byproduct().isEmpty() ? getWidth() : 96, 28);
        RecipeMetric.draw(graphics, recipe.sealed() ? RecipeSymbol.SEALED : RecipeSymbol.OPEN,
                Component.translatable(recipe.sealed() ? "jei.firstworks.barrel.sealed" : "jei.firstworks.barrel.open"),
                getWidth(), 41);
    }
}
