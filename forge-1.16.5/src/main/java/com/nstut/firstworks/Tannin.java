package com.nstut.firstworks;

import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.FlowingFluidBlock;
import net.minecraft.fluid.Fluid;
import net.minecraft.item.BucketItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fluids.FluidAttributes;
import net.minecraftforge.fluids.ForgeFlowingFluid;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class Tannin {
    static Supplier<ForgeFlowingFluid.Source> source;
    static Supplier<ForgeFlowingFluid.Flowing> flowing;
    private static Supplier<FlowingFluidBlock> block;
    static Supplier<Item> bucket;
    static Supplier<Item> clay;

    static boolean isBucket(ItemStack stack) {
        return stack.getItem() == bucket.get() || stack.getItem() == clay.get();
    }

    static void register(IEventBus bus, DeferredRegister<Item> items) {
        DeferredRegister<Fluid> fluids = DeferredRegister.create(ForgeRegistries.FLUIDS, "firstworks");
        source = fluids.register("tannin_solution", () -> new ForgeFlowingFluid.Source(properties()));
        flowing = fluids.register("flowing_tannin_solution", () -> new ForgeFlowingFluid.Flowing(properties()));
        DeferredRegister<Block> blocks = DeferredRegister.create(ForgeRegistries.BLOCKS, "firstworks");
        block = blocks.register("tannin_solution", () -> new FlowingFluidBlock(source, Block.Properties.copy(Blocks.WATER)));
        bucket = items.register("tannin_solution_bucket",
                () -> new BucketItem(source, CreativeGroup.properties().stacksTo(1).craftRemainder(Items.BUCKET)));
        clay = items.register("tannin_clay_bucket",
                () -> new ClayBucket(source, CreativeGroup.properties().craftRemainder(Firstworks.CLAY_BUCKET.get())));
        fluids.register(bus);
        blocks.register(bus);
    }

    private static ForgeFlowingFluid.Properties properties() {
        return new ForgeFlowingFluid.Properties(source, flowing, FluidAttributes.builder(
                new ResourceLocation("block/water_still"), new ResourceLocation("block/water_flow"))
                .color(0xFF6B3F22).density(1000).viscosity(1000)).canMultiply()
                .bucket(bucket).block(block).slopeFindDistance(4).levelDecreasePerBlock(1)
                .tickRate(5).explosionResistance(100F);
    }
}
