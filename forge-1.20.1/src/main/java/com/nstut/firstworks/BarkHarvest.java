package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

final class BarkHarvest {
    private static final Map<ServerLevel, Map<BlockPos, String>> pending = new WeakHashMap<>();

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, BarkHarvest::strip);
        MinecraftForge.EVENT_BUS.addListener(BarkHarvest::finish);
    }

    private static void strip(BlockEvent.BlockToolModificationEvent event) {
        if (!PortSettings.active.enableBarkDrops) return;
        if (event.isSimulated() || event.getToolAction() != ToolActions.AXE_STRIP) return;
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        String key = ForgeRegistries.BLOCKS.getKey(event.getState().getBlock()).toString();
        if (!WoodFamily.canStrip(key)) return;
        pending.computeIfAbsent(level, ignored -> new HashMap<>()).put(event.getPos().immutable(), key);
    }

    // The tool event precedes mutation. Only pay for a confirmed change, once per position.
    private static void finish(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.level;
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
