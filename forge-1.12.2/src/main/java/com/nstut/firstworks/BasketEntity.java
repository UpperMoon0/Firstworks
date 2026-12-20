package com.nstut.firstworks;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.ContainerChest;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityLockableLoot;
import net.minecraft.util.NonNullList;

public final class BasketEntity extends TileEntityLockableLoot {
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

    @Override public int getSizeInventory() { return 9; }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public String getName() { return hasCustomName() ? customName : "container.firstworks.basket"; }
    @Override public String getGuiID() { return "minecraft:chest"; }

    @Override public Container createContainer(InventoryPlayer inventory, EntityPlayer player) {
        fillWithLoot(player);
        return new ContainerChest(inventory, this, player);
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        if (!checkLootAndRead(tag)) ItemStackHelper.loadAllItems(tag, items);
        if (tag.hasKey("CustomName", 8)) customName = tag.getString("CustomName");
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (!checkLootAndWrite(tag)) ItemStackHelper.saveAllItems(tag, items);
        if (hasCustomName()) tag.setString("CustomName", customName);
        return tag;
    }
}
