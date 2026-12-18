package com.nstut.firstworks;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;

final class ClayBucket extends ItemBucket {
    private final boolean filled;

    ClayBucket(boolean filled) {
        super(filled ? Blocks.FLOWING_WATER : Blocks.AIR);
        this.filled = filled;
    }

    @Override public ActionResult<ItemStack> onItemRightClick(World level, EntityPlayer player, EnumHand hand) {
        if (!filled) {
            RayTraceResult hit = rayTrace(level, player, true);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK
                    || level.getBlockState(hit.getBlockPos()).getBlock() != Blocks.WATER) {
                return new ActionResult<>(EnumActionResult.FAIL, player.getHeldItem(hand));
            }
        }
        ActionResult<ItemStack> result = super.onItemRightClick(level, player, hand);
        if (result.getType() != EnumActionResult.SUCCESS) return result;
        if (result.getResult().getItem() != (filled ? Items.BUCKET : Items.WATER_BUCKET)) return result;
        return new ActionResult<>(EnumActionResult.SUCCESS,
                new ItemStack(filled ? Firstworks.CLAY_BUCKET : Firstworks.WATER_CLAY_BUCKET));
    }
}
