package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.registry.ModDataComponents;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.network.chat.Component;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import java.util.List;

public final class TongsItem extends Item {
    private static final java.util.Map<Player, Long> FULL_HINTS = new java.util.WeakHashMap<>();
    public TongsItem(Properties properties) { super(properties); }
    // RepairItemRecipe creates a new stack, discarding both inputs' container components.
    @Override public boolean isRepairable(ItemStack stack) {
        return held(stack).isEmpty() && super.isRepairable(stack);
    }
    public static boolean isTongs(ItemStack stack) { return stack.getItem() instanceof TongsItem; }
    public static ItemStack held(ItemStack tongs) {
        return isTongs(tongs) ? tongs.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyOne() : ItemStack.EMPTY;
    }
    public static void store(ItemStack tongs, ItemStack stack) {
        if (stack.isEmpty()) tongs.remove(DataComponents.CONTAINER);
        else tongs.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(stack.copy())));
    }
    public static InteractionHand equipped(Player player) {
        for (var hand : InteractionHand.values()) if (isTongs(player.getItemInHand(hand)) && held(player.getItemInHand(hand)).isEmpty()) return hand;
        for (var hand : InteractionHand.values()) if (isTongs(player.getItemInHand(hand))) return hand;
        return null;
    }
    public static int workpieceCount(ItemStack source) {
        var progress = source.get(ModDataComponents.FORGE_PROGRESS.get());
        // A multi-item forged billet is an indivisible workpiece, not an inventory stack.
        return progress == null ? 1 : progress.batchSize();
    }
    public static boolean capture(Player p, InteractionHand hand, ItemStack payload) {
        if (hand == null || p.level().isClientSide || payload.isEmpty() || isTongs(payload)) return false;
        var tongs = p.getItemInHand(hand);
        if (!isTongs(tongs) || payload.getCount() != workpieceCount(payload)) return false;
        if (!held(tongs).isEmpty()) {
            long now = p.level().getGameTime();
            if (now - FULL_HINTS.getOrDefault(p, now - 40) >= 40) {
                FULL_HINTS.put(p, now);
                com.nstut.firstworks.WorkDisplay.tooHot(p, payload);
            }
            return false;
        }
        store(tongs, payload);
        // Consume durability only once its payload has been safely discharged.
        return true;
    }
    public static void release(Player player, InteractionHand hand, ItemStack remainder) {
        var tongs = player.getItemInHand(hand);
        store(tongs, remainder);
        if (remainder.isEmpty())
            tongs.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
    }
    public static void checkpoint(ItemStack outer, Level level) {
        var payload = held(outer);
        if (!payload.isEmpty()) { ItemHeat.checkpoint(payload, level); store(outer, payload); }
    }
    public static ItemStack cool(ItemStack outer, Level level, net.minecraft.core.BlockPos pos) {
        var payload = held(outer);
        if (!payload.isEmpty()) store(outer, CoolingSystem.carried(payload, level, pos, item -> workpieceCount(payload)));
        return outer;
    }
    private static InteractionResultHolder<ItemStack> full(Player player, ItemStack tongs, ItemStack payload) {
        store(tongs, payload);
        player.displayClientMessage(Component.translatable("hint.firstworks.inventory_full"), true);
        return InteractionResultHolder.consume(tongs);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var tongs = player.getItemInHand(hand);
        var payload = held(tongs);
        if (payload.isEmpty()) return InteractionResultHolder.pass(tongs);
        if (!player.isShiftKeyDown()) return InteractionResultHolder.pass(tongs);
        if (!level.isClientSide) {
            int limit = workpieceCount(payload);
            payload = CoolingSystem.carried(payload, level, player.blockPosition(), ignored -> limit);
            boolean warn = !player.hasInfiniteMaterials() && !CoolingEvents.wornProtection(player)
                    && com.nstut.firstworks.FirstworksConfig.BURN_DAMAGE_MULTIPLIER.get() > 0
                    && HeatProtection.hot(ItemHeat.celsius(payload, level));
            // Vanilla inventory insertion mutates only the offered copy, retaining any remainder.
            if (payload.getCount() > 1) {
                int slot = player.getInventory().getFreeSlot();
                if (slot < 0) { return full(player, tongs, payload); }
                player.getInventory().setItem(slot, payload);
                payload = ItemStack.EMPTY;
            } else {
                // Creative inventory insertion discards the offered item when no slot can accept it.
                if (player.getInventory().getFreeSlot() < 0 && player.getInventory().getSlotWithRemainingSpace(payload) < 0) {
                    return full(player, tongs, payload);
                }
                player.getInventory().add(payload);
            }
            if (warn && payload.isEmpty()) player.displayClientMessage(Component.translatable("hint.firstworks.tongs.hot"), true);
            release(player, hand, payload);
        }
        return InteractionResultHolder.sidedSuccess(tongs, level.isClientSide);
    }
}
