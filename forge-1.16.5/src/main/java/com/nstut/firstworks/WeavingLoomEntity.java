package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

public final class WeavingLoomEntity extends TileEntity implements net.minecraft.tileentity.ITickableTileEntity {
    public WeavingLoomEntity() {
        super(WeavingLoom.TYPE.get());
    }

    final LoomInventory<ItemStack> slots = new LoomInventory<ItemStack>(ItemStack.EMPTY) {
        @Override ManualRecipe recipe(String item) {
            return level == null ? super.recipe(item) : ProcessRecipe.select(level, "loom", item, 64);
        }
        int count(ItemStack stack) { return stack.getCount(); }
        int limit(ItemStack stack) { return stack.getMaxStackSize(); }
        ItemStack copy(ItemStack stack, int count) {
            ItemStack result = stack.copy();
            result.setCount(count);
            return result;
        }
        String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSame(a, b) && ItemStack.tagMatches(a, b); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    boolean transfer(PlayerEntity player, ItemStack held) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
        if (!held.isEmpty()) {
            if (slots.insert(held, player.isCreative())) setChanged();
            return true;
        }
        boolean withdraw = player.isShiftKeyDown();
        if (!slots.collect(withdraw, give)) return withdraw;
        setChanged();
        return true;
    }

    void guide(PlayerEntity player, long time, double across, double height, double depth) {
        if (slots.guide(player.getUUID(), time, across, height, depth)) setChanged();
    }

    @Override public void tick() {
        if (level != null && !level.isClientSide() && slots.tick()) setChanged();
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("Passes", slots.passes);
        tag.putInt("Packing", slots.packing);
        tag.putInt("Shuttle", Float.floatToIntBits(slots.shuttle));
        tag.putInt("Started", slots.started ? 1 : 0);
        tag.put("Ingredient", slots.input.save(new CompoundNBT()));
        tag.put("Output", slots.output.save(new CompoundNBT()));
        return tag;
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
        slots.restore(tag.getInt("Passes"), tag.getInt("Packing"),
                Float.intBitsToFloat(tag.getInt("Shuttle")), tag.getInt("Started") != 0);
    }
}
