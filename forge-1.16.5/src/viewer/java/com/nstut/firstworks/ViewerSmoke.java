package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class ViewerSmoke {
    static volatile boolean verified;
    private static boolean started;
    private static int ticks;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getInstance();
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && client.player.tickCount > 40) {
            try {
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"), "PASS".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.stop();
        } else if (!started && client.screen instanceof net.minecraft.client.gui.screen.MainMenuScreen && ticks > 120) {
            started = true;
            String name = "Firstworks-" + System.currentTimeMillis();
            net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("level-seed", "101");
            client.createLevel(name, new net.minecraft.world.WorldSettings(name, net.minecraft.world.GameType.CREATIVE,
                    false, net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.GameRules(),
                    net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT), registries,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(registries, settings));
        }
    }
}
