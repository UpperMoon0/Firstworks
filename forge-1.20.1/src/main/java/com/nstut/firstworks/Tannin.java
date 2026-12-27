package com.nstut.firstworks;

import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;
import net.minecraftforge.common.SoundActions;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidType;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class Tannin {
    static Supplier<ForgeFlowingFluid.Source> source;
    static Supplier<ForgeFlowingFluid.Flowing> flowing;
    private static Supplier<LiquidBlock> block;
    static Supplier<Item> bucket;
    static Supplier<Item> copperBucket, ironBucket, goldBucket;
    static Supplier<Item> clay;
    private static Supplier<FluidType> type;

    static boolean isBucket(ItemStack stack) {
        return stack.getItem() == bucket.get() || stack.getItem() == clay.get();
    }

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Fluid> fluids = DeferredRegister.create(ForgeRegistries.FLUIDS, "firstworks");
        DeferredRegister<FluidType> types = DeferredRegister.create(ForgeRegistries.Keys.FLUID_TYPES, "firstworks");
        type = types.register("tannin_solution", () -> new FluidType(FluidType.Properties.create()
                .density(1000).viscosity(1000).canExtinguish(true).canConvertToSource(true)
                .supportsBoating(true).canHydrate(true)
                .sound(SoundActions.BUCKET_FILL, SoundBank.FILL)
                .sound(SoundActions.BUCKET_EMPTY, SoundBank.POUR)
                .descriptionId("fluid.firstworks.tannin_solution")) {
            @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                consumer.accept(new IClientFluidTypeExtensions() {
                    @Override public ResourceLocation getStillTexture() { return new ResourceLocation("block/water_still"); }
                    @Override public ResourceLocation getFlowingTexture() { return new ResourceLocation("block/water_flow"); }
                    @Override public ResourceLocation getOverlayTexture() { return new ResourceLocation("block/water_overlay"); }
                    @Override public int getTintColor() { return 0xFF6B3F22; }
                });
            }
        });
        airType = types.register("compressed_air", () -> new FluidType(FluidType.Properties.create()
            .density(-1).viscosity(100).temperature(300)
            .descriptionId("fluid.firstworks.compressed_air")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return new ResourceLocation("firstworks", "block/compressed_air"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
        air = fluids.register("compressed_air", () -> new ForgeFlowingFluid.Source(airProperties()));
        airFlowing = fluids.register("flowing_compressed_air", () -> new ForgeFlowingFluid.Flowing(airProperties()));
        copperType = types.register("molten_copper", () -> new FluidType(FluidType.Properties.create()
            .density(8000).viscosity(6000).temperature(1358).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_copper")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return new ResourceLocation("firstworks", "block/molten_copper"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
        copper = fluids.register("molten_copper", () -> new ForgeFlowingFluid.Source(copperProperties()));
        copperFlowing = fluids.register("flowing_molten_copper", () -> new ForgeFlowingFluid.Flowing(copperProperties()));
        ironType = types.register("molten_iron", () -> new FluidType(FluidType.Properties.create()
            .density(7870).viscosity(6000).temperature(1398).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_iron")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return new ResourceLocation("firstworks", "block/molten_iron"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
        iron = fluids.register("molten_iron", () -> new ForgeFlowingFluid.Source(ironProperties()));
        ironFlowing = fluids.register("flowing_molten_iron", () -> new ForgeFlowingFluid.Flowing(ironProperties()));
        goldType = types.register("molten_gold", () -> new FluidType(FluidType.Properties.create()
            .density(19300).viscosity(6000).temperature(1337).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_gold")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return new ResourceLocation("firstworks", "block/molten_gold"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
        gold = fluids.register("molten_gold", () -> new ForgeFlowingFluid.Source(goldProperties()));
        goldFlowing = fluids.register("flowing_molten_gold", () -> new ForgeFlowingFluid.Flowing(goldProperties()));
        types.register(bus);
        source = fluids.register("tannin_solution", () -> new ForgeFlowingFluid.Source(properties()));
        flowing = fluids.register("flowing_tannin_solution", () -> new ForgeFlowingFluid.Flowing(properties()));
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        block = blocks.register("tannin_solution", () -> new LiquidBlock(source, Block.Properties.copy(Blocks.WATER)));
        copperBucket = items.register("molten_copper_bucket", () -> new Item(new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        ironBucket = items.register("molten_iron_bucket", () -> new Item(new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        goldBucket = items.register("molten_gold_bucket", () -> new Item(new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        bucket = items.register("tannin_solution_bucket",
                () -> new BucketItem(source, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        clay = items.register("tannin_clay_bucket",
                () -> new ClayBucket(source.get(), new Item.Properties().craftRemainder(Firstworks.CLAY_BUCKET.get())));
        fluids.register(bus);
        blocks.register(bus);
    }

    static java.util.function.Supplier<FluidType> airType;
    static java.util.function.Supplier<ForgeFlowingFluid.Source> air;
    static java.util.function.Supplier<ForgeFlowingFluid.Flowing> airFlowing;

    private static ForgeFlowingFluid.Properties airProperties() {
        return new ForgeFlowingFluid.Properties(airType, air, airFlowing);
    }

    static java.util.function.Supplier<FluidType> copperType;
    static java.util.function.Supplier<ForgeFlowingFluid.Source> copper;
    static java.util.function.Supplier<ForgeFlowingFluid.Flowing> copperFlowing;

    private static ForgeFlowingFluid.Properties copperProperties() {
        return new ForgeFlowingFluid.Properties(copperType, copper, copperFlowing).bucket(copperBucket);
    }

    static java.util.function.Supplier<FluidType> ironType;
    static java.util.function.Supplier<ForgeFlowingFluid.Source> iron;
    static java.util.function.Supplier<ForgeFlowingFluid.Flowing> ironFlowing;

    private static ForgeFlowingFluid.Properties ironProperties() {
        return new ForgeFlowingFluid.Properties(ironType, iron, ironFlowing).bucket(ironBucket);
    }

    static java.util.function.Supplier<FluidType> goldType;
    static java.util.function.Supplier<ForgeFlowingFluid.Source> gold;
    static java.util.function.Supplier<ForgeFlowingFluid.Flowing> goldFlowing;

    private static ForgeFlowingFluid.Properties goldProperties() {
        return new ForgeFlowingFluid.Properties(goldType, gold, goldFlowing).bucket(goldBucket);
    }

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(type, source, flowing)
                .bucket(bucket).block(block).slopeFindDistance(4).levelDecreasePerBlock(1)
                .tickRate(5).explosionResistance(100F);
    }
}
