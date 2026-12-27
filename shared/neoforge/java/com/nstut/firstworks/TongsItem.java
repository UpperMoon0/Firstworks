package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class TongsItem extends Item {
    TongsItem(Properties properties) { super(properties); }

    @Override public boolean isCombineRepairable(ItemStack stack) {
        return HotItems.payload(stack).isEmpty() && super.isCombineRepairable(stack);
    }

    public static boolean loadedPair(ItemStack a, ItemStack b) {
        return a.getItem() instanceof TongsItem && a.getItem() == b.getItem()
                && (!HotItems.payload(a).isEmpty() || !HotItems.payload(b).isEmpty());
    }
}
