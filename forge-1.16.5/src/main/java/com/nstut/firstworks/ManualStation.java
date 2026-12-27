package com.nstut.firstworks;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.ContainerBlock;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.Item;
import net.minecraft.state.DirectionProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.shapes.VoxelShapes;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class ManualStation extends ContainerBlock {
    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static Supplier<TileEntityType<ManualStationEntity>> TYPE;

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<TileEntityType<?>> types = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : ManualData.BLOCKS) {
            Supplier<? extends Block> block = blocks.register(name, () -> new ManualStation(Properties.copy(material(name)).sound(name.equals("brick_mold") ? SoundBank.TIMBER : SoundBank.MASONRY)));
            variants.add(block);
            items.register(name, () -> name.equals("mortar_and_pestle") ? new HandheldMortar(block.get(), CreativeGroup.properties()) : new BlockItem(block.get(), CreativeGroup.properties()));
        }
        TYPE = types.register("manual_station", () -> {
            Block[] valid = variants.stream().map(Supplier::get).toArray(Block[]::new);
            return TileEntityType.Builder.of(ManualStationEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    private static Block material(String name) {
        if (name.equals("brick_mold")) return Blocks.OAK_PLANKS;
        return name.equals("pottery_wheel") ? Blocks.SMOOTH_STONE : Blocks.STONE;
    }

    ManualStation(Properties props) {
        super(props.noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override public BlockRenderType getRenderShape(BlockState state) { return BlockRenderType.MODEL; }

    @Override public TileEntity newBlockEntity(IBlockReader level) { return new ManualStationEntity(); }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ManualStationEntity)) return ActionResultType.PASS;
        if (!level.isClientSide()) {
            ManualStationEntity station = (ManualStationEntity) level.getBlockEntity(pos);
            station.interact(player, player.getItemInHand(hand), name(),
                    ManualInventory.action(name(), hit.getDirection() == Direction.UP,
                            hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ()), level.getGameTime());
        }
        return ActionResultType.SUCCESS;
    }

    @Override public void setPlacedBy(World level, BlockPos pos, BlockState state,
            net.minecraft.entity.LivingEntity placer, net.minecraft.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (stack.getItem() instanceof HandheldMortar && level.getBlockEntity(pos) != null) {
            level.getBlockEntity(pos).getTileData().putInt("FirstworksWear", stack.getDamageValue());
            level.getBlockEntity(pos).setChanged();
        }
    }

    @Override public void onRemove(BlockState state, World level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof ManualStationEntity) {
            ManualStationEntity station = (ManualStationEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, station.automation.drop(station.slots.input, name()));
            Block.popResource(level, pos, station.automation.drop(station.slots.catalyst, name()));
            Block.popResource(level, pos, station.automation.drop(station.slots.output, name()));
        }
        super.onRemove(state, level, pos, next, moved);
    }

    String name() { return ForgeRegistries.BLOCKS.getKey(this).getPath(); }

    private static final VoxelShape MOLD = VoxelShapes.or(
            Block.box(2, 0, 4, 14, 1, 12),
            Block.box(2, 0, 4, 14, 4, 5),
            Block.box(2, 0, 11, 14, 4, 12),
            Block.box(2, 0, 5, 3, 4, 11),
            Block.box(13, 0, 5, 14, 4, 11));
    private static final VoxelShape SIDEWAYS = VoxelShapes.or(
            Block.box(4, 0, 2, 12, 1, 14),
            Block.box(4, 0, 2, 5, 4, 14),
            Block.box(11, 0, 2, 12, 4, 14),
            Block.box(5, 0, 2, 11, 4, 3),
            Block.box(5, 0, 13, 11, 4, 14));
    private static final VoxelShape WHEEL = VoxelShapes.or(
            Block.box(2.0, 0.0, 2.0, 5.0, 7.0, 5.0),
            Block.box(11.0, 0.0, 2.0, 14.0, 7.0, 5.0),
            Block.box(2.0, 0.0, 11.0, 5.0, 7.0, 14.0),
            Block.box(11.0, 0.0, 11.0, 14.0, 7.0, 14.0),
            Block.box(2.0, 5.5, 3.0, 14.0, 7.0, 5.0),
            Block.box(2.0, 5.5, 11.0, 14.0, 7.0, 13.0),
            Block.box(7.2, 1.5, 7.2, 8.8, 9.2, 8.8),
            Block.box(3.7, 2.3, 3.7, 12.3, 3.1, 12.3),
            Block.box(2.8, 8.1, 2.8, 13.2, 9.15, 13.2));
    private static final VoxelShape MORTAR = VoxelShapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(4, 2, 3, 12, 6, 5),
            Block.box(4, 2, 11, 12, 6, 13),
            Block.box(3, 2, 5, 5, 6, 11),
            Block.box(11, 2, 5, 13, 6, 11));
    private static final VoxelShape QUERN = VoxelShapes.or(
            Block.box(1, 0, 1, 15, 6.5, 15),
            Block.box(2.5, 6.5, 2.5, 13.5, 9, 13.5),
            Block.box(7, 9, 7, 9, 12, 9));

    @Override public BlockState getStateForPlacement(BlockItemUseContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context) {
        switch (name()) {
            case "brick_mold": return state.getValue(FACING).getAxis() == Direction.Axis.X ? SIDEWAYS : MOLD;
            case "mortar_and_pestle": return MORTAR;
            case "pottery_wheel": return WHEEL;
            default: return QUERN;
        }
    }
}
