package com.nstut.firstworks.compat.jei;

import com.nstut.firstworks.RecipeSymbol;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

final class RecipeMetric {
    private RecipeMetric() {}

    static void draw(GuiGraphics graphics, RecipeSymbol symbol, Component label, int width, int y) {
        var font = Minecraft.getInstance().font;
        symbol.draw(graphics::fill, 4, y);
        float scale = Math.min(1f, (width - 21f) / Math.max(1, font.width(label)));
        graphics.pose().pushPose();
        graphics.pose().translate(17, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, label, 0, 0, 0xff383838, false);
        graphics.pose().popPose();
    }
}
