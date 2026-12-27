package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.api.distmarker.Dist;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class WorkOverlay {
    @SubscribeEvent public static void render(net.minecraftforge.client.event.RenderGameOverlayEvent.Post event) {
        if (event.getType() != net.minecraftforge.client.event.RenderGameOverlayEvent.ElementType.ALL) return;
        WorkHud<ItemStack> view = WorkPacket.current();
        Minecraft mc = Minecraft.getInstance();
        if (view == null || mc.player == null || mc.screen != null || mc.options.hideGui) return;
        if (view.action.equals("hot") && HotItems.protectedByEquipment(mc.player)) {
            WorkPacket.dismissHeat();
            return;
        }
        if (!PortSettings.active.workHud) {
            if (view.heatWarning()) {
                mc.gui.setOverlayMessage(new net.minecraft.util.text.TranslationTextComponent(view.action.equals("tongs_full")
                        ? "hint.firstworks.tongs.full" : "hint.firstworks.heat_protection"), false);
                WorkPacket.dismissHeat();
            }
            return;
        }
        view.draw(new WorkHud.Canvas<ItemStack>() {
            public void fill(int a, int b, int c, int d, int color) { net.minecraft.client.gui.AbstractGui.fill(event.getMatrixStack(), a, b, c, d, color); }
            public void icon(ItemStack stack, int x, int y) {
                if (stack.isEmpty()) return;
                mc.getItemRenderer().renderAndDecorateItem(stack, x, y);
                if (stack.getCount() > 1) {
                    String count = String.valueOf(stack.getCount());
                    text(count, x + 17 - width(count), y + 10, 0xffffffff);
                }
            }
            public void text(String s, int x, int y, int color) { mc.font.drawShadow(event.getMatrixStack(), s, x, y, color); }
            public int width(String s) { return mc.font.width(s); }
            public String translate(String key) { return net.minecraft.client.resources.I18n.get(key); }
        }, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight(),
                mc.options.keyUse.getTranslatedKeyMessage().getString(),
                mc.options.keyUse.getKey().getName().equals("key.mouse.right"), mc.options.keyUse.isDown());
    }
}
