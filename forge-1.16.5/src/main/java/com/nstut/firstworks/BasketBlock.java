package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ContainerBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.inventory.container.Container;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.stats.Stats;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class BasketBlock extends ContainerBlock {
    static Supplier<TileEntityType<BasketEntity>> TYPE;

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<TileEntityType<?>> types = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, "firstworks");
        Supplier<? extends Block> block = blocks.register("basket",
                () -> new BasketBlock(Properties.copy(Blocks.OAK_PLANKS).sound(SoundBank.TIMBER)));
        items.register("basket", () -> new BlockItem(block.get(), CreativeGroup.properties()));
        TYPE = types.register("basket", () -> TileEntityType.Builder.of(BasketEntity::new, block.get()).build(null));
        blocks.register(bus);
        types.register(bus);
    }

    BasketBlock(Properties props) { super(props.noOcclusion()); }

    @Override public BlockRenderType getRenderShape(BlockState state) { return BlockRenderType.MODEL; }

    @Override public TileEntity newBlockEntity(IBlockReader level) { return new BasketEntity(); }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BasketEntity) {
            player.openMenu((BasketEntity) level.getBlockEntity(pos));
            player.awardStat(Stats.OPEN_CHEST);
        }
        return ActionResultType.SUCCESS;
    }

    private static final VoxelShape SHAPE = VoxelShapes.or(
            Block.box(4, 0, 4, 12, 3, 12),
            Block.box(2, 3, 2, 14, 7, 14),
            Block.box(1, 7, 1, 15, 10, 15));

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        return SHAPE;
    }

    @Override public boolean hasAnalogOutputSignal(BlockState state) { return true; }
    @Override public int getAnalogOutputSignal(BlockState state, World level, BlockPos pos) {
        return Container.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    @Override public void onRemove(BlockState state, World level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof BasketEntity) {
            InventoryHelper.dropContents(level, pos, (BasketEntity) level.getBlockEntity(pos));
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, next, moved);
    }
}
