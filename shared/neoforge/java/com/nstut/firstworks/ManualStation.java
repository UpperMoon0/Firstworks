package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class ManualStation extends BaseEntityBlock {
    static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    static Supplier<BlockEntityType<ManualStationEntity>> TYPE;

    static void register(IEventBus bus, DeferredRegister.Items items) {
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : ManualData.BLOCKS) {
            Supplier<? extends Block> block = blocks.registerBlock(name, ManualStation::new,
                    () -> Properties.ofFullCopy(material(name)).sound(name.equals("brick_mold") ? SoundBank.TIMBER : SoundBank.MASONRY));
            variants.add(block);
            if (name.equals("mortar_and_pestle")) items.registerItem(name, props -> new HandheldMortar(block.get(), props));
            else items.registerSimpleBlockItem(name, block);
        }
        TYPE = types.register("manual_station", () -> {
            Block[] valid = variants.stream().map(Supplier::get).toArray(Block[]::new);
            return new BlockEntityType<>(ManualStationEntity::new, valid);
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

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    private static final MapCodec<ManualStation> CODEC = simpleCodec(ManualStation::new);

    @Override public MapCodec<ManualStation> codec() { return CODEC; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ManualStationEntity(pos, state);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        return use(state, level, pos, player, InteractionHand.MAIN_HAND, hit);
    }

    @Override protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return use(state, level, pos, player, hand, hit);
    }

    private InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ManualStationEntity)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            ManualStationEntity station = (ManualStationEntity) level.getBlockEntity(pos);
            station.interact(player, player.getItemInHand(hand), name(),
                    ManualInventory.action(name(), hit.getDirection() == Direction.UP,
                            hit.getLocation().x - pos.getX(), hit.getLocation().z - pos.getZ()), level.getGameTime());
        }
        return InteractionResult.SUCCESS;
    }

    String name() { return BuiltInRegistries.BLOCK.getKey(this).getPath(); }

    private static final VoxelShape MOLD = Shapes.or(
            Block.box(2, 0, 4, 14, 1, 12),
            Block.box(2, 0, 4, 14, 4, 5),
            Block.box(2, 0, 11, 14, 4, 12),
            Block.box(2, 0, 5, 3, 4, 11),
            Block.box(13, 0, 5, 14, 4, 11));
    private static final VoxelShape SIDEWAYS = Shapes.or(
            Block.box(4, 0, 2, 12, 1, 14),
            Block.box(4, 0, 2, 5, 4, 14),
            Block.box(11, 0, 2, 12, 4, 14),
            Block.box(5, 0, 2, 11, 4, 3),
            Block.box(5, 0, 13, 11, 4, 14));
    private static final VoxelShape WHEEL = Shapes.or(
            Block.box(2.0, 0.0, 2.0, 5.0, 7.0, 5.0),
            Block.box(11.0, 0.0, 2.0, 14.0, 7.0, 5.0),
            Block.box(2.0, 0.0, 11.0, 5.0, 7.0, 14.0),
            Block.box(11.0, 0.0, 11.0, 14.0, 7.0, 14.0),
            Block.box(2.0, 5.5, 3.0, 14.0, 7.0, 5.0),
            Block.box(2.0, 5.5, 11.0, 14.0, 7.0, 13.0),
            Block.box(7.2, 1.5, 7.2, 8.8, 9.2, 8.8),
            Block.box(3.7, 2.3, 3.7, 12.3, 3.1, 12.3),
            Block.box(2.8, 8.1, 2.8, 13.2, 9.15, 13.2));
    private static final VoxelShape MORTAR = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(4, 2, 3, 12, 6, 5),
            Block.box(4, 2, 11, 12, 6, 13),
            Block.box(3, 2, 5, 5, 6, 11),
            Block.box(11, 2, 5, 13, 6, 11));
    private static final VoxelShape QUERN = Shapes.or(
            Block.box(1, 0, 1, 15, 6.5, 15),
            Block.box(2.5, 6.5, 2.5, 13.5, 9, 13.5),
            Block.box(7, 9, 7, 9, 12, 9));

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        switch (name()) {
            case "brick_mold": return state.getValue(FACING).getAxis() == Direction.Axis.X ? SIDEWAYS : MOLD;
            case "mortar_and_pestle": return MORTAR;
            case "pottery_wheel": return WHEEL;
            default: return QUERN;
        }
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || !"pottery_wheel".equals(name())) return null;
        return createTickerHelper(type, TYPE.get(), (world, pos, current, wheel) -> wheel.coolWheel());
    }
}
