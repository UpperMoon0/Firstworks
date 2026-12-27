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

    static boolean container(ItemStack stack) {
        return stack.getItem() == Items.WATER_BUCKET || stack.getItem() == Items.BUCKET
                || Tannin.isBucket(stack) || WorkshopItems.INSTANCE.waterBottle(stack)
                || stack.getItem() instanceof ClayBucket || fluidContainer(stack);
    }

    private static boolean fluidContainer(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof net.minecraft.world.item.MobBucketItem) return false;
        return net.neoforged.neoforge.transfer.access.ItemAccess.forStack(stack).oneByOne()
                .getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM) != null;
    }

    // Infinite-materials access suppresses duplicate results. Match the reference by filling
    // one independent container even if a matching full one is already in the inventory.
    boolean creativeTransfer(Player player, ItemStack stack, Consumer<ItemStack> give) {
        var copy = net.minecraft.core.NonNullList.withSize(1, stack.copyWithCount(1));
        var handler = new net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler(copy);
        var access = net.neoforged.neoforge.transfer.access.ItemAccess.forHandlerIndexStrict(handler, 0);
        return transferOne(player, access, give);
    }

    private boolean transferOne(Player player, net.neoforged.neoforge.transfer.access.ItemAccess access,
                                Consumer<ItemStack> returnCopy) {
        var tank = access.getCapability(net.neoforged.neoforge.capabilities.Capabilities.Fluid.ITEM);
        if (tank == null) return false;
        var source = new BarrelFluids(this, slots.process.brewed > 0
                ? net.minecraft.core.Direction.DOWN : net.minecraft.core.Direction.UP);
        var moved = net.neoforged.neoforge.transfer.ResourceHandlerUtil.moveFirst(
                source, tank, fluid -> true, Integer.MAX_VALUE, null);
        boolean pickup = moved != null;
        if (!pickup) moved = net.neoforged.neoforge.transfer.ResourceHandlerUtil.moveFirst(
                tank, combined, fluid -> true, Integer.MAX_VALUE, null);
        if (moved == null) return false;
        if (pickup && returnCopy != null) returnCopy.accept(access.getResource().toStack(access.getAmount()));
        net.neoforged.neoforge.transfer.fluid.FluidUtil.triggerSoundAndGameEvent(moved.resource(),
                level, net.minecraft.world.phys.Vec3.atCenterOf(worldPosition), player, pickup);
        return true;
    }

    private BarrelInventory.Use nativeTransfer(Player player, net.minecraft.world.InteractionHand hand,
                                               ItemStack stack, Consumer<ItemStack> give) {
        if (!fluidContainer(stack)) return BarrelInventory.Use.IGNORED;
        if (player.hasInfiniteMaterials() ? creativeTransfer(player, stack, give)
                : transferOne(player, net.neoforged.neoforge.transfer.access.ItemAccess.forPlayerInteraction(player, hand).oneByOne(), null))
            return BarrelInventory.Use.NATIVE;
        var fluid = net.neoforged.neoforge.transfer.fluid.FluidUtil.getFirstStackContained(stack);
        if (fluid.isEmpty()) return slots.rejected("", 0, null);
        return slots.rejected(BarrelFluids.id(fluid.getFluid()), fluid.getAmount(),
                fluid.getComponentsPatch().isEmpty() ? null : fluid.getComponentsPatch());
    }

    void interact(Player player, ItemStack held, boolean sealed, Consumer<Boolean> lid) {
        Consumer<ItemStack> give = stack -> player.getInventory().placeItemBackInInventory(stack);
        boolean bucket = held.getItem() == Items.WATER_BUCKET || held.getItem() == Items.BUCKET && !slots.process.customDrain()
                || held.getItem() instanceof ClayBucket || Tannin.isBucket(held);
        net.minecraft.world.InteractionHand hand = held == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND;
        BarrelInventory.Use result = slots.use(held, sealed, player.isShiftKeyDown(), player.hasInfiniteMaterials(),
                WorkshopItems.INSTANCE.waterBottle(held), bucket, give, () -> nativeTransfer(player, hand, held, give));
        if (result == BarrelInventory.Use.IGNORED) {
            if (hand == net.minecraft.world.InteractionHand.MAIN_HAND && held == player.getMainHandItem() && container(player.getOffhandItem())) {
                interact(player, player.getOffhandItem(), false, lid);
                return;
            }
            result = slots.collect(player.isShiftKeyDown(), give) ? BarrelInventory.Use.COLLECT : BarrelInventory.Use.CLOSE;
        }
        if (result == BarrelInventory.Use.OPEN || result == BarrelInventory.Use.CLOSE)
            lid.accept(result == BarrelInventory.Use.CLOSE);
        switch (result) {
            case EMPTY: case INCOMPATIBLE: case CAPACITY: case REFUSED:
                if (PlayerFeedback.BARREL.due(player, player.level().getGameTime()))
                    HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable(
                            "message.firstworks.barrel." + result.name().toLowerCase(java.util.Locale.ROOT)));
                return;
            case OPEN: level.playSound(null, getBlockPos(), SoundBank.OPEN, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.9F); break;
            case CLOSE: level.playSound(null, getBlockPos(), SoundBank.CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 0.9F); break;
            case INSERT: level.playSound(null, getBlockPos(), SoundBank.INSERT, net.minecraft.sounds.SoundSource.BLOCKS, 0.8F, 1F); break;
            case POUR: level.playSound(null, getBlockPos(), SoundBank.POUR, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F); break;
            case FILL: level.playSound(null, getBlockPos(), SoundBank.FILL, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F); break;
            case BOTTLE: level.playSound(null, getBlockPos(), SoundBank.BOTTLE, net.minecraft.sounds.SoundSource.BLOCKS, 1F, 1F); break;
            default: break;
        }
        if (result != BarrelInventory.Use.NATIVE && result != BarrelInventory.Use.FILL) slots.process.cancelled = false;
        slots.process.progress = 0;
        inventoryChanged();
    }

    @Override protected void saveAdditional(ValueOutput tag) {
        super.saveAdditional(tag);
        tag.putInt("Water", slots.process.water);
        tag.putBoolean("ProcessCancelled", slots.process.cancelled);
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
        tag.store("Byproduct", ItemStack.OPTIONAL_CODEC, slots.byproduct);
    }

    @Override protected void loadAdditional(ValueInput tag) {
        super.loadAdditional(tag);
        slots.process.restore(tag.getIntOr("Water", 0), tag.getIntOr("Progress", 0));
        slots.process.cancelled = tag.getBooleanOr("ProcessCancelled", false);
        slots.process.restoreTannin(tag.getIntOr("Tannin", 0), tag.getIntOr("Brewed", 0));
        slots.process.restoreFluids(tag.getStringOr("OtherFluid", ""), tag.getIntOr("OtherVolume", 0),
                tag.getStringOr("OutputFluid", ""), tag.getStringOr("ActiveRecipe", ""));
        if (slots.process.amount(false) > 0)
            slots.process.inputData = tag.read("FluidData", net.minecraft.core.component.DataComponentPatch.CODEC).orElse(null);
        slots.input = tag.read("Ingredient", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.output = tag.read("Output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        slots.byproduct = tag.read("Byproduct", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
    }

    @Override public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !level.isClientSide()) {
            Block.popResource(level, pos, slots.input);
            Block.popResource(level, pos, slots.output);
            Block.popResource(level, pos, slots.byproduct);
        }
        super.preRemoveSideEffects(pos, state);
    }
}
