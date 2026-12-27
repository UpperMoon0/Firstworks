package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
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

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!filled) {
            var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
            if (hit.getType() == HitResult.Type.BLOCK && Fluids.LAVA.isSame(level.getFluidState(hit.getBlockPos()).getType())) {
                if (!level.isClientSide) {
                    if (!player.isCreative()) player.getItemInHand(hand).shrink(1);
                    level.playSound(null, hit.getBlockPos(), com.nstut.firstworks.SoundBank.SHATTER, net.minecraft.sounds.SoundSource.BLOCKS, .85F, 1F);
                    com.nstut.firstworks.CastingBlock.hint(player, "shattered");
                }
                return InteractionResultHolder.success(player.getItemInHand(hand));
            }
            if (hit.getType() != HitResult.Type.BLOCK || (!Fluids.WATER.isSame(level.getFluidState(hit.getBlockPos()).getType())
                    && !Tannin.source.get().isSame(level.getFluidState(hit.getBlockPos()).getType()))) {
                return InteractionResultHolder.fail(player.getItemInHand(hand));
            }
        }
        InteractionResultHolder<ItemStack> result = super.use(level, player, hand);
        if (!filled && result.getObject().getItem() == Tannin.bucket.get())
            return new InteractionResultHolder<>(result.getResult(), new ItemStack(Tannin.clay.get()));
        if (result.getObject().getItem() != (filled ? Items.BUCKET : Items.WATER_BUCKET)) return result;
        return new InteractionResultHolder<>(result.getResult(),
                new ItemStack(filled ? Firstworks.CLAY_BUCKET.get() : Firstworks.WATER_CLAY_BUCKET.get()));
    }
}
