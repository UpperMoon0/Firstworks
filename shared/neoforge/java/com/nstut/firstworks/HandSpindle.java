package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

final class HandSpindle extends Item {
    HandSpindle(Properties props) {
        super(props.durability(128));
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty()
                || (!level.isClientSide() && ProcessRecipe.spin(level, player.getOffhandItem()) == null)) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return 10000001;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof Player) {
            Player player = (Player) entity;
            ItemStack input = player.getOffhandItem();
            ManualRecipe recipe = ProcessRecipe.spin(level, input);
            if (recipe == null) {
                player.stopUsingItem();
            } else if (getUseDuration(stack, entity) - remaining + 1 >= recipe.work) {
                if (!player.hasInfiniteMaterials()) {
                    input.shrink(recipe.required);
                    stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
                }
                ItemStack output = ProcessRecipe.stack(recipe.result, recipe.yieldCount);
                player.getInventory().placeItemBackInInventory(output);
                player.stopUsingItem();
            }
        }
    }
}
