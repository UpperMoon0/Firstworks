package com.nstut.firstworks;

import com.nstut.firstworks.content.MortarGrindingRecipe;
import com.nstut.firstworks.content.SpinningRecipe;
import com.nstut.firstworks.content.barrel.BarrelRecipe;
import com.nstut.firstworks.content.brick_mold.BrickMoldingRecipe;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.*;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.*;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ProgressionGameTests {
    @GameTest(template = "empty")
    public static void guideFollowsInstalledReader(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        boolean rich = net.neoforged.fml.ModList.get().isLoaded("patchouli");
        var selected = manager.byKey(Firstworks.id(rich ? "field_guide" : "field_guide_plain")).orElseThrow();
        h.assertTrue(manager.byKey(Firstworks.id(rich ? "field_guide_plain" : "field_guide")).isEmpty(),
                "Both guide recipes are active");
        var output = selected.value().getResultItem(level.registryAccess());
        if (rich) {
            h.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(output.getItem())
                    .toString().equals("patchouli:guide_book"), "Missing illustrated guide");
        } else {
            var book = output.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            h.assertTrue(output.is(Items.WRITTEN_BOOK) && book != null && book.pages().size() >= 18
                            && book.pages().getFirst().raw().getString().startsWith("Firstworks\n"),
                    "Missing standalone guide pages");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void furnaceReachableWithEitherMasonrySetting(GameTestHelper h) {
        // Isolate each configuration from previous rewrites and other running GameTests.
        var level = h.getLevel();
        var baseline = new ArrayList<RecipeHolder<?>>(level.getRecipeManager().getRecipes());
        var furnace = ResourceLocation.withDefaultNamespace("furnace");
        var bricks = ResourceLocation.withDefaultNamespace("bricks");
        baseline.removeIf(r -> r.id().equals(furnace) || r.id().equals(bricks));
        var vanilla = new ShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(Map.of('#', Ingredient.of(Items.COBBLESTONE)), "###", "# #", "###"),
                new ItemStack(Items.FURNACE));
        baseline.add(new RecipeHolder<>(furnace, vanilla));
        baseline.add(new RecipeHolder<>(bricks, new ShapedRecipe("", CraftingBookCategory.BUILDING,
                ShapedRecipePattern.of(Map.of('#', Ingredient.of(Items.BRICK)), "##", "##"), new ItemStack(Items.BRICKS))));
        var placeholder = baseline.stream().filter(r -> r.id().equals(bricks)).findFirst().orElseThrow().value();
        var routes = new Masonry("1.21.1");
        for (String id : routes.vanilla) {
            var key = ResourceLocation.withDefaultNamespace(id);
            if (baseline.stream().noneMatch(r -> r.id().equals(key))) baseline.add(new RecipeHolder<>(key, placeholder));
        }
        var custom = Firstworks.id("mortar_bound_custom");
        baseline.add(new RecipeHolder<>(custom, placeholder));
        for (boolean masonry : List.of(false, true)) {
            for (boolean copper : List.of(false, true)) {
                var manager = new RecipeManager(level.registryAccess());
                manager.replaceRecipes(baseline);
                ToolBindingRecipes.rewrite(manager, false, false, true, masonry, false, copper, false);
                h.assertTrue(manager.byKey(bricks).isEmpty() == masonry
                        && manager.byKey(Firstworks.id("mortar_bound_brick_block")).isPresent() == masonry,
                        "Wrong brick route");
                for (String id : routes.bound)
                    h.assertTrue(manager.byKey(Firstworks.id(id)).isPresent() == masonry, id);
                for (String id : routes.vanilla)
                    h.assertTrue(manager.byKey(ResourceLocation.withDefaultNamespace(id)).isEmpty() == masonry, id);
                h.assertTrue(manager.byKey(custom).isPresent(), "Custom masonry route removed");
                h.assertTrue(manager.byKey(ResourceLocation.withDefaultNamespace("stone_brick_slab")).isPresent(),
                        "Shaping finished bricks must remain available");
                checkRoute(h, manager, copper);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void copperAssemblyAndBindings(GameTestHelper h) {
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        var shears = manager.byKey(ResourceLocation.withDefaultNamespace("shears")).orElseThrow().value();
        h.assertTrue(shears.getIngredients().stream().filter(i -> i.test(new ItemStack(ModItems.COPPER_FASTENERS.get()))).count() == 1,
                "Expected one fastener in iron shears");
        for (String tier : List.of("iron", "golden", "diamond")) {
            for (String tool : List.of("pickaxe", "axe", "shovel", "hoe", "sword")) {
                var id = ResourceLocation.withDefaultNamespace(tier + "_" + tool);
                var shaped = (ShapedRecipe) manager.byKey(id).orElseThrow().value();
                var grid = new ArrayList<ItemStack>();
                for (var ingredient : shaped.getIngredients())
                    grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
                var input = CraftingInput.of(shaped.getWidth(), shaped.getHeight(), grid);
                var matches = manager.getRecipesFor(RecipeType.CRAFTING, input, level);
                h.assertTrue(matches.size() == 1 && matches.getFirst().id().equals(id), "Ambiguous recipe " + id);
                h.assertTrue(grid.stream().filter(s -> s.is(ModItems.COPPER_FASTENERS.get())).count() == 1,
                        "Expected one fastener for " + id);
                grid.replaceAll(s -> s.is(ModItems.COPPER_FASTENERS.get()) ? ItemStack.EMPTY : s);
                h.assertTrue(!shaped.matches(CraftingInput.of(shaped.getWidth(), shaped.getHeight(), grid), level),
                        "Fastener optional for " + id);
            }
        }
        for (String name : List.of("pottery_wheel", "resin_tap", "stone_hammer", "copper_knife", "copper_axe", "copper_hoe", "copper_shovel",
                "copper_pickaxe", "copper_sword", "copper_hammer", "copper_spindle", "copper_chestplate",
                "copper_leggings", "copper_helmet", "copper_boots", "bellows", "loom", "basket", "barrel")) {
            var holder = manager.byKey(Firstworks.id(name)).orElseThrow();
            var recipe = (ShapedRecipe) holder.value();
            var grid = new ArrayList<ItemStack>();
            for (var ingredient : recipe.getIngredients())
                grid.add(ingredient.isEmpty() ? ItemStack.EMPTY : ingredient.getItems()[0].copy());
            var input = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), grid);
            var matches = manager.getRecipesFor(RecipeType.CRAFTING, input, level);
            h.assertTrue(matches.size() == 1 && matches.get(0).id().equals(holder.id()), "Ambiguous recipe " + name);
            for (int i = 0; i < grid.size(); i++) {
                var stack = grid.get(i);
                if (stack.isEmpty()) continue;
                Item wrong = stack.is(ModItems.HAFTING_COMPOUND.get()) ? ModItems.ROPE.get()
                        : stack.is(ModItems.ROPE.get()) ? ModItems.HAFTING_COMPOUND.get()
                        : stack.is(ModItems.COPPER_PLATE.get()) ? Items.COPPER_INGOT
                        : stack.is(ModItems.HEAVY_LEATHER.get()) ? Items.LEATHER
                        : stack.is(ModItems.COPPER_FASTENERS.get()) ? Items.AIR : null;
                if (wrong == null) continue;
                var altered = new ArrayList<>(grid);
                altered.set(i, new ItemStack(wrong));
                var invalid = CraftingInput.of(recipe.getWidth(), recipe.getHeight(), altered);
                h.assertTrue(!recipe.matches(invalid, level), "Wrong material accepted in " + name);
            }
        }
        h.succeed();
    }

    // Check ingredient reachability in dependency order. Basic gathering, crafting table,
    // wood conversion, water, spider string and mining supply the repeatable inputs.
    private static void checkRoute(GameTestHelper h, RecipeManager manager, boolean copper) {
        Set<Item> available = new HashSet<>(List.of(Items.OAK_LOG, Items.OAK_PLANKS, Items.OAK_SLAB, Items.STICK,
                Items.FLINT, Items.STRING, Items.ROTTEN_FLESH, ModItems.PLANT_FIBRE.get()));
        Set<String> fluids = new HashSet<>();
        for (String path : List.of("crude_cordage", "flint_knife", "flint_pickaxe", "fire_starter", "rope",
                "minecraft:campfire", "barrel", "unfired_clay_bucket", "fire_clay_bucket", "mix_mortar",
                "brick_mold", "mold_unfired_clay_brick", "fire_clay_brick", "mortar_and_pestle_cobblestone",
                "grind_grog", "refractory_clay", "mold_unfired_refractory_brick", "campfire_refractory_brick",
                "recover_raw_hide",
                "soak_raw_hide", "scraped_hide", "brew_tannin_solution", "tan_scraped_hide",
                "campfire_leather_from_tannin_soaked_hide", "wash_iron", "grind_ochre", "ochred_leather", "heavy_leather",
                "pottery_wheel", "wheel_crucible", "wheel_casting_mold", "wheel_tuyere", "campfire_crucible",
                "campfire_casting_mold", "campfire_tuyere", "crucible_furnace", "kiln", "stone_anvil", "wheel_clay_cup", "fire_clay_cup", "grind_charcoal",
                "hand_spindle", "ret_plant_fibre", "spin_twine", "resin_tap", "hafting_compound", "stone_hammer", "primitive_tongs",
                "campfire_anneal_copper", "anvil_work_copper", "copper_plate", "copper_fasteners", "bellows", "casting_channel", "pouring_spout")) {
            var id = path.contains(":") ? ResourceLocation.parse(path) : Firstworks.id(path);
            var recipe = manager.byKey(id).orElseThrow(() -> new AssertionError("Missing " + id)).value();
            var needs = new ArrayList<>(recipe.getIngredients());
            if (recipe instanceof BrickMoldingRecipe mold) needs.add(mold.ingredient());
            if (recipe instanceof MortarGrindingRecipe mortar) needs.add(mortar.ingredient());
            if (recipe instanceof SpinningRecipe spinning) needs.add(spinning.ingredient());
            if (recipe instanceof BarrelRecipe barrel) {
                needs.add(barrel.ingredient());
                h.assertTrue(fluids.contains(barrel.fluid().asString()), "Unavailable fluid for " + id);
                if (barrel.outputFluidAmount() > 0) fluids.add(barrel.outputFluid().toString());
            }
            if (recipe instanceof WorkshopRecipe workshop) {
                needs.add(workshop.ingredient());
                workshop.catalyst().ifPresent(needs::add);
            }
            for (var ingredient : needs) {
                h.assertTrue(ingredient.isEmpty() || available.stream().map(ItemStack::new).anyMatch(ingredient::test),
                        "Unavailable input for " + id + " " + Arrays.toString(ingredient.getItems()));
            }
            var result = recipe.getResultItem(h.getLevel().registryAccess());
            if (!result.isEmpty()) available.add(result.getItem());
            if (result.is(ModItems.WASHED_IRON.get())) available.add(ModItems.RAW_OCHRE.get());
            if (result.is(ModItems.RESIN_TAP.get())) available.add(ModItems.RESIN.get());
            if (result.is(Items.CAMPFIRE)) available.add(Items.CHARCOAL); // Burn covered log piles.
            if (result.is(ModItems.FLINT_KNIFE.get())) available.add(ModItems.TREE_BARK.get());
            if (result.is(ModItems.FLINT_PICKAXE.get())) available.addAll(List.of(Items.COBBLESTONE, Items.COAL,
                    Items.SAND, Items.CLAY_BALL, Items.RAW_IRON, Items.RAW_COPPER));
            if (available.containsAll(List.of(ModItems.CRUCIBLE.get(), ModItems.CRUCIBLE_FURNACE.get(),
                    Items.RAW_COPPER, Items.COAL)) && Foundry.SMELT <= 800)
                available.add(ModItems.CAST_COPPER_BILLET.get());
            if (result.is(ModItems.CLAY_BUCKET.get())) fluids.add("minecraft:water");
        }
        h.assertTrue(available.contains(ModItems.COPPER_FASTENERS.get()), "No fasteners");
        for (Item binding : List.of(ModItems.CRUDE_CORDAGE.get(), ModItems.ROPE.get())) {
            var knife = CraftingInput.of(1, 3, List.of(new ItemStack(Items.FLINT), new ItemStack(binding),
                    new ItemStack(Items.STICK)));
            var spindle = CraftingInput.of(2, 2, List.of(new ItemStack(Items.FLINT), new ItemStack(binding),
                    ItemStack.EMPTY, new ItemStack(Items.STICK)));
            for (var input : List.of(knife, spindle)) {
                var matches = manager.getRecipesFor(RecipeType.CRAFTING, input, h.getLevel());
                h.assertTrue(matches.size() == 1 && matches.get(0).value().assemble(input, h.getLevel().registryAccess())
                        .is(input == knife ? ModItems.FLINT_KNIFE.get() : ModItems.HAND_SPINDLE.get()),
                        "Knife and spindle must craft unambiguously with " + binding);
            }
        }
        var grid = new ArrayList<>(Collections.nCopies(9, new ItemStack(Items.COBBLESTONE)));
        for (boolean fastener : List.of(false, true)) {
            grid.set(4, fastener ? new ItemStack(ModItems.COPPER_FASTENERS.get()) : ItemStack.EMPTY);
            var input = CraftingInput.of(3, 3, grid);
            boolean crafted = manager.getRecipeFor(RecipeType.CRAFTING, input, h.getLevel())
                    .map(holder -> holder.value().assemble(input, h.getLevel().registryAccess()).is(Items.FURNACE)).orElse(false);
            h.assertTrue(crafted == (copper == fastener), "Wrong furnace gate");
        }
    }
}
