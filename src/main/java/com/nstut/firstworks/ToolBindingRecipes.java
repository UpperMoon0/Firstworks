package com.nstut.firstworks;

import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@EventBusSubscriber(modid = Firstworks.MOD_ID)
public final class ToolBindingRecipes {
    private static final TagKey<Item> WHEAT_DOUGHS = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "doughs/wheat"));
    private static final TagKey<Item> WHEAT_FLOURS = TagKey.create(
            Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "flours/wheat"));

    @SubscribeEvent
    public static void bindVanillaTools(OnDatapackSyncEvent event) {
        boolean bindTools = FirstworksConfig.BIND_VANILLA_TOOL_RECIPES.getAsBoolean();
        boolean bindPrimitive = bindTools && FirstworksConfig.BIND_PRIMITIVE_VANILLA_TOOLS.getAsBoolean();
        boolean bindMetal = bindTools && FirstworksConfig.BIND_METAL_VANILLA_TOOLS.getAsBoolean();
        boolean textiles = FirstworksConfig.ENABLE_TEXTILE_PROGRESSION.getAsBoolean();
        boolean masonry = FirstworksConfig.ENABLE_MASONRY_PROGRESSION.getAsBoolean();
        boolean grain = FirstworksConfig.ENABLE_GRAIN_PROGRESSION.getAsBoolean();
        boolean primitiveCopper = FirstworksConfig.ENABLE_PRIMITIVE_COPPER_PROGRESSION.getAsBoolean();
        boolean replaceLeather = FirstworksConfig.REPLACE_ANIMAL_LEATHER.getAsBoolean();
        rewrite(event.getPlayerList().getServer().getRecipeManager(), bindPrimitive, bindMetal, textiles,
                masonry, grain, primitiveCopper, replaceLeather);
        com.nstut.firstworks.content.barrel.BarrelBlockEntity.invalidateAllBarrels();
    }

    static void rewrite(RecipeManager manager, boolean bindPrimitive, boolean bindMetal,
                                boolean textiles, boolean masonry, boolean grain, boolean primitiveCopper,
                                boolean replaceLeather) {
        Ingredient primitiveBinding = Ingredient.of(ModTags.PRIMITIVE_BINDINGS);
        Ingredient rope = Ingredient.of(ModTags.STRONG_BINDINGS);
        Map<ResourceLocation, Recipe<?>> replacements = new HashMap<>();

        if (bindPrimitive) {
            addTier(replacements, "wooden", Ingredient.of(ItemTags.PLANKS), primitiveBinding,
                    Items.WOODEN_PICKAXE, Items.WOODEN_AXE, Items.WOODEN_SHOVEL, Items.WOODEN_HOE, Items.WOODEN_SWORD);
            addTier(replacements, "stone", Ingredient.of(ItemTags.STONE_TOOL_MATERIALS), primitiveBinding,
                    Items.STONE_PICKAXE, Items.STONE_AXE, Items.STONE_SHOVEL, Items.STONE_HOE, Items.STONE_SWORD);
        }
        if (bindMetal) {
            replacements.put(vanilla("shears"), shapedMisc(Items.SHEARS, 1,
                    Map.of('I', Ingredient.of(Items.IRON_INGOT),
                            'F', Ingredient.of(ModItems.COPPER_FASTENERS.get())), " I", "IF"));
            addTier(replacements, "iron", Ingredient.of(Items.IRON_INGOT), rope,
                    Items.IRON_PICKAXE, Items.IRON_AXE, Items.IRON_SHOVEL, Items.IRON_HOE, Items.IRON_SWORD);
            addTier(replacements, "golden", Ingredient.of(Items.GOLD_INGOT), rope,
                    Items.GOLDEN_PICKAXE, Items.GOLDEN_AXE, Items.GOLDEN_SHOVEL, Items.GOLDEN_HOE, Items.GOLDEN_SWORD);
            addTier(replacements, "diamond", Ingredient.of(Items.DIAMOND), rope,
                    Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE, Items.DIAMOND_SWORD);
        }

        if (primitiveCopper) {
            replacements.put(vanilla("furnace"), shapedMisc(Items.FURNACE, 1,
                    Map.of('#', Ingredient.of(ItemTags.STONE_CRAFTING_MATERIALS),
                            'F', Ingredient.of(ModItems.COPPER_FASTENERS.get())), "###", "#F#", "###"));
        }

        if (replaceLeather) {
            replacements.put(vanilla("leather"),
                    shapedSimple(ModItems.RAW_HIDE.get(), Ingredient.of(Items.RABBIT_HIDE), "##", "##"));
        }

        // Grain progression is applied at sync time rather than by shipping data/minecraft replacements.
        // When disabled, Firstworks leaves the winning datapack recipes untouched, preserving modpack overrides.
        if (grain) {
            addGrainProgressionRoutes(replacements);
        }

        List<RecipeHolder<?>> rewritten = new ArrayList<>(manager.getRecipes().size());
        int changed = 0;
        int removed = 0;
        for (RecipeHolder<?> holder : manager.getRecipes()) {
            if (FirstworksConfig.ENABLE_METAL_CASTING_PROGRESSION.get()
                    && (holder.value() instanceof net.minecraft.world.item.crafting.SmeltingRecipe
                    || holder.value() instanceof net.minecraft.world.item.crafting.BlastingRecipe)
                    && holder.id().getNamespace().equals("minecraft") && Foundry.vanillaCooking(holder.id().getPath())) {
                removed++;
                continue;
            }
            if (primitiveCopper && isVanillaCopperSmeltingRecipe(holder.id())) {
                removed++;
                continue;
            }
            if (textiles && isVanillaTextileRecipe(holder.id())) {
                removed++;
                continue;
            }
            if (!textiles && isFirstworksTextileRecipe(holder.id())) {
                removed++;
                continue;
            }
            if (masonry && isVanillaMasonryRecipe(holder.id())) {
                removed++;
                continue;
            }
            if (!masonry && isFirstworksMasonryRecipe(holder.id())) {
                removed++;
                continue;
            }

            Recipe<?> replacement = replacements.get(holder.id());
            if (replacement == null) {
                rewritten.add(holder);
            } else {
                rewritten.add(new RecipeHolder<>(holder.id(), replacement));
                changed++;
            }
        }
        if (changed > 0 || removed > 0) {
            manager.replaceRecipes(rewritten);
            Firstworks.LOGGER.info("Reworked {} progression recipes and removed {} bypass recipes", changed, removed);
        }
    }

    private static boolean isVanillaCopperSmeltingRecipe(ResourceLocation id) {
        return id.getNamespace().equals("minecraft") && Set.of(
                "copper_ingot_from_smelting_raw_copper", "copper_ingot_from_blasting_raw_copper",
                "copper_ingot_from_smelting_copper_ore", "copper_ingot_from_blasting_copper_ore",
                "copper_ingot_from_smelting_deepslate_copper_ore", "copper_ingot_from_blasting_deepslate_copper_ore"
        ).contains(id.getPath());
    }

    private static final Set<String> BED_RECIPES = Set.of(
            "white_bed", "orange_bed", "magenta_bed", "light_blue_bed", "yellow_bed", "lime_bed",
            "pink_bed", "gray_bed", "light_gray_bed", "cyan_bed", "purple_bed", "blue_bed",
            "brown_bed", "green_bed", "red_bed", "black_bed");

    private static boolean isVanillaTextileRecipe(ResourceLocation id) {
        return id.getNamespace().equals("minecraft")
                && (id.getPath().equals("white_wool_from_string") || BED_RECIPES.contains(id.getPath()));
    }

    private static boolean isFirstworksTextileRecipe(ResourceLocation id) {
        return id.getNamespace().equals(Firstworks.MOD_ID) && Set.of(
                "wash_raw_fleece", "fleece_dyeing", "wool_block", "textile_bed").contains(id.getPath());
    }

    private static boolean isVanillaMasonryRecipe(ResourceLocation id) {
        return id.getNamespace().equals("minecraft") && Set.of(
                "brick", "brick_from_blasting", "bricks").contains(id.getPath());
    }

    private static boolean isFirstworksMasonryRecipe(ResourceLocation id) {
        // Molding, campfire firing and mortar also supply grog, the Kiln and refractory parts.
        return id.equals(Firstworks.id("mortar_bound_brick_block"));
    }

    private static void addGrainProgressionRoutes(Map<ResourceLocation, Recipe<?>> replacements) {
        replacements.put(vanilla("bread"), shapedMisc(Items.BREAD, 1,
                Map.of('#', Ingredient.of(WHEAT_DOUGHS)), "###"));
        replacements.put(vanilla("cookie"), shapedMisc(Items.COOKIE, 8,
                Map.of('#', Ingredient.of(WHEAT_DOUGHS), 'X', Ingredient.of(Items.COCOA_BEANS)), "#X#"));
        replacements.put(vanilla("cake"), shapedMisc(Items.CAKE, 1,
                Map.of('A', Ingredient.of(Items.MILK_BUCKET), 'B', Ingredient.of(Items.SUGAR),
                        'C', Ingredient.of(Items.EGG), '#', Ingredient.of(WHEAT_FLOURS)),
                "AAA", "BCB", "###"));
    }

    private static ShapedRecipe shapedMisc(Item result, int count,
                                           Map<Character, Ingredient> keys, String... pattern) {
        return new ShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(keys, pattern), new ItemStack(result, count));
    }

    private static void addTier(Map<ResourceLocation, Recipe<?>> recipes, String tier, Ingredient material,
                                Ingredient binding, Item pickaxe, Item axe, Item shovel, Item hoe, Item sword) {
        boolean metal = !tier.equals("wooden") && !tier.equals("stone");
        String handle = metal ? "BSF" : "BS ";
        recipes.put(vanilla(tier + "_pickaxe"), shaped(pickaxe, material, binding, "MMM", handle, " S "));
        recipes.put(vanilla(tier + "_axe"), shaped(axe, material, binding, "MM ", "MSB", metal ? " SF" : " S "));
        recipes.put(vanilla(tier + "_shovel"), shaped(shovel, material, binding, " M ", handle, " S "));
        recipes.put(vanilla(tier + "_hoe"), shaped(hoe, material, binding, "MM ", handle, " S "));
        recipes.put(vanilla(tier + "_sword"), shaped(sword, material, binding, " M ", " M ", handle));
    }

    private static ShapedRecipe shaped(Item result, Ingredient material, Ingredient binding, String... pattern) {
        Map<Character, Ingredient> keys = new java.util.HashMap<>();
        keys.put('M', material);
        keys.put('S', Ingredient.of(Items.STICK));
        keys.put('B', binding);
        if (String.join("", pattern).contains("F")) keys.put('F', Ingredient.of(ModItems.COPPER_FASTENERS.get()));
        return new ShapedRecipe("", CraftingBookCategory.EQUIPMENT,
                ShapedRecipePattern.of(keys, pattern), new ItemStack(result));
    }

    private static ShapedRecipe shapedSimple(Item result, Ingredient material, String... pattern) {
        Map<Character, Ingredient> keys = Map.of('#', material);
        return new ShapedRecipe("", CraftingBookCategory.MISC,
                ShapedRecipePattern.of(keys, pattern), new ItemStack(result));
    }

    private static ResourceLocation vanilla(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private ToolBindingRecipes() {}
}
