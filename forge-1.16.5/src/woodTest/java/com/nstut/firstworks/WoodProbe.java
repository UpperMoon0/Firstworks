package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

final class WoodProbe {
    static void checkWood(net.minecraft.world.server.ServerWorld level,
                                  net.minecraft.inventory.container.Container menu,
                                  String wood, String boards, String slats) {
        ItemStack plank = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(boards)));
        ItemStack slab = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(slats)));
        if (plank.isEmpty() || slab.isEmpty()) throw new AssertionError(boards + " / " + slats);
        for (String kind : new String[]{"barrel", "loom"}) {
            ResourceLocation id = new ResourceLocation("firstworks", wood + "_" + kind);
            net.minecraft.inventory.CraftingInventory grid = new net.minecraft.inventory.CraftingInventory(menu, 3, 3);
            String pattern = kind.equals("barrel") ? "SPSPRPSPS" : "PRPSPSP P";
            for (int i = 0; i < pattern.length(); i++) {
                char c = pattern.charAt(i);
                if (c != ' ') grid.setItem(i, c == 'R' ? WorkshopItems.INSTANCE.create("firstworks:rope") : (c == 'P' ? plank : slab).copy());
            }
            net.minecraft.item.crafting.ICraftingRecipe recipe = (net.minecraft.item.crafting.ICraftingRecipe)
                    level.getServer().getRecipeManager().byKey(id).get();
            if (!recipe.matches(grid, level) || !id.equals(recipe.assemble(grid).getItem().getRegistryName()))
                throw new AssertionError(boards + " did not craft " + id);
            grid.setItem(pattern.indexOf('P'), new ItemStack(net.minecraft.item.Items.OAK_PLANKS));
            if (recipe.matches(grid, level)) throw new AssertionError("Wrong plank accepted by " + id);
            grid.setItem(pattern.indexOf('P'), plank.copy());
            grid.setItem(pattern.indexOf('S'), new ItemStack(net.minecraft.item.Items.OAK_SLAB));
            if (recipe.matches(grid, level)) throw new AssertionError("Wrong slab accepted by " + id);
        }
    }
}
