package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.BlockNewLog;
import net.minecraft.block.BlockOldLog;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.OreDictionary;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class BarkHarvest extends BlockRotatedPillar {
    private static final Map<String, Block> stripped = new HashMap<>();

    private BarkHarvest(String wood) {
        super(Material.WOOD);
        String id = "stripped_" + wood + "_log";
        setRegistryName("firstworks", id);
        setTranslationKey("firstworks." + id);
        setHardness(2);
        setSoundType(SoundBank.TIMBER);
        setHarvestLevel("axe", 0);
        setDefaultState(blockState.getBaseState().withProperty(AXIS, EnumFacing.Axis.Y));
    }

    @SubscribeEvent public static void blocks(RegistryEvent.Register<Block> event) {
        for (String wood : Materials.WOODS) {
            Block block = new BarkHarvest(wood);
            event.getRegistry().register(block);
            stripped.put(wood, block);
        }
    }

    @SubscribeEvent public static void items(RegistryEvent.Register<Item> event) {
        for (Block block : stripped.values()) {
            Item item = new ItemBlock(block).setRegistryName(block.getRegistryName());
            event.getRegistry().register(item);
            OreDictionary.registerOre("logWood", item);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void strip(PlayerInteractEvent.RightClickBlock event) {
        if (event.getUseItem() == Event.Result.DENY || event.getFace() == null) return;
        ItemStack tool = event.getItemStack();
        if (!(tool.getItem() instanceof ItemAxe) && !tool.getItem().getToolClasses(tool).contains("axe")) return;
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        EntityPlayer player = event.getEntityPlayer();
        if (!world.isBlockModifiable(player, pos) || !player.canPlayerEdit(pos, event.getFace(), tool)) return;
        IBlockState state = world.getBlockState(pos);
        String wood;
        if (state.getBlock() == Blocks.LOG) wood = state.getValue(BlockOldLog.VARIANT).getName();
        else if (state.getBlock() == Blocks.LOG2) wood = state.getValue(BlockNewLog.VARIANT).getName();
        else return;
        BlockLog.EnumAxis axis = state.getValue(BlockLog.LOG_AXIS);
        if (axis == BlockLog.EnumAxis.NONE || !stripped.containsKey(wood)) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (world.isRemote) return;
        IBlockState result = stripped.get(wood).getDefaultState().withProperty(AXIS, EnumFacing.Axis.valueOf(axis.name()));
        if (!world.setBlockState(pos, result, 3)) return;
        world.playSound(null, pos, SoundBank.BARK,
                net.minecraft.util.SoundCategory.BLOCKS, 1, 1);
        if (PortSettings.active.enableBarkDrops) {
            ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
            bark.setCount(1 + world.rand.nextInt(3));
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("FirstworksWood", ScriptWood.wood(state, wood));
            bark.setTagCompound(tag);
            Block.spawnAsEntity(world, pos, bark);
        }
        tool.damageItem(1, player);
    }
}
