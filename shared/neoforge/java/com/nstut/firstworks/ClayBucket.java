package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.HitResult;

final class ClayBucket extends BucketItem {
    private final boolean filled;

    ClayBucket(boolean filled, Properties props) {
        this(filled ? Fluids.WATER : Fluids.EMPTY, props);
    }

    ClayBucket(net.minecraft.world.level.material.Fluid fluid, Properties props) {
        super(fluid, props.stacksTo(1));
        this.filled = fluid != Fluids.EMPTY;
    }

    @Override public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!filled) {
            var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK && Fluids.LAVA.isSame(level.getFluidState(hit.getBlockPos()).getType())) {
                if (!level.isClientSide()) {
                    if (!player.hasInfiniteMaterials()) player.getItemInHand(hand).shrink(1);
                    level.playSound(null, hit.getBlockPos(), com.nstut.firstworks.SoundBank.SHATTER, net.minecraft.sounds.SoundSource.BLOCKS, .85F, 1F);
                    com.nstut.firstworks.CastingBlock.hint(player, "shattered");
                }
                return InteractionResult.SUCCESS;
            }
            if (hit.getType() != HitResult.Type.BLOCK || (!Fluids.WATER.isSame(level.getFluidState(hit.getBlockPos()).getType())
                    && !Tannin.source.get().isSame(level.getFluidState(hit.getBlockPos()).getType()))) {
                return InteractionResult.FAIL;
            }
        }
        InteractionResult result = super.use(level, player, hand);
        if (!(result instanceof InteractionResult.Success success) || success.heldItemTransformedTo() == null) return result;
        if (!filled && success.heldItemTransformedTo().getItem() == Tannin.bucket.get())
            return success.heldItemTransformedTo(new ItemStack(Tannin.clay.get()));
        if (success.heldItemTransformedTo().getItem() != (filled ? Items.BUCKET : Items.WATER_BUCKET)) return result;
        return success.heldItemTransformedTo(
                new ItemStack(filled ? Firstworks.CLAY_BUCKET.get() : Firstworks.WATER_CLAY_BUCKET.get()));
    }
}
