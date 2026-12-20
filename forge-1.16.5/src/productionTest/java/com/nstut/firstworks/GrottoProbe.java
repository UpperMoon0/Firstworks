package com.nstut.firstworks;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.server.FMLServerStartedEvent;

/** Separate probe mod for a disposable, installed Forge server. */
@Mod("firstworksgrottotest")
public final class GrottoProbe {
    public GrottoProbe() {
        MinecraftForge.EVENT_BUS.addListener(this::start);
    }

    private void start(FMLServerStartedEvent event) {
        if (!event.getServer().isDedicatedServer()) throw new AssertionError("Expected dedicated server");
        net.minecraft.world.server.ServerWorld level = event.getServer().overworld();
        net.minecraftforge.common.util.FakePlayer player = FakePlayerFactory.getMinecraft(level);
        WoodProbe.checkWood(level, player.inventoryMenu, "cherry",
                "cherryblossomgrotto:cherry_blossom_planks", "cherryblossomgrotto:cherry_blossom_slab");
        for (int i = 0; i < 20; i++) {
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.START, player));
            MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        }
        System.out.println("FIRSTWORKS_GROTTO_PRODUCTION_PASS");
    }
}
