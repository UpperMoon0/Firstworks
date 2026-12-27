package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ResinScar extends Block {
    static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty AGE = IntegerProperty.create("age", 0, ResinCycle.SCAR_STAGES);
    private static Supplier<ResinScar> scar;
    static Supplier<Item> tap;
    static Supplier<ResinTap> collector;
    private static final TagKey<Block> TREES = TagKey.create(Registries.BLOCK,
            Identifier.fromNamespaceAndPath("firstworks", "resin_trees"));
    private static final MapCodec<ResinScar> CODEC = simpleCodec(ResinScar::new);
    @Override public MapCodec<ResinScar> codec() { return CODEC; }

    static void register(IEventBus bus, DeferredRegister.Items items) {
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        scar = blocks.registerBlock("resin_scar", ResinScar::new);
        items.registerSimpleBlockItem("standing_torch", blocks.registerBlock("standing_torch", StandingTorch::new));
        collector = blocks.registerBlock("resin_tap", ResinTap::new);
        tap = items.registerItem("resin_tap", props -> new Item(props.stacksTo(16)));
        blocks.register(bus);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ResinScar::tapTree);
    }

    ResinScar(Properties props) {
        super(props.instabreak().sound(SoundBank.STICKY).randomTicks().noCollision()
                .noLootTable().pushReaction(PushReaction.DESTROY));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AGE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AGE);
    }

    static boolean tree(BlockState state) {
        return state.is(TREES);
    }

    static boolean living(LevelReader level, BlockPos origin) {
        return ResinSupport.living(origin, Direction.values(), BlockPos::relative,
                pos -> level.hasChunkAt(pos) && tree(level.getBlockState(pos)), pos -> {
                    if (!level.hasChunkAt(pos)) return false;
                    BlockState leaf = level.getBlockState(pos);
                    return leaf.is(BlockTags.LEAVES) && (!leaf.hasProperty(BlockStateProperties.PERSISTENT)
                            || !leaf.getValue(BlockStateProperties.PERSISTENT));
                });
    }

    private static void tapTree(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getUseBlock() == net.minecraft.util.TriState.FALSE || event.getUseItem() == net.minecraft.util.TriState.FALSE) return;
        if (ResinTap.interact(event) || !PortSettings.active.enableResinScarring) return;
        ItemStack held = event.getItemStack();
        if (!WorkshopItems.tagged(held, "resin_tapping_tools") && !WorkshopItems.INSTANCE.knife(held)) return;
        Direction side = event.getFace();
        Level level = event.getLevel();
        if (side == null || side.getAxis() == Direction.Axis.Y || !living(level, event.getPos())) return;
        BlockPos pos = event.getPos().relative(side);
        Player player = event.getEntity();
        if (!level.getBlockState(pos).canBeReplaced() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, side, held)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) return;
        if (level.setBlock(pos, scar.get().defaultBlockState().setValue(FACING, side.getOpposite()), 2)) {
            level.playSound(null, pos, SoundBank.BARK, SoundSource.BLOCKS, .55F, 1.25F);
            held.hurtAndBreak(1, player, event.getHand());
        }
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        switch (state.getValue(FACING)) {
            case EAST: return Block.box(14.5, 3, 4, 16, 13, 12);
            case SOUTH: return Block.box(4, 3, 14.5, 12, 13, 16);
            case WEST: return Block.box(0, 3, 4, 1.5, 13, 12);
            default: return Block.box(4, 3, 0, 12, 13, 1.5);
        }
    }

    @Override public boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return tree(level.getBlockState(pos.relative(state.getValue(FACING))));
    }

    @Override public BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
            BlockPos pos, Direction side, BlockPos other, BlockState neighbor, RandomSource random) {
        return side == state.getValue(FACING) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, side, other, neighbor, random);
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!living(level, pos.relative(state.getValue(FACING)))) {
            level.removeBlock(pos, false);
        } else if (state.getValue(AGE) < ResinCycle.SCAR_STAGES && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), 2);
        }
    }

    @Override public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (state.getValue(AGE) < ResinCycle.SCAR_STAGES) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            if (!living(level, pos.relative(state.getValue(FACING)))) level.removeBlock(pos, false);
            else {
                Block.popResource(level, pos, WorkshopItems.INSTANCE.create("firstworks:resin"));
                level.setBlock(pos, state.setValue(AGE, 0), 2);
                level.playSound(null, pos, SoundBank.RESIN, SoundSource.BLOCKS, .55F, 1.2F);
            }
        }
        return InteractionResult.SUCCESS;
    }
}
