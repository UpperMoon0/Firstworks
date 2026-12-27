package com.nstut.firstworks.content;

import com.nstut.firstworks.SoundBank;
import com.nstut.firstworks.TuyereBlock;

import com.mojang.serialization.MapCodec;
import com.nstut.firstworks.content.workshop.WorkshopBlock;
import com.nstut.firstworks.FirstworksConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

/** Hand-operated bellows. The nozzle must physically face an Air Pipe or a Smelter. */
public final class BellowsBlock extends BaseEntityBlock {
    public static final MapCodec<BellowsBlock> CODEC = simpleCodec(BellowsBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    private static final VoxelShape NORTH_SHAPE = Shapes.or(
            Block.box(1.5, 0.0, 2.5, 14.5, 3.45, 14.0),
            Block.box(2.3, 3.0, 3.6, 13.7, 6.9, 12.4),
            Block.box(2.0, 6.5, 3.0, 14.0, 9.7, 14.6),
            Block.box(7.0, 1.35, 0.0, 9.0, 3.2, 4.2)
    ).optimize();
    private static final Map<Direction, VoxelShape> SHAPES = WorkshopBlock.makeHorizontalShapes(NORTH_SHAPE);

    public BellowsBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BellowsBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        // FACING is the physical nozzle direction, unlike front-facing workstations that face the player.
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BellowsBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        Direction facing = state.getValue(FACING);
        BlockPos target = pos.relative(facing);
        if (!level.hasChunkAt(target) || !(level.getBlockEntity(pos) instanceof BellowsBlockEntity bellows))
            return InteractionResult.PASS;
        if (level instanceof ServerLevel server) {
            var grid = TuyereBlock.network(level, target);
            if (grid.pipes.isEmpty() && grid.sinks.isEmpty() && !com.nstut.firstworks.AirPort.external(level, target, facing.getOpposite()))
                return InteractionResult.PASS;
            int cost = FirstworksConfig.BELLOWS_FOOD_COST.get();
            var food = player.getFoodData();
            if ((player.hasInfiniteMaterials() || food.getFoodLevel() >= cost)
                    && grid.pump(bellows.air, level.getGameTime(), FirstworksConfig.BELLOWS_COOLDOWN_TICKS.get(),
                    FirstworksConfig.BELLOWS_PRODUCTION.get(), FirstworksConfig.BELLOWS_CAPACITY.get(),
                    FirstworksConfig.AIR_PIPE_CAPACITY.get(), FirstworksConfig.SMELTER_AIR_CAPACITY.get())) {
                if (!player.hasInfiniteMaterials()) {
                    food.setFoodLevel(food.getFoodLevel() - cost);
                    food.setSaturation(Math.min(food.getSaturationLevel(), food.getFoodLevel()));
                }
                bellows.press();
                level.playSound(null, pos, SoundBank.BELLOWS,
                        SoundSource.BLOCKS, 0.61F, 0.75F);
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + .5 + facing.getStepX() * .48,
                        pos.getY() + .34, pos.getZ() + .5 + facing.getStepZ() * .48, 5, .10, .025, .10, .018);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
