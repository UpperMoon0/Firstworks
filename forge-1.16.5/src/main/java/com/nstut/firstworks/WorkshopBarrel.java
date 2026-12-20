package com.nstut.firstworks;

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
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityType;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class WorkshopBarrel extends ContainerBlock {
    static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    static Supplier<TileEntityType<WorkshopBarrelEntity>> TYPE;

    static final List<Block> scripted = new ArrayList<>();

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        DeferredRegister<TileEntityType<?>> types = DeferredRegister.create(ForgeRegistries.TILE_ENTITIES, "firstworks");
        List<Supplier<? extends Block>> variants = new ArrayList<>();
        for (String name : BarrelData.BLOCKS) {
            Supplier<? extends Block> block = blocks.register(name, () -> new WorkshopBarrel(Properties.of(Material.WOOD)));
            variants.add(block);
            items.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        }
        TYPE = types.register("barrel", () -> {
            Block[] valid = java.util.stream.Stream.concat(variants.stream().map(Supplier::get), scripted.stream())
                    .toArray(Block[]::new);
            return TileEntityType.Builder.of(WorkshopBarrelEntity::new, valid).build(null);
        });
        blocks.register(bus);
        types.register(bus);
    }

    WorkshopBarrel(Properties props) {
        super(props.strength(2.5F).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(SEALED, false));
    }

    @Override protected void createBlockStateDefinition(StateContainer.Builder<Block, BlockState> builder) {
        builder.add(SEALED);
    }

    @Override public BlockRenderType getRenderShape(BlockState state) { return BlockRenderType.MODEL; }

    @Override public TileEntity newBlockEntity(IBlockReader level) { return new WorkshopBarrelEntity(); }

    @Override public ActionResultType use(BlockState state, World level, BlockPos pos, PlayerEntity player,
            Hand hand, BlockRayTraceResult hit) {
        if (!(level.getBlockEntity(pos) instanceof WorkshopBarrelEntity)) return ActionResultType.PASS;
        if (!state.getValue(SEALED) && hand == Hand.MAIN_HAND && player.getMainHandItem().isEmpty()
                && (player.getOffhandItem().getItem() == Items.WATER_BUCKET
                || player.getOffhandItem().getItem() == Items.BUCKET
                || Tannin.isBucket(player.getOffhandItem())
                || WorkshopItems.INSTANCE.waterBottle(player.getOffhandItem())
                || player.getOffhandItem().getItem() instanceof ClayBucket)) return ActionResultType.PASS;
        if (!level.isClientSide()) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
            barrel.interact(player, player.getItemInHand(hand), state.getValue(SEALED),
                    sealed -> level.setBlock(pos, state.setValue(SEALED, sealed), 3));
        }
        return ActionResultType.SUCCESS;
    }

    @Override public void onRemove(BlockState state, World level, BlockPos pos, BlockState next, boolean moved) {
        if (next.getBlock() == this) return;
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
            Block.popResource(level, pos, barrel.slots.input);
            Block.popResource(level, pos, barrel.slots.output);
        }
        super.onRemove(state, level, pos, next, moved);
    }

    @Override public void handleRain(World level, BlockPos pos) {
        if (!level.isClientSide() && !level.getBlockState(pos).getValue(SEALED)
                && level.getBlockEntity(pos) instanceof WorkshopBarrelEntity) {
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
            if (barrel.slots.process.rain()) barrel.inventoryChanged();
        }
    }
}
