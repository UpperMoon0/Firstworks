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
        @Override ManualRecipe recipe(String station, String item) {
            return ProcessRecipe.select(level, station, item, 64);
        }
        @Override ManualRecipe offered(String station, ItemStack stack) {
            return ProcessRecipe.select(level, station, id(stack), limit(stack), null, 0, stack, null);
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
        int capacity(ItemStack stack) { return ProcessRecipe.capacity(level, id(stack)); }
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
        @Override int batchLimit(String key) { return ProcessRecipe.batchLimit(level, key); }
        @Override ManualRecipe castingRecipe(ItemStack stack) {
            return ProcessRecipe.select(level, "crucible_furnace", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold);
        }
        @Override ManualRecipe anvilRecipe(ItemStack stack) {
            return ProcessRecipe.select(level, "stone_anvil", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold);
        }
        @Override boolean matchesProgress(ItemStack stack, ManualRecipe recipe) {
            if (!super.matchesProgress(stack, recipe)) return false;
            CompoundNBT tag = stack.getTag();
            return tag != null && signature(recipe).equals(tag.getString("FirstworksForge"));
        }
        @Override long gameTime() { return level.getGameTime(); }
        @Override int window(ItemStack stack) { return HotItems.capacity(stack); }
        @Override void eraseHeat(ItemStack stack) {
            if (HotItems.hasHeat(stack)) HotItems.clear(stack);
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

    private int presses;

    void press() {
        presses = presses == Integer.MAX_VALUE ? 1 : presses + 1;
        visualChanged();
    }

    boolean blow(PlayerEntity player) {
        boolean creative = player.isCreative();
        if (!creative && player.getFoodData().getFoodLevel() < PortSettings.active.bellowsFoodCost) return false;
        if (!slots.blow(level.getGameTime())) return false;
        if (!creative) {
            int food = player.getFoodData().getFoodLevel() - PortSettings.active.bellowsFoodCost;
            player.getFoodData().setFoodLevel(food);
            player.getFoodData().setSaturation(Math.min(food, player.getFoodData().getSaturationLevel()));
        }
        inventoryChanged();
        return true;
    }

    private static void feedback(PlayerEntity player, net.minecraft.util.text.ITextComponent message) {
        player.displayClientMessage(message, true);
    }

    private void guide(PlayerEntity player, String action, boolean hammer, long now) {
        feedback(player, slots.anvilHint(action, hammer, now, Treatments.locked(slots.input),
                recipe -> HotItems.readout(slots.input, recipe, slots.heat(slots.input, now)).seconds,
                (key, args) -> new net.minecraft.util.text.TranslationTextComponent(key, args)));
    }

    void interact(PlayerEntity player, HeatInventory.Station station, String action) {
        ItemStack held = player.getMainHandItem();
        ItemStack off = player.getOffhandItem();
        boolean creative = player.isCreative();
        long now = level.getGameTime();
        boolean anvil = station == HeatInventory.Station.STONE_ANVIL;
        boolean hammer = anvil && (WorkshopItems.tagged(held, "hammers") || WorkshopItems.tagged(off, "hammers"));
        if (hammer && (!"none".equals(action) || WorkshopItems.tagged(held, "hammers"))) {
            if ("none".equals(action) || !slots.strike(action, now)) {
                guide(player, action, true, now);
                return;
            }
            wear(WorkshopItems.tagged(held, "hammers") ? held : off, player);
        } else if (held.isEmpty()) {
            ItemStack next = slots.next();
            if (next.isEmpty()) return;
            boolean hot = !creative && slots.heat(next, now) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
            if (hot && !HotItems.protectedByEquipment(player)) {
                feedback(player, new net.minecraft.util.text.TranslationTextComponent("hint.firstworks.heat_protection"));
                return;
            }
            Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(level, stack);
            give.accept(slots.take());
            if (hot) HotItems.wear(player);
        } else if (WorkshopItems.igniter(held)) {
            if (!slots.ignite()) return;
            if (held.isDamageableItem()) wear(held, player);
            else if (!creative) held.shrink(1);
        } else if (!slots.insert(station, held, creative, player.isShiftKeyDown())) {
            if (anvil) guide(player, action, hammer, now);
            return;
        }
        if (anvil && (!slots.input.isEmpty() || !slots.output.isEmpty())) guide(player, action, hammer, now);
        inventoryChanged();
    }

    private ItemStack cool(ItemStack stack, long now, java.util.function.ToIntFunction<ItemStack> limit) {
        if (!HotItems.hasHeat(stack)) return stack;
        double degrees = slots.heat(stack, now);
        ItemStack updated = Treatments.observe(level, stack, CoolingProfiles.active.medium(CoolingProfiles.AIR),
                degrees, degrees, limit);
        if (degrees <= 20) HotItems.clear(updated);
        if (updated != stack || degrees <= 20) setChanged();
        return updated;
    }

    void advance() {
        HeatInventory.Station station = HeatStation.kind(getBlockState());
        if (station == null) return;
        long now = level.getGameTime();
        if (slots.burn > 0 || slots.boost > 0 || slots.temperature > 20) {
            slots.tick(station, now);
            setChanged();
        }
        if (!(station == HeatInventory.Station.KILN && slots.burn > 0))
            slots.input = cool(slots.input, now, result -> {
                if (station == HeatInventory.Station.KILN) return slots.worked(result) > 0 ? result.getCount() : 1;
                if (station == HeatInventory.Station.STONE_ANVIL) {
                    int batch = slots.batchLimit(slots.id(result));
                    if (batch > 0) return batch;
                }
                return result.getMaxStackSize();
            });
        slots.mold = cool(slots.mold, now, result -> station == HeatInventory.Station.CRUCIBLE_FURNACE
                ? 1 : result.getMaxStackSize());
        slots.fuel = cool(slots.fuel, now, ItemStack::getMaxStackSize);
        slots.output = cool(slots.output, now, ItemStack::getMaxStackSize);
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
        tag.putInt("burn", slots.burn);
        tag.putInt("boost", slots.boost);
        tag.putDouble("temperature", slots.temperature);
        tag.putLong("lastBlow", slots.lastBlow);
        tag.put("Ingredient", slots.input.save(new CompoundNBT()));
        tag.put("Output", slots.output.save(new CompoundNBT()));
        tag.put("Fuel", slots.fuel.save(new CompoundNBT()));
        tag.put("Mold", slots.mold.save(new CompoundNBT()));
        return tag;
    }

    @Override public void load(BlockState state, CompoundNBT tag) {
        super.load(state, tag);
        slots.progress = Math.max(0, tag.getInt("progress"));
        slots.burn = Math.max(0, tag.getInt("burn"));
        slots.boost = Math.max(0, tag.getInt("boost"));
        slots.temperature = Math.max(20, Math.min(1150, tag.getDouble("temperature")));
        slots.lastBlow = tag.getLong("lastBlow");
        slots.input = ItemStack.of(tag.getCompound("Ingredient"));
        slots.output = ItemStack.of(tag.getCompound("Output"));
        slots.fuel = ItemStack.of(tag.getCompound("Fuel"));
        slots.mold = ItemStack.of(tag.getCompound("Mold"));
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> level == null || isRemoved() || HeatStation.kind(getBlockState()) == null ? null : HeatStation.kind(getBlockState()).name().toLowerCase(java.util.Locale.ROOT), this::inventoryChanged);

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
