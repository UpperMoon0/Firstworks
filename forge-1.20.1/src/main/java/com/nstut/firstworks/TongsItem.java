package com.nstut.firstworks;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class TongsItem extends Item {
    TongsItem(Properties properties) { super(properties); }

    // Legacy repair recipes do not check both stacks. Return each workpiece in its own grid slot.
    @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return !HotItems.payload(stack).isEmpty(); }
    @Override public ItemStack getCraftingRemainingItem(ItemStack stack) { return HotItems.payload(stack); }

    public static boolean loadedPair(ItemStack a, ItemStack b) {
        return a.getItem() instanceof TongsItem && a.getItem() == b.getItem()
                && (!HotItems.payload(a).isEmpty() || !HotItems.payload(b).isEmpty());
    }
}
