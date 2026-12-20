package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;

final class CreativeGroup extends ItemGroup {
    static final CreativeGroup TAB = new CreativeGroup();

    private CreativeGroup() {
        super("firstworks");
        setBackgroundSuffix("item_search.png");
    }

    @Override public boolean hasSearchBar() { return true; }
    @Override public ItemStack makeIcon() { return WorkshopItems.INSTANCE.create(CreativeEntries.ICON); }

    static Item.Properties properties() {
        return new Item.Properties().tab(TAB);
    }

    static class MaterialItem extends Item {
        MaterialItem() { super(CreativeGroup.properties()); }

        @Override public void fillItemCategory(ItemGroup tab, NonNullList<ItemStack> output) {
            if (tab != TAB && tab != ItemGroup.TAB_SEARCH) return;
            String id = getRegistryName().toString();
            CreativeEntries.appearances(id, value -> output.add(WorkshopItems.INSTANCE.display(id, value)));
        }
    }
}
