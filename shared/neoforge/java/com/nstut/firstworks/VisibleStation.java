package com.nstut.firstworks;

import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.Connection;
import net.minecraft.world.item.ItemStack;

abstract class VisibleStation extends BlockEntity {
    private StationView sent = StationView.EMPTY;
    StationView display = StationView.EMPTY;
    ItemStack visible = ItemStack.EMPTY;
    ItemStack secondary = ItemStack.EMPTY;
    private QuernMotion runner;
    long changedAt = Long.MIN_VALUE;

    VisibleStation(net.minecraft.world.level.block.entity.BlockEntityType<?> type,
                   net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        super(type, pos, state);
    }

    abstract StationView snapshot();

    final void visualChanged() {
        if (level == null || level.isClientSide() || isRemoved()) return;
        StationView next = snapshot();
        if (sent.same(next)) return;
        sent = next;
        net.minecraft.world.level.block.state.BlockState state = getBlockState();
        level.sendBlockUpdated(worldPosition, state, state, 2);
    }

    final ItemStack cool(ItemStack stack, long now, java.util.function.ToIntFunction<ItemStack> limit) {
        if (!HotItems.hasHeat(stack)) return stack;
        double degrees = HotItems.heat(stack, now);
        ItemStack updated = Treatments.observe(level, stack, CoolingProfiles.active.medium(CoolingProfiles.AIR),
                degrees, degrees, limit);
        boolean changed = (degrees <= 20 || now % 20 == 0 || updated != stack)
                && HotItems.carried(updated, now, level.dimension().identifier().toString(),
                        level.getBiome(worldPosition).value().getBaseTemperature(), false);
        if (updated != stack || changed) setChanged();
        return updated;
    }

    final void inventoryChanged() {
        setChanged();
        visualChanged();
    }

    @Override public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        StationView view = snapshot();
        sent = view;
        CompoundTag tag = new CompoundTag();
        tag.putString("Station", view.station);
        tag.putString("Display", view.item);
        tag.putInt("Step", view.step);
        tag.putInt("Total", view.total);
        tag.putInt("Glow", view.glow);
        tag.putInt("Crushes", view.grindingStart);
        tag.putInt("Features", view.features);
        tag.putString("Secondary", view.secondary);
        if (!view.appearance(false).isEmpty()) tag.putString("FirstLook", view.appearance(false));
        if (view instanceof BarrelView) {
            BarrelView surface = (BarrelView) view;
            tag.putString("SurfaceFluid", surface.fluid);
            tag.putInt("SurfaceAmount", surface.surfaceAmount);
            if (surface.surfaceData != null)
                tag.store("SurfaceData", net.minecraft.core.component.DataComponentPatch.CODEC,
                        registries.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE),
                        (net.minecraft.core.component.DataComponentPatch) surface.surfaceData);
        }
        if (!view.appearance(true).isEmpty()) tag.putString("SecondLook", view.appearance(true));
        return tag;
    }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public void handleUpdateTag(net.minecraft.world.level.storage.ValueInput tag) { updateDisplay(tag, false); }

    @Override public void onDataPacket(Connection connection, net.minecraft.world.level.storage.ValueInput tag) {
        updateDisplay(tag, true);
    }

    private void updateDisplay(net.minecraft.world.level.storage.ValueInput tag, boolean animate) {
        if (tag == null) return;
        StationView next = StationView.restore(tag.getStringOr("Station", ""), tag.getStringOr("Display", ""),
                tag.getIntOr("Step", 0), tag.getIntOr("Total", 0), tag.getIntOr("Glow", 0), tag.getIntOr("Crushes", 0),
                tag.getIntOr("Features", 0), tag.getStringOr("Secondary", ""),
                tag.getStringOr("FirstLook", ""), tag.getStringOr("SecondLook", ""), tag.getStringOr("SurfaceFluid", ""),
                tag.getIntOr("SurfaceAmount", 0),
                tag.read("SurfaceData", net.minecraft.core.component.DataComponentPatch.CODEC).orElse(null));
        if (next.step != display.step || !next.item.equals(display.item)
                || next instanceof LoomView && next.grindingStart != display.grindingStart)
            changedAt = animate && level != null ? level.getGameTime() : Long.MIN_VALUE;
        if (!next.item.equals(display.item) || !next.appearance(false).equals(display.appearance(false)))
            visible = next.item.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.display(next.item, next.appearance(false));
        if (!next.secondary.equals(display.secondary) || !next.appearance(true).equals(display.appearance(true)))
            secondary = next.secondary.isEmpty() ? ItemStack.EMPTY : WorkshopItems.INSTANCE.display(next.secondary, next.appearance(true));
        if ("quern".equals(next.station)) {
            boolean continuing = runner != null;
            if (!continuing) runner = new QuernMotion();
            runner.update(next.features, next.grindingStart, level == null ? 0 : level.getGameTime(), animate && continuing);
        }
        if (animate && next instanceof LoomView) ((LoomView) next).transition(display);
        display = next;
    }

    float facing() {
        if (this instanceof WorkshopBarrelEntity) return 0;
        if (level == null) return 0;
        String direction = getBlockState().getValue(HeatStation.FACING).toString();
        switch (direction) {
            case "east": return -90;
            case "south": return 180;
            case "west": return 90;
            default: return 0;
        }
    }

    StationView.Part[] parts(float partial) {
        net.minecraft.world.level.block.state.BlockState state = getBlockState();
        if (state.getBlock() instanceof ManualStation) {
            long now = level == null ? 0 : level.getGameTime();
            StationView.Part part = display.part(((ManualStation) state.getBlock()).name(), facing(), age(partial),
                    now + (double) partial, runner == null ? 0 : runner.rotation(now, partial));
            return part == null ? StationView.NONE : new StationView.Part[] {part};
        }
        return display.parts(facing(), age(partial));
    }

    float age(float partial) {
        return changedAt == Long.MIN_VALUE || level == null ? 10F : level.getGameTime() - changedAt + partial;
    }

    StationView.Pose pose(float partial) {
        return display.pose(age(partial));
    }
}
