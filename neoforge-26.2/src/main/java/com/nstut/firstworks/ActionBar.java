package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class ActionBar {
    private ActionBar() {}

    static void show(Minecraft client, Component text, boolean animate) {
        client.gui.hud.setOverlayMessage(text, animate);
    }
}
