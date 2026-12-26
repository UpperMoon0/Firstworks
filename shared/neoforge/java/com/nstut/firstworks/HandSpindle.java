package com.nstut.firstworks;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.level.Level;

final class HandSpindle extends Item implements SpindleWork<Level, Player, ItemStack> {
    private final float scale;
    @Override public float durationScale() { return scale; }

    HandSpindle(Properties props) { this(props, false); }
    HandSpindle(Properties props, boolean copper) {
        this(props, copper ? 256 : 128, copper ? .75F : 1F);
    }
    HandSpindle(Properties props, int durability, float scale) {
        super(props.durability(durability));
        this.scale = scale;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || player.getOffhandItem().isEmpty()) {
            return InteractionResult.FAIL;
        }
        if (!level.isClientSide() && !begin(level, player, player.getOffhandItem())) {
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        // The range_dispatch model starts at remainder 1 and counts down modulo eight.
        return USE_TICKS;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof Player) {
            Player player = (Player) entity;
            if (advance(level, player, stack, player.getOffhandItem(), remaining, !player.hasInfiniteMaterials()))
                player.stopUsingItem();
        }
    }

    @Override public ManualRecipe spinning(Level level, ItemStack input) {
        return ProcessRecipe.spin(level, input);
    }

    @Override public ItemStack snapshot(ItemStack input, int count) {
        ItemStack consumed = input.copy();
        consumed.setCount(count);
        return consumed;
    }

    @Override public boolean event(Player player, ManualRecipe recipe, ItemStack input, boolean before) {
        return ScriptHooks.fire(player, "spindleSpinning", before, recipe.recipeId,
                before ? snapshot(input, recipe.required) : input, ProcessRecipe.result(recipe), ItemStack.EMPTY);
    }

    @Override public void transfer(Level level, Player player, ItemStack input, ManualRecipe recipe, boolean survival) {
        if (survival) input.shrink(recipe.required);
        ItemStack output = ProcessRecipe.result(recipe);
        player.getInventory().placeItemBackInInventory(output);
    }

    @Override public void wear(Player player, ItemStack stack) {
        stack.hurtAndBreak(1, player, InteractionHand.MAIN_HAND);
    }

    @Override public void feedback(Level level, Player player, boolean finished) {
        if (finished) WorkDisplay.finish(player);
        if (finished) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.sounds.SoundEvents.UI_LOOM_TAKE_RESULT, net.minecraft.sounds.SoundSource.PLAYERS, .75F, 1.1F);
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.sounds.SoundEvents.UI_LOOM_SELECT_PATTERN, net.minecraft.sounds.SoundSource.PLAYERS, .35F, 1.25F);
            if (level instanceof net.minecraft.server.level.ServerLevel)
                ((net.minecraft.server.level.ServerLevel) level).sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getEyeY() - .45, player.getZ(), 1, .08, .08, .08, .005);
        }
    }
}
