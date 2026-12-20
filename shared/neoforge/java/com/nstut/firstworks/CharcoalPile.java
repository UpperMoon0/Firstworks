package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class CharcoalPile extends Block {
    static final IntegerProperty AMOUNT = IntegerProperty.create("amount", 1, 4);
    static Supplier<? extends Block> PILE;

    static void register(IEventBus bus, DeferredRegister.Items items) {
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        PILE = blocks.registerBlock("charcoal_pile", CharcoalPile::new);
        items.registerSimpleBlockItem("charcoal_pile", PILE);
        blocks.register(bus);
        MoundData.register();
    }

    CharcoalPile(Properties props) {
        super(props.strength(0.5F).sound(SoundType.STONE).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(AMOUNT, 1));
    }

    private static final MapCodec<CharcoalPile> CODEC = simpleCodec(CharcoalPile::new);
    @Override public MapCodec<CharcoalPile> codec() { return CODEC; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AMOUNT);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Block.box(0, 0, 0, 16, 4 * state.getValue(AMOUNT), 16);
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return Block.canSupportRigidBlock(level, pos.below()) || Block.canSupportCenter(level, pos.below(), Direction.UP);
    }

    @Override public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos other, BlockState neighbor, RandomSource random) {
        return side == Direction.DOWN && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, other, neighbor, random);
    }

    @Override public boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return !context.isSecondaryUseActive() && context.getItemInHand().getItem() == asItem()
                && state.getValue(AMOUNT) < 4 || super.canBeReplaced(state, context);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (state.getBlock() == this) return state.setValue(AMOUNT, Math.min(4, state.getValue(AMOUNT) + 1));
        return super.getStateForPlacement(context);
    }

    @Override public InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        int n = state.getValue(AMOUNT);
        if (n == 4 || stack.getItem() != Items.CHARCOAL) return InteractionResult.PASS;
        if (!level.isClientSide() && level.setBlock(pos, state.setValue(AMOUNT, n + 1), 3)) {
            if (!player.hasInfiniteMaterials()) stack.shrink(1);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.STONE_PLACE,
                    net.minecraft.sounds.SoundSource.BLOCKS, .8F, .8F);
        }
        return InteractionResult.SUCCESS;
    }
}
