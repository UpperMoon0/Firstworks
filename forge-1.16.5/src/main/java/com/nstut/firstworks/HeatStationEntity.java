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

public final class HeatStationEntity extends VisibleStation implements ITickableTileEntity {
    @Override StationView snapshot() {
        if (level == null || !(getBlockState().getBlock() instanceof HeatStation)) return StationView.EMPTY;
        HeatInventory.Station kind = HeatStation.kind(getBlockState());
        if (kind == null) return new StationView("bellows", "", presses, 1, 0);
        return StationView.thermal(kind, slots, level.getGameTime());
    }

    public HeatStationEntity() {
        super(HeatStation.TYPE.get());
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
        String id(ItemStack stack) { return ForgeRegistries.ITEMS.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSame(a, b) && ItemStack.tagMatches(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
        int duration(ItemStack stack) { return net.minecraftforge.common.ForgeHooks.getBurnTime(stack, net.minecraft.item.crafting.IRecipeType.SMELTING); }
        ItemStack remainder(ItemStack stack) { return stack.getContainerItem(); }
        void drop(ItemStack stack) { net.minecraft.block.Block.popResource(level, worldPosition, stack); }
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
            CompoundNBT tag = stack.getTag();
            return tag == null ? 0 : tag.getInt("FirstworksWorked");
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
            CompoundNBT tag = stack.getTag();
            return tag != null && signature(recipe).equals(tag.getString("FirstworksForge"));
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
            CompoundNBT tag = stack.getOrCreateTag();
            tag.putInt("FirstworksWorked", steps);
            tag.putString("FirstworksForge", signature(recipe));
        }
    };

    private void wear(ItemStack stack, PlayerEntity player) {
        if (!player.isCreative()) stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(stack == player.getOffhandItem() ? net.minecraft.util.Hand.OFF_HAND : net.minecraft.util.Hand.MAIN_HAND));
    }

    { slots.air.changed = this::setChanged; }
    private int presses;

    void press() {
        StationEffects.play(level, worldPosition, StationCue.BELLOWS, ItemStack.EMPTY);
        presses = presses == Integer.MAX_VALUE ? 1 : presses + 1;
        visualChanged();
    }

    boolean blow(PlayerEntity player, net.minecraft.util.math.BlockPos target) {
        boolean creative = player.isCreative();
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

    static void feedback(PlayerEntity player, net.minecraft.util.text.ITextComponent message) {
        player.displayClientMessage(message, true);
    }

    private void guide(PlayerEntity player, String action, boolean hammer, long now) {
        feedback(player, slots.anvilHint(action, hammer, now, Treatments.locked(slots.input),
                recipe -> HotItems.readout(slots.input, recipe, slots.heat(slots.input, now)).seconds,
                (key, args) -> new net.minecraft.util.text.TranslationTextComponent(key, args)));
    }

    private void ignite(PlayerEntity player, ItemStack held) {
        if (!slots.ignite()) return;
        if (held.isDamageableItem()) wear(held, player);
        else if (!player.isCreative()) held.shrink(1);
        inventoryChanged();
    }

    void interact(PlayerEntity player, HeatInventory.Station station, String action) {
        ItemStack held = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        // Use the clicked tongs first, even if an empty pair is available for pickup.
        boolean mainTongs = HotItems.tongs(held);
        ItemStack tool = mainTongs ? held : HotItems.equipped(player);
        if (!tool.isEmpty()) {
            ItemStack payload = HotItems.payload(tool);
            if (!payload.isEmpty() && (held.isEmpty() || held == tool)) {
                ItemStack offered = HotItems.departure(player.level, player.blockPosition(), payload, result -> payload.getCount());
                HotItems.savePayload(tool, offered);
                if (HotItems.workpieceCount(offered) == offered.getCount()
                        && slots.insertCarried(station, offered, !HotItems.forgeSignature(offered).isEmpty())) {
                    HotItems.discharge(player, tool, offered);
                    inventoryChanged();
                } else HeatStationEntity.feedback(player, new net.minecraft.util.text.TranslationTextComponent("hint.firstworks.tongs.rejected"));
                return;
            }
            if (mainTongs && slots.next().isEmpty()) return;
        }
        boolean creative = player.isCreative();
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
                Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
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

    @Override public void tick() {
        if (level != null && !level.isClientSide()) advance();
    }

    @Override public CompoundNBT save(CompoundNBT tag) {
        super.save(tag);
        tag.putInt("progress", slots.progress);
        tag.putString("ActiveRecipe", slots.activeRecipe);
        tag.putBoolean("ProcessCancelled", slots.cancelled);
        tag.putInt("burn", slots.burn);
        tag.putInt("Air", slots.air.amount);
        tag.putInt("AirFraction", slots.air.fraction);
        tag.putDouble("temperature", slots.temperature);
        tag.putLong("LastForgeTick", slots.lastStrike);
        tag.putLong("lastBlow", slots.air.lastPump);
        tag.put("Ingredient", slots.input.save(new CompoundNBT()));
        tag.put("Output", slots.output.save(new CompoundNBT()));
        tag.put("Fuel", slots.fuel.save(new CompoundNBT()));
        tag.put("Mold", slots.mold.save(new CompoundNBT()));
        return tag;
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.progress = Math.max(0, tag.getInt("progress"));
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.burn = Math.max(0, tag.getInt("burn"));
        slots.air.restore(tag.getInt("Air"), tag.getInt("AirFraction"),
                Math.max(PortSettings.active.smelterAirCapacity, PortSettings.active.bellowsCapacity));
        slots.temperature = HeatInventory.restoredTemperature(tag.getDouble("temperature"));
        slots.lastStrike = tag.contains("LastForgeTick") ? tag.getLong("LastForgeTick") : Long.MIN_VALUE;
        slots.air.lastPump = tag.getLong("lastBlow");
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
        slots.fuel = ItemStack.of(tag.getCompound("Fuel"));
        slots.mold = ItemStack.of(tag.getCompound("Mold"));
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() || HeatStation.kind(getBlockState()) == null ? null : HeatStation.kind(getBlockState()).name().toLowerCase(java.util.Locale.ROOT), this::inventoryChanged,
            (source, limit) -> HotItems.departure(level, worldPosition, source, limit));

    private final java.util.Map<Direction, LazyOptional<StationItems>> handlers = new java.util.HashMap<>();

    @Override public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && !isRemoved()) {
            AirPort handler = port(side);
            if (handler == null) return LazyOptional.empty();
            if (!airHandler.isPresent()) airHandler = LazyOptional.of(() -> handler);
            return airHandler.cast();
        }
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY && !isRemoved())
            return handlers.computeIfAbsent(side, face -> LazyOptional.of(() -> new StationItems(automation, face))).cast();
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() {
        super.invalidateCaps();
        handlers.values().forEach(LazyOptional::invalidate);
        airHandler.invalidate();
        airHandler = LazyOptional.empty();
        handlers.clear();
    }
    AirPort port(net.minecraft.util.Direction side) {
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
    private LazyOptional<AirPort> airHandler = LazyOptional.empty();
}
