package com.nstut.firstworks;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.oredict.OreIngredient;
import org.junit.Test;
import static org.junit.Assert.*;

public class WoodCompatibilityTest {
    private Item register(String namespace, String id) {
        Item item = new Item().setRegistryName(namespace, id);
        ForgeRegistries.ITEMS.register(item);
        return item;
    }

    @Test public void optionalWoodsCoexistWithSurvivalBoardsWithoutMixingMetadata() {
        Bootstrap.register();
        Item planks = register("biomesoplenty", "planks_0");
        Item slabs = register("biomesoplenty", "wood_slab_0");
        Item cherry = register("suikecherry", "cherry_planks");
        Item boards = register("firstworks", "cherry_boards");
        WoodCompatibility.registerMaterial("cherry_boards", boards);
        OreIngredient ingredient = new OreIngredient("firstworksCherryPlanks");
        assertTrue(ingredient.apply(new ItemStack(boards)));
        WoodCompatibility.registerBackports();
        assertTrue(ingredient.apply(new ItemStack(cherry)));
        assertTrue(ingredient.apply(new ItemStack(planks, 1, 1)));
        assertFalse(ingredient.apply(new ItemStack(planks, 1, 6)));
        assertFalse(ingredient.apply(new ItemStack(slabs, 1, 1)));
        assertTrue(new OreIngredient("firstworksMangroveSlabs").apply(new ItemStack(slabs, 1, 6)));
        assertFalse(new OreIngredient("firstworksMangroveSlabs").apply(new ItemStack(slabs, 1, 1)));
    }
}
