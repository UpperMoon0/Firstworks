package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

final class CreativeGroup extends CreativeTabs {
    static final CreativeGroup TAB = new CreativeGroup();

    private CreativeGroup() {
        super("firstworks");
        setBackgroundImageName("item_search.png");
    }

    @Override public boolean hasSearchBar() { return true; }
    @Override public ItemStack createIcon() { return WorkshopItems.INSTANCE.create(CreativeEntries.ICON); }

    // Register after the scripted blocks have items. ItemBlock reads its group from the block.
    static void assignItems() {
        for (Item item : ForgeRegistries.ITEMS) {
            Block block = item instanceof ItemBlock ? ((ItemBlock) item).getBlock() : null;
            if (!CreativeEntries.includes(item.getRegistryName().toString(),
                    block instanceof WorkshopBarrel || block instanceof WeavingLoom)) continue;
            if (block != null) block.setCreativeTab(TAB);
            item.setCreativeTab(TAB);
        }
    }

    static class MaterialItem extends Item {
        @Override public void getSubItems(CreativeTabs tab, NonNullList<ItemStack> output) {
            if (tab != TAB && tab != CreativeTabs.SEARCH) return;
            String id = getRegistryName().toString();
            CreativeEntries.appearances(id, value -> output.add(WorkshopItems.INSTANCE.display(id, value)));
        }
    }
}
