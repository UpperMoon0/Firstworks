package com.nstut.firstworks;

import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.inventory.container.ChestContainer;
import net.minecraft.inventory.container.Container;
import net.minecraft.inventory.container.ContainerType;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.LockableLootTileEntity;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TranslationTextComponent;

public final class BasketEntity extends LockableLootTileEntity {
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);

    public BasketEntity() {
        super(BasketBlock.TYPE.get());
    }

    @Override public int getContainerSize() { return 9; }
    @Override protected NonNullList<ItemStack> getItems() { return items; }
    @Override protected void setItems(NonNullList<ItemStack> stacks) { items = stacks; }

    @Override protected ITextComponent getDefaultName() {
        return new TranslationTextComponent("container.firstworks.basket");
    }

    @Override protected Container createMenu(int id, PlayerInventory inventory) {
        return new ChestContainer(ContainerType.GENERIC_9x1, id, inventory, this, 1);
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        if (!tryLoadLootTable(tag)) ItemStackHelper.loadAllItems(tag, items);
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        if (!trySaveLootTable(tag)) ItemStackHelper.saveAllItems(tag, items);
        return tag;
    }
}
