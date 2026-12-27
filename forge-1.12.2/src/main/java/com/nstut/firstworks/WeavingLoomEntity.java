package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class WeavingLoomEntity extends VisibleStation implements net.minecraft.util.ITickable {
    @Override StationView snapshot() {
        return LoomView.snapshot(slots);
    }

    final LoomInventory<ItemStack> slots = new LoomInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(world, pos, cue, input);
        }
        @Override ManualRecipe forStack(ItemStack stack) {
            return LegacyProcesses.active.select("loom", id(stack), 64, null, 0, stack, null);
        }
        @Override ManualRecipe recipe(String item) {
            return LegacyProcesses.active.select("loom", item, 64);
        }
        @Override boolean event(String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
            return ScriptHooks.fire(WeavingLoomEntity.this, action, start, id, input, result, catalyst);
        }
        int count(ItemStack stack) { return stack.getCount(); }
        int limit(ItemStack stack) { return stack.getMaxStackSize(); }
        ItemStack copy(ItemStack stack, int count) {
            ItemStack result = stack.copy();
            result.setCount(count);
            return result;
        }
        String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    boolean transfer(EntityPlayer player, ItemStack held) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(world, stack);
        if (!held.isEmpty() && (slots.output.isEmpty() || player.isSneaking())) {
            if (slots.insert(held, player.isCreative())) inventoryChanged();
            return true;
        }
        boolean withdraw = player.isSneaking();
        if (!slots.collect(withdraw, give)) return withdraw;
        inventoryChanged();
        return true;
    }

    void guide(EntityPlayer player, long time, double across, double height, double depth) {
        guide(player, time, across, height, depth, false);
    }

    void guide(EntityPlayer player, long time, double across, double height, double depth, boolean assisted) {
        if (slots.guide(player.getUniqueID(), time, across, height, depth, assisted)) inventoryChanged();
    }

    @Override public void update() {
        if (world != null && !world.isRemote && slots.tick()) inventoryChanged();
    }

    @Override public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
            net.minecraft.block.state.IBlockState oldState, net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Passes", slots.passes);
        tag.setBoolean("ProcessCancelled", slots.cancelled);
        tag.setString("ActiveRecipe", slots.activeRecipe);
        tag.setInteger("Packing", slots.packing);
        tag.setInteger("Shuttle", Float.floatToIntBits(slots.shuttle));
        tag.setInteger("Started", slots.started ? 1 : 0);
        tag.setTag("Ingredient", slots.input.writeToNBT(new NBTTagCompound()));
        tag.setTag("Output", slots.output.writeToNBT(new NBTTagCompound()));
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        slots.input = new ItemStack(tag.getCompoundTag("Ingredient"));
        slots.output = new ItemStack(tag.getCompoundTag("Output"));
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.restore(tag.getInteger("Passes"), tag.getInteger("Packing"),
                Float.intBitsToFloat(tag.getInteger("Shuttle")), tag.getInteger("Started") != 0);
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> world == null || isInvalid() ? null : "loom", this::inventoryChanged);

    @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> cap, net.minecraft.util.EnumFacing side) {
        return cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(cap, side);
    }

    @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.util.EnumFacing side) {
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY)
            return net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new StationItems(automation, side));
        return super.getCapability(cap, side);
    }
}
