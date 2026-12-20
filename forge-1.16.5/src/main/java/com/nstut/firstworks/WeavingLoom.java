package com.nstut.firstworks;

import net.minecraft.util.math.RayTraceContext;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ContainerBlock;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.Item;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.IntegerProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WeavingLoom extends ContainerBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty SHUTTLE = IntegerProperty.create("shuttle", 0, 8);
    static Supplier<TileEntityType<WeavingLoomEntity>> TYPE;

    static final List<Block> scripted = new ArrayList<>();

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<TileEntityType<?>> types = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : LoomData.BLOCKS) {
            Supplier<? extends Block> block = blocks.register(name, () -> new WeavingLoom(Properties.of(Material.WOOD)));
            variants.add(block);
            items.register(name, () -> new BlockItem(block.get(), CreativeGroup.properties()));
        }
        TYPE = types.register("loom", () -> {
            Block[] valid = java.util.stream.Stream.concat(variants.stream().map(Supplier::get), scripted.stream())
                    .toArray(Block[]::new);
            return TileEntityType.Builder.of(WeavingLoomEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    WeavingLoom(Properties props) {
        super(props.strength(2.5F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(SHUTTLE, 0));
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING, SHUTTLE);
    }

    @Override public BlockRenderType getRenderShape(BlockState state) { return BlockRenderType.MODEL; }

    @Override public TileEntity newBlockEntity(IBlockReader level) { return new WeavingLoomEntity(); }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WeavingLoomEntity)) return ActionResultType.PASS;
        if (!level.isClientSide()) {
            WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(pos);
            loom.transfer(player, player.getItemInHand(hand));
            updateShuttle(level, pos, state, loom);
        }
        return ActionResultType.SUCCESS;
    }

    @Override public void onRemove(BlockState state, World level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WeavingLoomEntity) {
            WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, loom.slots.input);
            Block.popResource(level, pos, loom.slots.output);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    private static final VoxelShape[] FRAMES = new VoxelShape[4];
    static {
        for (int turns = 0; turns < 4; turns++) {
            VoxelShape frame = VoxelShapes.empty();
            for (double[] b : LoomShape.frame(turns)) frame = VoxelShapes.or(frame, bounds(b));
            FRAMES[turns] = frame;
        }
    }

    private static VoxelShape bounds(double[] b) {
        return Block.box(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    private int turns(BlockState state) {
        switch (state.getValue(FACING)) {
            case EAST: return 1;
            case SOUTH: return 2;
            case WEST: return 3;
            default: return 0;
        }
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        int turns = turns(state);
        Object entity = level.getBlockEntity(pos);
        if (!(entity instanceof WeavingLoomEntity)) return FRAMES[turns];
        WeavingLoomEntity loom = (WeavingLoomEntity) entity;
        double[] grip = LoomShape.grip(turns, loom.slots, loom.display);
        return grip == null ? FRAMES[turns] : VoxelShapes.or(FRAMES[turns], bounds(grip));
    }

    @Override public VoxelShape getCollisionShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        return FRAMES[turns(state)];
    }

    static LoomAim track(World level, BlockPos pos, BlockState state, PlayerEntity player) {
        net.minecraft.util.math.vector.Vector3d eye = player.getEyePosition(1);
        net.minecraft.util.math.vector.Vector3d look = player.getLookAngle();
        LoomAim aim = LoomAim.intersect(state.getValue(FACING).toString(), eye.x - pos.getX(),
                eye.y - pos.getY(), eye.z - pos.getZ(), look.x, look.y, look.z, player.getAttributeValue(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()));
        if (aim == null) return null;
        RayTraceResult ray = level.clip(new RayTraceContext(eye, eye.add(look.scale(aim.distance)),
                RayTraceContext.BlockMode.COLLIDER, RayTraceContext.FluidMode.NONE, player));
        if (ray.getType() == RayTraceResult.Type.BLOCK && !pos.equals(((BlockRayTraceResult) ray).getBlockPos())) return null;
        return aim;
    }

    static void sample(World level, BlockPos pos, BlockState state, PlayerEntity player, WeavingLoomEntity loom, boolean assisted) {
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
        RayTraceResult ray = player.pick(player.getAttributeValue(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()), 1, false);
        if (ray.getType() != RayTraceResult.Type.BLOCK || !pos.equals(((BlockRayTraceResult) ray).getBlockPos()))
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

    private static void updateShuttle(World level, BlockPos pos, BlockState state, WeavingLoomEntity loom) {
        int step = Math.round(loom.slots.shuttle * 8);
        if (step != state.getValue(SHUTTLE)) level.setBlock(pos, state.setValue(SHUTTLE, step), 3);
    }
}
