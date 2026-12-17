package com.nstut.firstworks;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

import java.util.function.Supplier;

final class HandSpindle extends Item {
    private final Supplier<Item> fibre;
    private final Supplier<Item> twine;

    HandSpindle(Supplier<Item> fibre, Supplier<Item> twine) {
        setMaxStackSize(1);
        // 1.12.2 breaks a stack when damage exceeds the maximum.
        setMaxDamage(127);
        this.fibre = fibre;
        this.twine = twine;
    }

    private boolean canSpin(ItemStack input) {
        return input.getItem() == fibre.get() && input.getCount() >= Materials.FIBRE_COUNT;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || !canSpin(player.getHeldItemOffhand())) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return Materials.SPIN_TICKS;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.BOW;
    }

    @Override
    public ItemStack onItemUseFinish(ItemStack stack, World level, EntityLivingBase entity) {
        if (!level.isRemote && entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            ItemStack input = player.getHeldItemOffhand();
            if (canSpin(input)) {
                boolean survival = !player.isCreative();
                if (survival) {
                    input.shrink(Materials.FIBRE_COUNT);
                }
                // Keep the hand occupied during insertion. Vanilla replaces it with
                // the returned stack after this callback, even when the tool breaks.
                ItemStack output = new ItemStack(twine.get(), Materials.TWINE_COUNT);
                player.inventory.placeItemBackInInventory(level, output);
                if (survival) {
                    stack.damageItem(1, player);
                }
            }
        }
        return stack;
    }
}
