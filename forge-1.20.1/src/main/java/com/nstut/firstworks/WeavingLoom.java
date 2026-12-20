package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WeavingLoom extends BaseEntityBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty SHUTTLE = IntegerProperty.create("shuttle", 0, 8);
    static Supplier<BlockEntityType<WeavingLoomEntity>> TYPE;

    static final List<Block> scripted = new ArrayList<>();

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : LoomData.BLOCKS) {
            Supplier<? extends Block> block = blocks.register(name, () -> new WeavingLoom(Properties.of()));
            variants.add(block);
            items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        TYPE = types.register("loom", () -> {
            Block[] valid = java.util.stream.Stream.concat(variants.stream().map(Supplier::get), scripted.stream())
                    .toArray(Block[]::new);
            return BlockEntityType.Builder.of(WeavingLoomEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    WeavingLoom(Properties props) {
        super(props.strength(2.5F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHUTTLE, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHUTTLE);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WeavingLoomEntity(pos, state);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WeavingLoomEntity)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(pos);
            if (!loom.transfer(player, player.getItemInHand(hand)) && player.mayBuild() && player.isAlive() && !player.isSpectator() && hand == InteractionHand.MAIN_HAND) {
                sample(level, pos, state, player, loom, false);
            } else {
                updateShuttle(level, pos, state, loom);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WeavingLoomEntity) {
            WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, loom.slots.input);
            Block.popResource(level, pos, loom.slots.output);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE.get(), (world, pos, current, loom) -> {
            if (loom.slots.tick()) loom.inventoryChanged();
        });
    }

    private static final VoxelShape[] FRAMES = new VoxelShape[4];
    static {
        for (int i = 0; i < 4; i++) {
            FRAMES[i] = Shapes.or(
                    rotate(i, 0.75, 0, 2, 4.25, 1.75, 14),
                    rotate(i, 11.75, 0, 2, 15.25, 1.75, 14),
                    rotate(i, 1.25, 1, 6.25, 3.75, 15, 9.75),
                    rotate(i, 12.25, 1, 6.25, 14.75, 15, 9.75),
                    rotate(i, 0.5, 13.75, 5.25, 15.5, 16, 10.75),
                    rotate(i, 2.5, 2.75, 5.5, 13.5, 4.25, 10.5),
                    rotate(i, 3, 11.5, 5.75, 13, 13, 10.25),
                    rotate(i, 3, 5.25, 5.75, 13, 6.75, 10.25));
        }
    }

    private static VoxelShape rotate(int turns, double x, double y, double z, double x2, double y2, double z2) {
        if (turns == 0) return Block.box(x, y, z, x2, y2, z2);
        return rotate(turns - 1, 16 - z2, y, x, 16 - z, y2, x2);
    }

    private int turns(BlockState state) {
        switch (state.getValue(FACING)) {
            case EAST: return 1;
            case SOUTH: return 2;
            case WEST: return 3;
            default: return 0;
        }
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        // Keep a continuous selection surface for the aim samples between the shuttle endpoints.
        int turns = turns(state);
        return Shapes.or(FRAMES[turns], rotate(turns, 1.3, 8, 4.45, 14.7, 10, 6.25));
    }

    @Override public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FRAMES[turns(state)];
    }

    static LoomAim track(Level level, BlockPos pos, BlockState state, Player player) {
        net.minecraft.world.phys.Vec3 eye = player.getEyePosition();
        net.minecraft.world.phys.Vec3 look = player.getLookAngle();
        LoomAim aim = LoomAim.intersect(state.getValue(FACING).toString(), eye.x - pos.getX(),
                eye.y - pos.getY(), eye.z - pos.getZ(), look.x, look.y, look.z, player.getBlockReach());
        if (aim == null) return null;
        HitResult ray = player.pick(aim.distance, 1, false);
        if (ray.getType() == HitResult.Type.BLOCK && !pos.equals(((BlockHitResult) ray).getBlockPos())) return null;
        return aim;
    }

    static void sample(Level level, BlockPos pos, BlockState state, Player player, WeavingLoomEntity loom, boolean assisted) {
        LoomAim aim = track(level, pos, state, player);
        if (aim == null) {
            loom.slots.release(player.getUUID());
            return;
        }
        if (loom.slots.gripping(player.getUUID())) {
            // Retain an existing grip through the open frame. A new grip still needs a shuttle hit.
            loom.guide(player, level.getGameTime(), Math.max(0, Math.min(1, aim.across)),
                    Math.min(1, aim.height), LoomAim.DEPTH, assisted);
            updateShuttle(level, pos, state, loom);
            return;
        }
        HitResult ray = player.pick(player.getBlockReach(), 1, false);
        if (ray.getType() != HitResult.Type.BLOCK || !pos.equals(((BlockHitResult) ray).getBlockPos()))
            return;
        double x = ray.getLocation().x - pos.getX();
        double y = ray.getLocation().y - pos.getY();
        double z = ray.getLocation().z - pos.getZ();
        Direction facing = state.getValue(FACING);
        double across = facing == Direction.EAST ? z : facing == Direction.WEST ? 1 - z
                : facing == Direction.SOUTH ? 1 - x : x;
        double depth = facing == Direction.EAST ? 1 - x : facing == Direction.WEST ? x
                : facing == Direction.SOUTH ? 1 - z : z;
        loom.guide(player, level.getGameTime(), across, y, depth, assisted);
        updateShuttle(level, pos, state, loom);
    }

    private static void updateShuttle(Level level, BlockPos pos, BlockState state, WeavingLoomEntity loom) {
        int step = Math.round(loom.slots.shuttle * 8);
        if (step != state.getValue(SHUTTLE)) level.setBlock(pos, state.setValue(SHUTTLE, step), 3);
    }
}
