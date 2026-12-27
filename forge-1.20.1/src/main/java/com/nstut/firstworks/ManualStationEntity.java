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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.registries.ForgeRegistries;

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
        String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameTags(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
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
        if (slots.interactAmountChecked(station, held, player.isCreative(), (player.isShiftKeyDown() || collectCarried), action, time, stack -> {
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

    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Progress", slots.progress);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putString("ActiveRecipe", slots.activeRecipe);
        tag.putInt("RotationSteps", slots.rotationSteps);
        tag.put("Ingredient", slots.input.save(new CompoundTag()));
        tag.put("Catalyst", slots.catalyst.save(new CompoundTag()));
        tag.put("Output", slots.output.save(new CompoundTag()));
    }

    @Override public void load(CompoundTag tag) {
        super.load(tag);
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.progress = Math.max(0, tag.getInt("Progress"));
        slots.rotationSteps = tag.contains("RotationSteps") ? tag.getInt("RotationSteps") : slots.progress;
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.catalyst = ItemStack.of(tag.getCompound("Catalyst"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() ? null : ((ManualStation) getBlockState().getBlock()).name(), this::inventoryChanged,
            (source, limit) -> HotItems.departure(level, worldPosition, source, limit));

    private final java.util.Map<Direction, LazyOptional<StationItems>> handlers = new java.util.HashMap<>();

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER && !isRemoved())
            return handlers.computeIfAbsent(side, face -> LazyOptional.of(() -> new StationItems(automation, face))).cast();
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        handlers.values().forEach(LazyOptional::invalidate);
        handlers.clear();
    }

    void coolWheel() {
        if (!HotItems.hasHeat(slots.input) && !HotItems.hasHeat(slots.catalyst) && !HotItems.hasHeat(slots.output)) return;
        long now = level.getGameTime();
        slots.coolWheel(stack -> cool(stack, now, ItemStack::getMaxStackSize));
        visualChanged();
    }
}
