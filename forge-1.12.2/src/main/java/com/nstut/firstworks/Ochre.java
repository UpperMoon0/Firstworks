package com.nstut.firstworks;

import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class Ochre {
    static boolean source(IBlockState state) {
        return state.getBlock() == Blocks.CLAY || state.getBlock() == Blocks.HARDENED_CLAY
                || state.getBlock() == Blocks.DIRT && Blocks.DIRT.getMetaFromState(state) == 1
                || state.getBlock() == Blocks.SAND && Blocks.SAND.getMetaFromState(state) == 1;
    }

    private static boolean matches(EntityPlayer player, IBlockState state) {
        if (player == null || player.isCreative() || !source(state)) return false;
        ItemStack held = player.getHeldItemMainhand();
        return WorkshopItems.INSTANCE.knife(held) && EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, held) == 0;
    }

    @SubscribeEvent
    public static void harvest(PlayerEvent.HarvestCheck event) {
        if (matches(event.getEntityPlayer(), event.getTargetBlock())) event.setCanHarvest(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void drops(BlockEvent.HarvestDropsEvent event) {
        EntityPlayer player = event.getHarvester();
        if (event.isSilkTouching() || event.getWorld().isRemote || !event.getWorld().getGameRules().getBoolean("doTileDrops")
                || !matches(player, event.getState())) return;
        event.getDrops().clear();
        event.getDrops().add(WorkshopItems.INSTANCE.create("firstworks:raw_ochre"));
        player.getHeldItemMainhand().damageItem(1, player);
    }
}
