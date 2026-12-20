package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class ViewerSmoke {
    private static TitleScreen title;
    private static boolean started;
    private static int ticks;
    static volatile boolean verified;

    @SubscribeEvent public static void opening(ScreenEvent.Opening event) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen) Minecraft.getInstance().stop();
        if (event.getNewScreen() != null) System.out.println("Firstworks viewer screen " + event.getNewScreen().getClass().getName());
        if (event.getNewScreen() instanceof TitleScreen menu) title = menu;
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getInstance();
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && client.player.tickCount > 40) {
            try {
                net.minecraft.world.item.ItemStack ingot = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                HotItems.heat(ingot, 560, client.level.getGameTime(), 1100, 3600);
                boolean readable = ingot.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(client.level), client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
                        .stream().map(entry -> entry.getString())
                        .anyMatch(text -> text.contains("560") && text.contains("Workable") && text.contains("~10s"));
                if (!readable) throw new AssertionError("Missing translated heat window");
                System.out.println("FIRSTWORKS_HEAT_TOOLTIP_PASS");
                if (Boolean.getBoolean("firstworks.testWood") || Boolean.getBoolean("firstworks.testConfiguredWood")) {
                    String namespace = Boolean.getBoolean("firstworks.testConfiguredWood") ? "packtest:" : "kubejs:";
                    for (String path : new String[]{"blockstates/smoked_oak_loom", "models/block/smoked_oak_loom_8",
                            "models/block/smoked_oak_barrel_sealed", "models/item/smoked_oak_barrel", "items/smoked_oak_loom"}) {
                        var resource = net.minecraft.resources.Identifier.parse(namespace + path + ".json");
                        if (client.getResourceManager().getResource(resource).isEmpty())
                            throw new AssertionError("Missing scripted wood asset " + path);
                    }
                    System.out.println("FIRSTWORKS_WOOD_ASSETS_PASS");
                }
                java.nio.file.Files.writeString(java.nio.file.Path.of("viewer.result"), "PASS");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.stop();
        } else if (!started && title != null && ticks > 120) {
            started = true;
            var settings = new LevelSettings("Firstworks JEI test", GameType.CREATIVE,
                    LevelSettings.DifficultySettings.DEFAULT, true, WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel("Firstworks-" + System.currentTimeMillis(), settings,
                    new WorldOptions(101L, false, false), WorldPresets::createNormalWorldDimensions, title);
        }
    }
}
