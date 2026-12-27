package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ToolType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

final class BarkHarvest {
    private static final Map<ServerWorld, Map<BlockPos, String>> pending = new WeakHashMap<>();

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, BarkHarvest::strip);
        MinecraftForge.EVENT_BUS.addListener(BarkHarvest::finish);
    }

    private static void strip(BlockEvent.BlockToolInteractEvent event) {
        if (!PortSettings.active.enableBarkDrops) return;
        if (event.getToolType() != ToolType.AXE) return;
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.getWorld();
        String key = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock()).toString();
        if (!WoodFamily.canStrip(key)) return;
        pending.computeIfAbsent(level, ignored -> new HashMap<>()).put(event.getPos().immutable(), key);
    }

    // The tool event precedes mutation. Only pay for a confirmed change, once per position.
    private static void finish(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.world;
        Map<BlockPos, String> actions = pending.remove(level);
        if (actions == null) return;
        actions.forEach((pos, original) -> {
            if (!level.hasChunkAt(pos)) return;
            String current = ForgeRegistries.BLOCKS.getKey(level.getBlockState(pos).getBlock()).toString();
            String wood = WoodFamily.bark(original, current);
            if (wood == null) return;
            if (!PortSettings.active.enableBarkDrops) return;
            ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
            bark.setCount(1 + level.getRandom().nextInt(3));
            bark.getOrCreateTag().putString("FirstworksWood", wood);
            Block.popResource(level, pos, bark);
        });
    }
}
