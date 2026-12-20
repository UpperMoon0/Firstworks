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
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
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
        for (net.minecraft.world.item.Item item : ForgeRegistries.ITEMS) {
            String name = ForgeRegistries.ITEMS.getKey(item).toString();
            if (spec.manual.acceptsCatalyst(name, spec.manual.catalystCount))
                rows.add(new Row(new ProcessDisplay(spec, input, name)));
        }
    }

    private static List<Row> displays() {
        List<Row> rows = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return rows;
        for (net.minecraft.world.item.crafting.Recipe<?> entry : Minecraft.getInstance().level.getRecipeManager().getRecipes()) {
            if (!(entry instanceof ProcessRecipe)) continue;
            ProcessRecipe recipe = (ProcessRecipe) entry;
            ProcessSpec spec = recipe.spec;
            if (spec.tag || spec.cooling != null) {
                for (net.minecraft.world.item.Item item : ForgeRegistries.ITEMS) {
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
            registration.addRecipes(category.type, matches);
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        for (Category category : categories)
            for (String block : ProcessDisplay.catalysts(category.station))
                registration.addRecipeCatalyst(stack("firstworks:" + block, 1), category.type);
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
    }

    static final class Category implements IRecipeCategory<Row> {
        final String station;
        final ItemStack block;
        final IDrawable icon;
        final RecipeType<Row> type;

        Category(String station, IGuiHelper gui) {
            this.station = station;
            block = stack("firstworks:" + (ProcessDisplay.COOLING.equals(station) ? "primitive_tongs" : station), 1);
            icon = gui.createDrawableItemStack(block);
            type = RecipeType.create("firstworks", station, Row.class);
        }

        @Override public RecipeType<Row> getRecipeType() { return type; }
        @Override public Component getTitle() {
            return ProcessDisplay.COOLING.equals(station) ? net.minecraft.network.chat.Component.translatable("jei.firstworks.cooling") : block.getHoverName(); }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 164; }
        @Override public int getHeight() { return 56; }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Row row, IFocusGroup focus) {
            layout.addSlot(RecipeIngredientRole.INPUT, 8, 3).setStandardSlotBackground().addItemStack(row.input);
            if (!row.extra.isEmpty())
                layout.addSlot(RecipeIngredientRole.INPUT, 40, 3).setStandardSlotBackground().addItemStack(row.extra);
            if (!row.output.isEmpty())
                layout.addSlot(RecipeIngredientRole.OUTPUT, 132, 3).setOutputSlotBackground().addItemStack(row.output);
            BarrelRule barrel = row.data.barrel;
            if (barrel != null) {
                var slot = layout.addSlot(RecipeIngredientRole.INPUT, 40, 3).setStandardSlotBackground();
                for (var fluid : row.data.fluids(net.minecraftforge.registries.ForgeRegistries.FLUIDS.getValues(), BarrelFluids::id))
                    slot.addFluidStack(fluid, barrel.fluidCost);
                if (barrel.produced > 0)
                    layout.addSlot(RecipeIngredientRole.OUTPUT, row.output.isEmpty() ? 132 : 104, 3)
                            .setStandardSlotBackground().addFluidStack(BarrelFluids.resolve(barrel.outputFluid), barrel.produced);
            }
        }

        @Override public void draw(Row row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphics gui,
                                   double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            gui.drawString(font, "->", 80, 8, 0xff404040, false);
            gui.drawString(font, row.data.detail, 3, 29, 0xff404040, false);
            gui.drawString(font, row.data.instruction, 3, 42, 0xff404040, false);
        }
    }
}
