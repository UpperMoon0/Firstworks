package com.nstut.firstworks.content.mortar;

import com.nstut.firstworks.Handwork;
import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.compat.OptionalIntegrations;
import com.nstut.firstworks.content.MortarGrindingRecipe;
import com.nstut.firstworks.registry.ModRecipes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.WeakHashMap;

/** Uses the existing recipe stages, without a placed inventory or automation. */
public final class HandheldMortarItem extends BlockItem {
    private static final int USE_DURATION = 72000;
    private final WeakHashMap<Player, Batch> batches = new WeakHashMap<>();

    private static final class Batch {
        final ServerLevel level;
        final ItemStack tool;
        final ItemStack input;
        final ItemStack inputSnapshot;
        final RecipeHolder<MortarGrindingRecipe> recipe;
        int stage, progress, tapTicks;
        long lastWork = Long.MIN_VALUE;
        boolean started, cancelled;

        Batch(ServerLevel level, Player player, RecipeHolder<MortarGrindingRecipe> recipe) {
            this.level = level;
            this.tool = player.getMainHandItem();
            this.input = player.getOffhandItem();
            this.inputSnapshot = input.copy();
            this.recipe = recipe;
        }
        MortarStage current() { return recipe.value().stages().get(stage); }
        boolean matches(Player player, RecipeHolder<MortarGrindingRecipe> current) {
            return player.level() == level && player.isAlive() && !player.isSpectator()
                    && player.getMainHandItem() == tool && player.getOffhandItem() == input
                    && input.getCount() == inputSnapshot.getCount()
                    && ItemStack.isSameItemSameComponents(inputSnapshot, input)
                    && current.id().equals(recipe.id()) && current.value() == recipe.value();
        }
    }

    public HandheldMortarItem(Block block, Properties properties) {
        super(block, properties.durability(128));
    }

    private static Optional<RecipeHolder<MortarGrindingRecipe>> find(Level level, ItemStack input) {
        if (input.isEmpty()) return Optional.empty();
        return level.getRecipeManager().getAllRecipesFor(ModRecipes.MORTAR_GRINDING_TYPE.get()).stream()
                .filter(h -> h.value().matches(new SingleRecipeInput(input), level))
                .sorted(Comparator.comparingInt((RecipeHolder<MortarGrindingRecipe> h) -> h.value().inputCount())
                        .reversed().thenComparing(h -> h.id().toString())).findFirst();
    }

    private static void preview(Player player) {
        var input = player.getOffhandItem();
        var level = player.level();
        var match = find(level, input);
        Component message;
        if (input.isEmpty()) {
            message = Component.translatable("hint.firstworks.handheld_mortar.empty");
        } else if (match.isPresent()) {
            var recipe = match.get().value();
            message = Component.translatable("hint.firstworks.handheld_mortar.preview",
                    recipe.inputCount(), input.getHoverName(), recipe.result().getCount(), recipe.result().getHoverName());
        } else {
            int needed = level.getRecipeManager().getAllRecipesFor(ModRecipes.MORTAR_GRINDING_TYPE.get()).stream()
                    .map(RecipeHolder::value).filter(r -> r.ingredient().test(input))
                    .mapToInt(MortarGrindingRecipe::inputCount).min().orElse(0);
            message = needed > input.getCount() ? Component.translatable("hint.firstworks.handheld_mortar.short", needed)
                    : Component.translatable("hint.firstworks.handheld_mortar.invalid");
        }
        player.displayClientMessage(message, true);
    }

    private Batch getBatch(Player player) {
        Batch batch = batches.get(player);
        if (batch == null) return null;
        var active = find(player.level(), player.getOffhandItem());
        if (active.isEmpty() || !batch.matches(player, active.get())) {
            batches.remove(player);
            return null;
        }
        return batch;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack tool = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isShiftKeyDown())
            return InteractionResultHolder.pass(tool);
        var recipe = find(level, player.getOffhandItem());
        if (recipe.isEmpty()) {
            if (!level.isClientSide) preview(player);
            return InteractionResultHolder.fail(tool);
        }
        if (level instanceof ServerLevel server) {
            Batch batch = getBatch(player);
            if (batch == null) {
                batch = new Batch(server, player, recipe.get());
                batches.put(player, batch);
            }
            if (batch.cancelled) {
                player.displayClientMessage(Component.translatable("hint.firstworks.cancelled"), true);
                return InteractionResultHolder.fail(tool);
            }
            batch.tapTicks = Handwork.tapTicks(player, FirstworksConfig.MORTAR_TAP_TICKS.get(),
                    FirstworksConfig.MORTAR_TAP_MIN.get(), FirstworksConfig.MORTAR_TAP_MAX.get());
            hint(player, batch);
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(tool);
    }

    // Sneak-use still places the old block; existing worlds and inventories remain recoverable.
    @Override public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null && !player.isShiftKeyDown() && context.getHand() == InteractionHand.MAIN_HAND) {
            return use(context.getLevel(), player, context.getHand()).getResult();
        }
        return super.useOn(context);
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity entity) { return USE_DURATION; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return UseAnim.NONE; }

    @Override public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remainingUseDuration) {
        if (!(level instanceof ServerLevel) || !(entity instanceof Player player)) return;
        Batch batch = getBatch(player);
        if (batch == null || stack != batch.tool || !player.isUsingItem() || player.getUsedItemHand() != InteractionHand.MAIN_HAND) {
            player.stopUsingItem();
            return;
        }
        // Minecraft decrements remaining use time after this callback.
        int held = USE_DURATION - remainingUseDuration + 1;
        if (batch.current().action().equals("grind") && held > batch.tapTicks) {
            if (work(player, batch, "grind")) player.stopUsingItem();
        } else if (batch.current().action().equals("crush") && held > batch.tapTicks) {
            player.displayClientMessage(Component.translatable("hint.firstworks.handheld_mortar.tap"), true);
        }
    }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (!(level instanceof ServerLevel) || !(entity instanceof Player player)) return;
        Batch batch = getBatch(player);
        int held = USE_DURATION - timeLeft;
        if (batch != null && stack == batch.tool && player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND
                && isTap(held, batch.tapTicks)) work(player, batch, "crush");
    }

    static boolean isTap(int held, int threshold) { return held >= 0 && held <= threshold; }

    /** True only when this gesture should stop (stage finished, completion, or cancellation). */
    private boolean work(Player player, Batch batch, String action) {
        if (batch.cancelled || !batch.current().action().equals(action)) return false;
        long now = batch.level.getGameTime();
        if (batch.lastWork == now || (action.equals("crush") && batch.lastWork != Long.MIN_VALUE
                && now - batch.lastWork < 4)) return false;
        var recipe = batch.recipe.value();
        if (!batch.started) {
            if (OptionalIntegrations.fireHandheldMortarStarting(batch.level, player, batch.recipe.id(), recipe,
                    batch.input.copyWithCount(recipe.inputCount()), recipe.result().copy())) {
                batch.cancelled = true;
                player.displayClientMessage(Component.translatable("hint.firstworks.cancelled"), true);
                return true;
            }
            // Scripts can change hands or recipe contents. Revalidate after callbacks.
            if (getBatch(player) != batch) return true;
            batch.started = true;
        }
        batch.lastWork = now;
        if (action.equals("crush") || now % 8 == 0) batch.level.playSound(null,
                player.getX(), player.getY(), player.getZ(), SoundEvents.STONE_HIT,
                SoundSource.PLAYERS, 0.6F, action.equals("crush") ? 0.9F : 1.3F);
        if (++batch.progress < batch.current().work()) {
            if (action.equals("crush") || batch.progress % 5 == 0) hint(player, batch);
            return false;
        }
        batch.progress = 0;
        if (++batch.stage < recipe.stages().size()) {
            hint(player, batch);
            return true;
        }
        batches.remove(player);
        ItemStack consumed = batch.input.copyWithCount(recipe.inputCount());
        if (!player.hasInfiniteMaterials()) batch.input.shrink(recipe.inputCount());
        ItemStack result = recipe.result().copy();
        player.getInventory().placeItemBackInInventory(result.copy());
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.hasInfiniteMaterials()) batch.tool.hurtAndBreak(1, player, net.minecraft.world.entity.EquipmentSlot.MAINHAND);
        OptionalIntegrations.fireHandheldMortarCompleted(batch.level, player, batch.recipe.id(), recipe, consumed, result);
        batch.level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ITEM_PICKUP,
                SoundSource.PLAYERS, 0.7F, 1.15F);
        return true;
    }

    private static void hint(Player player, Batch batch) {
        String action = batch.current().action().equals("crush") ? "tap" : "hold";
        player.displayClientMessage(Component.translatable("hint.firstworks.handheld_mortar." + action)
                .append(" ").append(Component.translatable("hint.firstworks.handheld_mortar.progress",
                        batch.stage + 1, batch.recipe.value().stages().size(), batch.progress, batch.current().work(),
                        Handwork.bar(batch.progress, batch.current().work()), batch.recipe.value().result().getCount(),
                        batch.recipe.value().result().getHoverName())), true);
    }

    @Override public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && entity instanceof Player player) {
            var batch = getBatch(player);
            var input = player.getOffhandItem();
            if (stack == player.getMainHandItem() && Handwork.previewChanged(player, stack, input,
                    input.getCount(), level.getGameTime()) && batch == null && !input.isEmpty()) preview(player);
        }
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("hint.firstworks.handheld_mortar.controls"));
    }
}
