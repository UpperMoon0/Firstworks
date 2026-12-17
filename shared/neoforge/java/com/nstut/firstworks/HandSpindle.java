package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

final class HandSpindle extends Item {
    private final Supplier<Item> fibre;
    private final Supplier<Item> twine;

    HandSpindle(Properties props, Supplier<Item> fibre, Supplier<Item> twine) {
        super(props.durability(128));
        this.fibre = fibre;
        this.twine = twine;
    }

    private boolean canSpin(ItemStack input) {
        return input.getItem() == fibre.get() && input.getCount() >= Materials.FIBRE_COUNT;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !canSpin(player.getOffhandItem())) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return Materials.SPIN_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof Player) {
            Player player = (Player) entity;
            ItemStack input = player.getOffhandItem();
            if (canSpin(input)) {
                if (!player.hasInfiniteMaterials()) {
                    input.shrink(Materials.FIBRE_COUNT);
                    stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
                }
                ItemStack output = new ItemStack(twine.get(), Materials.TWINE_COUNT);
                player.getInventory().placeItemBackInInventory(output);
            }
        }
        return stack;
    }
}
