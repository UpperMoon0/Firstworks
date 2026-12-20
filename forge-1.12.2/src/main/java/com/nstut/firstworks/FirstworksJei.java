package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import mezz.jei.api.IModPlugin;
import net.minecraft.client.Minecraft;
import mezz.jei.api.JEIPlugin;
import mezz.jei.api.IModRegistry;
import mezz.jei.api.IGuiHelper;
import mezz.jei.api.recipe.IRecipeCategory;
import mezz.jei.api.recipe.IRecipeCategoryRegistration;
import mezz.jei.api.recipe.IRecipeWrapper;
import mezz.jei.api.gui.IDrawable;
import mezz.jei.api.ingredients.VanillaTypes;
import mezz.jei.api.gui.IRecipeLayout;
import mezz.jei.api.ingredients.IIngredients;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

@JEIPlugin
public final class FirstworksJei implements IModPlugin {
    private final List<Category> categories = new ArrayList<>();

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
        if (id.equals("minecraft:bone_meal")) return new ItemStack(net.minecraft.init.Items.DYE, count, 15);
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
            String name = item.getRegistryName().toString();
            if (spec.manual.acceptsCatalyst(name, spec.manual.catalystCount))
                rows.add(new Row(new ProcessDisplay(spec, input, name)));
        }
    }

    private static List<Row> displays() {
        List<Row> rows = new ArrayList<>();
        for (ProcessSpec spec : LegacyProcesses.active.displays()) {
            if (spec.tag || spec.cooling != null) {
                for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
                    String name = item.getRegistryName().toString();
                    if (LegacyProcesses.active.matches(spec, name)) addRows(rows, spec, name);
                }
            } else addRows(rows, spec, spec.ingredient);
        }
        rows.removeIf(row -> row.input.isEmpty() || !row.data.fluidOnly() && row.output.isEmpty());
        return rows;
    }

    @Override public void register(IModRegistry registration) {
        List<Row> rows = displays();
        for (Category category : categories) {
            List<Row> matches = new ArrayList<>();
            for (Row row : rows) if (category.station.equals(row.data.station)) matches.add(row);
            registration.addRecipes(matches, category.getUid());
            for (String block : ProcessDisplay.catalysts(category.station))
                registration.addRecipeCatalyst(stack("firstworks:" + block, 1), category.getUid());
        }
    }

    static final class Row implements IRecipeWrapper {
        final ProcessDisplay data;
        final ItemStack input, extra, output;

        Row(ProcessDisplay data) {
            this.data = data;
            input = stack(data.input, data.count);
            extra = stack(data.extra, data.extraCount);
            output = data.fluidOnly() ? ItemStack.EMPTY : StackPatch.apply(stack(data.output, data.yieldCount), data.components);
        }

        @Override public void getIngredients(IIngredients ingredients) {
            List<ItemStack> inputs = new ArrayList<>();
            inputs.add(input);
            if (!extra.isEmpty()) inputs.add(extra);
            ingredients.setInputs(VanillaTypes.ITEM, inputs);
            if (!output.isEmpty()) ingredients.setOutput(VanillaTypes.ITEM, output);
            if (data.barrel != null) {
                List<net.minecraftforge.fluids.FluidStack> choices = new ArrayList<>();
                for (net.minecraftforge.fluids.Fluid fluid : data.fluids(net.minecraftforge.fluids.FluidRegistry.getRegisteredFluids().values(), BarrelFluids::id))
                    choices.add(new net.minecraftforge.fluids.FluidStack(fluid, data.barrel.fluidCost));
                if (!choices.isEmpty()) ingredients.setInputLists(VanillaTypes.FLUID, java.util.Collections.singletonList(choices));
                if (data.barrel.produced > 0)
                    ingredients.setOutput(VanillaTypes.FLUID, new net.minecraftforge.fluids.FluidStack(
                            BarrelFluids.resolve(data.barrel.outputFluid), data.barrel.produced));
            }
        }

        @Override public void drawInfo(Minecraft game, int width, int height, int mouseX, int mouseY) {
            game.fontRenderer.drawString("->", 80, 8, 0x404040);
            game.fontRenderer.drawString(data.detail, 3, 29, 0x404040);
            game.fontRenderer.drawString(data.instruction, 3, 42, 0x404040);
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

        @Override public String getUid() { return "firstworks:" + station; }
        @Override public String getTitle() {
            return ProcessDisplay.COOLING.equals(station) ? net.minecraft.client.resources.I18n.format("jei.firstworks.cooling") : block.getDisplayName(); }
        @Override public IDrawable getBackground() { return background; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public String getModName() { return "Firstworks"; }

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
