package com.nstut.firstworks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraft.util.math.BlockPos;

public final class CampfireEntity extends TileEntity implements ITickable {
    final NonNullList<ItemStack> slots = NonNullList.withSize(4, ItemStack.EMPTY);
    final int[] progress = new int[4];

    private static int duration(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.getItem() == Items.FISH && stack.getMetadata() > 1) return 0;
        LegacyCooking recipe = LegacyCooking.campfire(stack);
        return recipe != null ? recipe.duration : CampfireData.duration(WorkshopItems.INSTANCE.id(stack));
    }

    boolean insert(ItemStack held, boolean creative) {
        if (duration(held) <= 0) return false;
        for (int i = 0; i < slots.size(); i++) {
            if (!slots.get(i).isEmpty()) continue;
            ItemStack input = held.copy();
            input.setCount(1);
            slots.set(i, input);
            progress[i] = 0;
            if (!creative) held.shrink(1);
            markDirty();
            return true;
        }
        return false;
    }

    ItemStack advance(int slot, boolean lit) {
        ItemStack input = slots.get(slot);
        if (input.isEmpty()) return ItemStack.EMPTY;
        if (!lit) {
            progress[slot] = Math.max(0, progress[slot] - 2);
            return ItemStack.EMPTY;
        }
        if (++progress[slot] < duration(input)) return ItemStack.EMPTY;
        slots.set(slot, ItemStack.EMPTY);
        progress[slot] = 0;
        LegacyCooking recipe = LegacyCooking.campfire(input);
        if (recipe != null) return recipe.result();
        String result = CampfireData.result(WorkshopItems.INSTANCE.id(input));
        if (result == null) return input;
        if (input.getItem() == Items.FISH) return new ItemStack(Items.COOKED_FISH, 1, input.getMetadata());
        return WorkshopItems.INSTANCE.create(result);
    }

    @Override public void update() {
        if (world.isRemote) return;
        boolean lit = world.getBlockState(pos).getValue(Campfire.LIT);
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).isEmpty() || !lit && progress[i] == 0) continue;
            ItemStack result = advance(i, lit);
            if (!result.isEmpty()) net.minecraft.inventory.InventoryHelper.spawnItemStack(world,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, result);
            markDirty();
        }
    }

    @Override public boolean shouldRefresh(World level, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        net.minecraft.inventory.ItemStackHelper.saveAllItems(tag, slots);
        tag.setIntArray("CookingTimes", progress);
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        slots.clear();
        net.minecraft.inventory.ItemStackHelper.loadAllItems(tag, slots);
        int[] times = tag.getIntArray("CookingTimes");
        for (int i = 0; i < slots.size(); i++) progress[i] = i < times.length ? Math.max(0, times[i]) : 0;
    }
}
