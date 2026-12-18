package com.nstut.firstworks;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

final class HandSpindle extends Item {
    HandSpindle() {
        super(new Properties().durability(128));
    }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != Hand.MAIN_HAND || player.getOffhandItem().isEmpty()
                || (!level.isClientSide() && ProcessRecipe.spin(level, player.getOffhandItem()) == null)) {
            return ActionResult.fail(stack);
        }
        if (!level.isClientSide()) {
            ManualRecipe recipe = ProcessRecipe.spin(level, player.getOffhandItem());
            ItemStack consumed = player.getOffhandItem().copy();
            consumed.setCount(recipe.required);
            if (ScriptHooks.fire(player, "spindleSpinning", true, recipe.recipeId, consumed,
                    ProcessRecipe.stack(recipe.result, recipe.yieldCount), ItemStack.EMPTY)) return ActionResult.fail(stack);
        }
        player.startUsingItem(hand);
        return ActionResult.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 10000001;
    }

    @Override
    public UseAction getUseAnimation(ItemStack stack) {
        return UseAction.BOW;
    }

    @Override
    public void onUseTick(World level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) entity;
            ItemStack input = player.getOffhandItem();
            ManualRecipe recipe = ProcessRecipe.spin(level, input);
            if (recipe == null) {
                player.stopUsingItem();
            } else if (getUseDuration(stack) - remaining + 1 >= recipe.work) {
                ItemStack consumed = input.copy();
                consumed.setCount(recipe.required);
                if (!player.isCreative()) {
                    input.shrink(recipe.required);
                    stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(Hand.MAIN_HAND));
                }
                ItemStack output = ProcessRecipe.stack(recipe.result, recipe.yieldCount);
                player.inventory.placeItemBackInInventory(level, output);
                ScriptHooks.fire(player, "spindleSpinning", false, recipe.recipeId, consumed,
                        ProcessRecipe.stack(recipe.result, recipe.yieldCount), ItemStack.EMPTY);
                player.stopUsingItem();
            }
        }
    }
}
