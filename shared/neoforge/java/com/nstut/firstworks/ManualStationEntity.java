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

public final class ManualStationEntity extends VisibleStation {
    @Override StationView snapshot() {
        if (level == null || !(getBlockState().getBlock() instanceof ManualStation)) return StationView.EMPTY;
        return StationView.manual(((ManualStation) getBlockState().getBlock()).name(), slots);
    }

    public ManualStationEntity(BlockPos pos, BlockState state) {
        super(ManualStation.TYPE.get(), pos, state);
    }

    final ManualInventory<ItemStack> slots = new ManualInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(level, worldPosition, cue, input);
        }
        @Override ManualRecipe offered(String station, ItemStack stack) {
            return ProcessRecipe.select(level, station, id(stack), selectionLimit(station, stack), null, 0, stack, null);
        }
        @Override ManualRecipe smallest(String station, ItemStack stack) {
            return ProcessRecipe.select(level, station, id(stack), selectionLimit(station, stack), null, 0, stack, null, true);
        }
        @Override boolean prefersCatalyst(ItemStack held) {
            return ProcessRecipe.prefersCatalyst(level, "pottery_wheel", input, held, count(catalyst));
        }
        @Override boolean offeredCatalyst(ItemStack stack) {
            return ProcessRecipe.catalyst(level, "pottery_wheel", id(stack), stack);
        }
        @Override boolean acceptsCatalyst(String item) {
            return ProcessRecipe.catalyst(level, "pottery_wheel", item);
        }
        @Override ManualRecipe active(String station, String item, int available) {
            return ProcessRecipe.select(level, station, item, available,
                    catalyst.isEmpty() ? "" : id(catalyst), count(catalyst), input, catalyst);
        }
        @Override ManualRecipe select(String station, String item, int count) {
            return ProcessRecipe.select(level, station, item, count);
        }
        @Override boolean event(String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
            return ScriptHooks.fire(ManualStationEntity.this, action, start, id, input, result, catalyst);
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

    void interact(Player player, ItemStack held, String station, ManualInventory.Action action, long time) {
        boolean collectCarried = false;
        if (station.equals("pottery_wheel")) {
            ItemStack tool = HotItems.tongs(held) ? held : HotItems.equipped(player);
            if (!tool.isEmpty() && (held.isEmpty() || held == tool)) {
                ItemStack payload = HotItems.payload(tool);
                if (!payload.isEmpty()) {
                    final int limit = HotItems.workpieceCount(payload);
                    ItemStack offered = HotItems.departure(player.level(), player.blockPosition(), payload, result -> limit);
                    HotItems.savePayload(tool, offered);
                    if (HotItems.forgeSignature(offered).isEmpty() && offered.getCount() == 1 && slots.insertCarriedWheel(offered)) {
                        HotItems.discharge(player, tool, offered);
                        inventoryChanged();
                    } else HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.tongs.rejected"));
                    return;
                }
                held = ItemStack.EMPTY;
                collectCarried = true;
            }
        }
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        if (slots.interactAmountChecked(station, held, player.hasInfiniteMaterials(), (player.isShiftKeyDown() || collectCarried), action, time, stack -> {
            if (station.equals("pottery_wheel"))
                return HotItems.collectAmount(player, slots, stack, ItemStack::getMaxStackSize, give);
            int count = stack.getCount();
            give.accept(stack);
            return count;
        })) {
            inventoryChanged();
            if (!slots.cancelled) return;
        }
        if (held.isEmpty() && station.equals("mortar_and_pestle") && action != ManualInventory.Action.NONE) {
            net.minecraft.network.chat.Component hint = slots.mortarHint(action, (key, args) -> net.minecraft.network.chat.Component.translatable(key, args));
            if (hint != null) HeatStationEntity.feedback(player, hint);
        }
    }

    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", slots.progress);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putString("ActiveRecipe", slots.activeRecipe);
        tag.putInt("RotationSteps", slots.rotationSteps);
        tag.store("Ingredient", ItemStack.OPTIONAL_CODEC, slots.input);
        tag.store("Catalyst", ItemStack.OPTIONAL_CODEC, slots.catalyst);
        tag.store("Output", ItemStack.OPTIONAL_CODEC, slots.output);
    }

    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        slots.cancelled = tag.getBooleanOr("ProcessCancelled", false);
        slots.activeRecipe = tag.getStringOr("ActiveRecipe", "");
        slots.progress = Math.max(0, tag.getIntOr("Progress", 0));
        slots.rotationSteps = tag.getIntOr("RotationSteps", slots.progress);
        slots.input = tag.read("Ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.catalyst = tag.read("Catalyst", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.output = tag.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Block.popResource(level, pos, automation.drop(slots.input, ((ManualStation) state.getBlock()).name()));
            Block.popResource(level, pos, automation.drop(slots.catalyst, ((ManualStation) state.getBlock()).name()));
            Block.popResource(level, pos, automation.drop(slots.output, ((ManualStation) state.getBlock()).name()));
        }
        super.preRemoveSideEffects(pos, state);
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() ? null : ((ManualStation) getBlockState().getBlock()).name(), this::inventoryChanged,
            (source, limit) -> HotItems.departure(level, worldPosition, source, limit));
    final StationItems.Journal journal = new StationItems.Journal(automation);

    void coolWheel() {
        if (!HotItems.hasHeat(slots.input) && !HotItems.hasHeat(slots.catalyst) && !HotItems.hasHeat(slots.output)) return;
        long now = level.getGameTime();
        slots.coolWheel(stack -> cool(stack, now, ItemStack::getMaxStackSize));
        visualChanged();
    }
}
