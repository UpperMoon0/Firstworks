package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import java.util.WeakHashMap;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;

public final class WorkDisplay {
    private static final WeakHashMap<EntityPlayer, WorkHud.Feed<ItemStack>> feeds = new WeakHashMap<>();

    public static void tooHot(EntityPlayer player, ItemStack stack) {
        if (!(player instanceof EntityPlayerMP) || ((EntityPlayerMP) player).connection == null) return;
        ItemStack held = HotItems.equipped(player);
        boolean full = !held.isEmpty() && !HotItems.payload(held).isEmpty();
        ItemStack tongs = held.isEmpty() ? WorkshopItems.INSTANCE.create("firstworks:primitive_tongs")
                : new ItemStack(held.getItem());
        WorkPacket.send((EntityPlayerMP) player, new WorkHud<>(new ItemStack(stack.getItem()), tongs,
                full ? "tongs_full" : "hot", 0, 1));
    }

    public static void finish(EntityPlayer player) {
        WorkHud.Feed<ItemStack> feed = feeds.get(player);
        if (feed == null || !(player instanceof EntityPlayerMP)) return;
        WorkHud<ItemStack> view = feed.finish(player.ticksExisted);
        if (view != null) WorkPacket.send((EntityPlayerMP) player, view);
    }

    public static void tick(EntityPlayer player) {
        if (!(player instanceof EntityPlayerMP) || player.ticksExisted % 3 != 0) return;
        EntityPlayerMP server = (EntityPlayerMP) player;
        if (server.connection == null) return;
        WorkHud<ItemStack> view = player.isSpectator() || !player.isEntityAlive() ? null : inspect(server);
        if (view == null && !feeds.containsKey(player)) return;
        WorkHud.Feed<ItemStack> feed = feeds.computeIfAbsent(player, ignored -> new WorkHud.Feed<>());
        WorkHud<ItemStack> update = feed.update(view, player.ticksExisted, ItemStack.EMPTY, ItemStack::areItemStacksEqual);
        if (update != null) {
            WorkPacket.send(server, update);
            if (update.action.isEmpty()) feeds.remove(player);
        }
    }

    private static WorkHud<ItemStack> collect(ItemStack result) {
        return new WorkHud<>(ItemStack.EMPTY, result.copy(), "collect", 1, 1);
    }

    private static WorkHud<ItemStack> inspect(EntityPlayerMP p) {
        ItemStack tool = p.getHeldItemMainhand(), input = p.getHeldItemOffhand();
        if (!input.isEmpty() && !p.isSneaking()) {
            if (tool.getItem() instanceof HandheldMortar) {
                HandheldMortar mortar = (HandheldMortar) tool.getItem();
                HandheldMortarWork.Batch<?,ItemStack> batch = mortar.work.active(p);
                if (batch != null && batch.cancelled) return null;
                ManualRecipe recipe = batch != null ? batch.recipe : mortar.work.recipe(p.world, input);
                if (recipe == null) return null;
                return grinding(input, mortar.output(recipe), recipe, batch == null ? 0 : batch.stage,
                        batch == null ? 0 : batch.progress);
            }
            if (tool.getItem() instanceof HandSpindle) {
                HandSpindle spindle = (HandSpindle) tool.getItem();
                ManualRecipe recipe = spindle.spinning(p.world, input);
                if (recipe == null || input.getCount() < recipe.required) return null;
                int elapsed = p.getActiveItemStack() == tool ? p.getItemInUseMaxCount() : 0;
                return new WorkHud<>(copy(input, recipe.required), spindle.output(recipe), "spin",
                        elapsed, Math.round(recipe.work * spindle.durationScale()));
            }
        }
        RayTraceResult ray = HeldWork.trace(p, p.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue());
        if (ray == null || ray.typeOfHit != RayTraceResult.Type.BLOCK) return null;
        BlockPos pos = ray.getBlockPos();
        if (!p.world.isBlockLoaded(pos)) return null;
        Object block = p.world.getTileEntity(pos);
        if (block instanceof ManualStationEntity && p.world.getBlockState(pos).getBlock() instanceof ManualStation) {
            ManualInventory<ItemStack> slots = ((ManualStationEntity) block).slots;
            if (!slots.output.isEmpty()) return collect(slots.output);
            String station = ((ManualStation) p.world.getBlockState(pos).getBlock()).name();
            ManualRecipe recipe = slots.readyRecipe(station);
            if (recipe == null || slots.cancelled) return null;
            ItemStack result = slots.result(recipe, recipe.yieldCount);
            if (station.equals("mortar_and_pestle")) return grinding(slots.input, result, recipe, -1, slots.progress);
            String action = station.equals("pottery_wheel") ? "wheel" : station.equals("brick_mold") ? "press" : "quern";
            return new WorkHud<>(copy(slots.input, recipe.required), result, action, slots.progress, recipe.work);
        }
        if (block instanceof HeatStationEntity && p.world.getBlockState(pos).getBlock() instanceof HeatStation
                && HeatStation.kind(p.world.getBlockState(pos)) == HeatInventory.Station.STONE_ANVIL) {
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
