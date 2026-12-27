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
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class FirstworksJei implements IModPlugin {
    private static final ProcessDisplay.Text TEXT = net.minecraft.client.resources.language.I18n::get;
    private final List<Category> categories = new ArrayList<>();
    @Override public Identifier getPluginUid() { return Identifier.parse("firstworks:" + "workshops"); }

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
        return ProcessDisplay.registeredCatalysts(station, net.minecraft.core.registries.BuiltInRegistries.BLOCK,
                WorkshopBarrel.class, WeavingLoom.class, block -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(block).toString());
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
            for (ItemStack sample : nativeInput.ingredient.display().resolveForStacks(
                net.minecraft.world.item.crafting.display.SlotDisplayContext.fromLevel(Minecraft.getInstance().level))) {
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
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
            if (!spec.extra.candidate(name, ProcessRecipe::matchesTag)) continue;
            for (ItemStack catalyst : previews(spec.extra, name, spec.manual.catalystCount))
                rows.add(new Row(new ProcessDisplay(spec, input, name), sample, catalyst));
        }
    }

    static List<Row> displays() {
        List<Row> rows = new ArrayList<>();
        List<ProcessRecipe> heating = new ArrayList<>();
        if (Minecraft.getInstance().level == null) return rows;
        for (ProcessRecipe recipe : ClientProcesses.recipes) {
            ProcessSpec spec = recipe.spec;
            if (spec.manual != null && "stone_anvil".equals(spec.manual.station) && spec.manual.heatTicks > 0)
                heating.add(recipe);
            if (spec.tag || spec.cooling != null) {
                for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
                    String name = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item).toString();
                    if (spec.input.candidate(name, ProcessRecipe::matchesTag)) addRows(rows, spec, name);
                }
            } else addRows(rows, spec, spec.ingredient);
        }
        rows.removeIf(row -> row.input.isEmpty() || row.data.itemOutput() && row.output.isEmpty());
        List<ItemStack> items = new ArrayList<>();
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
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
                stack -> stack.getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING, Minecraft.getInstance().level.fuelValues()) > 0,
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
        for (var log : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            if (ResinScar.tree(log.defaultBlockState()) && !new ItemStack(log).isEmpty()) logs.add(new ItemStack(log));
        }
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            ItemStack tool = new ItemStack(item);
            if (WorkshopItems.INSTANCE.knife(tool) || WorkshopItems.tagged(tool, "resin_tapping_tools")
                    && tool.getItem() != ResinScar.tap.get()) knives.add(tool);
        }
        if (PortSettings.active.enableResinScarring && !logs.isEmpty() && !knives.isEmpty()) {
            List<ResinRow> harvests = java.util.Arrays.asList(
                    new ResinRow(logs, knives, false), new ResinRow(logs, knives, true));
            registration.addRecipes(resin.type, harvests);
        }
        registration.addRecipes(compression.type, strokes);
        registration.addRecipes(airHeating.type, stages);
        registration.addRecipes(smelting.type, heats);
        registration.addRecipes(casting.type, pours);
        ProcessDisplay.pages(PortSettings.active, (item, key, args) ->
                registration.addIngredientInfo(stack(item, 1),
                        mezz.jei.api.constants.VanillaTypes.ITEM_STACK, Component.translatable(key, args)));
        registration.addRecipes(mezz.jei.api.constants.RecipeTypes.CRAFTING, TextileRecipes.displays());
        List<Row> rows = displays();
        for (Category category : categories) {
            List<Row> matches = new ArrayList<>();
            for (Row row : rows) if (category.station.equals(row.data.station)) matches.add(row);
            registration.addRecipes(category.type, matches);
        }
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), compression.type);
        registration.addRecipeCatalyst(stack("firstworks:crucible_furnace", 1), airHeating.type);
        registration.addRecipeCatalyst(stack("firstworks:tuyere", 1), airHeating.type);
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), airHeating.type);
        for (String id : FoundryDisplay.SMELTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), smelting.type);
        for (String id : FoundryDisplay.CASTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), casting.type);
        for (Category category : categories)
            for (String block : catalysts(category.station))
                registration.addRecipeCatalyst(stack(block, 1), category.type);
    }

    static final class Row {
        final ProcessDisplay data;
        ProcessDisplay.Tools<ItemStack> tools;
        final ItemStack input, extra, output;

        Row(ProcessDisplay data, ItemStack input, ItemStack extra) {
            this.data = data;
            this.input = input;
            this.extra = extra;
            StackPatch patch = data.components;
            if (data.cooling != null && data.cooling.components != null) {
                var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE);
                patch = net.minecraft.core.component.DataComponentPatch.CODEC.parse(ops, data.cooling.components)
                        .result().map(StackPatch::new).orElse(null);
            }
            output = !data.itemOutput() ? ItemStack.EMPTY : StackPatch.apply(stack(data.output, data.yieldCount), patch);
        }
    }

    static final class Category implements IRecipeCategory<Row> {
        final String station;
        final ItemStack block;
        final IDrawable icon;
        final RecipeType<Row> type;

        Category(String station, IGuiHelper gui) {
            this.station = station;
            block = stack("firstworks:" + ProcessDisplay.icon(station), 1);
            icon = gui.createDrawableItemStack(block);
            type = RecipeType.create("firstworks", station, Row.class);
        }

        @Override public RecipeType<Row> getRecipeType() { return type; }
        @Override public Component getTitle() {
            String title = ProcessDisplay.title(station);
            return title == null ? block.getHoverName() : Component.translatable(title);
        }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 164; }
        @Override public int getHeight() { return ProcessDisplay.height(station); }

        @Override public void setRecipe(IRecipeLayoutBuilder layout, Row row, IFocusGroup focus) {
            var input = layout.addSlot(RecipeIngredientRole.INPUT, 8, 3).setStandardSlotBackground();
            input.addItemStacks(row.data.choices(false, row.input, FirstworksJei::variant));
            if (row.data.cooling != null) input.addRichTooltipCallback((view, lines) -> {
                for (String line : row.data.effects(TEXT)) lines.add(Component.literal(line));
            });
            if (!row.extra.isEmpty()) {
                var extra = layout.addSlot(row.data.reusable ? RecipeIngredientRole.CRAFTING_STATION : RecipeIngredientRole.INPUT, 40, 3);
                extra.setStandardSlotBackground().addItemStack(row.extra);
                if (row.data.reusable) extra.addRichTooltipCallback((view, lines) ->
                        lines.add(Component.translatable(ProcessDisplay.NOT_CONSUMED)));
            }
            for (ProcessDisplay.Requirement role : ProcessDisplay.requirements(station)) {
                var slot = layout.addSlot(role == ProcessDisplay.Requirement.FUEL
                        ? RecipeIngredientRole.INPUT : RecipeIngredientRole.CRAFTING_STATION, role.x, role.y());
                slot.setSlotName(role.nameKey()).setStandardSlotBackground();
                slot.addItemStacks(row.tools.choices.get(role));
                slot.addRichTooltipCallback((view, lines) -> lines.add(Component.translatable(role.tooltip())));
            }
            if (!row.output.isEmpty()) {
                var output = layout.addSlot(RecipeIngredientRole.OUTPUT, 132, 3).setOutputSlotBackground();
                output.addItemStacks(row.data.choices(true, row.output, FirstworksJei::variant));
                if (row.data.washingFleece()) layout.createFocusLink(input, output);
            }
            BarrelRule barrel = row.data.barrel;
            if (barrel != null) {
                var slot = layout.addSlot(RecipeIngredientRole.INPUT, 40, 3).setStandardSlotBackground();
                for (var fluid : row.data.fluids(net.minecraft.core.registries.BuiltInRegistries.FLUID, BarrelFluids::id))
                    slot.addFluidStack(fluid, barrel.fluidCost);
                if (barrel.byproduct != null)
                    layout.addSlot(RecipeIngredientRole.OUTPUT, barrel.produced > 0 ? 81 : 104, 3)
                            .setStandardSlotBackground().addItemStack(stack(barrel.byproduct, barrel.bonusCount));
                if (barrel.produced > 0)
                    layout.addSlot(RecipeIngredientRole.OUTPUT, row.output.isEmpty() ? 132 : 104, 3)
                            .setStandardSlotBackground().addFluidStack(BarrelFluids.resolve(barrel.outputFluid), barrel.produced);
            }
        }

        @Override public void draw(Row row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor gui,
                                   double mouseX, double mouseY) {
            var font = Minecraft.getInstance().font;
            row.data.draw(TEXT, font::width,
                    (line, left, top) -> gui.text(font, line, left, top, 0xff404040, false),
                    gui::fill);
        }

        @Override public void getTooltip(mezz.jei.api.gui.builder.ITooltipBuilder tooltip, Row row,
                                         IRecipeSlotsView slots, double x, double y) {
            for (String line : row.data.hover(TEXT, x, y)) tooltip.add(Component.literal(line));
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
    }

    private static final class CastCategory implements IRecipeCategory<CastRow> {
        final IDrawable icon;
        final RecipeType<CastRow> type;
        final String id;

        CastCategory(IGuiHelper gui, String id, String item) {
            this.id = id;
            type = RecipeType.create("firstworks", id, CastRow.class);
            icon = item == null ? gui.drawableBuilder(Identifier.parse("firstworks:" + "textures/gui/" + id + ".png"), 0, 0, 16, 16)
                    .setTextureSize(16, 16).build() : gui.createDrawableItemStack(stack("firstworks:" + item, 1));
        }
        @Override public RecipeType<CastRow> getRecipeType() { return type; }
        @Override public IDrawable getIcon() { return icon; }
        @Override public int getWidth() { return 168; }
        @Override public int getHeight() { return 46; }
        @Override public Component getTitle() { return Component.translatable("jei.firstworks." + id); }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, CastRow row, IFocusGroup focus) {
            Foundry.Page page = row.page;
            int y = FoundryDisplay.slotY(page);
            if (!row.input.isEmpty()) layout.addSlot(RecipeIngredientRole.INPUT, 8, y)
                    .setStandardSlotBackground().addItemStack(row.input);
            if (!row.output.isEmpty()) layout.addSlot(RecipeIngredientRole.OUTPUT, 144, y)
                    .setOutputSlotBackground().addItemStack(row.output);
            for (int j = 0; j < row.stations.size(); j++)
                layout.addSlot(RecipeIngredientRole.CRAFTING_STATION, FoundryDisplay.stationX(row.page, row.stations.size(), j), y)
                        .setStandardSlotBackground().addItemStack(row.stations.get(j));
            if (page.fluid != null) layout.addSlot(page.fluidIn ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT,
                    FoundryDisplay.fluidX(page), y).setStandardSlotBackground()
                    .setFluidRenderer(page.amount, false, 16, 16).addFluidStack(BarrelFluids.resolve(page.fluid), page.amount);
        }
        @Override public void draw(CastRow row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor gui,
                                   double x, double y) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            FoundryDisplay.draw(row.page, row.stations.size(), row.temperature(), font::width,
                    (line, left, top) -> gui.text(font, line, left, top, 0xff404040, false), gui::fill);
        }

        @Override public void getTooltip(mezz.jei.api.gui.builder.ITooltipBuilder tooltip, CastRow row,
                                         IRecipeSlotsView slots, double x, double y) {
            if (FoundryDisplay.showHint(row.page, x, y)) tooltip.add(Component.literal(row.label()));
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
    }

    private static final class ResinCategory implements IRecipeCategory<ResinRow> {
        final IDrawable icon;
        @Override public IDrawable getIcon() { return icon; }
        final RecipeType<ResinRow> type = RecipeType.create("firstworks", "resin_collection", ResinRow.class);
        ResinCategory(IGuiHelper gui) { icon = gui.createDrawableItemStack(stack("firstworks:resin_tap", 1)); }
        @Override public RecipeType<ResinRow> getRecipeType() { return type; }
        @Override public int getWidth() { return 168; }
        @Override public int getHeight() { return ResinDisplay.HEIGHT; }
        @Override public Component getTitle() { return Component.translatable("jei.firstworks.resin_collection"); }
        @Override public void setRecipe(IRecipeLayoutBuilder layout, ResinRow row, IFocusGroup focus) {
            layout.addSlot(RecipeIngredientRole.CRAFTING_STATION, 8, 8).setStandardSlotBackground().addItemStacks(row.knives);
            layout.addSlot(RecipeIngredientRole.CRAFTING_STATION, 50, 8).setStandardSlotBackground().addItemStacks(row.logs);
            if (row.cup) layout.addSlot(RecipeIngredientRole.CRAFTING_STATION, 87, 8)
                    .setStandardSlotBackground().addItemStack(stack("firstworks:resin_tap", 1));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 148, 8).setOutputSlotBackground().addItemStack(row.output());
        }
        @Override public void draw(ResinRow row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphicsExtractor gui,
                                   double x, double y) {
            net.minecraft.server.MinecraftServer server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
            int speed = server == null ? ResinDisplay.DEFAULT_SPEED
                    : server.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.RANDOM_TICK_SPEED);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            ResinDisplay.draw(row.cup, speed, TEXT::translate, font::width,
                    (line, left, top) -> gui.text(font, line, left, top, 0xff404040, false), gui::fill);
        }
    }
}
