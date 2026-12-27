package com.nstut.firstworks;

import net.minecraft.util.Hand;
import net.minecraft.util.ActionResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BucketItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.world.World;
import net.minecraft.fluid.Fluids;
import net.minecraft.util.math.RayTraceResult;

final class ClayBucket extends BucketItem {
    private final boolean filled;

    ClayBucket(boolean filled, Properties props) {
        super(() -> filled ? Fluids.WATER : Fluids.EMPTY, props.stacksTo(1));
        this.filled = filled;
    }

    ClayBucket(java.util.function.Supplier<? extends net.minecraft.fluid.Fluid> fluid, Properties props) {
        super(fluid, props.stacksTo(1));
        this.filled = true;
    }

    @Override public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        if (!filled) {
            net.minecraft.util.math.BlockRayTraceResult hit = getPlayerPOVHitResult(level, player, RayTraceContext.FluidMode.SOURCE_ONLY);
            if (hit.getType() == RayTraceResult.Type.BLOCK && Fluids.LAVA.isSame(level.getFluidState(hit.getBlockPos()).getType())) {
                if (!level.isClientSide) {
                    if (!player.isCreative()) player.getItemInHand(hand).shrink(1);
                    level.playSound(null, hit.getBlockPos(), com.nstut.firstworks.SoundBank.SHATTER, net.minecraft.util.SoundCategory.BLOCKS, .85F, 1F);
                    com.nstut.firstworks.CastingBlock.hint(player, "shattered");
                }
                return ActionResult.success(player.getItemInHand(hand));
            }
            if (hit.getType() != RayTraceResult.Type.BLOCK || (!Fluids.WATER.isSame(level.getFluidState(hit.getBlockPos()).getType())
                    && !Tannin.source.get().isSame(level.getFluidState(hit.getBlockPos()).getType()))) {
                return ActionResult.fail(player.getItemInHand(hand));
            }
        }
        ActionResult<ItemStack> result = super.use(level, player, hand);
        if (!filled && result.getObject().getItem() == Tannin.bucket.get())
            return new ActionResult<>(result.getResult(), new ItemStack(Tannin.clay.get()));
        if (result.getObject().getItem() != (filled ? Items.BUCKET : Items.WATER_BUCKET)) return result;
        return new ActionResult<>(result.getResult(),
                new ItemStack(filled ? Firstworks.CLAY_BUCKET.get() : Firstworks.WATER_CLAY_BUCKET.get()));
    }
}
