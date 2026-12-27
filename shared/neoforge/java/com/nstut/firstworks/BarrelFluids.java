package com.nstut.firstworks;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

final class BarrelFluids implements ResourceHandler<FluidResource> {
    private final WorkshopBarrelEntity barrel;
    private final BarrelProcess process;
    private final boolean input, output;

    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Item.BLOCK, WorkshopBarrel.TYPE.get(), BarrelItems::new);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, AirPipeEntity.TYPE.get(), AirPipeEntity::port);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, HeatStation.TYPE.get(), HeatStationEntity::port);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, WorkshopBarrel.TYPE.get(),
                (barrel, side) -> side == null ? barrel.combined : new BarrelFluids(barrel, side));
    }

    // All faces of a barrel share one journal so a rollback restores both tanks and slots together.
    record State(int water, int tannin, int brewed, int progress, String otherId, int other, String outputId,
                 String recipe, Object data, boolean cancelled, ItemStack input, ItemStack output, ItemStack byproduct) {}

    static final class Journal extends SnapshotJournal<State> {
        private final WorkshopBarrelEntity barrel;
        Journal(WorkshopBarrelEntity barrel) { this.barrel = barrel; }

        @Override protected State createSnapshot() {
            BarrelProcess p = barrel.slots.process;
            return new State(p.water, p.tannin, p.brewed, p.progress, p.otherId, p.other, p.outputId, p.activeRecipe, p.inputData, p.cancelled,
                    barrel.slots.input.copy(), barrel.slots.output.copy(), barrel.slots.byproduct.copy());
        }

        @Override protected void revertToSnapshot(State state) {
            BarrelProcess p = barrel.slots.process;
            p.restore(state.water, state.progress);
            p.cancelled = state.cancelled;
            p.restoreTannin(state.tannin, state.brewed);
            p.restoreFluids(state.otherId, state.other, state.outputId, state.recipe);
            p.inputData = state.data;
            barrel.slots.input = state.input;
            barrel.slots.output = state.output;
            barrel.slots.byproduct = state.byproduct;
        }

        @Override protected void onRootCommit(State original) { barrel.inventoryChanged(); }
    }

    static String id(net.minecraft.world.level.material.Fluid fluid) {
        return net.minecraft.core.registries.BuiltInRegistries.FLUID.getKey(fluid).toString();
    }

    static net.minecraft.world.level.material.Fluid resolve(String name) {
        net.minecraft.world.level.material.Fluid fluid = net.minecraft.core.registries.BuiltInRegistries.FLUID.getValue(net.minecraft.resources.Identifier.parse(name));
        return fluid == Fluids.EMPTY ? null : fluid;
    }

    static boolean tagged(String tag, String name) {
        net.minecraft.world.level.material.Fluid fluid = resolve(name);
        return fluid != null && fluid.defaultFluidState().typeHolder().is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, net.minecraft.resources.Identifier.parse(tag)));
    }

    BarrelFluids(WorkshopBarrelEntity barrel, Direction side) {
        this.barrel = barrel;
        this.process = barrel.slots.process;
        input = side != Direction.DOWN;
        output = side != Direction.UP;
    }

    @Override public int size() { return input && output ? 2 : 1; }

    private boolean bottom(int index) {
        if (index < 0 || index >= size()) throw new IndexOutOfBoundsException(index);
        return !input || index == 1;
    }

    @Override public FluidResource getResource(int index) {
        if (getAmountAsLong(index) == 0) return FluidResource.EMPTY;
        var fluid = resolve(process.fluid(bottom(index)));
        if (fluid == null) return FluidResource.EMPTY;
        return !bottom(index) && process.inputData instanceof net.minecraft.core.component.DataComponentPatch patch
                ? FluidResource.of(fluid, patch) : FluidResource.of(fluid);
    }

    @Override public long getAmountAsLong(int index) { return process.amount(bottom(index)); }

    @Override public long getCapacityAsLong(int index, FluidResource resource) {
        bottom(index);
        return BarrelProcess.CAPACITY;
    }

    @Override public boolean isValid(int index, FluidResource resource) {
        return !bottom(index) && !resource.isEmpty();
    }

    @Override public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (barrel.locked() || !isValid(index, resource) || amount <= 0) return 0;
        barrel.journal.updateSnapshots(transaction);
        return process.transfer(false, id(resource.getFluid()), true, amount, true,
                resource.getComponentsPatch().isEmpty() ? null : resource.getComponentsPatch());
    }

    @Override public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
        if (barrel.locked() || amount <= 0 || resource.isEmpty() || !resource.equals(getResource(index))) return 0;
        barrel.journal.updateSnapshots(transaction);
        return process.transfer(bottom(index), id(resource.getFluid()), false, amount, true,
                bottom(index) ? null : process.inputData);
    }
}
