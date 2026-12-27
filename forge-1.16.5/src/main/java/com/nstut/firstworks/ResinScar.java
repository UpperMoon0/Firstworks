package com.nstut.firstworks;

import java.util.Random;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.IWorldReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class ResinScar extends Block {
    private static final net.minecraft.tags.ITag.INamedTag<Block> TREES =
            BlockTags.createOptional(new net.minecraft.util.ResourceLocation("firstworks", "resin_trees"));
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty AGE = IntegerProperty.create("age", 0, ResinCycle.SCAR_STAGES);
    private static Supplier<ResinScar> scar;
    static Supplier<Item> tap;
    static Supplier<ResinTap> collector;

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        scar = blocks.register("resin_scar", () -> new ResinScar(Properties.of(Material.DECORATION)));
        Supplier<Block> torch = blocks.register("standing_torch", () -> new StandingTorch(Properties.of(Material.DECORATION)));
        items.register("standing_torch", () -> new BlockItem(torch.get(), CreativeGroup.properties()));
        collector = blocks.register("resin_tap", () -> new ResinTap(Properties.of(Material.DECORATION)));
        tap = items.register("resin_tap", () -> new Item(CreativeGroup.properties().stacksTo(16)));
        blocks.register(bus);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, ResinScar::tapTree);
    }

    ResinScar(Properties props) {
        super(props.instabreak().sound(SoundBank.STICKY).randomTicks().noCollission()
                .noDrops());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AGE, 0));
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING, AGE);
    }

    static boolean tree(BlockState state) {
        return state.is(TREES);
    }

    static boolean living(IWorldReader level, BlockPos origin) {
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
        World level = event.getWorld();
        if (side == null || side.getAxis() == Direction.Axis.Y || !living(level, event.getPos())) return;
        BlockPos pos = event.getPos().relative(side);
        PlayerEntity player = event.getPlayer();
        if (!level.getBlockState(pos).getMaterial().isReplaceable() || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, side, held)) return;
        event.setCanceled(true);
        event.setCancellationResult(ActionResultType.SUCCESS);
        if (level.isClientSide()) return;
        if (level.setBlock(pos, scar.get().defaultBlockState().setValue(FACING, side.getOpposite()), 2)) {
            level.playSound(null, pos, SoundBank.BARK, SoundCategory.BLOCKS, .55F, 1.25F);
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
        }
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        switch (state.getValue(FACING)) {
            case EAST: return Block.box(14.5, 3, 4, 16, 13, 12);
            case SOUTH: return Block.box(4, 3, 14.5, 12, 13, 16);
            case WEST: return Block.box(0, 3, 4, 1.5, 13, 12);
            default: return Block.box(4, 3, 0, 12, 13, 1.5);
        }
    }

    @Override public boolean canSurvive(BlockState state, IWorldReader level, BlockPos pos) {
        return tree(level.getBlockState(pos.relative(state.getValue(FACING))));
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            IWorld level, BlockPos pos, BlockPos other) {
        return side == state.getValue(FACING) && !canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, neighbor, level, pos, other);
    }

    @Override public void randomTick(BlockState state, ServerWorld level, BlockPos pos, Random random) {
        if (!living(level, pos.relative(state.getValue(FACING)))) {
            level.removeBlock(pos, false);
        } else if (state.getValue(AGE) < ResinCycle.SCAR_STAGES && random.nextInt(ResinCycle.GROWTH_DENOMINATOR) == 0) {
            level.setBlock(pos, state.setValue(AGE, state.getValue(AGE) + 1), 2);
        }
    }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos,
            PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (state.getValue(AGE) < ResinCycle.SCAR_STAGES || hand != Hand.MAIN_HAND) return ActionResultType.PASS;
        if (!level.isClientSide()) {
            if (!living(level, pos.relative(state.getValue(FACING)))) level.removeBlock(pos, false);
            else {
                Block.popResource(level, pos, WorkshopItems.INSTANCE.create("firstworks:resin"));
                level.setBlock(pos, state.setValue(AGE, 0), 2);
                level.playSound(null, pos, SoundBank.RESIN, SoundCategory.BLOCKS, .55F, 1.2F);
            }
        }
        return ActionResultType.SUCCESS;
    }
}
