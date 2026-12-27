package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class HeatStationEntity extends VisibleStation {
    @Override StationView snapshot() {
        if (level == null || !(getBlockState().getBlock() instanceof HeatStation)) return StationView.EMPTY;
        HeatInventory.Station kind = HeatStation.kind(getBlockState());
        if (kind == null) return new StationView("bellows", "", presses, 1, 0);
        return StationView.thermal(kind, slots, level.getGameTime());
    }

    public HeatStationEntity(BlockPos pos, BlockState state) {
        super(HeatStation.TYPE.get(), pos, state);
    }

    final HeatInventory<ItemStack> slots = new HeatInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(level, worldPosition, cue, input);
        }
        @Override ManualRecipe recipe(String station, String item) {
            return ProcessRecipe.select(level, station, item, 64);
        }
        @Override ManualRecipe offered(String station, ItemStack stack) {
            return ProcessRecipe.select(level, station, id(stack), limit(stack), null, 0, stack, null);
        }
        @Override ManualRecipe smallest(String station, ItemStack stack) {
            return ProcessRecipe.select(level, station, id(stack), limit(stack), null, 0, stack, null, true);
        }
        @Override boolean prefersMold(ItemStack held) {
            return ProcessRecipe.prefersCatalyst(level, "crucible_furnace", input, held, count(mold));
        }
        @Override boolean offeredCatalyst(String station, ItemStack stack) {
            return ProcessRecipe.catalyst(level, station, id(stack), stack);
        }
        @Override boolean catalyst(String station, String item) { return ProcessRecipe.catalyst(level, station, item); }
        @Override boolean event(String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
            return ScriptHooks.fire(HeatStationEntity.this, action, start, id, input, result, catalyst);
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
        int duration(ItemStack stack) { return stack.getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING, level.fuelValues()); }
        ItemStack remainder(ItemStack stack) { return stack.getItem().getCraftingRemainder() == null ? ItemStack.EMPTY : stack.getItem().getCraftingRemainder().create(); }
        void drop(ItemStack stack) { Block.popResource(level, worldPosition, stack); }
        int maximum(ItemStack stack) { return HotItems.maximum(stack); }
        void copyHeat(ItemStack source, ItemStack target, long now) {
            if (heat(source, now) > 20)
                HotItems.heat(target, heat(source, now), now, maximum(source), HotItems.capacity(source));
        }
        double heat(ItemStack stack, long now) { return HotItems.heat(stack, now); }
        int capacity(ItemStack stack) { return ProcessRecipe.capacity(level, stack); }
        void heat(ItemStack stack, double value, long now) {
            int window = capacity(stack);
            if (window <= 0 || Treatments.locked(stack)) return;
            Treatments.reset(stack);
            HotItems.heat(stack, value, now, PortSettings.active.maximum(id(stack)), window);
        }
        int worked(ItemStack stack) {
            CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            return tag == null ? 0 : tag.getIntOr("FirstworksWorked", 0);
        }
        @Override int batchLimit(ItemStack stack) { return ProcessRecipe.batchLimit(level, stack); }
        @Override boolean matchesCondition(ItemStack stack, ProcessIngredient condition) {
            return StackPatch.matches(stack, condition);
        }
        @Override ManualRecipe castingRecipe(ItemStack stack) {
            return ProcessRecipe.select(level, "crucible_furnace", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold);
        }
        @Override ManualRecipe previewForge(ItemStack stack) { return ProcessRecipe.previewForge(level, stack); }
        @Override ManualRecipe anvilRecipe(ItemStack stack, String action) {
            return ProcessRecipe.select(level, "stone_anvil", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold, false, action);
        }
        @Override boolean matchesProgress(ItemStack stack, ManualRecipe recipe) {
            if (!super.matchesProgress(stack, recipe)) return false;
            CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
            return tag != null && signature(recipe).equals(tag.getStringOr("FirstworksForge", ""));
        }
        @Override long gameTime() { return level.getGameTime(); }
        @Override int window(ItemStack stack) { return HotItems.capacity(stack); }
        @Override boolean pendingTreatment(ItemStack stack) { return Treatments.keepForMerge(stack, true); }
        @Override void eraseHeat(ItemStack stack, boolean cold) {
            HotItems.prepareMerge(stack, cold);
        }
        @Override void combinedHeat(ItemStack stack, double degrees, int window) {
            HotItems.heat(stack, degrees, gameTime(), PortSettings.active.maximum(id(stack)), window);
        }
        @Override
        void remember(ItemStack stack, ManualRecipe recipe, int steps) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.putInt("FirstworksWorked", steps);
                tag.putString("FirstworksForge", signature(recipe));
                tag.putInt("FirstworksBatch", recipe.required);
            });
        }
    };

    private void wear(ItemStack stack, Player player) {
        if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(1, player, stack == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    { slots.air.changed = this::setChanged; }
    private int presses;

    void press() {
        StationEffects.play(level, worldPosition, StationCue.BELLOWS, ItemStack.EMPTY);
        presses = presses == Integer.MAX_VALUE ? 1 : presses + 1;
        visualChanged();
    }

    boolean blow(Player player, net.minecraft.core.BlockPos target) {
        boolean creative = player.hasInfiniteMaterials();
        if (!creative && player.getFoodData().getFoodLevel() < PortSettings.active.bellowsFoodCost) return false;
        Airflow.Grid grid = TuyereBlock.network(level, target);
        PortSettings settings = PortSettings.active;
        if (grid.pipes.isEmpty() && grid.sinks.isEmpty() && !AirPort.external(level, target,
                level.getBlockState(worldPosition).getValue(HeatStation.FACING).getOpposite())) return false;
        if (!grid.pump(slots.air, level.getGameTime(), settings.bellowsCooldownTicks, settings.bellowsProduction,
                settings.bellowsCapacity, settings.airPipeCapacity, settings.smelterAirCapacity)) return false;
        if (!creative) {
            int food = player.getFoodData().getFoodLevel() - PortSettings.active.bellowsFoodCost;
            player.getFoodData().setFoodLevel(food);
            player.getFoodData().setSaturation(Math.min(food, player.getFoodData().getSaturationLevel()));
        }
        inventoryChanged();
        return true;
    }

    static void feedback(Player player, net.minecraft.network.chat.Component message) {
        if (player instanceof net.minecraft.server.level.ServerPlayer server) server.sendOverlayMessage(message);
    }

    private void guide(Player player, String action, boolean hammer, long now) {
        feedback(player, slots.anvilHint(action, hammer, now, Treatments.locked(slots.input),
                recipe -> HotItems.readout(slots.input, recipe, slots.heat(slots.input, now)).seconds,
                (key, args) -> net.minecraft.network.chat.Component.translatable(key, args)));
    }

    private void ignite(Player player, ItemStack held) {
        if (!slots.ignite()) return;
        if (held.isDamageableItem()) wear(held, player);
        else if (!player.hasInfiniteMaterials()) held.shrink(1);
        inventoryChanged();
    }

    void interact(Player player, HeatInventory.Station station, String action) {
        ItemStack held = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        // Use the clicked tongs first, even if an empty pair is available for pickup.
        boolean mainTongs = HotItems.tongs(held);
        ItemStack tool = mainTongs ? held : HotItems.equipped(player);
        if (!tool.isEmpty()) {
            ItemStack payload = HotItems.payload(tool);
            if (!payload.isEmpty() && (held.isEmpty() || held == tool)) {
                ItemStack offered = HotItems.departure(player.level(), player.blockPosition(), payload, result -> payload.getCount());
                HotItems.savePayload(tool, offered);
                if (HotItems.workpieceCount(offered) == offered.getCount()
                        && slots.insertCarried(station, offered, !HotItems.forgeSignature(offered).isEmpty())) {
                    HotItems.discharge(player, tool, offered);
                    inventoryChanged();
                } else HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.tongs.rejected"));
                return;
            }
            if (mainTongs && slots.next().isEmpty()) return;
        }
        boolean creative = player.hasInfiniteMaterials();
        long now = level.getGameTime();
        boolean anvil = station == HeatInventory.Station.STONE_ANVIL;
        boolean hammer = !mainTongs && anvil && (WorkshopItems.tagged(held, "hammers") || WorkshopItems.tagged(off, "hammers"));
        if (hammer && (slots.output.isEmpty() || player.isShiftKeyDown())
                && (WorkshopItems.tagged(held, "hammers") || slots.useOffhandHammer(held))) {
            if (!slots.strike(action, now)) {
                if (slots.cancelled) inventoryChanged();
                guide(player, action, true, now);
                return;
            }
            wear(WorkshopItems.tagged(held, "hammers") ? held : off, player);
        } else {
            HeatInventory.Use use = mainTongs ? HeatInventory.Use.COLLECT
                    : slots.use(station, held, creative, player.isShiftKeyDown(),
                            !anvil && WorkshopItems.igniter(held), !anvil && WorkshopItems.igniter(off));
            if (use == HeatInventory.Use.IGNITE_MAIN || use == HeatInventory.Use.IGNITE_OFF) {
                ignite(player, use == HeatInventory.Use.IGNITE_MAIN ? held : off);
                return;
            }
            if (use == HeatInventory.Use.PASS) {
                if (anvil && !held.isEmpty()) guide(player, action, hammer, now);
                return;
            }
            if (use == HeatInventory.Use.COLLECT) {
                ItemStack next = slots.next();
                if (!tool.isEmpty() && HotItems.hotForTongs(player, next)) {
                    int count = HotItems.capture(player,next);
                    if (count <= 0) return;
                    if (count == next.getCount()) slots.take();
                    else next.shrink(count);
                    inventoryChanged();
                    return;
                }
                Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
                if (!HotItems.collect(player, slots, next, result -> slots.sourceLimit(station, next, result), give)) return;
                slots.take();
            }
        }
        if (anvil && (!slots.input.isEmpty() || !slots.output.isEmpty())) guide(player, action, hammer, now);
        inventoryChanged();
    }

    void advance() {
        HeatInventory.Station station = HeatStation.kind(getBlockState());
        if (station == null) return;
        long now = level.getGameTime();
        // Resolve a treatment that became due in storage before reheating clears its state.
        if (station != HeatInventory.Station.KILN || slots.burn <= 0
                || HotItems.hasHeat(slots.input) && Treatments.coolBeforeHeating(slots.input, slots.heat(slots.input, now)))
            slots.input = cool(slots.input, now, result -> slots.sourceLimit(station, slots.input, result));
        slots.mold = cool(slots.mold, now, result -> slots.sourceLimit(station, slots.mold, result));
        slots.fuel = cool(slots.fuel, now, ItemStack::getMaxStackSize);
        slots.output = cool(slots.output, now, ItemStack::getMaxStackSize);
        if (slots.burn > 0 || slots.temperature > 20) {
            if (station == HeatInventory.Station.CRUCIBLE_FURNACE && slots.burn > 0)
                TuyereBlock.supply(level, worldPosition, slots.air);
            slots.tick(station, now);
            setChanged();
        }
        visualChanged();
        int light = slots.light(station, now);
        if (light != getBlockState().getValue(HeatStation.LIGHT))
            level.setBlock(worldPosition, getBlockState().setValue(HeatStation.LIGHT, light), 2);
    }

    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("progress", slots.progress);
        tag.putString("ActiveRecipe", slots.activeRecipe);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putInt("burn", slots.burn);
        tag.putInt("Air", slots.air.amount);
        tag.putInt("AirFraction", slots.air.fraction);
        tag.putDouble("temperature", slots.temperature);
        tag.putLong("LastForgeTick", slots.lastStrike);
        tag.putLong("lastBlow", slots.air.lastPump);
        tag.store("Ingredient", ItemStack.OPTIONAL_CODEC, slots.input);
        tag.store("Output", ItemStack.OPTIONAL_CODEC, slots.output);
        tag.store("Fuel", ItemStack.OPTIONAL_CODEC, slots.fuel);
        tag.store("Mold", ItemStack.OPTIONAL_CODEC, slots.mold);
    }

    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        slots.cancelled = tag.getBooleanOr("ProcessCancelled", false);
        slots.progress = Math.max(0, tag.getIntOr("progress", 0));
        slots.activeRecipe = tag.getStringOr("ActiveRecipe", "");
        slots.burn = Math.max(0, tag.getIntOr("burn", 0));
        slots.air.restore(tag.getIntOr("Air", 0), tag.getIntOr("AirFraction", 0),
                Math.max(PortSettings.active.smelterAirCapacity, PortSettings.active.bellowsCapacity));
        slots.temperature = HeatInventory.restoredTemperature(tag.getDoubleOr("temperature", 20));
        slots.lastStrike = tag.getLongOr("LastForgeTick", Long.MIN_VALUE);
        slots.air.lastPump = tag.getLongOr("lastBlow", Long.MIN_VALUE);
        slots.input = tag.read("Ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.output = tag.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.fuel = tag.read("Fuel", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.mold = tag.read("Mold", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Block.popResource(level, pos, automation.drop(slots.input, HeatStation.kind(state)));
            Block.popResource(level, pos, automation.drop(slots.output, HeatStation.kind(state)));
            Block.popResource(level, pos, automation.drop(slots.fuel, HeatStation.kind(state)));
            Block.popResource(level, pos, automation.drop(slots.mold, HeatStation.kind(state)));
        }
        super.preRemoveSideEffects(pos, state);
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() || HeatStation.kind(getBlockState()) == null ? null : HeatStation.kind(getBlockState()).name().toLowerCase(java.util.Locale.ROOT), this::inventoryChanged,
            (source, limit) -> HotItems.departure(level, worldPosition, source, limit));
    final StationItems.Journal journal = new StationItems.Journal(automation);
    AirPort port(net.minecraft.core.Direction side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        if (level == null) return null;
        HeatInventory.Station kind = HeatStation.kind(level.getBlockState(worldPosition));
        boolean source = kind == null;
        if (!source && kind != HeatInventory.Station.CRUCIBLE_FURNACE) return null;
        if (source && side != null && side != level.getBlockState(worldPosition).getValue(HeatStation.FACING)) return null;
        return new AirPort(new Airflow.Port(!source, source, source ? PortSettings.active.bellowsCapacity
                : PortSettings.active.smelterAirCapacity, () -> !isRemoved()
                ? java.util.Collections.singletonList(slots.air) : java.util.Collections.emptyList()));
    }
}
