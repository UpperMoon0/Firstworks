package com.nstut.firstworks.registry;

import com.nstut.firstworks.SoundBank;

import com.nstut.firstworks.Firstworks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Consumer;

public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES = DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES,
            Firstworks.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS = DeferredRegister.create(BuiltInRegistries.FLUID,
            Firstworks.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> TANNIN_SOLUTION_TYPE = FLUID_TYPES.register("tannin_solution",
            () -> new FluidType(FluidType.Properties.create()
                    .density(1000)
                    .viscosity(1000)
                    .canExtinguish(true)
                    .canConvertToSource(true)
                    .supportsBoating(true)
                    .canHydrate(true)
                    .sound(SoundActions.BUCKET_FILL, SoundBank.FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundBank.POUR)
                    .descriptionId("fluid.firstworks.tannin_solution")) {
                @Override
                @OnlyIn(Dist.CLIENT)
                public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        private static final ResourceLocation STILL = ResourceLocation.withDefaultNamespace("block/water_still");
                        private static final ResourceLocation FLOWING = ResourceLocation.withDefaultNamespace("block/water_flow");
                        private static final ResourceLocation OVERLAY = ResourceLocation.withDefaultNamespace("block/water_overlay");

                        @Override public ResourceLocation getStillTexture() { return STILL; }
                        @Override public ResourceLocation getFlowingTexture() { return FLOWING; }
                        @Override public ResourceLocation getOverlayTexture() { return OVERLAY; }
                        @Override public int getTintColor() { return 0xFF6B3F22; }
                    });
                }
            });

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> TANNIN_SOLUTION = FLUIDS.register(
            "tannin_solution", () -> new BaseFlowingFluid.Source(properties()));
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> FLOWING_TANNIN_SOLUTION = FLUIDS.register(
            "flowing_tannin_solution", () -> new BaseFlowingFluid.Flowing(properties()));

    static final java.util.function.Supplier<FluidType> airType = FLUID_TYPES.register("compressed_air", () -> new FluidType(FluidType.Properties.create()
            .density(-1).viscosity(100).temperature(300)
            .descriptionId("fluid.firstworks.compressed_air")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("firstworks:block/compressed_air"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
    public static final java.util.function.Supplier<BaseFlowingFluid.Source> air = FLUIDS.register("compressed_air", () -> new BaseFlowingFluid.Source(airProperties()));
    static final java.util.function.Supplier<BaseFlowingFluid.Flowing> airFlowing = FLUIDS.register("flowing_compressed_air", () -> new BaseFlowingFluid.Flowing(airProperties()));

    private static BaseFlowingFluid.Properties airProperties() {
        return new BaseFlowingFluid.Properties(airType, air, airFlowing);
    }

    static final java.util.function.Supplier<FluidType> copperType = FLUID_TYPES.register("molten_copper", () -> new FluidType(FluidType.Properties.create()
            .density(8000).viscosity(6000).temperature(1358).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_copper")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("firstworks:block/molten_copper"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
    static final java.util.function.Supplier<BaseFlowingFluid.Source> copper = FLUIDS.register("molten_copper", () -> new BaseFlowingFluid.Source(copperProperties()));
    static final java.util.function.Supplier<BaseFlowingFluid.Flowing> copperFlowing = FLUIDS.register("flowing_molten_copper", () -> new BaseFlowingFluid.Flowing(copperProperties()));

    private static BaseFlowingFluid.Properties copperProperties() {
        return new BaseFlowingFluid.Properties(copperType, copper, copperFlowing).bucket(ModItems.MOLTEN_COPPER_BUCKET);
    }

    static final java.util.function.Supplier<FluidType> ironType = FLUID_TYPES.register("molten_iron", () -> new FluidType(FluidType.Properties.create()
            .density(7870).viscosity(6000).temperature(1398).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_iron")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("firstworks:block/molten_iron"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
    static final java.util.function.Supplier<BaseFlowingFluid.Source> iron = FLUIDS.register("molten_iron", () -> new BaseFlowingFluid.Source(ironProperties()));
    static final java.util.function.Supplier<BaseFlowingFluid.Flowing> ironFlowing = FLUIDS.register("flowing_molten_iron", () -> new BaseFlowingFluid.Flowing(ironProperties()));

    private static BaseFlowingFluid.Properties ironProperties() {
        return new BaseFlowingFluid.Properties(ironType, iron, ironFlowing).bucket(ModItems.MOLTEN_IRON_BUCKET);
    }

    static final java.util.function.Supplier<FluidType> goldType = FLUID_TYPES.register("molten_gold", () -> new FluidType(FluidType.Properties.create()
            .density(19300).viscosity(6000).temperature(1337).lightLevel(12)
            .descriptionId("fluid.firstworks.molten_gold")) {
                @Override public void initializeClient(Consumer<IClientFluidTypeExtensions> consumer) {
                    consumer.accept(new IClientFluidTypeExtensions() {
                        @Override public ResourceLocation getStillTexture() { return ResourceLocation.parse("firstworks:block/molten_gold"); }
                        @Override public ResourceLocation getFlowingTexture() { return getStillTexture(); }
                    });
                }
            });
    static final java.util.function.Supplier<BaseFlowingFluid.Source> gold = FLUIDS.register("molten_gold", () -> new BaseFlowingFluid.Source(goldProperties()));
    static final java.util.function.Supplier<BaseFlowingFluid.Flowing> goldFlowing = FLUIDS.register("flowing_molten_gold", () -> new BaseFlowingFluid.Flowing(goldProperties()));

    private static BaseFlowingFluid.Properties goldProperties() {
        return new BaseFlowingFluid.Properties(goldType, gold, goldFlowing).bucket(ModItems.MOLTEN_GOLD_BUCKET);
    }

    private static BaseFlowingFluid.Properties properties() {
        return new BaseFlowingFluid.Properties(TANNIN_SOLUTION_TYPE, TANNIN_SOLUTION, FLOWING_TANNIN_SOLUTION)
                .bucket(ModItems.TANNIN_SOLUTION_BUCKET)
                .block(ModBlocks.TANNIN_SOLUTION)
                .slopeFindDistance(4)
                .levelDecreasePerBlock(1)
                .tickRate(5)
                .explosionResistance(100.0F);
    }

    public static void register(net.neoforged.bus.api.IEventBus bus) {
        FLUID_TYPES.register(bus);
        FLUIDS.register(bus);
    }

    private ModFluids() {}
}
