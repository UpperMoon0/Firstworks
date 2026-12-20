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

    static boolean container(ItemStack stack) {
        return stack.getItem() == Items.WATER_BUCKET || stack.getItem() == Items.BUCKET
                || Tannin.isBucket(stack) || WorkshopItems.INSTANCE.waterBottle(stack)
                || stack.getItem() instanceof ClayBucket || fluidContainer(stack);
    }

    private static boolean fluidContainer(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return net.minecraftforge.fluids.FluidUtil.getFluidHandler(stack) != null;
    }

    private BarrelInventory.Use nativeTransfer(EntityPlayer player, net.minecraft.util.EnumHand hand,
                                               ItemStack stack, Consumer<ItemStack> give) {
        if (!fluidContainer(stack)) return BarrelInventory.Use.IGNORED;
        BarrelFluids handler = new BarrelFluids(this, null);
        if (player.isCreative()) {
            net.minecraftforge.fluids.FluidActionResult filled = net.minecraftforge.fluids.FluidUtil.tryFillContainer(
                    stack, handler, Integer.MAX_VALUE, player, true);
            if (filled.isSuccess()) {
                give.accept(filled.getResult());
                return BarrelInventory.Use.NATIVE;
            }
            if (net.minecraftforge.fluids.FluidUtil.tryEmptyContainer(stack, handler, Integer.MAX_VALUE, player, true).isSuccess())
                return BarrelInventory.Use.NATIVE;
        } else if (net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(player, hand, handler)) {
            return BarrelInventory.Use.NATIVE;
        }
        net.minecraftforge.fluids.FluidStack fluid = net.minecraftforge.fluids.FluidUtil.getFluidContained(stack);
        if (fluid == null) return slots.rejected("", 0, null);
        return slots.rejected(BarrelFluids.id(fluid.getFluid()), fluid.amount, fluid.tag);
    }

    void interact(EntityPlayer player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(world, stack);
        boolean bucket = held.getItem() == Items.WATER_BUCKET || held.getItem() == Items.BUCKET && !slots.process.customDrain()
                || held.getItem() instanceof ClayBucket || Tannin.isBucket(held);
        net.minecraft.util.EnumHand hand = held == player.getHeldItemOffhand() ? net.minecraft.util.EnumHand.OFF_HAND : net.minecraft.util.EnumHand.MAIN_HAND;
        BarrelInventory.Use result = slots.use(held, sealed, player.isSneaking(), player.isCreative(),
                WorkshopItems.INSTANCE.waterBottle(held), bucket, give, () -> nativeTransfer(player, hand, held, give));
        if (result == BarrelInventory.Use.IGNORED) {
            if (hand == net.minecraft.util.EnumHand.MAIN_HAND && held == player.getHeldItemMainhand() && container(player.getHeldItemOffhand())) {
                interact(player, player.getHeldItemOffhand(), false, lid);
                return;
            }
            result = slots.collect(player.isSneaking(), give) ? BarrelInventory.Use.COLLECT : BarrelInventory.Use.CLOSE;
        }
        if (result == BarrelInventory.Use.OPEN || result == BarrelInventory.Use.CLOSE)
            lid.accept(result == BarrelInventory.Use.CLOSE);
        switch (result) {
            case EMPTY: case INCOMPATIBLE: case CAPACITY: case REFUSED:
                if (PlayerFeedback.BARREL.due(player, player.world.getTotalWorldTime()))
                    HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation(
                            "message.firstworks.barrel." + result.name().toLowerCase(java.util.Locale.ROOT)));
                return;
            case OPEN: world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_WOODEN_TRAPDOOR_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F); break;
            case CLOSE: world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_WOODEN_TRAPDOOR_CLOSE, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F); break;
            case INSERT: world.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_GRAVEL_PLACE, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 1F); break;
            case POUR: world.playSound(null, pos, net.minecraft.init.SoundEvents.ITEM_BUCKET_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            case FILL: world.playSound(null, pos, net.minecraft.init.SoundEvents.ITEM_BUCKET_FILL, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            case BOTTLE: world.playSound(null, pos, net.minecraft.init.SoundEvents.ITEM_BOTTLE_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            default: break;
        }
        if (result != BarrelInventory.Use.NATIVE && result != BarrelInventory.Use.FILL) slots.process.cancelled = false;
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
        tag.setBoolean("ProcessCancelled", slots.process.cancelled);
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
        slots.process.cancelled = tag.getBoolean("ProcessCancelled");
        slots.process.restoreTannin(tag.getInteger("Tannin"), tag.getInteger("Brewed"));
        slots.process.restoreFluids(tag.getString("OtherFluid"), tag.getInteger("OtherVolume"),
                tag.getString("OutputFluid"), tag.getString("ActiveRecipe"));
        if (slots.process.amount(false) > 0 && tag.hasKey("FluidData"))
            slots.process.inputData = tag.getCompoundTag("FluidData").copy();
        slots.input = new ItemStack(tag.getCompoundTag("Ingredient"));
        slots.output = new ItemStack(tag.getCompoundTag("Output"));
    }
}
