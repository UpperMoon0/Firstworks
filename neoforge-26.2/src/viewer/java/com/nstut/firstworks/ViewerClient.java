package com.nstut.firstworks;

import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class ViewerClient {
    static RenderTarget target(Minecraft client) {
        return client.gameRenderer.mainRenderTarget();
    }

    static void prompt(Minecraft client, String text) {
        client.player.sendOverlayMessage(Component.literal(text));
    }
}
