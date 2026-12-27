package com.nstut.firstworks;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.fluids.BlockFluidClassic;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class Tannin {
    static BlockFluidClassic block;
    static Item bucket;
    static Item clay;

    @SubscribeEvent public static void registerBlocks(RegistryEvent.Register<Block> event) {
        ResourceLocation air = new ResourceLocation("firstworks", "block/compressed_air");
        FluidRegistry.registerFluid(new Fluid("compressed_air", air, air)
                .setUnlocalizedName("firstworks.compressed_air").setGaseous(true).setDensity(-1).setViscosity(100));
        ResourceLocation copper = new ResourceLocation("firstworks", "block/molten_copper");
        FluidRegistry.registerFluid(new Fluid("molten_copper", copper, copper)
                .setUnlocalizedName("firstworks.molten_copper")
                .setDensity(8000).setViscosity(6000).setTemperature(1358).setLuminosity(12));
        ResourceLocation iron = new ResourceLocation("firstworks", "block/molten_iron");
        FluidRegistry.registerFluid(new Fluid("molten_iron", iron, iron)
                .setUnlocalizedName("firstworks.molten_iron")
                .setDensity(7870).setViscosity(6000).setTemperature(1398).setLuminosity(12));
        ResourceLocation gold = new ResourceLocation("firstworks", "block/molten_gold");
        FluidRegistry.registerFluid(new Fluid("molten_gold", gold, gold)
                .setUnlocalizedName("firstworks.molten_gold")
                .setDensity(19300).setViscosity(6000).setTemperature(1337).setLuminosity(12));
        Fluid fluid = new Fluid("tannin_solution", new ResourceLocation("blocks/water_still"),
                new ResourceLocation("blocks/water_flow"), 0xFF6B3F22).setUnlocalizedName("firstworks.tannin_solution");
        if (!FluidRegistry.registerFluid(fluid)) fluid = FluidRegistry.getFluid("tannin_solution");
        block = new BlockFluidClassic(fluid, Material.WATER);
        block.setRegistryName("firstworks", "tannin_solution");
        block.setTranslationKey("firstworks.tannin_solution");
        event.getRegistry().register(block);
    }

    @SubscribeEvent public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().register(new Item().setMaxStackSize(1).setContainerItem(Items.BUCKET)
                .setTranslationKey("firstworks.molten_copper_bucket").setRegistryName("firstworks", "molten_copper_bucket"));
        event.getRegistry().register(new Item().setMaxStackSize(1).setContainerItem(Items.BUCKET)
                .setTranslationKey("firstworks.molten_iron_bucket").setRegistryName("firstworks", "molten_iron_bucket"));
        event.getRegistry().register(new Item().setMaxStackSize(1).setContainerItem(Items.BUCKET)
                .setTranslationKey("firstworks.molten_gold_bucket").setRegistryName("firstworks", "molten_gold_bucket"));
        bucket = new ItemBucket(block).setContainerItem(Items.BUCKET).setTranslationKey("firstworks.tannin_solution_bucket")
                .setRegistryName("firstworks", "tannin_solution_bucket");
        clay = new ClayBucket(block).setContainerItem(Firstworks.CLAY_BUCKET).setTranslationKey("firstworks.tannin_clay_bucket")
                .setRegistryName("firstworks", "tannin_clay_bucket");
        event.getRegistry().register(bucket);
        event.getRegistry().register(clay);
    }

    static boolean isBucket(ItemStack stack) {
        return stack.getItem() == bucket || stack.getItem() == clay;
    }

    @SubscribeEvent public static void pickup(FillBucketEvent event) {
        RayTraceResult hit = event.getTarget();
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) return;
        ItemStack stack = event.getEmptyBucket();
        boolean ceramic = stack.getItem() == Firstworks.CLAY_BUCKET;
        if (!ceramic && stack.getItem() != Items.BUCKET) return;
        World world = event.getWorld();
        BlockPos pos = hit.getBlockPos();
        EntityPlayer player = event.getEntityPlayer();
        if (world.getBlockState(pos).getBlock() != block || !block.canDrain(world, pos)
                || !world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, hit.sideHit, stack)) return;
        if (!world.isRemote && block.drain(world, pos, true) == null) return;
        event.setFilledBucket(new ItemStack(ceramic ? clay : bucket));
        event.setResult(Event.Result.ALLOW);
    }
}
