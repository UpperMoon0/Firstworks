package com.nstut.firstworks;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.core.Direction;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

public final class WorkshopBarrelEntity extends VisibleStation {
    public WorkshopBarrelEntity(BlockPos pos, BlockState state) {
        super(WorkshopBarrel.TYPE.get(), pos, state);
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
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameTags(a, b); }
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
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER && !isRemoved())
            return fluids.computeIfAbsent(side, face -> LazyOptional.of(() -> new BarrelFluids(this, face))).cast();
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER && !isRemoved())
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

    void interact(Player player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        if (sealed) {
            lid.accept(false);
        } else if (held.isEmpty()) {
            if (!slots.collect(player.isShiftKeyDown(), give)) lid.accept(true);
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
                net.minecraft.world.InteractionHand.MAIN_HAND, new BarrelFluids(this, null))
                && !slots.insert(held, player.isCreative())) return;
        slots.cancelled = false;
        slots.process.progress = 0;
        inventoryChanged();
    }

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Water", slots.process.water);
        tag.putInt("Tannin", slots.process.tannin);
        tag.putInt("Brewed", slots.process.brewed);
        tag.putString("OtherFluid", slots.process.otherId);
        tag.putInt("OtherVolume", slots.process.other);
        if (slots.process.inputData != null)
            tag.put("FluidData", ((net.minecraft.nbt.CompoundTag) slots.process.inputData).copy());
        tag.putString("OutputFluid", slots.process.outputId);
        tag.putString("ActiveRecipe", slots.process.activeRecipe);
        tag.putInt("Progress", slots.process.progress);
        tag.put("Ingredient", slots.input.save(new CompoundTag()));
        tag.put("Output", slots.output.save(new CompoundTag()));
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        slots.process.restore(tag.getInt("Water"), tag.getInt("Progress"));
        slots.process.restoreTannin(tag.getInt("Tannin"), tag.getInt("Brewed"));
        slots.process.restoreFluids(tag.getString("OtherFluid"), tag.getInt("OtherVolume"),
                tag.getString("OutputFluid"), tag.getString("ActiveRecipe"));
        if (slots.process.amount(false) > 0 && tag.contains("FluidData"))
            slots.process.inputData = tag.getCompound("FluidData").copy();
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
    }
}
