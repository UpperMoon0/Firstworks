package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

public final class ManualStationEntity extends TileEntity {
    public ManualStationEntity() {
        super(ManualStation.TYPE.get());
    }

    final ManualInventory<ItemStack> slots = new ManualInventory<ItemStack>(ItemStack.EMPTY) {
        @Override ManualRecipe select(String station, String item, int count) {
            return ProcessRecipe.select(level, station, item, count);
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

    void interact(PlayerEntity player, ItemStack held, String station, ManualInventory.Action action, long time) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
        if (slots.interact(station, held, player.isCreative(), player.isShiftKeyDown(), action, time, give)) {
            setChanged();
        }
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("Progress", slots.progress);
        tag.put("Ingredient", slots.input.save(new CompoundNBT()));
        tag.put("Output", slots.output.save(new CompoundNBT()));
        return tag;
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        slots.progress = Math.max(0, tag.getInt("Progress"));
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
    }
}
