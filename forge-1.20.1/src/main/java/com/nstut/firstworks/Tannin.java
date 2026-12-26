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
        types.register(bus);
        source = fluids.register("tannin_solution", () -> new ForgeFlowingFluid.Source(properties()));
        flowing = fluids.register("flowing_tannin_solution", () -> new ForgeFlowingFluid.Flowing(properties()));
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        block = blocks.register("tannin_solution", () -> new LiquidBlock(source, Block.Properties.copy(Blocks.WATER)));
        bucket = items.register("tannin_solution_bucket",
                () -> new BucketItem(source, new Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        clay = items.register("tannin_clay_bucket",
                () -> new ClayBucket(source.get(), new Item.Properties().craftRemainder(Firstworks.CLAY_BUCKET.get())));
        fluids.register(bus);
        blocks.register(bus);
    }

    static java.util.function.Supplier<FluidType> copperType;
    static java.util.function.Supplier<ForgeFlowingFluid.Source> copper;
    static java.util.function.Supplier<ForgeFlowingFluid.Flowing> copperFlowing;

    private static ForgeFlowingFluid.Properties copperProperties() {
        return new ForgeFlowingFluid.Properties(copperType, copper, copperFlowing);
    }

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(type, source, flowing)
                .bucket(bucket).block(block).slopeFindDistance(4).levelDecreasePerBlock(1)
                .tickRate(5).explosionResistance(100F);
    }
}
