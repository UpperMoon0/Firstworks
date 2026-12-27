package com.nstut.firstworks.registry;

import com.nstut.firstworks.Airflow;
import com.nstut.firstworks.AirPort;
import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.TuyereBlock;
import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.BellowsBlockEntity;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.brick_mold.BrickMoldBlockEntity;
import com.nstut.firstworks.content.basket.BasketBlockEntity;
import com.nstut.firstworks.content.loom.LoomBlockEntity;
import com.nstut.firstworks.content.loom.LoomBlock;
import com.nstut.firstworks.content.mortar.MortarBlockEntity;
import com.nstut.firstworks.content.quern.QuernBlockEntity;
import com.nstut.firstworks.CastingEntity;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Firstworks.MOD_ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BarrelBlockEntity>> BARREL = TYPES.register("barrel", () -> BlockEntityType.Builder.of(BarrelBlockEntity::new, BuiltInRegistries.BLOCK.stream().filter(BarrelBlock.class::isInstance).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LoomBlockEntity>> LOOM = TYPES.register("loom", () -> BlockEntityType.Builder.of(LoomBlockEntity::new, BuiltInRegistries.BLOCK.stream().filter(LoomBlock.class::isInstance).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BrickMoldBlockEntity>> BRICK_MOLD = TYPES.register("brick_mold", () -> BlockEntityType.Builder.of(BrickMoldBlockEntity::new, ModBlocks.BRICK_MOLD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasketBlockEntity>> BASKET = TYPES.register("basket", () -> BlockEntityType.Builder.of(BasketBlockEntity::new, ModBlocks.BASKET.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MortarBlockEntity>> MORTAR = TYPES.register("mortar_and_pestle", () -> BlockEntityType.Builder.of(MortarBlockEntity::new, ModBlocks.MORTAR_AND_PESTLE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<QuernBlockEntity>> QUERN = TYPES.register("quern", () -> BlockEntityType.Builder.of(QuernBlockEntity::new, ModBlocks.QUERN.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CastingEntity>> CASTING =
            TYPES.register("casting", () -> BlockEntityType.Builder.of(CastingEntity::new, ModBlocks.CRUCIBLE.get(),
                    ModBlocks.CASTING_MOLD.get(), ModBlocks.CASTING_CHANNEL.get(), ModBlocks.POURING_SPOUT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkshopBlockEntity>> WORKSHOP = TYPES.register("workshop", () -> BlockEntityType.Builder.of(WorkshopBlockEntity::new, ModBlocks.KILN.get(), ModBlocks.POTTERY_WHEEL.get(), ModBlocks.STONE_ANVIL.get(), ModBlocks.CRUCIBLE_FURNACE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.nstut.firstworks.AirPipeEntity>> AIR_PIPE =
            TYPES.register("tuyere", () -> BlockEntityType.Builder.of(com.nstut.firstworks.AirPipeEntity::new, ModBlocks.TUYERE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BellowsBlockEntity>> BELLOWS = TYPES.register("bellows", () -> BlockEntityType.Builder.of(BellowsBlockEntity::new, ModBlocks.BELLOWS.get()).build(null));

    public static void register(IEventBus bus) { TYPES.register(bus); bus.addListener(ModBlockEntities::registerCapabilities); }
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        // NeoForge supplies wrappers only for the exact BucketItem class, not subclasses.
        event.registerItem(Capabilities.FluidHandler.ITEM,
                (stack, context) -> new net.neoforged.neoforge.fluids.capability.wrappers.FluidBucketWrapper(stack),
                ModItems.TANNIN_SOLUTION_BUCKET.get());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, AIR_PIPE.get(), (pipe, side) ->
                !FirstworksConfig.ENABLE_AIR_AUTOMATION.get() ? null : new AirPort(new Airflow.Port(FirstworksConfig.AIR_PIPE_CAPACITY.get(), () ->
                        pipe.isRemoved() || pipe.getLevel() == null ? new Airflow.Grid()
                                : TuyereBlock.network(pipe.getLevel(), pipe.getBlockPos()))));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BELLOWS.get(), (pump, side) ->
                !FirstworksConfig.ENABLE_AIR_AUTOMATION.get() || side != null && side != pump.getBlockState().getValue(com.nstut.firstworks.content.BellowsBlock.FACING)
                        ? null : new AirPort(new Airflow.Port(false, true, FirstworksConfig.BELLOWS_CAPACITY.get(),
                        () -> pump.isRemoved() ? java.util.List.of() : java.util.List.of(pump.air))));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, WORKSHOP.get(), (smelter, side) ->
                !FirstworksConfig.ENABLE_AIR_AUTOMATION.get() || !smelter.getBlockState().is(ModBlocks.CRUCIBLE_FURNACE.get()) ? null
                        : new AirPort(new Airflow.Port(true, false, FirstworksConfig.SMELTER_AIR_CAPACITY.get(),
                        () -> smelter.isRemoved() ? java.util.List.of() : java.util.List.of(smelter.air))));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BARREL.get(), (barrel, side) -> barrel.getFluidHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BARREL.get(), (barrel, side) -> barrel.getItemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LOOM.get(), (loom, side) -> loom.getItemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BRICK_MOLD.get(), (mold, side) -> mold.getItemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BASKET.get(), (basket, side) -> basket.getItemHandler());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MORTAR.get(), (mortar, side) -> mortar.getItemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, QUERN.get(), (quern, side) -> quern.getItemHandler(side));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, WORKSHOP.get(), (workshop, side) -> workshop.getItemHandler(side));
    }
    private ModBlockEntities() {}
}
