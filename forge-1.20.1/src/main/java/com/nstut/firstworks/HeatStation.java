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
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class HeatStation extends BaseEntityBlock {
    @Override public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        Object entity = level.getBlockEntity(pos);
        if (!(entity instanceof HeatStationEntity)) return;
        StationCue.ambient(((HeatStationEntity) entity).display, random::nextInt, random::nextDouble,
                (type, height, vx, vy, vz) -> level.addParticle(
                        type == StationCue.Particle.SMOKE ? net.minecraft.core.particles.ParticleTypes.SMOKE
                                : type == StationCue.Particle.FLAME ? net.minecraft.core.particles.ParticleTypes.SMALL_FLAME
                                : net.minecraft.core.particles.ParticleTypes.LAVA,
                        pos.getX() + .5, pos.getY() + height, pos.getZ() + .5, vx, vy, vz));
    }

    static final String[] NAMES = {"kiln", "crucible_furnace", "stone_anvil", "bellows"};
    private final HeatInventory.Station station;

    static HeatInventory.Station kind(BlockState state) {
        return ((HeatStation) state.getBlock()).station;
    }

    private static HeatInventory.Station station(String name) {
        return name.equals("bellows") ? null : HeatInventory.Station.valueOf(name.toUpperCase(java.util.Locale.ROOT));
    }

    static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    static final IntegerProperty LIGHT = IntegerProperty.create("heat_light", 0, 12);
    static Supplier<BlockEntityType<HeatStationEntity>> TYPE;

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<BlockEntityType<?>> types = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : NAMES) {
            Supplier<? extends Block> block = blocks.register(name, () -> new HeatStation(name, Properties.of()));
            variants.add(block);
            items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        AirPipeEntity.TYPE = types.register("tuyere", () -> {
            Block[] valid = ForgeRegistries.BLOCKS.getValues().stream().filter(TuyereBlock.class::isInstance).toArray(Block[]::new);
            return BlockEntityType.Builder.of(AirPipeEntity::new, valid).build(null);
        });
        CastingEntity.TYPE = types.register("casting", () -> {
            Block[] valid = ForgeRegistries.BLOCKS.getValues().stream().filter(CastingBlock.class::isInstance).toArray(Block[]::new);
            return BlockEntityType.Builder.of(CastingEntity::new, valid).build(null);
        });
        TYPE = types.register("thermal_station", () -> {
            Block[] valid = variants.stream().map(Supplier::get).toArray(Block[]::new);
            return BlockEntityType.Builder.of(HeatStationEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    HeatStation(String name, Properties props) {
        super(props.strength(name.equals("stone_anvil") ? 1.5F : 2, name.equals("bellows") ? 3 : 6)
                .sound(name.equals("bellows") ? SoundBank.TIMBER : SoundBank.MASONRY).noOcclusion()
                .lightLevel(state -> state.getValue(LIGHT)));
        station = station(name);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIGHT, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIGHT);
    }

    @Override public RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeatStationEntity(pos, state);
    }

    @Override public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE && CastingBlock.placing(player.getMainHandItem())) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof HeatStationEntity)) return InteractionResult.PASS;
        if (!level.isClientSide()) {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator()) return InteractionResult.SUCCESS;
            if (station == null) {
                BlockPos target = pos.relative(state.getValue(FACING));
                HeatStationEntity pump = (HeatStationEntity) level.getBlockEntity(pos);
                if (pump.blow(player, target)) pump.press();
            } else {
                String action = hit.getDirection() == Direction.UP
                        ? HeatInventory.action(state.getValue(FACING).toString(), hit.getLocation().x - pos.getX(),
                                hit.getLocation().y - pos.getY(), hit.getLocation().z - pos.getZ()) : "none";
                ((HeatStationEntity) level.getBlockEntity(pos)).interact(player, station, action);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof HeatStationEntity) {
            HeatStationEntity stationEntity = (HeatStationEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, stationEntity.automation.drop(stationEntity.slots.input, station));
            Block.popResource(level, pos, stationEntity.automation.drop(stationEntity.slots.output, station));
            Block.popResource(level, pos, stationEntity.automation.drop(stationEntity.slots.mold, station));
            Block.popResource(level, pos, stationEntity.automation.drop(stationEntity.slots.fuel, station));
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, station == null ? context.getHorizontalDirection() : context.getHorizontalDirection().getOpposite());
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TYPE.get(), (world, pos, current, stationEntity) -> {
            stationEntity.advance();
        });
    }

    private static final VoxelShape[][] PARTS = new VoxelShape[4][4];
    static {
        for (int i = 0; i < 4; i++) {
            PARTS[0][i] = Shapes.or(
                    rotate(i, 1.0, 0.0, 1.0, 15.0, 2.0, 15.0),
                    rotate(i, 1.0, 2.0, 1.0, 4.0, 11.0, 15.0),
                    rotate(i, 12.0, 2.0, 1.0, 15.0, 11.0, 15.0),
                    rotate(i, 4.0, 2.0, 12.0, 12.0, 11.0, 15.0),
                    rotate(i, 4.0, 2.0, 1.0, 12.0, 3.0, 12.0),
                    rotate(i, 1.0, 11.0, 1.0, 6.0, 13.0, 15.0),
                    rotate(i, 10.0, 11.0, 1.0, 15.0, 13.0, 15.0),
                    rotate(i, 6.0, 11.0, 1.0, 10.0, 13.0, 6.0),
                    rotate(i, 6.0, 11.0, 10.0, 10.0, 13.0, 15.0),
                    rotate(i, 5.0, 13.0, 5.0, 6.0, 15.0, 11.0),
                    rotate(i, 10.0, 13.0, 5.0, 11.0, 15.0, 11.0),
                    rotate(i, 6.0, 13.0, 5.0, 10.0, 15.0, 6.0),
                    rotate(i, 6.0, 13.0, 10.0, 10.0, 15.0, 11.0),
                    rotate(i, 4.75, 15.0, 4.75, 6.0, 16.0, 11.25),
                    rotate(i, 10.0, 15.0, 4.75, 11.25, 16.0, 11.25),
                    rotate(i, 6.0, 15.0, 4.75, 10.0, 16.0, 6.0),
                    rotate(i, 6.0, 15.0, 10.0, 10.0, 16.0, 11.25),
                    rotate(i, 4.0, 3.0, 3.0, 4.5, 10.9, 12.0),
                    rotate(i, 11.5, 3.0, 3.0, 12.0, 10.9, 12.0),
                    rotate(i, 4.5, 3.0, 11.5, 11.5, 10.9, 12.0),
                    rotate(i, 4.5, 3.0, 3.0, 11.5, 3.3, 11.5),
                    rotate(i, 4.5, 4.4, 2.0, 11.5, 5.0, 10.5),
                    rotate(i, 4.0, 3.0, 1.0, 4.5, 11.0, 3.0),
                    rotate(i, 11.5, 3.0, 1.0, 12.0, 11.0, 3.0),
                    rotate(i, 4.5, 10.4, 1.4, 11.5, 11.0, 3.0));
            PARTS[1][i] = Shapes.or(
                    rotate(i, 1.0, 0.0, 1.0, 15.0, 2.0, 15.0),
                    rotate(i, 1.0, 2.0, 1.0, 4.2, 11.5, 15.0),
                    rotate(i, 11.8, 2.0, 1.0, 15.0, 11.5, 15.0),
                    rotate(i, 4.2, 2.0, 11.5, 11.8, 11.5, 15.0),
                    rotate(i, 4.2, 2.0, 1.0, 11.8, 5.2, 4.2),
                    rotate(i, 4.5, 8.5, 3.5, 11.5, 9.5, 10.5),
                    rotate(i, 4.5, 9.5, 3.5, 5.5, 12.5, 10.5),
                    rotate(i, 10.5, 9.5, 3.5, 11.5, 12.5, 10.5),
                    rotate(i, 5.5, 9.5, 3.5, 10.5, 12.5, 4.5),
                    rotate(i, 5.5, 9.5, 9.5, 10.5, 12.5, 10.5),
                    rotate(i, 6.0, 2.8, -0.3, 10.0, 5.7, 1.0));
            PARTS[2][i] = Shapes.or(
                    rotate(i, 2, 0, 2, 14, 2.5, 14),
                    rotate(i, 3, 2.5, 3, 13, 4.2, 13),
                    rotate(i, 5, 4.2, 5, 11, 7.2, 11),
                    rotate(i, 3, 7.2, 3, 13, 9.4, 13),
                    rotate(i, 2, 9.4, 3, 14, 10.6, 13),
                    rotate(i, 5, 8, 1.5, 11, 9.7, 4),
                    rotate(i, 6, 8.3, 0.5, 10, 9.7, 1.5),
                    rotate(i, 6, 3.4, 1.7, 10, 5.2, 4.7));
            PARTS[3][i] = Shapes.or(
                    rotate(i, 1.5, 0.0, 2.5, 14.5, 3.45, 14.0),
                    rotate(i, 2.3, 3.0, 3.6, 13.7, 6.9, 12.4),
                    rotate(i, 2.0, 6.5, 3.0, 14.0, 9.7, 14.6),
                    rotate(i, 7.0, 1.35, 0.0, 9.0, 3.2, 4.2));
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
        if (station == HeatInventory.Station.CRUCIBLE_FURNACE) return Block.box(1, 0, 1, 15, 16, 15);
        return PARTS[station == null ? 3 : station.ordinal()][turns(state)];
    }
}
