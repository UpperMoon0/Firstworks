package com.nstut.firstworks;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.UseAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.world.World;

final class HandSpindle extends Item implements SpindleWork<World, PlayerEntity, ItemStack> {
    private final float scale;
    @Override public float durationScale() { return scale; }

    HandSpindle() { this(false); }
    HandSpindle(boolean copper) {
        this(copper ? 256 : 128, copper ? .75F : 1F);
    }
    HandSpindle(int durability, float scale) {
        super(CreativeGroup.properties().durability(durability));
        this.scale = scale;
    }

    @Override
    public ActionResult<ItemStack> use(World level, PlayerEntity player, Hand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != Hand.MAIN_HAND || player.getOffhandItem().isEmpty()) {
            return ActionResult.fail(stack);
        }
        if (!level.isClientSide() && !begin(level, player, player.getOffhandItem())) {
            return ActionResult.fail(stack);
        }
        player.startUsingItem(hand);
        return ActionResult.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_TICKS;
    }

    @Override
    public UseAction getUseAnimation(ItemStack stack) {
        return UseAction.NONE;
    }

    @Override
    public void onUseTick(World level, LivingEntity entity, ItemStack stack, int remaining) {
        if (!level.isClientSide() && entity instanceof PlayerEntity) {
            PlayerEntity player = (PlayerEntity) entity;
            if (advance(level, player, stack, player.getOffhandItem(), remaining, !player.isCreative()))
                player.stopUsingItem();
        }
    }

    @Override public ManualRecipe spinning(World level, ItemStack input) {
        return ProcessRecipe.spin(level, input);
    }

    @Override public ItemStack snapshot(ItemStack input, int count) {
        ItemStack consumed = input.copy();
        consumed.setCount(count);
        return consumed;
    }

    @Override public boolean event(PlayerEntity player, ManualRecipe recipe, ItemStack input, boolean before) {
        return ScriptHooks.fire(player, "spindleSpinning", before, recipe.recipeId,
                before ? snapshot(input, recipe.required) : input, ProcessRecipe.result(recipe), ItemStack.EMPTY);
    }

    @Override public void transfer(World level, PlayerEntity player, ItemStack input, ManualRecipe recipe, boolean survival) {
        if (survival) input.shrink(recipe.required);
        ItemStack output = ProcessRecipe.result(recipe);
        player.inventory.placeItemBackInInventory(level, output);
    }

    @Override public void wear(PlayerEntity player, ItemStack stack) {
        stack.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(Hand.MAIN_HAND));
    }

    @Override public void feedback(World level, PlayerEntity player, boolean finished) {
        if (finished) WorkDisplay.finish(player);
        if (finished) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.util.SoundEvents.UI_LOOM_TAKE_RESULT, net.minecraft.util.SoundCategory.PLAYERS, .75F, 1.1F);
            player.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        } else {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    net.minecraft.util.SoundEvents.UI_LOOM_SELECT_PATTERN, net.minecraft.util.SoundCategory.PLAYERS, .35F, 1.25F);
            if (level instanceof net.minecraft.world.server.ServerWorld)
                ((net.minecraft.world.server.ServerWorld) level).sendParticles(net.minecraft.particles.ParticleTypes.CLOUD,
                        player.getX(), player.getEyeY() - .45, player.getZ(), 1, .08, .08, .08, .005);
        }
    }
}
