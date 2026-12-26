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

final class HandSpindle extends Item implements SpindleWork<World, EntityPlayer, ItemStack> {
    private final float scale;
    @Override public float durationScale() { return scale; }

    HandSpindle() { this(false); }
    HandSpindle(boolean copper) {
        this(copper ? 256 : 128, copper ? .75F : 1F);
    }
    HandSpindle(int durability, float scale) {
        setMaxStackSize(1);
        // 1.12.2 breaks a stack when damage exceeds the maximum.
        setMaxDamage(durability - 1);
        this.scale = scale;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (hand != EnumHand.MAIN_HAND || player.getHeldItemOffhand().isEmpty()) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        if (!level.isRemote && !begin(level, player, player.getHeldItemOffhand())) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return USE_TICKS;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.NONE;
    }

    @Override
    public void onUsingTick(ItemStack stack, EntityLivingBase entity, int remaining) {
        World level = entity.world;
        if (!level.isRemote && entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            if (advance(level, player, stack, player.getHeldItemOffhand(), remaining, !player.isCreative()))
                player.resetActiveHand();
        }
    }

    @Override public ManualRecipe spinning(World level, ItemStack input) {
        if (input.isEmpty()) return null;
        ManualRecipe recipe = LegacyProcesses.active.select("hand_spindle", WorkshopItems.INSTANCE.id(input), input.getCount(), null, 0, input, null);
        return recipe == null || output(recipe).isEmpty() ? null : recipe;
    }

    ItemStack output(ManualRecipe recipe) {
        if ("minecraft:bone_meal".equals(recipe.result))
            return StackPatch.apply(new ItemStack(net.minecraft.init.Items.DYE, recipe.yieldCount, 15), recipe.components);
        ItemStack output = WorkshopItems.INSTANCE.create(recipe.result);
        output.setCount(recipe.yieldCount);
        return StackPatch.apply(output, recipe.components);
    }

    @Override public ItemStack snapshot(ItemStack input, int count) {
        ItemStack consumed = input.copy();
        consumed.setCount(count);
        return consumed;
    }

    @Override public boolean event(EntityPlayer player, ManualRecipe recipe, ItemStack input, boolean before) {
        return ScriptHooks.fire(player, "spindleSpinning", before, recipe.recipeId,
                before ? snapshot(input, recipe.required) : input, output(recipe), ItemStack.EMPTY);
    }

    @Override public void transfer(World level, EntityPlayer player, ItemStack input, ManualRecipe recipe, boolean survival) {
        if (survival) input.shrink(recipe.required);
        ItemStack output = output(recipe);
        player.inventory.placeItemBackInInventory(level, output);
    }

    @Override public void wear(EntityPlayer player, ItemStack stack) {
        stack.damageItem(1, player);
    }

    @Override public void feedback(World level, EntityPlayer player, boolean finished) {
        if (finished) WorkDisplay.finish(player);
        if (finished) {
            level.playSound(null, player.posX, player.posY, player.posZ,
                    net.minecraft.init.SoundEvents.ENTITY_ITEM_PICKUP, net.minecraft.util.SoundCategory.PLAYERS, .75F, 1.1F);
            net.minecraft.stats.StatBase stat = net.minecraft.stats.StatList.getObjectUseStats(this);
            if (stat != null) player.addStat(stat);
        } else {
            level.playSound(null, player.posX, player.posY, player.posZ,
                    net.minecraft.init.SoundEvents.BLOCK_CLOTH_HIT, net.minecraft.util.SoundCategory.PLAYERS, .35F, 1.25F);
            if (level instanceof net.minecraft.world.WorldServer)
                ((net.minecraft.world.WorldServer) level).spawnParticle(net.minecraft.util.EnumParticleTypes.CLOUD,
                        player.posX, player.posY + player.getEyeHeight() - .45, player.posZ, 1, .08, .08, .08, .005);
        }
    }
}
