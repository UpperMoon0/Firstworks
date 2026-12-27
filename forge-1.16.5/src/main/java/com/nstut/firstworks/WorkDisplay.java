package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import java.util.WeakHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.BlockRayTraceResult;

public final class WorkDisplay {
    private static final WeakHashMap<PlayerEntity, WorkHud.Feed<ItemStack>> feeds = new WeakHashMap<>();

    public static void tooHot(PlayerEntity player, ItemStack stack) {
        if (!(player instanceof ServerPlayerEntity) || ((ServerPlayerEntity) player).connection == null) return;
        ItemStack held = HotItems.equipped(player);
        boolean full = !held.isEmpty() && !HotItems.payload(held).isEmpty();
        ItemStack tongs = held.isEmpty() ? WorkshopItems.INSTANCE.create("firstworks:primitive_tongs")
                : new ItemStack(held.getItem());
        WorkPacket.send((ServerPlayerEntity) player, new WorkHud<>(new ItemStack(stack.getItem()), tongs,
                full ? "tongs_full" : "hot", 0, 1));
    }

    public static void finish(PlayerEntity player) {
        WorkHud.Feed<ItemStack> feed = feeds.get(player);
        if (feed == null || !(player instanceof ServerPlayerEntity)) return;
        WorkHud<ItemStack> view = feed.finish(player.tickCount);
        if (view != null) WorkPacket.send((ServerPlayerEntity) player, view);
    }

    public static void tick(PlayerEntity player) {
        if (!(player instanceof ServerPlayerEntity) || player.tickCount % 3 != 0) return;
        ServerPlayerEntity server = (ServerPlayerEntity) player;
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

    private static WorkHud<ItemStack> inspect(ServerPlayerEntity p) {
        ItemStack tool = p.getMainHandItem(), input = p.getOffhandItem();
        if (!input.isEmpty() && !p.isShiftKeyDown()) {
            if (tool.getItem() instanceof HandheldMortar) {
                HandheldMortar mortar = (HandheldMortar) tool.getItem();
                HandheldMortarWork.Batch<?,ItemStack> batch = mortar.work.active(p);
                if (batch != null && batch.cancelled) return null;
                ManualRecipe recipe = batch != null ? batch.recipe : mortar.work.recipe(p.level, input);
                if (recipe == null) return null;
                return grinding(input, mortar.output(recipe), recipe, batch == null ? 0 : batch.stage,
                        batch == null ? 0 : batch.progress);
            }
            if (tool.getItem() instanceof HandSpindle) {
                HandSpindle spindle = (HandSpindle) tool.getItem();
                ManualRecipe recipe = spindle.spinning(p.level, input);
                if (recipe == null || input.getCount() < recipe.required) return null;
                int elapsed = p.getUseItem() == tool ? p.getTicksUsingItem() : 0;
                return new WorkHud<>(copy(input, recipe.required), ProcessRecipe.result(recipe), "spin",
                        elapsed, Math.round(recipe.work * spindle.durationScale()));
            }
        }
        RayTraceResult ray = p.pick(p.getAttributeValue(net.minecraftforge.common.ForgeMod.REACH_DISTANCE.get()), 1, false);
        if (!(ray instanceof BlockRayTraceResult) || ray.getType() != RayTraceResult.Type.BLOCK) return null;
        BlockPos pos = ((BlockRayTraceResult) ray).getBlockPos();
        if (!p.level.hasChunkAt(pos)) return null;
        Object block = p.level.getBlockEntity(pos);
        if (block instanceof ManualStationEntity && p.level.getBlockState(pos).getBlock() instanceof ManualStation) {
            ManualInventory<ItemStack> slots = ((ManualStationEntity) block).slots;
            if (!slots.output.isEmpty()) return collect(slots.output);
            String station = ((ManualStation) p.level.getBlockState(pos).getBlock()).name();
            ManualRecipe recipe = slots.readyRecipe(station);
            if (recipe == null || slots.cancelled) return null;
            ItemStack result = slots.result(recipe, recipe.yieldCount);
            if (station.equals("mortar_and_pestle")) return grinding(slots.input, result, recipe, -1, slots.progress);
            String action = station.equals("pottery_wheel") ? "wheel" : station.equals("brick_mold") ? "press" : "quern";
            return new WorkHud<>(copy(slots.input, recipe.required), result, action, slots.progress, recipe.work);
        }
        if (block instanceof HeatStationEntity && p.level.getBlockState(pos).getBlock() instanceof HeatStation
                && HeatStation.kind(p.level.getBlockState(pos)) == HeatInventory.Station.STONE_ANVIL) {
            HeatInventory<ItemStack> slots = ((HeatStationEntity) block).slots;
            if (!slots.output.isEmpty()) return collect(slots.output);
            if (slots.input.isEmpty()) return null;
            ManualRecipe recipe = slots.anvilRecipe(slots.input);
            if (recipe == null || slots.input.getCount() < recipe.required) return null;
            int step = recipe.actions == null ? slots.progress : slots.worked(slots.input);
            String action = recipe.actions == null ? "strike" : recipe.actions[Math.min(step, recipe.actions.length - 1)];
            return new WorkHud<>(copy(slots.input, recipe.required), slots.result(recipe, recipe.yieldCount),
                    action, step, recipe.actions == null ? recipe.work : recipe.actions.length);
        }
        return null;
    }

    private static ItemStack copy(ItemStack stack, int count) {
        ItemStack copy = stack.copy();
        copy.setCount(count);
        return copy;
    }

    private static WorkHud<ItemStack> grinding(ItemStack input, ItemStack result, ManualRecipe recipe, int stage, int progress) {
        int[] steps = recipe.mortarStages;
        if (steps == null) steps = recipe.crushes > 0 && recipe.work > 0 ? new int[]{recipe.crushes, -recipe.work}
                : new int[]{recipe.crushes > 0 ? recipe.crushes : -recipe.work};
        if (stage < 0) {
            stage = 0;
            while (stage + 1 < steps.length && progress >= Math.abs(steps[stage])) progress -= Math.abs(steps[stage++]);
        }
        return new WorkHud<>(copy(input, recipe.required), result, steps[stage] > 0 ? "crush" : "grind",
                progress, Math.abs(steps[stage]), stage, steps.length);
    }
}
