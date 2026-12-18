package com.nstut.firstworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;

final class HotItems {
    static boolean hasHeat(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .contains("FirstworksCelsius");
    }

    static long heatedAt(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLongOr("FirstworksHeated", Long.MIN_VALUE);
    }

    static void clear(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove("FirstworksCelsius");
            tag.remove("FirstworksHeated");
            tag.remove("FirstworksMaximum");
            tag.remove("FirstworksCapacity");
        });
    }

    static int capacity(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("FirstworksCapacity", 0) : 0;
        return HeatInventory.validCapacity(saved);
    }

    static int maximum(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("FirstworksMaximum", 0) : 0;
        return saved > 20 && saved <= 5000 ? saved : PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack));
    }

    static double heat(ItemStack stack, long now) {
        if (stack.isEmpty()) return 20;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag == null ? 20 : HeatInventory.cooled(tag.getDoubleOr("FirstworksCelsius", 20), tag.getLongOr("FirstworksHeated", now), now, maximum(stack), capacity(stack));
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
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putDouble("FirstworksCelsius", actual);
            tag.putLong("FirstworksHeated", now);
            tag.putInt("FirstworksMaximum", maximum);
            tag.putInt("FirstworksCapacity", capacity);
        });
    }

    private static boolean tongs(ItemStack stack) {
        return !stack.isEmpty() && "firstworks:primitive_tongs".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    private static boolean protects(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.is(TagKey.create(Registries.ITEM, Identifier.parse("firstworks:heat_protection")));
    }

    static boolean protectedByEquipment(Player player) {
        if (protects(player.getOffhandItem())) return true;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (protects(player.getItemBySlot(slot))) return true;
        return false;
    }

    static void wear(Player player) {
        ItemStack stack = player.getOffhandItem();
        if (!tongs(stack) || !protects(stack)) return;
        if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(1, player, stack == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    private static boolean hazardous(Player player, ItemStack stack) {
        return !player.hasInfiniteMaterials() && heat(stack, player.level().getGameTime()) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(HotItems::before);
        NeoForge.EVENT_BUS.addListener(HotItems::after);
        NeoForge.EVENT_BUS.addListener(DroppedHeat::tick);
    }

    static void before(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        if (hazardous(player, event.getItemEntity().getItem()) && !protectedByEquipment(player))
            event.setCanPickup(TriState.FALSE);
    }

    static void after(ItemEntityPickupEvent.Post event) {
        if (event.getCurrentStack().getCount() < event.getOriginalStack().getCount()
                && hazardous(event.getPlayer(), event.getOriginalStack())) wear(event.getPlayer());
    }
}
