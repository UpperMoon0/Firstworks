package com.nstut.firstworks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/** Retain the native three-slot container and fields without swapping to vanilla furnace blocks. */
public final class SmokerEntity extends TileEntityFurnace {
    private static final int BURN = 0, FUEL_TIME = 1, COOK = 2, REQUIRED = 3;

    @Override public String getName() { return hasCustomName() ? super.getName() : "tile.firstworks.smoker.name"; }

    @Override public boolean shouldRefresh(World level, BlockPos pos, IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        setField(FUEL_TIME, data.getInteger("FirstworksFuelTime"));
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setInteger("FirstworksFuelTime", getField(FUEL_TIME));
        return data;
    }

    @Override public int getCookTime(ItemStack stack) {
        if (stack.isEmpty()) return 100;
        LegacyCooking recipe = LegacyCooking.find(stack, true);
        return recipe == null ? 100 : recipe.duration;
    }

    private static ItemStack result(ItemStack input) {
        if (input.isEmpty()) return ItemStack.EMPTY;
        LegacyCooking recipe = LegacyCooking.find(input, true);
        if (recipe != null) return recipe.result();
        if (input.getItem() == Items.FISH)
            return input.getMetadata() > 1 ? ItemStack.EMPTY : new ItemStack(Items.COOKED_FISH, 1, input.getMetadata());
        String id = CampfireData.result(WorkshopItems.INSTANCE.id(input));
        return id == null ? ItemStack.EMPTY : WorkshopItems.INSTANCE.create(id);
    }

    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return slot == 0 ? !result(stack).isEmpty() : super.isItemValidForSlot(slot, stack);
    }

    private boolean fits(ItemStack result) {
        ItemStack out = getStackInSlot(2);
        return !result.isEmpty() && (out.isEmpty() || ItemStack.areItemsEqual(result, out)
                && ItemStack.areItemStackTagsEqual(result, out)
                && out.getCount() + result.getCount() <= out.getMaxStackSize());
    }

    @Override public void smeltItem() {
        ItemStack input = getStackInSlot(0);
        ItemStack result = result(input);
        if (!fits(result)) return;
        if (getStackInSlot(2).isEmpty()) setInventorySlotContents(2, result);
        else getStackInSlot(2).grow(result.getCount());
        input.shrink(1);
    }

    void advance() {
        ItemStack input = getStackInSlot(0);
        boolean ready = fits(result(input));
        if (isBurning()) setField(BURN, getField(BURN) - 1);
        if (!isBurning() && ready) {
            ItemStack fuel = getStackInSlot(1);
            int ticks = getItemBurnTime(fuel) / 2;
            if (ticks > 0) {
                setField(BURN, ticks);
                setField(FUEL_TIME, ticks);
                ItemStack container = fuel.getItem().getContainerItem(fuel);
                fuel.shrink(1);
                if (fuel.isEmpty()) setInventorySlotContents(1, container);
            }
        }
        if (isBurning() && ready) {
            setField(REQUIRED, getCookTime(input));
            int elapsed = getField(COOK) + 1;
            if (elapsed >= getField(REQUIRED)) {
                smeltItem();
                elapsed = 0;
            }
            setField(COOK, elapsed);
        } else setField(COOK, ready ? Math.max(0, getField(COOK) - 2) : 0);
    }

    @Override public void update() {
        if (world.isRemote) return;
        boolean active = isBurning() || getField(COOK) > 0;
        if (active || !getStackInSlot(1).isEmpty() && !getStackInSlot(0).isEmpty()) advance();
        IBlockState state = world.getBlockState(pos);
        if (state.getValue(Smoker.LIT) != isBurning())
            world.setBlockState(pos, state.withProperty(Smoker.LIT, isBurning()), 3);
        if (active || isBurning()) markDirty();
    }
}
