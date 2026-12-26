package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import com.nstut.firstworks.content.workshop.TongsItem;
import com.nstut.firstworks.registry.ModItems;
import java.util.WeakHashMap;

public final class WorkDisplay {
    private static final WeakHashMap<Player, WorkHud.Feed<ItemStack>> feeds = new WeakHashMap<>();

    public static void tooHot(Player player, ItemStack stack) {
        if (!(player instanceof ServerPlayer) || ((ServerPlayer) player).connection == null) return;
        var hand = TongsItem.equipped(player);
        ItemStack tongs = hand == null ? new ItemStack(ModItems.PRIMITIVE_TONGS.get())
                : new ItemStack(player.getItemInHand(hand).getItem());
        boolean full = hand != null && !TongsItem.held(player.getItemInHand(hand)).isEmpty();
        WorkPacket.send((ServerPlayer) player, new WorkHud<>(new ItemStack(stack.getItem()), tongs,
                full ? "tongs_full" : "hot", 0, 1));
    }

    public static void finish(Player player) {
        WorkHud.Feed<ItemStack> feed = feeds.get(player);
        if (feed == null || !(player instanceof ServerPlayer)) return;
        WorkHud<ItemStack> view = feed.finish(player.tickCount);
        if (view != null) WorkPacket.send((ServerPlayer) player, view);
    }

    public static void tick(Player player) {
        if (!(player instanceof ServerPlayer) || player.tickCount % 3 != 0) return;
        ServerPlayer server = (ServerPlayer) player;
        if (server.connection == null) return;
        WorkHud<ItemStack> view = player.isSpectator() || !player.isAlive() ? null : inspect(server);
        if (view == null && !feeds.containsKey(player)) return;
        WorkHud.Feed<ItemStack> feed = feeds.computeIfAbsent(player, ignored -> new WorkHud.Feed<>());
        WorkHud<ItemStack> update = feed.update(view, player.tickCount, ItemStack.EMPTY, ItemStack::matches);
        if (update != null) {
            WorkPacket.send(server, update);
            if (update.action.isEmpty()) feeds.remove(player);
        }
    }

    private static WorkHud<ItemStack> collect(ItemStack result) {
        return new WorkHud<>(ItemStack.EMPTY, result.copy(), "collect", 1, 1);
    }

    private static WorkHud<ItemStack> inspect(ServerPlayer p) {
        ItemStack tool = p.getMainHandItem(), input = p.getOffhandItem();
        if (!input.isEmpty() && !p.isShiftKeyDown()) {
            if (tool.getItem() instanceof com.nstut.firstworks.content.mortar.HandheldMortarItem mortar)
                return mortar.view(p);
            if (tool.getItem() instanceof com.nstut.firstworks.content.HandSpindleItem spindle)
                return spindle.view(p);
        }
        if (!(p.pick(p.blockInteractionRange(), 1, false) instanceof net.minecraft.world.phys.BlockHitResult hit)
                || hit.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) return null;
        var at = hit.getBlockPos();
        if (!p.level().hasChunkAt(at)) return null;
        var block = p.level().getBlockEntity(at);
        if (block instanceof com.nstut.firstworks.content.brick_mold.BrickMoldBlockEntity mold) {
            if (!mold.getOutput().isEmpty()) return collect(mold.getOutput());
            var match = mold.getMatchingRecipe().orElse(null);
            if (match != null && mold.getInput().getCount() >= match.value().inputCount())
                return new WorkHud<>(mold.getInput().copyWithCount(match.value().inputCount()), match.value().result().copy(),
                        "press", mold.getPressProgress(), mold.getRequiredPresses());
        } else if (block instanceof com.nstut.firstworks.content.quern.QuernBlockEntity quern) {
            if (!quern.getOutput().isEmpty()) return collect(quern.getOutput());
            var match = quern.findRecipeForIngredient(quern.getInput()).orElse(null);
            if (match != null && quern.getInput().getCount() >= match.value().inputCount())
                return new WorkHud<>(quern.getInput().copyWithCount(match.value().inputCount()), match.value().result().copy(),
                        "quern", quern.getProgress(), match.value().work());
        } else if (block instanceof com.nstut.firstworks.content.mortar.MortarBlockEntity mortar) {
            if (!mortar.getOutput().isEmpty()) return collect(mortar.getOutput());
            var match = mortar.getActiveRecipe().orElse(null);
            var step = mortar.getStage().orElse(null);
            if (match != null && step != null && !mortar.isProcessCancelled()
                    && mortar.getInput().getCount() >= match.value().inputCount())
                return new WorkHud<>(mortar.getInput().copyWithCount(match.value().inputCount()), match.value().result().copy(),
                        step.action(), mortar.getStageProgress(), step.work(), mortar.getStageIndex(), match.value().stages().size());
        } else if (block instanceof com.nstut.firstworks.content.workshop.WorkshopBlockEntity workshop) {
            boolean wheel = workshop.station().equals("pottery_wheel");
            if (!wheel && !workshop.station().equals("stone_anvil")) return null;
            if (!workshop.getOutput().isEmpty()) return collect(workshop.getOutput());
            var match = workshop.activeRecipe().orElse(null);
            if (match == null) return null;
            var recipe = match.value();
            int step = workshop.getProgress();
            String action = recipe.forge().map(f -> f.actions().get(Math.min(f.actions().size()-1, step)))
                    .orElse(wheel ? "wheel" : "strike");
            return new WorkHud<>(workshop.getInput().copyWithCount(recipe.inputCount()), recipe.result().copy(),
                    action, step, recipe.requiredWork());
        }
        return null;
    }
}
