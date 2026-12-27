package com.nstut.firstworks;

import java.util.function.Consumer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

public final class ManualStationEntity extends VisibleStation implements net.minecraft.util.ITickable {
    @Override StationView snapshot() {
        if (world == null || !(world.getBlockState(pos).getBlock() instanceof ManualStation)) return StationView.EMPTY;
        return StationView.manual(((ManualStation) world.getBlockState(pos).getBlock()).name(), slots);
    }

    final ManualInventory<ItemStack> slots = new ManualInventory<ItemStack>(ItemStack.EMPTY) {
        @Override void cue(StationCue cue) {
            StationEffects.play(world, pos, cue, input);
        }
        @Override ManualRecipe offered(String station, ItemStack stack) {
            return LegacyProcesses.active.select(station, id(stack), selectionLimit(station, stack), null, 0, stack, null);
        }
        @Override ManualRecipe smallest(String station, ItemStack stack) {
            return LegacyProcesses.active.select(station, id(stack), selectionLimit(station, stack), null, 0, stack, null, true);
        }
        @Override boolean prefersCatalyst(ItemStack held) {
            return LegacyProcesses.active.prefersCatalyst("pottery_wheel", input, held, count(catalyst));
        }
        @Override boolean offeredCatalyst(ItemStack stack) {
            return LegacyProcesses.active.catalyst("pottery_wheel", id(stack), stack);
        }
        @Override boolean acceptsCatalyst(String item) {
            return LegacyProcesses.active.catalyst("pottery_wheel", item);
        }
        @Override ManualRecipe active(String station, String item, int available) {
            return LegacyProcesses.active.select(station, item, available,
                    catalyst.isEmpty() ? "" : id(catalyst), count(catalyst), input, catalyst);
        }
        @Override ManualRecipe select(String station, String item, int count) {
            return LegacyProcesses.active.select(station, item, count);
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
        String id(ItemStack stack) {
            if (stack.getItem() == Items.COAL && stack.getMetadata() == 1) return "minecraft:charcoal";
            return stack.getItem().getRegistryName().toString();
        }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            if ("minecraft:bone_meal".equals(id)) return new ItemStack(Items.DYE, count, 15);
            return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    void interact(EntityPlayer player, ItemStack held, String station, ManualInventory.Action action, long time) {
        boolean collectCarried = false;
        if (station.equals("pottery_wheel")) {
            ItemStack tool = HotItems.tongs(held) ? held : HotItems.equipped(player);
            if (!tool.isEmpty() && (held.isEmpty() || held == tool)) {
                ItemStack payload = HotItems.payload(tool);
                if (!payload.isEmpty()) {
                    final int limit = HotItems.workpieceCount(payload);
                    ItemStack offered = HotItems.departure(player.world, player.getPosition(), payload, result -> limit);
                    HotItems.savePayload(tool, offered);
                    if (HotItems.forgeSignature(offered).isEmpty() && offered.getCount() == 1 && slots.insertCarriedWheel(offered)) {
                        HotItems.discharge(player, tool, offered);
                        inventoryChanged();
                    } else HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.tongs.rejected"));
                    return;
                }
                held = ItemStack.EMPTY;
                collectCarried = true;
            }
        }
        Consumer<ItemStack> give = stack -> player.inventory.placeItemBackInInventory(world, stack);
        if (slots.interactAmountChecked(station, held, player.isCreative(), (player.isSneaking() || collectCarried), action, time, stack -> {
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
            net.minecraft.util.text.ITextComponent hint = slots.mortarHint(action, (key, args) -> new net.minecraft.util.text.TextComponentTranslation(key, args));
            if (hint != null) HeatStationEntity.feedback(player, hint);
        }
    }

    @Override public boolean shouldRefresh(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos,
            net.minecraft.block.state.IBlockState oldState, net.minecraft.block.state.IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("Progress", slots.progress);
        tag.setBoolean("ProcessCancelled", slots.cancelled);
        tag.setString("ActiveRecipe", slots.activeRecipe);
        tag.setInteger("RotationSteps", slots.rotationSteps);
        tag.setTag("Ingredient", slots.input.writeToNBT(new NBTTagCompound()));
        tag.setTag("Catalyst", slots.catalyst.writeToNBT(new NBTTagCompound()));
        tag.setTag("Output", slots.output.writeToNBT(new NBTTagCompound()));
        return tag;
    }

    @Override public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        slots.cancelled = tag.getBoolean("ProcessCancelled");
        slots.activeRecipe = tag.getString("ActiveRecipe");
        slots.progress = Math.max(0, tag.getInteger("Progress"));
        slots.rotationSteps = tag.hasKey("RotationSteps") ? tag.getInteger("RotationSteps") : slots.progress;
        slots.input = new ItemStack(tag.getCompoundTag("Ingredient"));
        slots.catalyst = new ItemStack(tag.getCompoundTag("Catalyst"));
        slots.output = new ItemStack(tag.getCompoundTag("Output"));
    }

    final StationSlots<ItemStack> automation = new StationSlots<>(slots,
            () -> world == null || isInvalid() ? null : ((ManualStation) world.getBlockState(pos).getBlock()).name(), this::inventoryChanged,
            (source, limit) -> HotItems.departure(world, pos, source, limit));

    @Override public boolean hasCapability(net.minecraftforge.common.capabilities.Capability<?> cap, net.minecraft.util.EnumFacing side) {
        return cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(cap, side);
    }

    @Override public <T> T getCapability(net.minecraftforge.common.capabilities.Capability<T> cap, net.minecraft.util.EnumFacing side) {
        if (cap == net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY)
            return net.minecraftforge.items.CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new StationItems(automation, side));
        return super.getCapability(cap, side);
    }

    @Override public void update() {
        if (world != null && !world.isRemote && world.getBlockState(pos).getBlock() instanceof ManualStation
                && "pottery_wheel".equals(((ManualStation) world.getBlockState(pos).getBlock()).name())) coolWheel();
    }

    void coolWheel() {
        if (!HotItems.hasHeat(slots.input) && !HotItems.hasHeat(slots.catalyst) && !HotItems.hasHeat(slots.output)) return;
        long now = world.getTotalWorldTime();
        slots.coolWheel(stack -> cool(stack, now, ItemStack::getMaxStackSize));
        visualChanged();
    }
}
