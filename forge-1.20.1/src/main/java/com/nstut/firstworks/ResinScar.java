package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class ResinScar extends Block {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty AGE = IntegerProperty.create("age", 0, ResinCycle.SCAR_STAGES);
    private static Supplier<ResinScar> scar;
    static Supplier<Item> tap;
    static Supplier<ResinTap> collector;
    private static final TagKey<Block> TREES = BlockTags.create(new ResourceLocation("firstworks", "resin_trees"));

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        scar = blocks.register("resin_scar", () -> new ResinScar(Properties.of()));
        Supplier<Block> torch = blocks.register("standing_torch", () -> new StandingTorch(Properties.of()));
        items.register("standing_torch", () -> new BlockItem(torch.get(), new Item.Properties()));
        collector = blocks.register("resin_tap", () -> new ResinTap(Properties.of()));
        tap = items.register("resin_tap", () -> new Item(new Item.Properties().stacksTo(16)));
        blocks.register(bus);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, ResinScar::tapTree);
    }

    ResinScar(Properties props) {
        super(props.instabreak().sound(SoundBank.STICKY).randomTicks().noCollission()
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
        if (event.isCanceled() || event.getUseBlock() == net.minecraftforge.eventbus.api.Event.Result.DENY
                || event.getUseItem() == net.minecraftforge.eventbus.api.Event.Result.DENY) return;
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
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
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

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos other) {
        return side == state.getValue(FACING) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, neighbor, level, pos, other);
    }

    @Override public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!living(level, pos.relative(state.getValue(FACING)))) {
            level.removeBlock(pos, false);
        } else if (state.getValue(AGE) < ResinCycle.SCAR_STAGES && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), 2);
        }
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (state.getValue(AGE) < ResinCycle.SCAR_STAGES || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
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
