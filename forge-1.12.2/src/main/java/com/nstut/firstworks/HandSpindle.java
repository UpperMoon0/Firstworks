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

    private ManualRecipe recipe() {
        return LegacyProcesses.active.select("hand_spindle", "firstworks:retted_fibre", 64);
    }

    private boolean canSpin(ItemStack input) {
        return input.getItem() == fibre.get() && recipe() != null && input.getCount() >= recipe().required;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || !canSpin(player.getHeldItemOffhand())) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!level.isRemote) {
            ManualRecipe recipe = recipe();
            ItemStack consumed = player.getHeldItemOffhand().copy();
            consumed.setCount(recipe.required);
            if (ScriptHooks.fire(player, "spindleSpinning", true, recipe.recipeId, consumed,
                    new ItemStack(twine.get(), recipe.yieldCount), ItemStack.EMPTY)) return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return recipe() == null ? 0 : recipe().work;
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
                ManualRecipe recipe = recipe();
                ItemStack consumed = input.copy();
                consumed.setCount(recipe.required);
                boolean survival = !player.isCreative();
                if (survival) {
                    input.shrink(recipe().required);
                }
                // Keep the hand occupied during insertion. Vanilla replaces it with
                // the returned stack after this callback, even when the tool breaks.
                ItemStack output = new ItemStack(twine.get(), recipe().yieldCount);
                player.inventory.placeItemBackInInventory(level, output);
                ScriptHooks.fire(player, "spindleSpinning", false, recipe.recipeId, consumed,
                        new ItemStack(twine.get(), recipe.yieldCount), ItemStack.EMPTY);
                if (survival) {
                    stack.damageItem(1, player);
                }
            }
        }
        return stack;
    }
}
