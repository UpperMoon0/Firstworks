package com.nstut.firstworks;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

final class TongsItem extends Item {
    // Legacy repair recipes do not check both stacks. Return each workpiece in its own grid slot.
    @Override public boolean hasContainerItem(ItemStack stack) { return !HotItems.payload(stack).isEmpty(); }
    @Override public ItemStack getContainerItem(ItemStack stack) { return HotItems.payload(stack); }
}
