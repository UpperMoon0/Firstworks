package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class BasketBlock extends BaseEntityBlock {
    static Supplier<BlockEntityType<BasketEntity>> TYPE;

    static void register(IEventBus bus, DeferredRegister.Items items) {
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "firstworks");
        Supplier<? extends Block> block = blocks.registerBlock("basket", BasketBlock::new,
                () -> Properties.ofFullCopy(Blocks.BAMBOO_PLANKS).sound(SoundBank.TIMBER));
        items.registerSimpleBlockItem("basket", block);
        TYPE = types.register("basket", () -> new BlockEntityType<>(BasketEntity::new, block.get()));
        blocks.register(bus);
        types.register(bus);
    }

    BasketBlock(Properties props) { super(props.noOcclusion()); }

    private static final MapCodec<BasketBlock> CODEC = simpleCodec(BasketBlock::new);

    @Override public MapCodec<BasketBlock> codec() { return CODEC; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BasketEntity(pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BasketEntity) {
            player.openMenu((BasketEntity) level.getBlockEntity(pos));
            player.awardStat(Stats.OPEN_CHEST);
        }
        return InteractionResult.SUCCESS;
    }

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 3, 12),
            Block.box(2, 3, 2, 14, 7, 14),
            Block.box(1, 7, 1, 15, 10, 15));

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
