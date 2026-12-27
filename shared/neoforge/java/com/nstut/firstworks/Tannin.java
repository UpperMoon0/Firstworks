package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

final class Tannin {
    static Supplier<BaseFlowingFluid.Source> source;
    static Supplier<BaseFlowingFluid.Flowing> flowing;
    private static Supplier<LiquidBlock> block;
    static Supplier<Item> bucket;
    static Supplier<Item> copperBucket, ironBucket, goldBucket;
    static Supplier<Item> clay;
    private static Supplier<FluidType> type;

    static boolean isBucket(ItemStack stack) {
        return stack.getItem() == bucket.get() || stack.getItem() == clay.get();
    }

    static void register(IEventBus bus, DeferredRegister.Items items) {
        DeferredRegister<Fluid> fluids = DeferredRegister.create(Registries.FLUID, "firstworks");
        DeferredRegister<FluidType> types = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, "firstworks");
        type = types.register("tannin_solution", () -> new FluidType(FluidType.Properties.create()
                .density(1000).viscosity(1000).canExtinguish(true).canConvertToSource(true)
                .supportsBoating(true).canHydrate(true)
                .sound(SoundActions.BUCKET_FILL, SoundBank.FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundBank.POUR)
                .descriptionId("fluid.firstworks.tannin_solution")) {});
        airType = types.register("compressed_air", () -> new FluidType(FluidType.Properties.create()
            .density(-1).viscosity(100).temperature(300)
            .descriptionId("fluid.firstworks.compressed_air")));
        air = fluids.register("compressed_air", () -> new BaseFlowingFluid.Source(airProperties()));
        airFlowing = fluids.register("flowing_compressed_air", () -> new BaseFlowingFluid.Flowing(airProperties()));
        copperType = types.register("molten_copper", () -> new FluidType(FluidType.Properties.create()
            .density(8000).viscosity(6000).temperature(1358).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_copper")));
        copper = fluids.register("molten_copper", () -> new BaseFlowingFluid.Source(copperProperties()));
        copperFlowing = fluids.register("flowing_molten_copper", () -> new BaseFlowingFluid.Flowing(copperProperties()));
        ironType = types.register("molten_iron", () -> new FluidType(FluidType.Properties.create()
            .density(7870).viscosity(6000).temperature(1398).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_iron")));
        iron = fluids.register("molten_iron", () -> new BaseFlowingFluid.Source(ironProperties()));
        ironFlowing = fluids.register("flowing_molten_iron", () -> new BaseFlowingFluid.Flowing(ironProperties()));
        goldType = types.register("molten_gold", () -> new FluidType(FluidType.Properties.create()
            .density(19300).viscosity(6000).temperature(1337).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_gold")));
        gold = fluids.register("molten_gold", () -> new BaseFlowingFluid.Source(goldProperties()));
        goldFlowing = fluids.register("flowing_molten_gold", () -> new BaseFlowingFluid.Flowing(goldProperties()));
        types.register(bus);
        source = fluids.register("tannin_solution", () -> new BaseFlowingFluid.Source(properties()));
        flowing = fluids.register("flowing_tannin_solution", () -> new BaseFlowingFluid.Flowing(properties()));
        DeferredRegister.Blocks blocks = DeferredRegister.createBlocks("firstworks");
        block = blocks.registerBlock("tannin_solution", props -> new LiquidBlock(source.get(), props),
                () -> Block.Properties.ofFullCopy(Blocks.WATER));
        copperBucket = items.registerItem("molten_copper_bucket", props -> new Item(props.stacksTo(1).craftRemainder(Items.BUCKET)));
        ironBucket = items.registerItem("molten_iron_bucket", props -> new Item(props.stacksTo(1).craftRemainder(Items.BUCKET)));
        goldBucket = items.registerItem("molten_gold_bucket", props -> new Item(props.stacksTo(1).craftRemainder(Items.BUCKET)));
        bucket = items.registerItem("tannin_solution_bucket",
                props -> new BucketItem(source.get(), props.stacksTo(1).craftRemainder(Items.BUCKET)));
        clay = items.registerItem("tannin_clay_bucket",
                props -> new ClayBucket(source.get(), props.craftRemainder(Firstworks.CLAY_BUCKET.get())));
        fluids.register(bus);
        blocks.register(bus);
    }

    static java.util.function.Supplier<FluidType> airType;
    static java.util.function.Supplier<BaseFlowingFluid.Source> air;
    static java.util.function.Supplier<BaseFlowingFluid.Flowing> airFlowing;

    private static BaseFlowingFluid.Properties airProperties() {
        return new BaseFlowingFluid.Properties(airType, air, airFlowing);
    }

    static java.util.function.Supplier<FluidType> copperType;
    static java.util.function.Supplier<BaseFlowingFluid.Source> copper;
    static java.util.function.Supplier<BaseFlowingFluid.Flowing> copperFlowing;

    private static BaseFlowingFluid.Properties copperProperties() {
        return new BaseFlowingFluid.Properties(copperType, copper, copperFlowing).bucket(copperBucket);
    }

    static java.util.function.Supplier<FluidType> ironType;
    static java.util.function.Supplier<BaseFlowingFluid.Source> iron;
    static java.util.function.Supplier<BaseFlowingFluid.Flowing> ironFlowing;

    private static BaseFlowingFluid.Properties ironProperties() {
        return new BaseFlowingFluid.Properties(ironType, iron, ironFlowing).bucket(ironBucket);
    }

    static java.util.function.Supplier<FluidType> goldType;
    static java.util.function.Supplier<BaseFlowingFluid.Source> gold;
    static java.util.function.Supplier<BaseFlowingFluid.Flowing> goldFlowing;

    private static BaseFlowingFluid.Properties goldProperties() {
        return new BaseFlowingFluid.Properties(goldType, gold, goldFlowing).bucket(goldBucket);
    }

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(type, source, flowing)
                .bucket(bucket).block(block).slopeFindDistance(4).levelDecreasePerBlock(1)
                .tickRate(5).explosionResistance(100F);
    }
}
