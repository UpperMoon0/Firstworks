package com.nstut.firstworks;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraft.util.Direction;

import java.util.function.Consumer;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.registries.ForgeRegistries;

public final class WeavingLoomEntity extends VisibleStation implements net.minecraft.tileentity.ITickableTileEntity {
    public WeavingLoomEntity() {
        super(WeavingLoom.TYPE.get());
    }

    @Override StationView snapshot() {
        return LoomView.snapshot(slots);
    }

    final LoomInventory<ItemStack> slots = new LoomInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(level, worldPosition, cue, input);
        }
        @Override ManualRecipe forStack(ItemStack stack) {
            return level == null ? super.forStack(stack) : ProcessRecipe.select(level, "loom", id(stack), 64, null, 0, stack, null);
        }
        @Override ManualRecipe recipe(String item) {
            return level == null ? super.recipe(item) : ProcessRecipe.select(level, "loom", item, 64);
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
        String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSame(a, b) && ItemStack.tagMatches(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    boolean transfer(PlayerEntity player, ItemStack held) {
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
        if (!held.isEmpty() && (slots.output.isEmpty() || player.isShiftKeyDown())) {
            if (slots.insert(held, player.isCreative())) inventoryChanged();
            return true;
        }
        boolean withdraw = player.isShiftKeyDown();
        if (!slots.collect(withdraw, give)) return withdraw;
        inventoryChanged();
        return true;
    }

    void guide(PlayerEntity player, long time, double across, double height, double depth) {
        guide(player, time, across, height, depth, false);
    }

    void guide(PlayerEntity player, long time, double across, double height, double depth, boolean assisted) {
        if (slots.guide(player.getUUID(), time, across, height, depth, assisted)) inventoryChanged();
    }

    @Override public void tick() {
        if (level != null && !level.isClientSide() && slots.tick()) inventoryChanged();
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("Passes", slots.passes);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putString("ActiveRecipe", slots.activeRecipe);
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
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.restore(tag.getInt("Passes"), tag.getInt("Packing"),
                Float.intBitsToFloat(tag.getInt("Shuttle")), tag.getInt("Started") != 0);
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() ? null : "loom", this::inventoryChanged);

    private final java.util.Map<Direction, LazyOptional<StationItems>> handlers = new java.util.HashMap<>();

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && !isRemoved())
            return handlers.computeIfAbsent(side, face -> LazyOptional.of(() -> new StationItems(automation, face))).cast();
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        handlers.values().forEach(LazyOptional::invalidate);
        handlers.clear();
    }
}
