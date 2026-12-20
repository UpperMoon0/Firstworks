package com.nstut.firstworks;

import java.util.function.Consumer;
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

public final class WorkshopBarrelEntity extends VisibleStation {
    public WorkshopBarrelEntity(BlockPos pos, BlockState state) {
        super(WorkshopBarrel.TYPE.get(), pos, state);
    }

    final BarrelInventory<ItemStack> slots = new BarrelInventory<ItemStack>(ItemStack.EMPTY) {
        ItemStack wash(ItemStack stack, int amount) {
            return WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, amount, WorkshopItems.INSTANCE.color(stack));
        }
        @Override BarrelRule find(String item) { return ProcessRecipe.find(level, item); }
        @Override BarrelRule matching(ItemStack stack, java.util.function.Predicate<BarrelRule> test) {
            return ProcessRecipe.find(level, id(stack), stack, test);
        }
        @Override boolean event(String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
            return ScriptHooks.fire(WorkshopBarrelEntity.this, action, start, id, input, result, catalyst);
        }
        int count(ItemStack stack) { return stack.getCount(); }
        int limit(ItemStack stack) { return stack.getMaxStackSize(); }
        ItemStack copy(ItemStack stack, int count) {
            ItemStack result = stack.copy();
            result.setCount(count);
            return result;
        }
        @Override String appearance(ItemStack stack) { return WorkshopItems.INSTANCE.appearance(stack); }
        String id(ItemStack stack) { return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(); }
        boolean same(ItemStack a, ItemStack b) { return ItemStack.isSameItemSameComponents(a, b); }
        @Override ItemStack decorate(ItemStack stack, StackPatch patch) { return StackPatch.apply(stack, patch); }
        ItemStack create(String id, int count) {
            return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id)), count);
        }
        void consume(ItemStack stack, int amount) { stack.shrink(amount); }
    };

    final BarrelFluids.Journal journal = new BarrelFluids.Journal(this);
    final BarrelFluids combined = new BarrelFluids(this, null);

    @Override StationView snapshot() {
        return BarrelView.snapshot(slots, locked());
    }

    boolean locked() {
        return level == null || isRemoved() || getBlockState().getValue(WorkshopBarrel.SEALED);
    }

    void interact(Player player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        if (sealed) {
            lid.accept(false);
        } else if (held.isEmpty()) {
            if (!slots.collect(player.isShiftKeyDown(), give)) lid.accept(true);
        } else if (WorkshopItems.INSTANCE.waterBottle(held)) {
            if (!slots.process.fill(250)) return;
            if (!player.hasInfiniteMaterials()) {
                held.shrink(1);
                give.accept(new ItemStack(Items.GLASS_BOTTLE));
            }
        } else if (held.getItem() == Items.WATER_BUCKET || held.getItem() == Items.BUCKET && !slots.process.customDrain()
                || held.getItem() instanceof ClayBucket || Tannin.isBucket(held)) {
            if (!slots.transferBucket(held, player.hasInfiniteMaterials(), give)) return;
        } else if (!net.neoforged.neoforge.transfer.fluid.FluidUtil.interactWithFluidHandler(player,
                net.minecraft.world.InteractionHand.MAIN_HAND, worldPosition, combined)
                && !slots.insert(held, player.hasInfiniteMaterials())) return;
        slots.cancelled = false;
        slots.process.progress = 0;
        inventoryChanged();
    }

    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Water", slots.process.water);
        tag.putInt("Tannin", slots.process.tannin);
        tag.putInt("Brewed", slots.process.brewed);
        tag.putString("OtherFluid", slots.process.otherId);
        tag.putInt("OtherVolume", slots.process.other);
        if (slots.process.inputData instanceof net.minecraft.core.component.DataComponentPatch patch)
            tag.store("FluidData", net.minecraft.core.component.DataComponentPatch.CODEC, patch);
        tag.putString("OutputFluid", slots.process.outputId);
        tag.putString("ActiveRecipe", slots.process.activeRecipe);
        tag.putInt("Progress", slots.process.progress);
        tag.store("Ingredient", ItemStack.OPTIONAL_CODEC, slots.input);
        tag.store("Output", ItemStack.OPTIONAL_CODEC, slots.output);
    }

    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        slots.process.restore(tag.getIntOr("Water", 0), tag.getIntOr("Progress", 0));
        slots.process.restoreTannin(tag.getIntOr("Tannin", 0), tag.getIntOr("Brewed", 0));
        slots.process.restoreFluids(tag.getStringOr("OtherFluid", ""), tag.getIntOr("OtherVolume", 0),
                tag.getStringOr("OutputFluid", ""), tag.getStringOr("ActiveRecipe", ""));
        if (slots.process.amount(false) > 0)
            slots.process.inputData = tag.read("FluidData", net.minecraft.core.component.DataComponentPatch.CODEC).orElse(null);
        slots.input = tag.read("Ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.output = tag.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Block.popResource(level, pos, slots.input);
            Block.popResource(level, pos, slots.output);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
