package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

final class BarkHarvest {
    private static final Map<ServerLevel, Map<BlockPos, String>> pending = new WeakHashMap<>();

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, BarkHarvest::strip);
        NeoForge.EVENT_BUS.addListener(BarkHarvest::finish);
    }

    private static void strip(BlockEvent.BlockToolModificationEvent event) {
        if (event.isSimulated() || event.getItemAbility() != ItemAbilities.AXE_STRIP) return;
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        String key = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock()).toString();
        String path = key.substring(key.indexOf(':') + 1);
        if (path.startsWith("stripped_") || !(path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_stem") || path.endsWith("_hyphae") || path.equals("bamboo_block"))) return;
        pending.computeIfAbsent(level, ignored -> new HashMap<>()).put(event.getPos().immutable(), key);
    }

    // The tool event precedes mutation. Only pay for a confirmed change, once per position.
    private static void finish(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        Map<BlockPos, String> actions = pending.remove(level);
        if (actions == null) return;
        actions.forEach((pos, original) -> {
            if (!level.hasChunkAt(pos)) return;
            String current = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).toString();
            int split = original.indexOf(':') + 1;
            String namespace = original.substring(0, split);
            String path = original.substring(split);
            if (!current.equals(namespace + "stripped_" + path)) return;
            String wood = (namespace.equals("minecraft:") ? "" : namespace) + path.substring(0, path.lastIndexOf('_'));
            ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
            bark.setCount(1 + level.getRandom().nextInt(3));
            CustomData.update(DataComponents.CUSTOM_DATA, bark, tag -> tag.putString("FirstworksWood", wood));
            Block.popResource(level, pos, bark);
        });
    }
}
