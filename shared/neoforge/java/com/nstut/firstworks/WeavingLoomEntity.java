package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class WeavingLoomEntity extends VisibleStation {
    public WeavingLoomEntity(BlockPos pos, BlockState state) {
        super(WeavingLoom.TYPE.get(), pos, state);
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
        String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    boolean transfer(Player player, ItemStack held) {
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        if (!held.isEmpty() && (slots.output.isEmpty() || player.isShiftKeyDown())) {
            if (slots.insert(held, player.hasInfiniteMaterials())) inventoryChanged();
            return true;
        }
        boolean withdraw = player.isShiftKeyDown();
        if (!slots.collect(withdraw, give)) return withdraw;
        inventoryChanged();
        return true;
    }

    void guide(Player player, long time, double across, double height, double depth) {
        guide(player, time, across, height, depth, false);
    }

    void guide(Player player, long time, double across, double height, double depth, boolean assisted) {
        if (slots.guide(player.getUUID(), time, across, height, depth, assisted)) inventoryChanged();
    }

    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Passes", slots.passes);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putString("ActiveRecipe", slots.activeRecipe);
        tag.putInt("Packing", slots.packing);
        tag.putInt("Shuttle", Float.floatToIntBits(slots.shuttle));
        tag.putInt("Started", slots.started ? 1 : 0);
        tag.store("Ingredient", ItemStack.OPTIONAL_CODEC, slots.input);
        tag.store("Output", ItemStack.OPTIONAL_CODEC, slots.output);
    }

    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        slots.input = tag.read("Ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.output = tag.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.cancelled = tag.getBooleanOr("ProcessCancelled", false);
        slots.activeRecipe = tag.getStringOr("ActiveRecipe", "");
        slots.restore(tag.getIntOr("Passes", 0), tag.getIntOr("Packing", 0),
                Float.intBitsToFloat(tag.getIntOr("Shuttle", 0)), tag.getIntOr("Started", 0) != 0);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Block.popResource(level, pos, slots.input);
            Block.popResource(level, pos, slots.output);
        }
        super.preRemoveSideEffects(pos, state);
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() ? null : "loom", this::inventoryChanged);
    final StationItems.Journal journal = new StationItems.Journal(automation);
}
