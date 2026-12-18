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
        if (event.getToolType() != ToolType.AXE) return;
        if (!(event.getWorld() instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.getWorld();
        String key = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock()).toString();
        String path = key.substring(key.indexOf(':') + 1);
        if (path.startsWith("stripped_") || !(path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_stem") || path.endsWith("_hyphae") || path.equals("bamboo_block"))) return;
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
            int split = original.indexOf(':') + 1;
            String namespace = original.substring(0, split);
            String path = original.substring(split);
            if (!current.equals(namespace + "stripped_" + path)) return;
            String wood = (namespace.equals("minecraft:") ? "" : namespace) + path.substring(0, path.lastIndexOf('_'));
            ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
            bark.setCount(1 + level.getRandom().nextInt(3));
            bark.getOrCreateTag().putString("FirstworksWood", wood);
            Block.popResource(level, pos, bark);
        });
    }
}
