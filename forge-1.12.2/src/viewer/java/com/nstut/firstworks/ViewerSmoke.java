package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public final class ViewerSmoke {
    static volatile boolean verified;
    private static boolean started;
    private static int ticks, joined;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getMinecraft();
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && ++joined > 40) {
            for (String name : Progression.REPLACE.keySet()) {
                net.minecraft.item.crafting.IRecipe route = net.minecraft.item.crafting.CraftingManager.getRecipe(
                        new net.minecraft.util.ResourceLocation("minecraft", name));
                if (route == null) throw new IllegalStateException("Missing progression recipe " + name);
            }
            for (String name : Progression.REMOVE) {
                net.minecraft.item.crafting.IRecipe route = net.minecraft.item.crafting.CraftingManager.getRecipe(
                        new net.minecraft.util.ResourceLocation("minecraft", name));
                if (!(route instanceof WorkshopRecipe.DisabledRoute) || route.canFit(3, 3))
                    throw new IllegalStateException("Unexpected active recipe " + name);
            }
            try {
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"), "PASS".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.shutdown();
        } else if (!started && client.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu && ticks > 120) {
            started = true;
            String name = "Firstworks-" + System.currentTimeMillis();
            client.launchIntegratedServer(name, name, new net.minecraft.world.WorldSettings(101L,
                    net.minecraft.world.GameType.CREATIVE, false, false, net.minecraft.world.WorldType.FLAT));
        }
    }
}
