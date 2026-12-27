package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import static com.nstut.firstworks.ResinScar.FACING;

public final class ResinTap extends Block {
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, ResinCycle.DRY);
    private static final MapCodec<ResinTap> CODEC = simpleCodec(ResinTap::new);
    @Override public MapCodec<ResinTap> codec() { return CODEC; }

    public ResinTap(Properties props) {
        super(props.strength(.5F).sound(SoundBank.STICKY).randomTicks().noCollision().pushReaction(PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FILL, 0));
    }

    @Override public net.minecraft.world.item.Item asItem() { return ResinScar.tap.get(); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FILL);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        switch (state.getValue(FACING)) {
            case EAST: return Block.box(6, 1, 3, 16, 15, 13);
            case SOUTH: return Block.box(3, 1, 6, 13, 15, 16);
            case WEST: return Block.box(0, 1, 3, 10, 15, 13);
            default: return Block.box(3, 1, 0, 13, 15, 10);
        }
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return ResinScar.tree(level.getBlockState(pos.relative(state.getValue(FACING))));
    }

    @Override public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos other, BlockState neighbor, RandomSource random) {
        return side == state.getValue(FACING) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, other, neighbor, random);
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int fill = state.getValue(FILL);
        if (!ResinScar.living(level, pos.relative(state.getValue(FACING)))) {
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
        boolean tap = held.getItem() == ResinScar.tap.get();
        boolean installed = state.getBlock() instanceof ResinTap;
        boolean mount = tap && state.getBlock() instanceof ResinScar;
        if (!installed && !mount && !(tap && ResinScar.tree(state))) return false;
        if (player.isSpectator() || !player.mayBuild() || !level.mayInteract(player, pos)
                || event.getFace() == null || !player.mayUseItemAt(pos, event.getFace(), held)) return true;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) return true;
        if (!installed && !mount) {
            HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.resin.cut"));
        } else if (mount) {
            if (!ResinScar.living(level, pos.relative(state.getValue(FACING)))) return true;
            int initial = state.getValue(ResinScar.AGE) == ResinCycle.SCAR_STAGES ? 1 : 0;
            BlockState mounted = ResinScar.collector.get().defaultBlockState()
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
                if (!tap && (WorkshopItems.INSTANCE.knife(held) || WorkshopItems.tagged(held, "resin_tapping_tools")) && ResinScar.living(level, pos.relative(state.getValue(FACING)))) {
                    if (level.setBlock(pos, state.setValue(FILL, 0), 2)) {
                        if (!player.hasInfiniteMaterials()) held.hurtAndBreak(1, player, event.getHand());
                        level.playSound(null, pos, SoundBank.BARK, SoundSource.BLOCKS, .6F, 1F);
                    }
                } else {
                    HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.resin.refresh"));
                }
            } else if (fill > 0) {
                int next = ResinCycle.afterHarvest(fill, level.getRandom().nextInt(ResinCycle.CAPACITY));
                if (level.setBlock(pos, state.setValue(FILL, next), 2)) {
                    ItemStack resin = WorkshopItems.INSTANCE.create("firstworks:resin");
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
