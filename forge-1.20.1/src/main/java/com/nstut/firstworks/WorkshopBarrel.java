package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopBarrel extends BaseEntityBlock {
    static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    static Supplier<BlockEntityType<WorkshopBarrelEntity>> TYPE;

    static final List<Block> scripted = new ArrayList<>();

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : BarrelData.BLOCKS) {
            Supplier<? extends Block> block = blocks.register(name, () -> new WorkshopBarrel(Properties.of()));
            variants.add(block);
            items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        TYPE = types.register("barrel", () -> {
            Block[] valid = java.util.stream.Stream.concat(variants.stream().map(Supplier::get), scripted.stream())
                    .toArray(Block[]::new);
            return BlockEntityType.Builder.of(WorkshopBarrelEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    WorkshopBarrel(Properties props) {
        super(props.strength(2.5F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(SEALED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEALED);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WorkshopBarrelEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE.get(), (world, pos, current, barrel) -> {
            if (barrel.slots.tick(current.getValue(SEALED))) barrel.inventoryChanged();
        });
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkshopBarrelEntity)) return InteractionResult.PASS;
        if (!state.getValue(SEALED) && hand == InteractionHand.MAIN_HAND && player.getMainHandItem().isEmpty()
                && (player.getOffhandItem().getItem() == Items.WATER_BUCKET
                || player.getOffhandItem().getItem() == Items.BUCKET
                || Tannin.isBucket(player.getOffhandItem())
                || WorkshopItems.INSTANCE.waterBottle(player.getOffhandItem())
                || player.getOffhandItem().getItem() instanceof ClayBucket)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
            barrel.interact(player, player.getItemInHand(hand), state.getValue(SEALED),
                    sealed -> level.setBlock(pos, state.setValue(SEALED, sealed), 3));
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, barrel.slots.input);
            Block.popResource(level, pos, barrel.slots.output);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override public void handlePrecipitation(BlockState state, Level level, BlockPos pos,
            net.minecraft.world.level.biome.Biome.Precipitation precipitation) {
        if (!level.isClientSide() && !state.getValue(SEALED)
                && precipitation == net.minecraft.world.level.biome.Biome.Precipitation.RAIN
                && level.getBlockEntity(pos) instanceof WorkshopBarrelEntity barrel
                && barrel.slots.process.rain()) barrel.inventoryChanged();
    }
}
