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
    private static final ProcessDisplay.Text TEXT = net.minecraft.client.resources.I18n::get;
    private final List<Category> categories = new ArrayList<>();
    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("firstworks", "workshops"); }

    @Override public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper foundryGui = registration.getJeiHelpers().getGuiHelper();
        compression = new CastCategory(foundryGui, "air_compression", null);
        airHeating = new CastCategory(foundryGui, "air_heating", null);
        smelting = new CastCategory(foundryGui, "smelting", "crucible_furnace");
        casting = new CastCategory(foundryGui, "casting", "casting_mold");
        resin = new ResinCategory(foundryGui);
        registration.addRecipeCategories(resin);
        registration.addRecipeCategories(compression);
        registration.addRecipeCategories(airHeating);
        registration.addRecipeCategories(smelting);
        registration.addRecipeCategories(casting);
        categories.clear();
        for (String station : ProcessDisplay.categories()) {
            Category category = new Category(station, registration.getJeiHelpers().getGuiHelper());
            categories.add(category);
            registration.addRecipeCategories(category);
        }
    }

    static java.util.Set<String> catalysts(String station) {
        return ProcessDisplay.registeredCatalysts(station, ForgeRegistries.BLOCKS,
                WorkshopBarrel.class, WeavingLoom.class, block -> ForgeRegistries.BLOCKS.getKey(block).toString());
    }

    private static ItemStack stack(String id, int count) {
        if (id == null) return ItemStack.EMPTY;
        ItemStack stack = WorkshopItems.INSTANCE.create(id);
        if (!stack.isEmpty()) stack.setCount(count);
        return stack;
    }

    private static ItemStack variant(String id, String appearance, int count, StackPatch patch) {
        ItemStack stack = WorkshopItems.INSTANCE.display(id, appearance);
        stack.setCount(count);
        return StackPatch.apply(stack, patch);
    }

    static List<ItemStack> previews(ProcessIngredient ingredient, String id, int count) {
        ItemStack plain = stack(id, count);
        if (ingredient == null) return java.util.Collections.singletonList(plain);
        return ingredient.previews(id, ProcessRecipe::matchesTag, plain, nativeInput -> {
            List<ItemStack> examples = new ArrayList<>();
            for (ItemStack sample : nativeInput.examples()) {
                if (!id.equals(WorkshopItems.INSTANCE.id(sample))) continue;
                ItemStack copy = sample.copy();
                copy.setCount(count);
                examples.add(copy);
            }
            return examples;
        }, (base, patch) -> StackPatch.apply(base.copy(), patch), StackPatch::matches);
    }

    private static void addRows(List<Row> rows, ProcessSpec spec, String input) {
        ProcessDisplay data = new ProcessDisplay(spec, input);
        for (ItemStack sample : previews(spec.input, input, data.count))
            addRows(rows, spec, input, sample);
    }

    private static void addRows(List<Row> rows, ProcessSpec spec, String input, ItemStack sample) {
        if (spec.manual == null || !spec.manual.catalystTag) {
            ProcessDisplay data = new ProcessDisplay(spec, input);
            rows.add(new Row(data, sample, stack(data.extra, data.extraCount)));
            return;
        }
        for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
            String name = ForgeRegistries.ITEMS.getKey(item).toString();
            if (!spec.extra.candidate(name, ProcessRecipe::matchesTag)) continue;
            for (ItemStack catalyst : previews(spec.extra, name, spec.manual.catalystCount))
                rows.add(new Row(new ProcessDisplay(spec, input, name), sample, catalyst));
        }
    }

    static List<Row> displays() {
        List<Row> rows = new ArrayList<>();
        List<ProcessRecipe> heating = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return rows;
        for (net.minecraft.item.crafting.IRecipe<?> entry : Minecraft.getInstance().level.getRecipeManager().getRecipes()) {
            if (!(entry instanceof ProcessRecipe)) continue;
            ProcessRecipe recipe = (ProcessRecipe) entry;
            ProcessSpec spec = recipe.spec;
            if (spec.manual != null && "stone_anvil".equals(spec.manual.station) && spec.manual.heatTicks > 0)
                heating.add(recipe);
            if (spec.tag || spec.cooling != null) {
                for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
                    String name = ForgeRegistries.ITEMS.getKey(item).toString();
                    if (spec.input.candidate(name, ProcessRecipe::matchesTag)) addRows(rows, spec, name);
                }
            } else addRows(rows, spec, spec.ingredient);
        }
        rows.removeIf(row -> row.input.isEmpty() || row.data.itemOutput() && row.output.isEmpty());
        List<ItemStack> items = new ArrayList<>();
        for (net.minecraft.item.Item item : ForgeRegistries.ITEMS) {
            ItemStack sample = item.getDefaultInstance();
            if (sample.isEmpty()) continue;
            items.add(sample);
            String id = WorkshopItems.INSTANCE.id(sample);
            if (WorkshopItems.tagged(sample, "heatable_items")
                    || heating.stream().anyMatch(recipe -> recipe.accepts(id, sample))) {
                ProcessDisplay data = new ProcessDisplay(id, PortSettings.active, TEXT);
                rows.add(new Row(data, sample, ItemStack.EMPTY));
            }
        }
        ProcessDisplay.Tools<ItemStack> tools = new ProcessDisplay.Tools<>(stack("firstworks:bellows", 1), items,
                stack -> net.minecraftforge.common.ForgeHooks.getBurnTime(stack, net.minecraft.item.crafting.IRecipeType.SMELTING) > 0,
                WorkshopItems::igniter, stack -> WorkshopItems.tagged(stack, "hammers"));
        for (Row row : rows) row.tools = tools;
        return rows;
    }

    @Override public void registerRecipes(IRecipeRegistration registration) {
        List<CastRow> strokes = new java.util.ArrayList<>();
        List<CastRow> stages = new java.util.ArrayList<>();
        List<CastRow> heats = new java.util.ArrayList<>();
        List<CastRow> pours = new java.util.ArrayList<>();
        for (Foundry.Page page : Foundry.displayPages(HeatData.RAW, HeatData.INGOT,
                PortSettings.active.bellowsProduction,
                PortSettings.active.crucibleBaseTemperature,
                PortSettings.active.crucibleBoostTemperature,
                PortSettings.active.airUseLow,
                PortSettings.active.airUseMedium,
                PortSettings.active.airUseHigh,
                PortSettings.active.crucibleHeatingRate)) {
            CastRow row = new CastRow(page);
            if (!row.available()) continue;
            if (page.compression()) strokes.add(row);
            else if (page.airHeating()) stages.add(row);
            else if (page.smelting()) heats.add(row);
            else pours.add(row);
        }
        List<ItemStack> logs = new java.util.ArrayList<>();
        List<ItemStack> knives = new java.util.ArrayList<>();
        for (net.minecraft.block.Block log : net.minecraftforge.registries.ForgeRegistries.BLOCKS) {
            if (ResinScar.tree(log.defaultBlockState()) && !new ItemStack(log).isEmpty()) logs.add(new ItemStack(log));
        }
        for (net.minecraft.item.Item item : net.minecraftforge.registries.ForgeRegistries.ITEMS) {
            ItemStack tool = new ItemStack(item);
            if (WorkshopItems.INSTANCE.knife(tool) || WorkshopItems.tagged(tool, "resin_tapping_tools")
                    && tool.getItem() != ResinScar.tap.get()) knives.add(tool);
        }
        if (PortSettings.active.enableResinScarring && !logs.isEmpty() && !knives.isEmpty()) {
            List<ResinRow> harvests = java.util.Arrays.asList(
                    new ResinRow(logs, knives, false), new ResinRow(logs, knives, true));
            registration.addRecipes(harvests, resin.getUid());
        }
        registration.addRecipes(strokes, compression.getUid());
        registration.addRecipes(stages, airHeating.getUid());
        registration.addRecipes(heats, smelting.getUid());
        registration.addRecipes(pours, casting.getUid());
        ProcessDisplay.pages(PortSettings.active, (item, key, args) ->
                registration.addIngredientInfo(stack(item, 1),
                        VanillaTypes.ITEM, new net.minecraft.util.text.TranslationTextComponent(key, args)));
        registration.addRecipes(TextileRecipes.displays(), mezz.jei.api.constants.VanillaRecipeCategoryUid.CRAFTING);
        List<Row> rows = displays();
        for (Category category : categories) {
            List<Row> matches = new ArrayList<>();
            for (Row row : rows) if (category.station.equals(row.data.station)) matches.add(row);
            registration.addRecipes(matches, category.getUid());
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), compression.getUid());
        registration.addRecipeCatalyst(stack("firstworks:crucible_furnace", 1), airHeating.getUid());
        registration.addRecipeCatalyst(stack("firstworks:tuyere", 1), airHeating.getUid());
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), airHeating.getUid());
        for (String id : FoundryDisplay.SMELTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), smelting.getUid());
        for (String id : FoundryDisplay.CASTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), casting.getUid());
        for (Category category : categories)
            for (String block : catalysts(category.station))
                registration.addRecipeCatalyst(stack(block, 1), category.getUid());
    }

    static final class Row {
        final ProcessDisplay data;
        ProcessDisplay.Tools<ItemStack> tools;
        final ItemStack input, extra, output;

        Row(ProcessDisplay data, ItemStack input, ItemStack extra) {
            this.data = data;
            this.input = input;
            this.extra = extra;
            output = !data.itemOutput() ? ItemStack.EMPTY : StackPatch.apply(stack(data.output, data.yieldCount), data.components);
        }

        void getIngredients(IIngredients ingredients) {
            List<List<ItemStack>> inputs = new ArrayList<>();
            inputs.add(data.choices(false, input, FirstworksJei::variant));
            if (!extra.isEmpty()) inputs.add(java.util.Collections.singletonList(extra));
            for (ProcessDisplay.Requirement role : ProcessDisplay.requirements(data.station))
                inputs.add(tools.choices.get(role));
            ingredients.setInputLists(VanillaTypes.ITEM, inputs);
            if (!output.isEmpty()) {
                List<List<ItemStack>> results = new ArrayList<>();
                results.add(data.choices(true, output, FirstworksJei::variant));
                if (data.barrel != null && data.barrel.byproduct != null)
                    results.add(java.util.Collections.singletonList(stack(data.barrel.byproduct, data.barrel.bonusCount)));
                ingredients.setOutputLists(VanillaTypes.ITEM, results);
            }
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
            block = stack("firstworks:" + ProcessDisplay.icon(station), 1);
            icon = gui.createDrawableIngredient(block);
            background = gui.createBlankDrawable(164, ProcessDisplay.height(station));
        }

        @Override public ResourceLocation getUid() { return new ResourceLocation("firstworks", station); }
        @Override public String getTitle() {
            String title = ProcessDisplay.title(station);
            return title == null ? block.getHoverName().getString() : TEXT.translate(title);
        }
        @Override public IDrawable getBackground() { return background; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public Class<? extends Row> getRecipeClass() { return Row.class; }
        @Override public void setIngredients(Row row, IIngredients ingredients) { row.getIngredients(ingredients); }
        @Override public void draw(Row row, com.mojang.blaze3d.matrix.MatrixStack matrix, double x, double y) {
            row.data.draw(TEXT, Minecraft.getInstance().font::width,
                    (line, left, top) -> Minecraft.getInstance().font.draw(matrix, line, left, top, 0x404040),
                    (a, b, c, d, color) -> net.minecraft.client.gui.AbstractGui.fill(matrix, a, b, c, d, color));
        }

        @Override public List<net.minecraft.util.text.ITextComponent> getTooltipStrings(Row row, double x, double y) {
            List<net.minecraft.util.text.ITextComponent> lines = new ArrayList<>();
            for (String line : row.data.hover(TEXT, x, y)) lines.add(new net.minecraft.util.text.StringTextComponent(line));
            return lines;
        }

        @Override public void setRecipe(IRecipeLayout layout, Row row, IIngredients ingredients) {
            layout.getItemStacks().init(0, true, 8, 3);
            if (!row.extra.isEmpty()) layout.getItemStacks().init(1, true, 40, 3);
            if (!row.output.isEmpty()) layout.getItemStacks().init(2, false, 132, 3);
            if (row.data.barrel != null) {
                if (row.data.barrel.byproduct != null)
                    layout.getItemStacks().init(8, false, row.data.barrel.produced > 0 ? 81 : 104, 3);
                layout.getFluidStacks().init(0, true, 41, 4, 16, 16, row.data.barrel.fluidCost, false, null);
                if (row.data.barrel.produced > 0)
                    layout.getFluidStacks().init(1, false, row.output.isEmpty() ? 133 : 105, 4, 16, 16,
                            row.data.barrel.produced, false, null);
                layout.getFluidStacks().set(ingredients);
            }
            ProcessDisplay.Requirement[] roles = ProcessDisplay.requirements(station);
            for (int i = 0; i < roles.length; i++)
                layout.getItemStacks().init(3 + i, true, roles[i].x, roles[i].y());
            layout.getItemStacks().addTooltipCallback((index, input, stack, lines) -> {
                if (index == 0) for (String line : row.data.effects(TEXT))
                    lines.add(new net.minecraft.util.text.StringTextComponent(line));
                String key = index == 1 && row.data.reusable ? ProcessDisplay.NOT_CONSUMED
                        : index >= 3 && index < 3 + roles.length ? roles[index - 3].tooltip() : null;
                if (key != null) lines.add(new net.minecraft.util.text.TranslationTextComponent(key));
            });
            layout.getItemStacks().set(ingredients);
            // Legacy JEI cycles the group together but focuses one slot at a time.
            if (row.data.washingFleece() && layout.getFocus() != null && layout.getFocus().getValue() instanceof ItemStack) {
                ItemStack focused = (ItemStack) layout.getFocus().getValue();
                if (focused.getItem() == row.input.getItem() || focused.getItem() == row.output.getItem()) {
                    int color = WorkshopItems.INSTANCE.color(focused);
                    layout.getItemStacks().set(0, ingredients.getInputs(VanillaTypes.ITEM).get(0).get(color));
                    layout.getItemStacks().set(2, ingredients.getOutputs(VanillaTypes.ITEM).get(0).get(color));
                }
            }
        }
    }

    private ResinCategory resin;
    private CastCategory smelting, casting, compression, airHeating;

    private static final class CastRow {
        final Foundry.Page page;
        final ItemStack input, output;
        final List<ItemStack> stations = new java.util.ArrayList<>();
        CastRow(Foundry.Page page) {
            this.page = page;
            input = stack(page.input, page.count);
            output = stack(page.output, 1);
            for (String id : page.stations(PortSettings.active.crucibleBaseTemperature)) stations.add(stack("firstworks:" + id, 1));
        }

        boolean available() {
            return (page.input == null || !input.isEmpty()) && (page.output == null || !output.isEmpty())
                    && (page.fluid == null || BarrelFluids.resolve(page.fluid) != null);
        }

        String temperature() {
            if (page.compression()) return TEXT.translate("jei.firstworks.pump_once");
            return page.smelting() || page.airHeating() ? PortSettings.active.heatTemperatureUnit.format(page.temperature) : "";
        }

        String label() {
            String key = "jei.firstworks.foundry." + page.action;
            return TEXT.translate(key);
        }
        public void getIngredients(IIngredients ingredients) {
            List<ItemStack> items = new ArrayList<>();
            if (!input.isEmpty()) items.add(input);
            items.addAll(stations);
            ingredients.setInputs(VanillaTypes.ITEM, items);
            if (!output.isEmpty()) ingredients.setOutput(VanillaTypes.ITEM, output);
            if (page.fluid != null) {
                net.minecraftforge.fluids.FluidStack liquid = new net.minecraftforge.fluids.FluidStack(
                        BarrelFluids.resolve(page.fluid), page.amount);
                if (page.fluidIn) ingredients.setInput(VanillaTypes.FLUID, liquid);
                else ingredients.setOutput(VanillaTypes.FLUID, liquid);
            }
        }
    }

    private static final class CastCategory implements IRecipeCategory<CastRow> {
        final IDrawable icon;
        final IDrawable background;
        final String id;

        CastCategory(IGuiHelper gui, String id, String item) {
            this.id = id;
            icon = item == null ? gui.drawableBuilder(new ResourceLocation("firstworks", "textures/gui/" + id + ".png"), 0, 0, 16, 16)
                    .setTextureSize(16, 16).build() : gui.createDrawableIngredient(stack("firstworks:" + item, 1));
            background = gui.createBlankDrawable(168, 46);
        }
        @Override public IDrawable getIcon() { return icon; }
        @Override public IDrawable getBackground() { return background; }
        @Override public String getTitle() { return TEXT.translate("jei.firstworks." + id); }
        @Override public ResourceLocation getUid() { return new ResourceLocation("firstworks", id); }
        @Override public Class<? extends CastRow> getRecipeClass() { return CastRow.class; }
        @Override public void setIngredients(CastRow row, IIngredients ingredients) { row.getIngredients(ingredients); }
        @Override public void draw(CastRow row, com.mojang.blaze3d.matrix.MatrixStack matrix, double x, double y) {
            net.minecraft.client.gui.FontRenderer font = Minecraft.getInstance().font;
            FoundryDisplay.draw(row.page, row.stations.size(), row.temperature(), font::width,
                    (line, left, top) -> font.draw(matrix, line, left, top, 0x404040), (a, b, c, d, color) -> net.minecraft.client.gui.AbstractGui.fill(matrix, a, b, c, d, color));
        }

        @Override public List<net.minecraft.util.text.ITextComponent> getTooltipStrings(CastRow row, double x, double y) {
            return FoundryDisplay.showHint(row.page, x, y) ? java.util.Collections.singletonList(new net.minecraft.util.text.StringTextComponent(row.label()))
                    : java.util.Collections.emptyList();
        }
        @Override public void setRecipe(IRecipeLayout layout, CastRow row, IIngredients ingredients) {
            int y = FoundryDisplay.slotY(row.page) - 1;
            int index = 0;
            if (!row.input.isEmpty()) layout.getItemStacks().init(index++, true, 7, y);
            for (int j = 0; j < row.stations.size(); j++)
                layout.getItemStacks().init(index++, true, FoundryDisplay.stationX(row.page, row.stations.size(), j) - 1, y);
            if (!row.output.isEmpty()) layout.getItemStacks().init(index, false, 143, y);
            layout.getItemStacks().set(ingredients);
            if (row.page.fluid != null) {
                layout.getFluidStacks().init(0, row.page.fluidIn, FoundryDisplay.fluidX(row.page), y + 1, 16, 16,
                        row.page.amount, false, null);
                layout.getFluidStacks().set(ingredients);
            }
        }
    }

    private static final class ResinRow {
        final List<ItemStack> logs, knives;
        final boolean cup;

        ResinRow(List<ItemStack> logs, List<ItemStack> knives, boolean cup) {
            this.logs = logs;
            this.knives = knives;
            this.cup = cup;
        }

        ItemStack output() { return stack("firstworks:resin", cup ? ResinCycle.CAPACITY : 1); }

        public void getIngredients(IIngredients ingredients) {
            List<List<ItemStack>> inputs = new java.util.ArrayList<>();
            inputs.add(knives);
            inputs.add(logs);
            if (cup) inputs.add(java.util.Collections.singletonList(stack("firstworks:resin_tap", 1)));
            ingredients.setInputLists(VanillaTypes.ITEM, inputs);
            ingredients.setOutput(VanillaTypes.ITEM, output());
        }
    }

    private static final class ResinCategory implements IRecipeCategory<ResinRow> {
        final IDrawable icon;
        @Override public IDrawable getIcon() { return icon; }
        final IDrawable background;
        ResinCategory(IGuiHelper gui) {
            icon = gui.createDrawableIngredient(stack("firstworks:resin_tap", 1));
            background = gui.createBlankDrawable(168, ResinDisplay.HEIGHT);
        }
        @Override public IDrawable getBackground() { return background; }
        @Override public String getTitle() { return TEXT.translate("jei.firstworks.resin_collection"); }
        @Override public ResourceLocation getUid() { return new ResourceLocation("firstworks", "resin_collection"); }
        @Override public Class<? extends ResinRow> getRecipeClass() { return ResinRow.class; }
        @Override public void setIngredients(ResinRow row, IIngredients ingredients) { row.getIngredients(ingredients); }
        @Override public void draw(ResinRow row, com.mojang.blaze3d.matrix.MatrixStack matrix, double x, double y) {
            net.minecraft.server.MinecraftServer server = Minecraft.getInstance().getSingleplayerServer();
            int speed = server == null ? ResinDisplay.DEFAULT_SPEED
                    : server.getGameRules().getInt(net.minecraft.world.GameRules.RULE_RANDOMTICKING);
            net.minecraft.client.gui.FontRenderer font = Minecraft.getInstance().font;
            ResinDisplay.draw(row.cup, speed, TEXT::translate, font::width,
                    (line, left, top) -> font.draw(matrix, line, left, top, 0x404040), (a, b, c, d, color) -> net.minecraft.client.gui.AbstractGui.fill(matrix, a, b, c, d, color));
        }
        @Override public void setRecipe(IRecipeLayout layout, ResinRow row, IIngredients ingredients) {
            layout.getItemStacks().init(0, true, 7, 7);
            layout.getItemStacks().init(1, true, 49, 7);
            if (row.cup) layout.getItemStacks().init(2, true, 86, 7);
            layout.getItemStacks().init(row.cup ? 3 : 2, false, 147, 7);
            layout.getItemStacks().set(ingredients);
        }
    }
}
