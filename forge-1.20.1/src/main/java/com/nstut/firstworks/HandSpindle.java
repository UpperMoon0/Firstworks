package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

final class HandSpindle extends Item {
    HandSpindle() {
        super(new Properties().durability(128));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty()
                || (!level.isClientSide() && ProcessRecipe.spin(level, player.getOffhandItem()) == null)) {
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 10000001;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof Player) {
            Player player = (Player) entity;
            ItemStack input = player.getOffhandItem();
            ManualRecipe recipe = ProcessRecipe.spin(level, input);
            if (recipe == null) {
                player.stopUsingItem();
            } else if (getUseDuration(stack) - remaining + 1 >= recipe.work) {
                if (!player.isCreative()) {
                    input.shrink(recipe.required);
                    stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
                }
                ItemStack output = ProcessRecipe.stack(recipe.result, recipe.yieldCount);
                player.getInventory().placeItemBackInInventory(output);
                player.stopUsingItem();
            }
        }
    }
}
