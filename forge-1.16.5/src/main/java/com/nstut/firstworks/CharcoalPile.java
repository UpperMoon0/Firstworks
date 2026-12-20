package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.IWorldReader;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class CharcoalPile extends Block {
    static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 4);
    static Supplier<? extends Block> PILE;

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        PILE = blocks.register("charcoal_pile", () -> new CharcoalPile(Properties.of(Material.STONE)));
        items.register("charcoal_pile", () -> new BlockItem(PILE.get(), CreativeGroup.properties()));
        blocks.register(bus);
        MoundData.register();
    }

    CharcoalPile(Properties props) {
        super(props.strength(0.5F).sound(SoundType.STONE).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(AMOUNT, 1));
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(AMOUNT);
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        return Block.box(0, 0, 0, 16, 4 * state.getValue(AMOUNT), 16);
    }

    @Override public boolean canSurvive(BlockState state, IWorldReader level, BlockPos pos) {
        return Block.canSupportRigidBlock(level, pos.below()) || Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            IWorld level, BlockPos pos, BlockPos other) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, neighbor, level, pos, other);
    }

    @Override public boolean canBeReplaced(BlockState state, BlockItemUseContext context) {
        return !context.isSecondaryUseActive() && context.getItemInHand().getItem() == asItem()
                && state.getValue(AMOUNT) < 4 || super.canBeReplaced(state, context);
    }

    @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (state.getBlock() == this) return state.setValue(AMOUNT, Math.min(4, state.getValue(AMOUNT) + 1));
        return super.getStateForPlacement(context);
    }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        ItemStack stack = player.getItemInHand(hand);
        int n = state.getValue(AMOUNT);
        if (n == 4 || stack.getItem() != Items.CHARCOAL) return ActionResultType.PASS;
        if (!level.isClientSide() && level.setBlock(pos, state.setValue(AMOUNT, n + 1), 3)) {
            if (!player.isCreative()) stack.shrink(1);
            level.playSound(null, pos, net.minecraft.util.SoundEvents.STONE_PLACE,
                    net.minecraft.util.SoundCategory.BLOCKS, .8F, .8F);
        }
        return ActionResultType.SUCCESS;
    }
}
