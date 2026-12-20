package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class WorkshopBarrelEntity extends VisibleStation implements ITickable {
    final BarrelInventory<ItemStack> slots = new BarrelInventory<ItemStack>(ItemStack.EMPTY) {
        ItemStack wash(ItemStack stack, int amount) {
            return WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, amount, WorkshopItems.INSTANCE.color(stack));
        }
        @Override BarrelRule find(String item) { return LegacyProcesses.active.barrel(item); }
        @Override BarrelRule matching(ItemStack stack, java.util.function.Predicate<BarrelRule> test) {
            return LegacyProcesses.active.barrel(id(stack), stack, test);
        }
        @Override boolean event(String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
            return ScriptHooks.fire(WorkshopBarrelEntity.this, action, start, id, input, result, catalyst);
        }
        int count(ItemStack stack) { return stack.getCount(); }
        int limit(ItemStack stack) { return stack.getMaxStackSize(); }
        ItemStack copy(ItemStack stack, int count) {
            ItemStack result = stack.copy();
            result.setCount(count);
            return result;
        }
        @Override String appearance(ItemStack stack) { return WorkshopItems.INSTANCE.appearance(stack); }
        String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> cap, net.minecraft.util.EnumFacing side) {
        return cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                || cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY
                || super.hasCapability(cap, side);
    }

    @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.util.EnumFacing side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY)
            return net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(new BarrelFluids(this, side));
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY)
            return net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new BarrelItems(this, side));
        return super.getCapability(cap, side);
    }

    @Override StationView snapshot() {
        return BarrelView.snapshot(slots, locked());
    }

    boolean locked() {
        return world == null || isInvalid() || world.getBlockState(pos).getValue(WorkshopBarrel.SEALED);
    }

    void interact(EntityPlayer player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(world, stack);
        if (sealed) {
            lid.accept(false);
        } else if (held.isEmpty()) {
            if (!slots.collect(player.isSneaking(), give)) lid.accept(true);
        } else if (WorkshopItems.INSTANCE.waterBottle(held)) {
            if (!slots.process.fill(250)) return;
            if (!player.isCreative()) {
                held.shrink(1);
                give.accept(new ItemStack(Items.GLASS_BOTTLE));
            }
        } else if (held.getItem() == Items.WATER_BUCKET || held.getItem() == Items.BUCKET && !slots.process.customDrain()
                || held.getItem() instanceof ClayBucket || Tannin.isBucket(held)) {
            if (!slots.transferBucket(held, player.isCreative(), give)) return;
        } else if (!net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(player,
                net.minecraft.util.EnumHand.MAIN_HAND, new BarrelFluids(this, null))
                && !slots.insert(held, player.isCreative())) return;
        slots.cancelled = false;
        slots.process.progress = 0;
        inventoryChanged();
    }

    @Override public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
            net.minecraft.block.state.IBlockState oldState, net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public void update() {
        if (!world.isRemote && slots.tick(world.getBlockState(pos).getValue(WorkshopBarrel.SEALED))) inventoryChanged();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Water", slots.process.water);
        tag.setInteger("Tannin", slots.process.tannin);
        tag.setInteger("Brewed", slots.process.brewed);
        tag.setString("OtherFluid", slots.process.otherId);
        tag.setInteger("OtherVolume", slots.process.other);
        if (slots.process.inputData != null)
            tag.setTag("FluidData", ((net.minecraft.nbt.NBTTagCompound) slots.process.inputData).copy());
        tag.setString("OutputFluid", slots.process.outputId);
        tag.setString("ActiveRecipe", slots.process.activeRecipe);
        tag.setInteger("Progress", slots.process.progress);
        tag.setTag("Ingredient", slots.input.writeToNBT(new NBTTagCompound()));
        tag.setTag("Output", slots.output.writeToNBT(new NBTTagCompound()));
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        slots.process.restore(tag.getInteger("Water"), tag.getInteger("Progress"));
        slots.process.restoreTannin(tag.getInteger("Tannin"), tag.getInteger("Brewed"));
        slots.process.restoreFluids(tag.getString("OtherFluid"), tag.getInteger("OtherVolume"),
                tag.getString("OutputFluid"), tag.getString("ActiveRecipe"));
        if (slots.process.amount(false) > 0 && tag.hasKey("FluidData"))
            slots.process.inputData = tag.getCompoundTag("FluidData").copy();
        slots.input = new ItemStack(tag.getCompoundTag("Ingredient"));
        slots.output = new ItemStack(tag.getCompoundTag("Output"));
    }
}
