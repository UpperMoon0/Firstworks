package com.nstut.firstworks;

import com.nstut.firstworks.content.ResinScarBlock;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.nstut.firstworks.content.ResinScarBlock.FACING;

public final class ResinTap extends Block {
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, ResinCycle.DRY);

    public ResinTap(Properties props) {
        super(props.strength(.5F).sound(SoundBank.STICKY).randomTicks().noCollission().pushReaction(PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILL, 0));
    }

    @Override public net.minecraft.world.item.Item asItem() { return ModItems.RESIN_TAP.get(); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        switch (state.getValue(FACING)) {
            case EAST: return Block.box(6, 1, 3, 16, 15, 13);
            case SOUTH: return Block.box(3, 1, 6, 13, 15, 16);
            case WEST: return Block.box(0, 1, 3, 10, 15, 13);
            default: return Block.box(3, 1, 0, 13, 15, 10);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.relative(state.getValue(FACING))).is(ModTags.RESIN_TREES);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == state.getValue(FACING) && !canSurvive(state, level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int fill = state.getValue(FILL);
        if (!ResinScarBlock.hasLivingSupport(state, level, pos)) {
            level.destroyBlock(pos, true);
        } else if (fill < ResinCycle.CAPACITY && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            level.setBlock(pos, state.setValue(FILL, fill + 1), 2);
            level.playSound(null, pos, SoundBank.RESIN_DRIP, SoundSource.BLOCKS, .38F, .9F + random.nextFloat() * .2F);
        }
    }

    // Handle secondary use even with an occupied hand, before the held item can place a block.
    static boolean interact(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = player.getItemInHand(event.getHand());
        boolean tap = held.getItem() == ModItems.RESIN_TAP.get();
        boolean installed = state.getBlock() instanceof ResinTap;
        boolean mount = tap && state.getBlock() instanceof ResinScarBlock;
        if (!installed && !mount && !(tap && state.is(ModTags.RESIN_TREES))) return false;
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)
                || event.getFace() == null || !player.mayUseItemAt(pos, event.getFace(), held)) return true;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) return true;
        if (!installed && !mount) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("hint.firstworks.resin.cut"), true);
        } else if (mount) {
            if (!ResinScarBlock.hasLivingSupport(state, level, pos)) return true;
            int initial = state.getValue(ResinScarBlock.AGE) == ResinCycle.SCAR_STAGES ? 1 : 0;
            BlockState mounted = ModBlocks.RESIN_TAP.get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING)).setValue(FILL, initial);
            if (level.setBlock(pos, mounted, 3)) {
                if (!player.hasInfiniteMaterials()) held.shrink(1);
                level.playSound(null, pos, SoundBank.TAP_MOUNT, SoundSource.BLOCKS, .8F, 1F);
            }
        } else {
            int fill = state.getValue(FILL);
            if (player.isShiftKeyDown()) {
                level.destroyBlock(pos, true);
            } else if (fill == ResinCycle.DRY) {
                if (!tap && (held.is(ModTags.PRIMITIVE_KNIVES) || held.is(ModTags.RESIN_TAPPING_TOOLS)) && ResinScarBlock.hasLivingSupport(state, level, pos)) {
                    if (level.setBlock(pos, state.setValue(FILL, 0), 2)) {
                        if (!player.hasInfiniteMaterials()) held.hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(event.getHand()));
                        level.playSound(null, pos, SoundBank.BARK, SoundSource.BLOCKS, .6F, 1F);
                    }
                } else {
                    player.displayClientMessage(net.minecraft.network.chat.Component.translatable("hint.firstworks.resin.refresh"), true);
                }
            } else if (fill > 0) {
                int next = ResinCycle.afterHarvest(fill, level.random.nextInt(ResinCycle.CAPACITY));
                if (level.setBlock(pos, state.setValue(FILL, next), 2)) {
                    ItemStack resin = new ItemStack(ModItems.RESIN.get());
                    resin.setCount(fill);
                    // Creative insertion discards overflow when no slots are free.
                    if (!(player.hasInfiniteMaterials() && player.getInventory().getFreeSlot() < 0)) player.getInventory().add(resin);
                    if (!resin.isEmpty()) player.drop(resin, false);
                    level.playSound(null, pos, SoundBank.RESIN, SoundSource.BLOCKS, .6F, 1F);
                }
            }
        }
        return true;
    }
}
