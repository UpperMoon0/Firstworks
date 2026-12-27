package com.nstut.firstworks;

import java.util.Random;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.IWorldReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import static com.nstut.firstworks.ResinScar.FACING;

public final class ResinTap extends Block {
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, ResinCycle.DRY);

    public ResinTap(Properties props) {
        super(props.strength(.5F).sound(SoundBank.STICKY).randomTicks().noCollission());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILL, 0));
    }

    @Override public net.minecraft.item.Item asItem() { return ResinScar.tap.get(); }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL);
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        switch (state.getValue(FACING)) {
            case EAST: return Block.box(6, 1, 3, 16, 15, 13);
            case SOUTH: return Block.box(3, 1, 6, 13, 15, 16);
            case WEST: return Block.box(0, 1, 3, 10, 15, 13);
            default: return Block.box(3, 1, 0, 13, 15, 10);
        }
    }

    @Override public boolean canSurvive(BlockState state, IWorldReader level, BlockPos pos) {
        return ResinScar.tree(level.getBlockState(pos.relative(state.getValue(FACING))));
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            IWorld level, BlockPos pos, BlockPos other) {
        return side == state.getValue(FACING) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, neighbor, level, pos, other);
    }

    @Override public void randomTick(BlockState state, ServerWorld level, BlockPos pos, Random random) {
        int fill = state.getValue(FILL);
        if (!ResinScar.living(level, pos.relative(state.getValue(FACING)))) {
            level.destroyBlock(pos, true);
        } else if (fill < ResinCycle.CAPACITY && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            level.setBlock(pos, state.setValue(FILL, fill + 1), 2);
            level.playSound(null, pos, SoundBank.RESIN_DRIP, SoundCategory.BLOCKS, .38F, .9F + random.nextFloat() * .2F);
        }
    }

    // Handle secondary use even with an occupied hand, before the held item can place a block.
    static boolean interact(PlayerInteractEvent.RightClickBlock event) {
        World level = event.getWorld();
        PlayerEntity player = event.getPlayer();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack held = player.getItemInHand(event.getHand());
        boolean tap = held.getItem() == ResinScar.tap.get();
        boolean installed = state.getBlock() instanceof ResinTap;
        boolean mount = tap && state.getBlock() instanceof ResinScar;
        if (!installed && !mount && !(tap && ResinScar.tree(state))) return false;
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)
                || event.getFace() == null || !player.mayUseItemAt(pos, event.getFace(), held)) return true;
        event.setCanceled(true);
        event.setCancellationResult(ActionResultType.SUCCESS);
        if (level.isClientSide()) return true;
        if (!installed && !mount) {
            player.displayClientMessage(new net.minecraft.util.text.TranslationTextComponent("hint.firstworks.resin.cut"), true);
        } else if (mount) {
            if (!ResinScar.living(level, pos.relative(state.getValue(FACING)))) return true;
            int initial = state.getValue(ResinScar.AGE) == ResinCycle.SCAR_STAGES ? 1 : 0;
            BlockState mounted = ResinScar.collector.get().defaultBlockState()
                    .setValue(FACING, state.getValue(FACING)).setValue(FILL, initial);
            if (level.setBlock(pos, mounted, 3)) {
                if (!player.isCreative()) held.shrink(1);
                level.playSound(null, pos, SoundBank.TAP_MOUNT, SoundCategory.BLOCKS, .8F, 1F);
            }
        } else {
            int fill = state.getValue(FILL);
            if (player.isShiftKeyDown()) {
                level.destroyBlock(pos, true);
            } else if (fill == ResinCycle.DRY) {
                if (!tap && (WorkshopItems.INSTANCE.knife(held) || WorkshopItems.tagged(held, "resin_tapping_tools")) && ResinScar.living(level, pos.relative(state.getValue(FACING)))) {
                    if (level.setBlock(pos, state.setValue(FILL, 0), 2)) {
                        if (!player.isCreative()) held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
                        level.playSound(null, pos, SoundBank.BARK, SoundCategory.BLOCKS, .6F, 1F);
                    }
                } else {
                    player.displayClientMessage(new net.minecraft.util.text.TranslationTextComponent("hint.firstworks.resin.refresh"), true);
                }
            } else if (fill > 0) {
                int next = ResinCycle.afterHarvest(fill, level.random.nextInt(ResinCycle.CAPACITY));
                if (level.setBlock(pos, state.setValue(FILL, next), 2)) {
                    ItemStack resin = WorkshopItems.INSTANCE.create("firstworks:resin");
                    resin.setCount(fill);
                    // Creative insertion discards overflow when no slots are free.
                    if (!(player.isCreative() && player.inventory.getFreeSlot() < 0)) player.inventory.add(resin);
                    if (!resin.isEmpty()) player.drop(resin, false);
                    level.playSound(null, pos, SoundBank.RESIN, SoundCategory.BLOCKS, .6F, 1F);
                }
            }
        }
        return true;
    }
}
