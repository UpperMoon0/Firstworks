package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import net.minecraft.client.Minecraft;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import net.minecraft.item.ItemStack;
import mezz.jei.api.constants.VanillaTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

@JeiPlugin
public final class FirstworksJei implements IModPlugin {
    private final List<Category> categories = new ArrayList<>();
    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("firstworks", "workshops"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        categories.clear();
        for (String station : ProcessDisplay.categories()) {
            Category category = new Category(station, registration.getJeiHelpers().getGuiHelper());
            categories.add(category);
            registration.addRecipeCategories(category);
        }
    }

    private static ItemStack stack(String id, int count) {
        if (id == null) return ItemStack.EMPTY;
        ItemStack stack = WorkshopItems.INSTANCE.create(id);
        if (!stack.isEmpty()) stack.setCount(count);
        return stack;
    }

    private static void addRows(List<Row> rows, ProcessSpec spec, String input) {
        if (spec.manual == null || !spec.manual.catalystTag) {
            rows.add(new Row(new ProcessDisplay(spec, input)));
            return;
        }
        for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
            String name = ForgeRegistries.ITEMS.getKey(item).toString();
            if (spec.manual.acceptsCatalyst(name, spec.manual.catalystCount))
                rows.add(new Row(new ProcessDisplay(spec, input, name)));
        }
    }

    private static List<Row> displays() {
        List<Row> rows = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return rows;
        for (net.minecraft.item.crafting.IRecipe<?> entry : Minecraft.getInstance().level.getRecipeManager().getRecipes()) {
            if (!(entry instanceof ProcessRecipe)) continue;
            ProcessRecipe recipe = (ProcessRecipe) entry;
            ProcessSpec spec = recipe.spec;
            if (spec.tag || spec.cooling != null) {
                for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
                    String name = ForgeRegistries.ITEMS.getKey(item).toString();
                    if (recipe.accepts(name)) addRows(rows, spec, name);
                }
            } else addRows(rows, spec, spec.ingredient);
        }
        rows.removeIf(row -> row.input.isEmpty() || !row.data.fluidOnly() && row.output.isEmpty());
        return rows;
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        List<Row> rows = displays();
        for (Category category : categories) {
            List<Row> matches = new ArrayList<>();
            for (Row row : rows) if (category.station.equals(row.data.station)) matches.add(row);
            registration.addRecipes(matches, category.getUid());
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (Category category : categories)
            for (String block : ProcessDisplay.catalysts(category.station))
                registration.addRecipeCatalyst(stack("firstworks:" + block, 1), category.getUid());
    }

    static final class Row {
        final ProcessDisplay data;
        final ItemStack input, extra, output;

        Row(ProcessDisplay data) {
            this.data = data;
            input = stack(data.input, data.count);
            extra = stack(data.extra, data.extraCount);
            output = data.fluidOnly() ? ItemStack.EMPTY : StackPatch.apply(stack(data.output, data.yieldCount), data.components);
        }

        void getIngredients(IIngredients ingredients) {
            List<ItemStack> inputs = new ArrayList<>();
            inputs.add(input);
            if (!extra.isEmpty()) inputs.add(extra);
            ingredients.setInputs(VanillaTypes.ITEM, inputs);
            if (!output.isEmpty()) ingredients.setOutput(VanillaTypes.ITEM, output);
            if (data.barrel != null) {
                List<net.minecraftforge.fluids.FluidStack> choices = new ArrayList<>();
                for (net.minecraft.fluid.Fluid fluid : data.fluids(net.minecraftforge.registries.ForgeRegistries.FLUIDS, BarrelFluids::id))
                    choices.add(new net.minecraftforge.fluids.FluidStack(fluid, data.barrel.fluidCost));
                if (!choices.isEmpty()) ingredients.setInputLists(VanillaTypes.FLUID, java.util.Collections.singletonList(choices));
                if (data.barrel.produced > 0)
                    ingredients.setOutput(VanillaTypes.FLUID, new net.minecraftforge.fluids.FluidStack(
                            BarrelFluids.resolve(data.barrel.outputFluid), data.barrel.produced));
            }
        }
    }

    static final class Category implements IRecipeCategory<Row> {
        final String station;
        final ItemStack block;
        final IDrawable icon;
        final IDrawable background;

        Category(String station, IGuiHelper gui) {
            this.station = station;
            block = stack("firstworks:" + (ProcessDisplay.COOLING.equals(station) ? "primitive_tongs" : station), 1);
            icon = gui.createDrawableIngredient(block);
            background = gui.createBlankDrawable(164, 56);
        }

        @Override public ResourceLocation getUid() { return new ResourceLocation("firstworks", station); }
        @Override public String getTitle() {
            return ProcessDisplay.COOLING.equals(station) ? net.minecraft.client.resources.I18n.get("jei.firstworks.cooling") : block.getHoverName().getString(); }
        @Override public IDrawable getBackground() { return background; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public Class<? extends Row> getRecipeClass() { return Row.class; }
        @Override public void setIngredients(Row row, IIngredients ingredients) { row.getIngredients(ingredients); }
        @Override public void draw(Row row, com.mojang.blaze3d.matrix.MatrixStack matrix, double x, double y) {
            Minecraft.getInstance().font.draw(matrix, "->", 80, 8, 0x404040);
            Minecraft.getInstance().font.draw(matrix, row.data.detail, 3, 29, 0x404040);
            Minecraft.getInstance().font.draw(matrix, row.data.instruction, 3, 42, 0x404040);
        }

        @Override public void setRecipe(IRecipeLayout layout, Row row, IIngredients ingredients) {
            layout.getItemStacks().init(0, true, 8, 3);
            if (!row.extra.isEmpty()) layout.getItemStacks().init(1, true, 40, 3);
            if (!row.output.isEmpty()) layout.getItemStacks().init(2, false, 132, 3);
            if (row.data.barrel != null) {
                layout.getFluidStacks().init(0, true, 41, 4, 16, 16, row.data.barrel.fluidCost, false, null);
                if (row.data.barrel.produced > 0)
                    layout.getFluidStacks().init(1, false, row.output.isEmpty() ? 133 : 105, 4, 16, 16,
                            row.data.barrel.produced, false, null);
                layout.getFluidStacks().set(ingredients);
            }
            layout.getItemStacks().set(ingredients);
        }
    }
}
