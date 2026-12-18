package com.nstut.firstworks;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.oredict.OreDictionary;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class HotItems {
    static boolean hasHeat(ItemStack stack) {
        return !stack.isEmpty() && stack.getTagCompound() != null && stack.getTagCompound().hasKey("FirstworksCelsius");
    }

    static long heatedAt(ItemStack stack) {
        return stack.getTagCompound().getLong("FirstworksHeated");
    }

    static void clear(ItemStack stack) {
        stack.getTagCompound().removeTag("FirstworksCelsius");
        stack.getTagCompound().removeTag("FirstworksHeated");
        stack.getTagCompound().removeTag("FirstworksMaximum");
        stack.getTagCompound().removeTag("FirstworksCapacity");
        if (stack.getTagCompound().isEmpty()) stack.setTagCompound(null);
    }

    static int capacity(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getTagCompound().getInteger("FirstworksCapacity") : 0;
        return HeatInventory.validCapacity(saved);
    }

    static int maximum(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getTagCompound().getInteger("FirstworksMaximum") : 0;
        return saved > 20 && saved <= 5000 ? saved : PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack));
    }

    static double heat(ItemStack stack, long now) {
        if (stack.isEmpty()) return 20;
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? 20 : HeatInventory.cooled(tag.getDouble("FirstworksCelsius"), tag.getLong("FirstworksHeated"), now, maximum(stack), capacity(stack));
    }
    static void heat(ItemStack stack, double value, long now) {
        heat(stack, value, now, PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack)));
    }

    static void heat(ItemStack stack, double value, long now, int maximum) {
        heat(stack, value, now, maximum, capacity(stack));
    }

    static void heat(ItemStack stack, double value, long now, int maximum, int capacity) {
        if (stack.isEmpty() || !Double.isFinite(value)) return;
        double actual = Math.max(20, Math.min(maximum, value));
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        NBTTagCompound tag = stack.getTagCompound();
        tag.setDouble("FirstworksCelsius", actual);
        tag.setLong("FirstworksHeated", now);
        tag.setInteger("FirstworksMaximum", maximum);
        tag.setInteger("FirstworksCapacity", capacity);
    }

    private static boolean tongs(ItemStack stack) {
        return !stack.isEmpty() && "firstworks:primitive_tongs".equals(stack.getItem().getRegistryName().toString());
    }

    private static boolean protects(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (tongs(stack)) return true;
        for (int key : OreDictionary.getOreIDs(stack))
            if ("firstworksHeatProtection".equals(OreDictionary.getOreName(key))) return true;
        return false;
    }

    static boolean protectedByEquipment(EntityPlayer player) {
        if (protects(player.getHeldItemOffhand())) return true;
        for (ItemStack stack : player.getArmorInventoryList()) if (protects(stack)) return true;
        return false;
    }

    static void wear(EntityPlayer player) {
        ItemStack stack = player.getHeldItemOffhand();
        if (!tongs(stack) || !protects(stack)) return;
        if (!player.isCreative()) stack.damageItem(1, player);
    }

    private static boolean hazardous(EntityPlayer player, ItemStack stack) {
        return !player.isCreative() && heat(stack, player.world.getTotalWorldTime()) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
    }

    @SubscribeEvent
    public static void before(EntityItemPickupEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (hazardous(player, event.getItem().getItem()) && !protectedByEquipment(player)) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void after(PlayerEvent.ItemPickupEvent event) {
        EntityPlayer player = event.player;
        if (!event.getStack().isEmpty() && hazardous(player, event.getStack())) wear(player);
    }
}
