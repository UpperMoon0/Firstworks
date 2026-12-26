package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

@Mod.EventBusSubscriber(modid = "firstworks", value = Side.CLIENT)
public final class WorkOverlay {
    @SubscribeEvent public static void render(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event) {
        if (event.getType() != net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) return;
        WorkHud<ItemStack> view = WorkPacket.current();
        Minecraft mc = Minecraft.getMinecraft();
        if (view == null || mc.player == null || mc.currentScreen != null || mc.gameSettings.hideGUI) return;
        if (view.action.equals("hot") && HotItems.protectedByEquipment(mc.player)) {
            WorkPacket.dismissHeat();
            return;
        }
        if (!PortSettings.active.workHud) {
            if (view.heatWarning()) {
                mc.ingameGUI.setOverlayMessage(net.minecraft.client.resources.I18n.format(view.action.equals("tongs_full")
                        ? "hint.firstworks.tongs.full" : "hint.firstworks.heat_protection"), false);
                WorkPacket.dismissHeat();
            }
            return;
        }
        net.minecraft.client.gui.ScaledResolution res = event.getResolution();
        view.draw(new WorkHud.Canvas<ItemStack>() {
            public void fill(int a, int b, int c, int d, int color) { net.minecraft.client.gui.Gui.drawRect(a, b, c, d, color); }
            public void icon(ItemStack stack, int x, int y) {
                if (stack.isEmpty()) return;
                mc.getRenderItem().renderItemAndEffectIntoGUI(stack, x, y);
                if (stack.getCount() > 1) {
                    String count = String.valueOf(stack.getCount());
                    text(count, x + 17 - width(count), y + 10, 0xffffffff);
                }
            }
            public void text(String s, int x, int y, int color) { mc.fontRenderer.drawStringWithShadow(s, x, y, color); }
            public int width(String s) { return mc.fontRenderer.getStringWidth(s); }
            public String translate(String key) { return net.minecraft.client.resources.I18n.format(key); }
        }, res.getScaledWidth(), res.getScaledHeight(),
                net.minecraft.client.settings.GameSettings.getKeyDisplayString(mc.gameSettings.keyBindUseItem.getKeyCode()),
                mc.gameSettings.keyBindUseItem.getKeyCode() == -99, mc.gameSettings.keyBindUseItem.isKeyDown());
    }
}
