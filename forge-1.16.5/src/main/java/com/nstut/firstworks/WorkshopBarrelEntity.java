package com.nstut.firstworks;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.util.Direction;

import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.ITickableTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

public final class WorkshopBarrelEntity extends VisibleStation implements ITickableTileEntity {
    public WorkshopBarrelEntity() {
        super(WorkshopBarrel.TYPE.get());
    }

    final BarrelInventory<ItemStack> slots = new BarrelInventory<ItemStack>(ItemStack.EMPTY) {
        ItemStack wash(ItemStack stack, int amount) {
            return WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, amount, WorkshopItems.INSTANCE.color(stack));
        }
        @Override BarrelRule find(String item) { return ProcessRecipe.find(level, item); }
        @Override BarrelRule matching(ItemStack stack, java.util.function.Predicate<BarrelRule> test) {
            return ProcessRecipe.find(level, id(stack), stack, test);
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
        String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSame(a, b) && ItemStack.tagMatches(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    @Override StationView snapshot() {
        return BarrelView.snapshot(slots, locked());
    }

    boolean locked() {
        return level == null || isRemoved() || getBlockState().getValue(WorkshopBarrel.SEALED);
    }

    private final java.util.Map<Direction, LazyOptional<BarrelFluids>> fluids = new java.util.HashMap<>();

    private final java.util.Map<Direction, LazyOptional<BarrelItems>> items = new java.util.HashMap<>();

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && !isRemoved())
            return fluids.computeIfAbsent(side, face -> LazyOptional.of(() -> new BarrelFluids(this, face))).cast();
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && !isRemoved())
            return items.computeIfAbsent(side, face -> LazyOptional.of(() -> new BarrelItems(this, face))).cast();
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        fluids.values().forEach(LazyOptional::invalidate);
        fluids.clear();
        items.values().forEach(LazyOptional::invalidate);
        items.clear();
    }

    static boolean container(ItemStack stack) {
        return stack.getItem() == Items.WATER_BUCKET || stack.getItem() == Items.BUCKET
                || Tannin.isBucket(stack) || WorkshopItems.INSTANCE.waterBottle(stack)
                || stack.getItem() instanceof ClayBucket || fluidContainer(stack);
    }

    private static boolean fluidContainer(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof net.minecraft.item.FishBucketItem) return false;
        return net.minecraftforge.fluids.FluidUtil.getFluidHandler(stack).isPresent();
    }

    private BarrelInventory.Use nativeTransfer(PlayerEntity player, net.minecraft.util.Hand hand,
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
        net.minecraftforge.fluids.FluidStack fluid = net.minecraftforge.fluids.FluidUtil.getFluidContained(stack).orElse(null);
        if (fluid == null) return slots.rejected("", 0, null);
        return slots.rejected(BarrelFluids.id(fluid.getFluid()), fluid.getAmount(), fluid.getTag());
    }

    void interact(PlayerEntity player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
        boolean bucket = held.getItem() == Items.WATER_BUCKET || held.getItem() == Items.BUCKET && !slots.process.customDrain()
                || held.getItem() instanceof ClayBucket || Tannin.isBucket(held);
        net.minecraft.util.Hand hand = held == player.getOffhandItem() ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND;
        BarrelInventory.Use result = slots.use(held, sealed, player.isShiftKeyDown(), player.isCreative(),
                WorkshopItems.INSTANCE.waterBottle(held), bucket, give, () -> nativeTransfer(player, hand, held, give));
        if (result == BarrelInventory.Use.IGNORED) {
            if (hand == net.minecraft.util.Hand.MAIN_HAND && held == player.getMainHandItem() && container(player.getOffhandItem())) {
                interact(player, player.getOffhandItem(), false, lid);
                return;
            }
            result = slots.collect(player.isShiftKeyDown(), give) ? BarrelInventory.Use.COLLECT : BarrelInventory.Use.CLOSE;
        }
        if (result == BarrelInventory.Use.OPEN || result == BarrelInventory.Use.CLOSE)
            lid.accept(result == BarrelInventory.Use.CLOSE);
        switch (result) {
            case EMPTY: case INCOMPATIBLE: case CAPACITY: case REFUSED:
                if (PlayerFeedback.BARREL.due(player, player.level.getGameTime()))
                    HeatStationEntity.feedback(player, new net.minecraft.util.text.TranslationTextComponent(
                            "message.firstworks.barrel." + result.name().toLowerCase(java.util.Locale.ROOT)));
                return;
            case OPEN: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.WOODEN_TRAPDOOR_OPEN, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F); break;
            case CLOSE: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.WOODEN_TRAPDOOR_CLOSE, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 0.9F); break;
            case INSERT: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.COMPOSTER_FILL_SUCCESS, net.minecraft.util.SoundCategory.BLOCKS, 0.8F, 1F); break;
            case POUR: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.BUCKET_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            case FILL: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.BUCKET_FILL, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            case BOTTLE: level.playSound(null, getBlockPos(), net.minecraft.util.SoundEvents.BOTTLE_EMPTY, net.minecraft.util.SoundCategory.BLOCKS, 1F, 1F); break;
            default: break;
        }
        if (result != BarrelInventory.Use.NATIVE && result != BarrelInventory.Use.FILL) slots.process.cancelled = false;
        slots.process.progress = 0;
        inventoryChanged();
    }

    @Override public void tick() {
        if (level != null && !level.isClientSide() && slots.tick(getBlockState().getValue(WorkshopBarrel.SEALED))) inventoryChanged();
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("Water", slots.process.water);
        tag.putBoolean("ProcessCancelled", slots.process.cancelled);
        tag.putInt("Tannin", slots.process.tannin);
        tag.putInt("Brewed", slots.process.brewed);
        tag.putString("OtherFluid", slots.process.otherId);
        tag.putInt("OtherVolume", slots.process.other);
        if (slots.process.inputData != null)
            tag.put("FluidData", ((net.minecraft.nbt.CompoundNBT) slots.process.inputData).copy());
        tag.putString("OutputFluid", slots.process.outputId);
        tag.putString("ActiveRecipe", slots.process.activeRecipe);
        tag.putInt("Progress", slots.process.progress);
        tag.put("Ingredient", slots.input.save(new CompoundNBT()));
        tag.put("Output", slots.output.save(new CompoundNBT()));
        return tag;
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        slots.process.restore(tag.getInt("Water"), tag.getInt("Progress"));
        slots.process.cancelled = tag.getBoolean("ProcessCancelled");
        slots.process.restoreTannin(tag.getInt("Tannin"), tag.getInt("Brewed"));
        slots.process.restoreFluids(tag.getString("OtherFluid"), tag.getInt("OtherVolume"),
                tag.getString("OutputFluid"), tag.getString("ActiveRecipe"));
        if (slots.process.amount(false) > 0 && tag.contains("FluidData"))
            slots.process.inputData = tag.getCompound("FluidData").copy();
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
    }
}
