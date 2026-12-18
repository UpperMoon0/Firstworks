package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

public final class WeavingLoomEntity extends BlockEntity {
    public WeavingLoomEntity(BlockPos pos, BlockState state) {
        super(WeavingLoom.TYPE.get(), pos, state);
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
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameTags(a, b); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    boolean transfer(Player player, ItemStack held) {
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        if (!held.isEmpty()) {
            if (slots.insert(held, player.isCreative())) setChanged();
            return true;
        }
        boolean withdraw = player.isShiftKeyDown();
        if (!slots.collect(withdraw, give)) return withdraw;
        setChanged();
        return true;
    }

    void guide(Player player, long time, double across, double height, double depth) {
        if (slots.guide(player.getUUID(), time, across, height, depth)) setChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Passes", slots.passes);
        tag.putInt("Packing", slots.packing);
        tag.putInt("Shuttle", Float.floatToIntBits(slots.shuttle));
        tag.putInt("Started", slots.started ? 1 : 0);
        tag.put("Ingredient", slots.input.save(new CompoundTag()));
        tag.put("Output", slots.output.save(new CompoundTag()));
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
        slots.restore(tag.getInt("Passes"), tag.getInt("Packing"),
                Float.intBitsToFloat(tag.getInt("Shuttle")), tag.getInt("Started") != 0);
    }
}
