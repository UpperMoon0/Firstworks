package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModTags;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.Map;
import java.util.WeakHashMap;

public final class HeatProtection {
    private static final Map<Player,Long> HINTS = new WeakHashMap<>();

    private static InteractionHand otherHand(InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private static boolean requiresProtection(Player player, ItemStack stack) {
        return !player.hasInfiniteMaterials() && hazardous(ItemHeat.celsius(stack, player.level()));
    }

    public static boolean hazardous(double temperature) {
        return FirstworksConfig.REQUIRE_HEAT_PROTECTION.get()
                && temperature >= FirstworksConfig.HOT_HANDLING_THRESHOLD.get();
    }

    public static boolean protectedByEquipment(Player player,InteractionHand hand) {
        for (var h : InteractionHand.values()) {
            var held = player.getItemInHand(h);
            if (TongsItem.isTongs(held) && TongsItem.held(held).isEmpty()) return true;
            if (h == otherHand(hand) && !TongsItem.isTongs(held) && held.is(ModTags.HEAT_PROTECTION)) return true;
        }
        for (ItemStack armor : player.getArmorSlots()) if (armor.is(ModTags.HEAT_PROTECTION)) return true;
        return false;
    }
    public static boolean allow(Player player,ItemStack stack,InteractionHand hand) {
        if (!requiresProtection(player, stack) || protectedByEquipment(player,hand)) return true;
        long now=player.level().getGameTime();
        if (!player.level().isClientSide && now-HINTS.getOrDefault(player,now-40)>=40) {
            player.displayClientMessage(Component.translatable("hint.firstworks.heat_protection"),true);
            HINTS.put(player,now);
        }
        return false;
    }

    public static void wearTongs(Player player, ItemStack collected, InteractionHand hand) {
        if (player.level().isClientSide || !requiresProtection(player, collected)) return;
        var protectionHand = otherHand(hand);
        var protection = player.getItemInHand(protectionHand);
        if (protection.is(ModItems.PRIMITIVE_TONGS.get()) && protection.is(ModTags.HEAT_PROTECTION)) {
            protection.hurtAndBreak(1, player, LivingEntity.getSlotForHand(protectionHand));
        }
    }

    private HeatProtection() {}
}
