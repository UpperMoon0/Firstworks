package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class WorkOverlay {
    @SubscribeEvent public static void render(net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Post event) {
        WorkHud<ItemStack> view = WorkPacket.current();
        Minecraft mc = Minecraft.getInstance();
        if (view == null || mc.player == null || !mc.mouseHandler.isMouseGrabbed() || !event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR)) return;
        if (view.action.equals("hot") && HotItems.protectedByEquipment(mc.player)) {
            WorkPacket.dismissHeat();
            return;
        }
        if (!PortSettings.active.workHud) {
            if (view.heatWarning()) {
                ActionBar.show(mc, net.minecraft.network.chat.Component.translatable(view.action.equals("tongs_full")
                        ? "hint.firstworks.tongs.full" : "hint.firstworks.heat_protection"), false);
                WorkPacket.dismissHeat();
            }
            return;
        }
        var g = event.getGuiGraphics();
        view.draw(new WorkHud.Canvas<ItemStack>() {
            public void fill(int a, int b, int c, int d, int color) { g.fill(a, b, c, d, color); }
            public void icon(ItemStack stack, int x, int y) {
                if (stack.isEmpty()) return;
                g.item(stack, x, y);
                if (stack.getCount() > 1) {
                    String count = String.valueOf(stack.getCount());
                    text(count, x + 17 - width(count), y + 10, 0xffffffff);
                }
            }
            public void text(String s, int x, int y, int color) { g.text(mc.font, s, x, y, color, true); }
            public int width(String s) { return mc.font.width(s); }
            public String translate(String key) { return net.minecraft.client.resources.language.I18n.get(key); }
        }, g.guiWidth(), g.guiHeight(),
                mc.options.keyUse.getTranslatedKeyMessage().getString(),
                mc.options.keyUse.getKey().getName().equals("key.mouse.right"), mc.options.keyUse.isDown());
    }
}
