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

public final class HeatStationEntity extends VisibleStation implements ITickable {
    @Override StationView snapshot() {
        if (world == null || !(world.getBlockState(pos).getBlock() instanceof HeatStation)) return StationView.EMPTY;
        HeatInventory.Station kind = HeatStation.kind(world.getBlockState(pos));
        if (kind == null) return new StationView("bellows", "", presses, 1, 0);
        return StationView.thermal(kind, slots, world.getTotalWorldTime());
    }

    final HeatInventory<ItemStack> slots = new HeatInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(world, pos, cue, input);
        }
        @Override ManualRecipe recipe(String station, String item) {
            return LegacyProcesses.active.select(station, item, 64);
        }
        @Override ManualRecipe offered(String station, ItemStack stack) {
            return LegacyProcesses.active.select(station, id(stack), limit(stack), null, 0, stack, null);
        }
        @Override ManualRecipe smallest(String station, ItemStack stack) {
            return LegacyProcesses.active.select(station, id(stack), limit(stack), null, 0, stack, null, true);
        }
        @Override boolean prefersMold(ItemStack held) {
            return LegacyProcesses.active.prefersCatalyst("crucible_furnace", input, held, count(mold));
        }
        @Override boolean offeredCatalyst(String station, ItemStack stack) {
            return LegacyProcesses.active.catalyst(station, id(stack), stack);
        }
        @Override boolean catalyst(String station, String item) { return LegacyProcesses.active.catalyst(station, item); }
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
        String id(ItemStack stack) { return stack.getItem().getRegistryName().toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
        int duration(ItemStack stack) { return net.minecraft.tileentity.TileEntityFurnace.getItemBurnTime(stack); }
        ItemStack remainder(ItemStack stack) { return stack.getItem().getContainerItem(stack); }
        void drop(ItemStack stack) { net.minecraft.block.Block.spawnAsEntity(world, pos, stack); }
        int maximum(ItemStack stack) { return HotItems.maximum(stack); }
        void copyHeat(ItemStack source, ItemStack target, long now) {
            if (heat(source, now) > 20)
                HotItems.heat(target, heat(source, now), now, maximum(source), HotItems.capacity(source));
        }
        double heat(ItemStack stack, long now) { return HotItems.heat(stack, now); }
        int capacity(ItemStack stack) { return LegacyProcesses.active.capacity(stack); }
        void heat(ItemStack stack, double value, long now) {
            int window = capacity(stack);
            if (window <= 0 || Treatments.locked(stack)) return;
            Treatments.reset(stack);
            HotItems.heat(stack, value, now, PortSettings.active.maximum(id(stack)), window);
        }
        int worked(ItemStack stack) {
            NBTTagCompound tag = stack.getTagCompound();
            return tag == null ? 0 : tag.getInteger("FirstworksWorked");
        }
        @Override int batchLimit(ItemStack stack) { return LegacyProcesses.active.batchLimit(stack); }
        @Override boolean matchesCondition(ItemStack stack, ProcessIngredient condition) {
            return StackPatch.matches(stack, condition);
        }
        @Override ManualRecipe castingRecipe(ItemStack stack) {
            return LegacyProcesses.active.select("crucible_furnace", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold);
        }
        @Override ManualRecipe previewForge(ItemStack stack) { return LegacyProcesses.active.previewForge(stack); }
        @Override ManualRecipe anvilRecipe(ItemStack stack, String action) {
            return LegacyProcesses.active.select("stone_anvil", id(stack), count(stack),
                    mold.isEmpty() ? "" : id(mold), count(mold), stack, mold, false, action);
        }
        @Override boolean matchesProgress(ItemStack stack, ManualRecipe recipe) {
            if (!super.matchesProgress(stack, recipe)) return false;
            NBTTagCompound tag = stack.getTagCompound();
            return tag != null && signature(recipe).equals(tag.getString("FirstworksForge"));
        }
        @Override long gameTime() { return world.getTotalWorldTime(); }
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
            if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
            NBTTagCompound tag = stack.getTagCompound();
            tag.setInteger("FirstworksWorked", steps);
            tag.setString("FirstworksForge", signature(recipe));
        }
    };

    private void wear(ItemStack stack, EntityPlayer player) {
        if (!player.isCreative()) stack.damageItem(1, player);
    }

    { slots.air.changed = this::markDirty; }
    private int presses;

    void press() {
        StationEffects.play(world, pos, StationCue.BELLOWS, ItemStack.EMPTY);
        presses = presses == Integer.MAX_VALUE ? 1 : presses + 1;
        visualChanged();
    }

    boolean blow(EntityPlayer player, net.minecraft.util.math.BlockPos target) {
        boolean creative = player.isCreative();
        if (!creative && player.getFoodStats().getFoodLevel() < PortSettings.active.bellowsFoodCost) return false;
        Airflow.Grid grid = TuyereBlock.network(world, target);
        PortSettings settings = PortSettings.active;
        if (grid.pipes.isEmpty() && grid.sinks.isEmpty() && !AirPort.external(world, target,
                world.getBlockState(pos).getValue(HeatStation.FACING).getOpposite())) return false;
        if (!grid.pump(slots.air, world.getTotalWorldTime(), settings.bellowsCooldownTicks, settings.bellowsProduction,
                settings.bellowsCapacity, settings.airPipeCapacity, settings.smelterAirCapacity)) return false;
        if (!creative) {
            int food = player.getFoodStats().getFoodLevel() - PortSettings.active.bellowsFoodCost;
            player.getFoodStats().setFoodLevel(food);
            player.getFoodStats().setFoodSaturationLevel(Math.min(food, player.getFoodStats().getSaturationLevel()));
        }
        inventoryChanged();
        return true;
    }

    static void feedback(EntityPlayer player, net.minecraft.util.text.ITextComponent message) {
        player.sendStatusMessage(message, true);
    }

    private void guide(EntityPlayer player, String action, boolean hammer, long now) {
        feedback(player, slots.anvilHint(action, hammer, now, Treatments.locked(slots.input),
                recipe -> HotItems.readout(slots.input, recipe, slots.heat(slots.input, now)).seconds,
                (key, args) -> new net.minecraft.util.text.TextComponentTranslation(key, args)));
    }

    private void ignite(EntityPlayer player, ItemStack held) {
        if (!slots.ignite()) return;
        if (held.isItemStackDamageable()) wear(held, player);
        else if (!player.isCreative()) held.shrink(1);
        inventoryChanged();
    }

    void interact(EntityPlayer player, HeatInventory.Station station, String action) {
        ItemStack held = player.getHeldItemMainhand();
        ItemStack off = player.getHeldItemOffhand();
        // Use the clicked tongs first, even if an empty pair is available for pickup.
        boolean mainTongs = HotItems.tongs(held);
        ItemStack tool = mainTongs ? held : HotItems.equipped(player);
        if (!tool.isEmpty()) {
            ItemStack payload = HotItems.payload(tool);
            if (!payload.isEmpty() && (held.isEmpty() || held == tool)) {
                ItemStack offered = HotItems.departure(player.world, player.getPosition(), payload, result -> payload.getCount());
                HotItems.savePayload(tool, offered);
                if (HotItems.workpieceCount(offered) == offered.getCount()
                        && slots.insertCarried(station, offered, !HotItems.forgeSignature(offered).isEmpty())) {
                    HotItems.discharge(player, tool, offered);
                    inventoryChanged();
                } else HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.tongs.rejected"));
                return;
            }
            if (mainTongs && slots.next().isEmpty()) return;
        }
        boolean creative = player.isCreative();
        long now = world.getTotalWorldTime();
        boolean anvil = station == HeatInventory.Station.STONE_ANVIL;
        boolean hammer = !mainTongs && anvil && (WorkshopItems.tagged(held, "hammers") || WorkshopItems.tagged(off, "hammers"));
        if (hammer && (slots.output.isEmpty() || player.isSneaking())
                && (WorkshopItems.tagged(held, "hammers") || slots.useOffhandHammer(held))) {
            if (!slots.strike(action, now)) {
                if (slots.cancelled) inventoryChanged();
                guide(player, action, true, now);
                return;
            }
            wear(WorkshopItems.tagged(held, "hammers") ? held : off, player);
        } else {
            HeatInventory.Use use = mainTongs ? HeatInventory.Use.COLLECT
                    : slots.use(station, held, creative, player.isSneaking(),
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
                Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(world, stack);
                if (!HotItems.collect(player, slots, next, result -> slots.sourceLimit(station, next, result), give)) return;
                slots.take();
            }
        }
        if (anvil && (!slots.input.isEmpty() || !slots.output.isEmpty())) guide(player, action, hammer, now);
        inventoryChanged();
    }

    void advance() {
        HeatInventory.Station station = HeatStation.kind(world.getBlockState(pos));
        if (station == null) return;
        long now = world.getTotalWorldTime();
        // Resolve a treatment that became due in storage before reheating clears its state.
        if (station != HeatInventory.Station.KILN || slots.burn <= 0
                || HotItems.hasHeat(slots.input) && Treatments.coolBeforeHeating(slots.input, slots.heat(slots.input, now)))
            slots.input = cool(slots.input, now, result -> slots.sourceLimit(station, slots.input, result));
        slots.mold = cool(slots.mold, now, result -> slots.sourceLimit(station, slots.mold, result));
        slots.fuel = cool(slots.fuel, now, ItemStack::getMaxStackSize);
        slots.output = cool(slots.output, now, ItemStack::getMaxStackSize);
        if (slots.burn > 0 || slots.temperature > 20) {
            if (station == HeatInventory.Station.CRUCIBLE_FURNACE && slots.burn > 0)
                TuyereBlock.supply(world, pos, slots.air);
            slots.tick(station, now);
            markDirty();
        }
        visualChanged();
        int light = slots.light(station, now);
        int step = light == 0 ? 0 : Math.min(3, (light + 3) / 4);
        if (step != world.getBlockState(pos).getValue(HeatStation.LIGHT))
            world.setBlockState(pos, world.getBlockState(pos).withProperty(HeatStation.LIGHT, step), 2);
    }

    @Override public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
            net.minecraft.block.state.IBlockState oldState, net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public void update() {
        if (!world.isRemote) advance();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("progress", slots.progress);
        tag.setString("ActiveRecipe", slots.activeRecipe);
        tag.setBoolean("ProcessCancelled", slots.cancelled);
        tag.setInteger("burn", slots.burn);
        tag.setInteger("Air", slots.air.amount);
        tag.setInteger("AirFraction", slots.air.fraction);
        tag.setDouble("temperature", slots.temperature);
        tag.setLong("LastForgeTick", slots.lastStrike);
        tag.setLong("lastBlow", slots.air.lastPump);
        tag.setTag("Ingredient", slots.input.writeToNBT(new NBTTagCompound()));
        tag.setTag("Output", slots.output.writeToNBT(new NBTTagCompound()));
        tag.setTag("Fuel", slots.fuel.writeToNBT(new NBTTagCompound()));
        tag.setTag("Mold", slots.mold.writeToNBT(new NBTTagCompound()));
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.progress = Math.max(0, tag.getInteger("progress"));
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.burn = Math.max(0, tag.getInteger("burn"));
        slots.air.restore(tag.getInteger("Air"), tag.getInteger("AirFraction"),
                Math.max(PortSettings.active.smelterAirCapacity, PortSettings.active.bellowsCapacity));
        slots.temperature = HeatInventory.restoredTemperature(tag.getDouble("temperature"));
        slots.lastStrike = tag.hasKey("LastForgeTick") ? tag.getLong("LastForgeTick") : Long.MIN_VALUE;
        slots.air.lastPump = tag.getLong("lastBlow");
        slots.input = new ItemStack(tag.getCompoundTag("Ingredient"));
        slots.output = new ItemStack(tag.getCompoundTag("Output"));
        slots.fuel = new ItemStack(tag.getCompoundTag("Fuel"));
        slots.mold = new ItemStack(tag.getCompoundTag("Mold"));
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> world == null || isInvalid() || HeatStation.kind(world.getBlockState(pos)) == null ? null : HeatStation.kind(world.getBlockState(pos)).name().toLowerCase(java.util.Locale.ROOT), this::inventoryChanged,
            (source, limit) -> HotItems.departure(world, pos, source, limit));

    @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> cap, net.minecraft.util.EnumFacing side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return port(side) != null;
        return cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(cap, side);
    }

    @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.util.EnumFacing side) {
        if (cap == net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY && port(side) != null) return net.minecraftforge.fluids.capability.CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(port(side));
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY)
            return net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new StationItems(automation, side));
        return super.getCapability(cap, side);
    }
    AirPort port(net.minecraft.util.EnumFacing side) {
        if (!PortSettings.active.enableAirAutomation) return null;
        if (world == null) return null;
        HeatInventory.Station kind = HeatStation.kind(world.getBlockState(pos));
        boolean source = kind == null;
        if (!source && kind != HeatInventory.Station.CRUCIBLE_FURNACE) return null;
        if (source && side != null && side != world.getBlockState(pos).getValue(HeatStation.FACING)) return null;
        return new AirPort(new Airflow.Port(!source, source, source ? PortSettings.active.bellowsCapacity
                : PortSettings.active.smelterAirCapacity, () -> !isInvalid()
                ? java.util.Collections.singletonList(slots.air) : java.util.Collections.emptyList()));
    }
}
