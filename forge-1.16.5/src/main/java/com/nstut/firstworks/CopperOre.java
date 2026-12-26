package com.nstut.firstworks;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.loot.LootContext;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.GenerationStage;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import net.minecraft.world.gen.feature.Feature;
import net.minecraft.world.gen.feature.OreFeatureConfig;
import net.minecraft.world.gen.placement.DepthAverageConfig;
import net.minecraft.world.gen.placement.Placement;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.event.world.BiomeLoadingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class CopperOre extends Block {
    private CopperOre() {
        super(Block.Properties.copy(Blocks.IRON_ORE).sound(SoundBank.MASONRY).harvestTool(net.minecraftforge.common.ToolType.PICKAXE)
                .harvestLevel(1).requiresCorrectToolForDrops());
    }

    static void register(DeferredRegister<Block> blocks, DeferredRegister<Item> items, IEventBus bus) {
        bus.addListener(CopperOre::setup);
        if (!CopperSupply.active.registers("copper_ore")) return;
        Supplier<Block> ore = blocks.register("copper_ore", CopperOre::new);
        items.register("copper_ore", () -> new BlockItem(ore.get(), CreativeGroup.properties()));
        if (CopperSupply.active.generateOre)
            MinecraftForge.EVENT_BUS.addListener((BiomeLoadingEvent event) -> add(event, ore.get()));
    }

    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            CopperSupply.active.validate(id -> ForgeRegistries.ITEMS.containsKey(new ResourceLocation(id)));
            CraftingHelper.register(new ResourceLocation(CopperSupply.INGOT), new IIngredientSerializer<Ingredient>() {
                public Ingredient parse(com.google.gson.JsonObject json) {
                    return Ingredient.of(ForgeRegistries.ITEMS.getValue(new ResourceLocation(CopperSupply.active.ingot)));
                }
                public Ingredient parse(PacketBuffer buffer) { return Ingredient.fromNetwork(buffer); }
                public void write(PacketBuffer buffer, Ingredient ingredient) { ingredient.toNetwork(buffer); }
            });
        });
    }

    // Dynamic entries keep this table loadable when a pack omits the Firstworks ore and raw item.
    // Count, Silk Touch, Fortune and explosion decay stay in the overridable loot table.
    @Override public List<ItemStack> getDrops(BlockState state, LootContext.Builder builder) {
        builder.withDynamicDrop(new ResourceLocation("firstworks:copper_ore"),
                (context, out) -> out.accept(new ItemStack(this)));
        builder.withDynamicDrop(new ResourceLocation(CopperSupply.RAW),
                (context, out) -> out.accept(WorkshopItems.INSTANCE.create(CopperSupply.active.raw)));
        return super.getDrops(state, builder);
    }

    static void add(BiomeLoadingEvent event, Block ore) {
        Biome.Category category = event.getCategory();
        if (category == Biome.Category.NETHER || category == Biome.Category.THEEND || category == Biome.Category.NONE) return;
        ConfiguredFeature<?, ?> copper = Feature.ORE.configured(new OreFeatureConfig(
                OreFeatureConfig.FillerBlockType.NATURAL_STONE, ore.defaultBlockState(), 10))
                .decorated(Placement.DEPTH_AVERAGE.configured(new DepthAverageConfig(49, 65))).squared().count(16);
        event.getGeneration().getFeatures(GenerationStage.Decoration.UNDERGROUND_ORES).add(() -> copper);
    }
}
