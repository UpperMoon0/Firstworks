package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.content.brick_mold.BrickMoldingRecipe;
import com.nstut.firstworks.ResinDisplay;
import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.Foundry;
import com.nstut.firstworks.FoundryDisplay;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.barrel.BarrelRecipe;
import com.nstut.firstworks.content.loom.LoomBlock;
import com.nstut.firstworks.content.loom.LoomRecipe;
import com.nstut.firstworks.content.ColoredFleeceItem;
import com.nstut.firstworks.content.TextileColors;
import com.nstut.firstworks.content.SpinningRecipe;
import com.nstut.firstworks.content.MortarGrindingRecipe;
import com.nstut.firstworks.content.quern.QuernGrindingRecipe;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModRecipes;
import com.nstut.firstworks.registry.ModItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@JeiPlugin
public final class FirstworksJeiPlugin implements IModPlugin {
    public static final RecipeType<BarrelRecipe> BARREL_PROCESSING =
            RecipeType.create(Firstworks.MOD_ID, "barrel_processing", BarrelRecipe.class);
    public static final RecipeType<LoomRecipe> LOOM_WEAVING =
            RecipeType.create(Firstworks.MOD_ID, "loom_weaving", LoomRecipe.class);
    public static final RecipeType<SpinningRecipe> SPINDLE_SPINNING =
            RecipeType.create(Firstworks.MOD_ID, "spinning", SpinningRecipe.class);
    public static final RecipeType<BrickMoldingRecipe> BRICK_MOLDING =
            RecipeType.create(Firstworks.MOD_ID, "brick_molding", BrickMoldingRecipe.class);
    public static final RecipeType<MortarGrindingRecipe> MORTAR_GRINDING =
            RecipeType.create(Firstworks.MOD_ID, "mortar_grinding", MortarGrindingRecipe.class);
    public static final RecipeType<QuernGrindingRecipe> QUERN_GRINDING =
            RecipeType.create(Firstworks.MOD_ID, "quern_grinding", QuernGrindingRecipe.class);
    private static final ResourceLocation UID = Firstworks.id("jei_plugin");

    @Override
    public ResourceLocation getPluginUid() {
        return UID;
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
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
        registration.addRecipeCategories(new BarrelRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new LoomRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new SpinningRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new BrickMoldingRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new MortarGrindingRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
        registration.addRecipeCategories(new QuernGrindingRecipeCategory(registration.getJeiHelpers().getGuiHelper()));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        List<CastRow> strokes = new java.util.ArrayList<>();
        List<CastRow> stages = new java.util.ArrayList<>();
        List<CastRow> heats = new java.util.ArrayList<>();
        List<CastRow> pours = new java.util.ArrayList<>();
        for (Foundry.Page page : Foundry.displayPages("minecraft:raw_copper", "minecraft:copper_ingot",
                com.nstut.firstworks.FirstworksConfig.BELLOWS_PRODUCTION.get(),
                com.nstut.firstworks.FirstworksConfig.CRUCIBLE_BASE_TEMPERATURE.get(),
                com.nstut.firstworks.FirstworksConfig.CRUCIBLE_BOOST_TEMPERATURE.get(),
                com.nstut.firstworks.FirstworksConfig.AIR_USE_LOW.get(),
                com.nstut.firstworks.FirstworksConfig.AIR_USE_MEDIUM.get(),
                com.nstut.firstworks.FirstworksConfig.AIR_USE_HIGH.get(),
                com.nstut.firstworks.FirstworksConfig.CRUCIBLE_HEATING_RATE.get())) {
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
            if (log.defaultBlockState().is(com.nstut.firstworks.registry.ModTags.RESIN_TREES) && !new ItemStack(log).isEmpty()) logs.add(new ItemStack(log));
        }
        for (var item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            ItemStack tool = new ItemStack(item);
            if (tool.is(com.nstut.firstworks.registry.ModTags.PRIMITIVE_KNIVES)
                    || tool.is(com.nstut.firstworks.registry.ModTags.RESIN_TAPPING_TOOLS) && !tool.is(ModItems.RESIN_TAP.get())) knives.add(tool);
        }
        if (com.nstut.firstworks.FirstworksConfig.ENABLE_RESIN_SCARRING.get() && !logs.isEmpty() && !knives.isEmpty()) {
            List<ResinRow> harvests = java.util.Arrays.asList(
                    new ResinRow(logs, knives, false), new ResinRow(logs, knives, true));
            registration.addRecipes(resin.type, harvests);
        }
        registration.addRecipes(compression.type, strokes);
        registration.addRecipes(airHeating.type, stages);
        registration.addRecipes(smelting.type, heats);
        registration.addRecipes(casting.type, pours);
        for (var entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof com.nstut.firstworks.content.workshop.TongsItem)
                registration.addIngredientInfo(entry.get(), Component.translatable("jei.firstworks.primitive_tongs.use"));
        }
        for (var part : java.util.List.of(ModItems.CRUCIBLE_FURNACE.get(), ModItems.CRUCIBLE.get(),
                ModItems.CAST_COPPER_BILLET.get(), ModItems.BELLOWS.get(), ModItems.TUYERE.get(),
                ModItems.CASTING_MOLD.get(), ModItems.POURING_SPOUT.get(), ModItems.CASTING_CHANNEL.get())) {
            registration.addIngredientInfo(part, Component.translatable(
                    "jei.firstworks.foundry.info." + BuiltInRegistries.ITEM.getKey(part).getPath()));
        }
        if (com.nstut.firstworks.FirstworksConfig.ENABLE_RESIN_SCARRING.get())
            registration.addIngredientInfo(ModItems.RESIN.get(), Component.translatable("jei.firstworks.resin"));
        if (com.nstut.firstworks.FirstworksConfig.ENABLE_RESIN_SCARRING.get())
            registration.addIngredientInfo(ModItems.RESIN_TAP.get(), Component.translatable("jei.firstworks.resin"));
        registration.addIngredientInfo(ModItems.RAW_OCHRE.get(),
                Component.translatable("jei.firstworks.raw_ochre.obtain"));
        if (com.nstut.firstworks.FirstworksConfig.ENABLE_BARK_DROPS.get())
            registration.addIngredientInfo(ModItems.TREE_BARK.get(),
                Component.translatable("jei.firstworks.tree_bark.obtain"));
        if (com.nstut.firstworks.FirstworksConfig.ENABLE_PLANT_FIBRE_DROPS.get())
            registration.addIngredientInfo(ModItems.PLANT_FIBRE.get(),
                Component.translatable("jei.firstworks.plant_fibre.obtain"));
        registration.addIngredientInfo(ModItems.RAW_FLEECE.get(),
                Component.translatable("jei.firstworks.raw_fleece.use"));

        int minLogs = com.nstut.firstworks.FirstworksConfig.CHARCOAL_MIN_LOGS.get();
        int maxLogs = com.nstut.firstworks.FirstworksConfig.CHARCOAL_MAX_LOGS.get();
        int sealSec = com.nstut.firstworks.FirstworksConfig.CHARCOAL_SEAL_WINDOW.get() / 20;
        int durationSec = com.nstut.firstworks.FirstworksConfig.CHARCOAL_CARBONIZE_DURATION.get() / 20;
        String durationStr = durationSec >= 60 && durationSec % 60 == 0
                ? (durationSec / 60) + " minutes"
                : (durationSec >= 60 ? (durationSec / 60) + "m " + (durationSec % 60) + "s" : durationSec + " seconds");
        int normalYieldPct = (int) Math.round(com.nstut.firstworks.FirstworksConfig.CHARCOAL_NORMAL_YIELD.get() * 100.0);
        int breachedYieldPct = (int) Math.round(com.nstut.firstworks.FirstworksConfig.CHARCOAL_BREACHED_YIELD.get() * 100.0);
        Component moundInfo = Component.translatable("jei.firstworks.charcoal_mound.info",
                minLogs, maxLogs, sealSec, durationStr, normalYieldPct, breachedYieldPct);

        registration.addIngredientInfo(net.minecraft.world.item.Items.CHARCOAL, moundInfo);
        registration.addIngredientInfo(ModBlocks.CHARCOAL_PILE.get().asItem(), moundInfo);

        if (Minecraft.getInstance().level == null) return;
        var recipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.BARREL_PROCESSING_TYPE.get())
                .stream()
                .map(holder -> holder.value())
                .toList();
        registration.addRecipes(BARREL_PROCESSING, recipes);
        var loomRecipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.LOOM_WEAVING_TYPE.get())
                .stream().map(holder -> holder.value()).toList();
        registration.addRecipes(LOOM_WEAVING, loomRecipes);
        var spinningRecipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.SPINNING_TYPE.get())
                .stream().map(holder -> holder.value()).toList();
        registration.addRecipes(SPINDLE_SPINNING, spinningRecipes);
        var brickMoldingRecipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.BRICK_MOLDING_TYPE.get())
                .stream().map(holder -> holder.value()).toList();
        registration.addRecipes(BRICK_MOLDING, brickMoldingRecipes);
        var mortarRecipes = Minecraft.getInstance().level.getRecipeManager()
                .getAllRecipesFor(ModRecipes.MORTAR_GRINDING_TYPE.get())
                .stream().map(holder -> holder.value()).toList();
        registration.addRecipes(MORTAR_GRINDING, mortarRecipes);
        var quernRecipes = Minecraft.getInstance().level.getRecipeManager().getAllRecipesFor(ModRecipes.QUERN_GRINDING_TYPE.get())
                .stream().map(RecipeHolder::value).toList();
        registration.addRecipes(QUERN_GRINDING, quernRecipes);

        var manager = Minecraft.getInstance().level.getRecipeManager();
        List<RecipeHolder<CraftingRecipe>> textileDisplays = new ArrayList<>();
        if (manager.byKey(Firstworks.id("wool_block")).isPresent()) {
            addWoolDisplays(textileDisplays);
        }
        if (manager.byKey(Firstworks.id("textile_bed")).isPresent()) {
            addBedDisplays(textileDisplays);
        }
        registration.addRecipes(RecipeTypes.CRAFTING, textileDisplays);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), compression.type);
        registration.addRecipeCatalyst(stack("firstworks:crucible_furnace", 1), airHeating.type);
        registration.addRecipeCatalyst(stack("firstworks:tuyere", 1), airHeating.type);
        registration.addRecipeCatalyst(stack("firstworks:bellows", 1), airHeating.type);
        for (String id : FoundryDisplay.SMELTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), smelting.type);
        for (String id : FoundryDisplay.CASTING)
            registration.addRecipeCatalyst(stack("firstworks:" + id, 1), casting.type);
        BuiltInRegistries.BLOCK.stream()
                .filter(BarrelBlock.class::isInstance)
                .forEach(barrel -> registration.addRecipeCatalyst(barrel, BARREL_PROCESSING));
        BuiltInRegistries.BLOCK.stream()
                .filter(LoomBlock.class::isInstance)
                .forEach(loom -> registration.addRecipeCatalyst(loom, LOOM_WEAVING));
        for (var tool : com.nstut.firstworks.ToolTypes.all()) if (tool.spindle())
            registration.addRecipeCatalyst(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    com.nstut.firstworks.Firstworks.id(tool.id)), SPINDLE_SPINNING);
        registration.addRecipeCatalyst(ModItems.COPPER_SPINDLE.get(), SPINDLE_SPINNING);
        registration.addRecipeCatalyst(ModItems.HAND_SPINDLE.get(), SPINDLE_SPINNING);
        registration.addRecipeCatalyst(ModBlocks.BRICK_MOLD.get(), BRICK_MOLDING);
        registration.addRecipeCatalyst(ModBlocks.MORTAR_AND_PESTLE.get(), MORTAR_GRINDING);
        registration.addRecipeCatalyst(ModBlocks.QUERN.get(), QUERN_GRINDING);
    }

    static List<ItemStack> fleeceVariants(Item item, int count) {
        return Arrays.stream(DyeColor.values())
                .map(color -> ColoredFleeceItem.create(item, color, count))
                .toList();
    }

    public static List<ItemStack> treeBarkVariants(Item item, int count) {
        String[] woodTypes = {
            "oak", "spruce", "birch", "jungle", "acacia", "dark_oak",
            "mangrove", "cherry", "bamboo", "crimson", "warped"
        };
        return Arrays.stream(woodTypes)
                .map(type -> com.nstut.firstworks.content.TreeBarkItem.create(item, type, count))
                .toList();
    }

    private static void addWoolDisplays(List<RecipeHolder<CraftingRecipe>> recipes) {
        for (DyeColor color : DyeColor.values()) {
            Ingredient wool = exactFleece(ModItems.CLEAN_WOOL.get(), color);
            ShapedRecipe recipe = new ShapedRecipe("", CraftingBookCategory.BUILDING,
                    ShapedRecipePattern.of(Map.of('W', wool), "WW", "WW"),
                    new ItemStack(TextileColors.wool(color)));
            recipes.add(new RecipeHolder<>(Firstworks.id("jei/wool_block_" + color.getName()), recipe));
        }
    }

    private static void addBedDisplays(List<RecipeHolder<CraftingRecipe>> recipes) {
        for (DyeColor color : DyeColor.values()) {
            Map<Character, Ingredient> keys = Map.of(
                    'C', Ingredient.of(ModItems.CLOTH.get()),
                    'W', exactFleece(ModItems.CLEAN_WOOL.get(), color),
                    'P', Ingredient.of(ItemTags.PLANKS));
            ShapedRecipe recipe = new ShapedRecipe("", CraftingBookCategory.MISC,
                    ShapedRecipePattern.of(keys, "CCC", "WWW", "PPP"),
                    new ItemStack(TextileColors.bed(color)));
            recipes.add(new RecipeHolder<>(Firstworks.id("jei/textile_bed_" + color.getName()), recipe));
        }
    }

    private static Ingredient exactFleece(Item item, DyeColor color) {
        return DataComponentIngredient.of(true, ColoredFleeceItem.create(item, color, 1));
    }

    private ResinCategory resin;
    private CastCategory smelting, casting, compression, airHeating;

    private static ItemStack stack(String id, int count) {
        if (id == null) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)), count);
    }

    private static final class CastRow {
        final Foundry.Page page;
        final ItemStack input, output;
        final List<ItemStack> stations = new java.util.ArrayList<>();
        CastRow(Foundry.Page page) {
            this.page = page;
            input = stack(page.input, page.count);
            output = stack(page.output, 1);
            for (String id : page.stations(com.nstut.firstworks.FirstworksConfig.CRUCIBLE_BASE_TEMPERATURE.get())) stations.add(stack("firstworks:" + id, 1));
        }

        boolean available() {
            return (page.input == null || !input.isEmpty()) && (page.output == null || !output.isEmpty())
                    && (page.fluid == null || BuiltInRegistries.FLUID.get(ResourceLocation.parse(page.fluid)) != net.minecraft.world.level.material.Fluids.EMPTY);
        }

        String temperature() {
            if (page.compression()) return Component.translatable("jei.firstworks.pump_once").getString();
            return page.smelting() || page.airHeating() ? com.nstut.firstworks.FirstworksClientConfig.HEAT_UNIT.get().format(page.temperature) : "";
        }

        String label() {
            String key = "jei.firstworks.foundry." + page.action;
            return Component.translatable(key).getString();
        }
    }

    private static final class CastCategory implements IRecipeCategory<CastRow> {
        final IDrawable icon;
        final RecipeType<CastRow> type;
        final String id;

        CastCategory(IGuiHelper gui, String id, String item) {
            this.id = id;
            type = RecipeType.create("firstworks", id, CastRow.class);
            icon = item == null ? gui.drawableBuilder(ResourceLocation.parse("firstworks:" + "textures/gui/" + id + ".png"), 0, 0, 16, 16)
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
                layout.addSlot(RecipeIngredientRole.CATALYST, FoundryDisplay.stationX(row.page, row.stations.size(), j), y)
                        .setStandardSlotBackground().addItemStack(row.stations.get(j));
            if (page.fluid != null) layout.addSlot(page.fluidIn ? RecipeIngredientRole.INPUT : RecipeIngredientRole.OUTPUT,
                    FoundryDisplay.fluidX(page), y).setStandardSlotBackground()
                    .setFluidRenderer(page.amount, false, 16, 16).addFluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(page.fluid)), page.amount);
        }
        @Override public void draw(CastRow row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphics gui,
                                   double x, double y) {
            var font = net.minecraft.client.Minecraft.getInstance().font;
            FoundryDisplay.draw(row.page, row.stations.size(), row.temperature(), font::width,
                    (line, left, top) -> gui.drawString(font, line, left, top, 0xff404040, false), gui::fill);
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

        ItemStack output() { return stack("firstworks:resin", cup ? com.nstut.firstworks.ResinCycle.CAPACITY : 1); }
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
            layout.addSlot(RecipeIngredientRole.CATALYST, 8, 8).setStandardSlotBackground().addItemStacks(row.knives);
            layout.addSlot(RecipeIngredientRole.CATALYST, 50, 8).setStandardSlotBackground().addItemStacks(row.logs);
            if (row.cup) layout.addSlot(RecipeIngredientRole.CATALYST, 87, 8)
                    .setStandardSlotBackground().addItemStack(stack("firstworks:resin_tap", 1));
            layout.addSlot(RecipeIngredientRole.OUTPUT, 148, 8).setOutputSlotBackground().addItemStack(row.output());
        }
        @Override public void draw(ResinRow row, IRecipeSlotsView slots, net.minecraft.client.gui.GuiGraphics gui,
                                   double x, double y) {
            net.minecraft.server.MinecraftServer server = net.minecraft.client.Minecraft.getInstance().getSingleplayerServer();
            int speed = server == null ? ResinDisplay.DEFAULT_SPEED
                    : server.getGameRules().getInt(net.minecraft.world.level.GameRules.RULE_RANDOMTICKING);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            ResinDisplay.draw(row.cup, speed, net.minecraft.client.resources.language.I18n::get, font::width,
                    (line, left, top) -> gui.drawString(font, line, left, top, 0xff404040, false), gui::fill);
        }
    }
}
