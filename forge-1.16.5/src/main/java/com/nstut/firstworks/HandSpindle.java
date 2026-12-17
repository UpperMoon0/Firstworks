package com.nstut.firstworks;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

import java.util.function.Supplier;

final class HandSpindle extends Item {
    private final Supplier<Item> fibre;
    private final Supplier<Item> twine;

    HandSpindle(Supplier<Item> fibre, Supplier<Item> twine) {
        super(new Properties().durability(128));
        this.fibre = fibre;
        this.twine = twine;
    }

    private boolean canSpin(ItemStack input) {
        return input.getItem() == fibre.get() && input.getCount() >= Materials.FIBRE_COUNT;
    }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != Hand.MAIN_HAND || !canSpin(player.getOffhandItem())) {
            return ActionResult.fail(stack);
        }
        player.startUsingItem(hand);
        return ActionResult.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return Materials.SPIN_TICKS;
    }

    @Override
    public UseAction getUseAnimation(ItemStack stack) {
        return UseAction.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, World level, LivingEntity entity) {
        if (!level.isClientSide() && entity instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) entity;
            ItemStack input = player.getOffhandItem();
            if (canSpin(input)) {
                if (!player.isCreative()) {
                    input.shrink(Materials.FIBRE_COUNT);
                    stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(Hand.MAIN_HAND));
                }
                ItemStack output = new ItemStack(twine.get(), Materials.TWINE_COUNT);
                player.inventory.placeItemBackInInventory(level, output);
            }
        }
        return stack;
    }
}
