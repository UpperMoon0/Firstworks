package com.nstut.firstworks.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.ITooltip;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

final class JadeVisual {
    static final ResourceLocation STORAGE = com.nstut.firstworks.Firstworks.id("storage_meter");
    static final int HEAT = 0xffaa4922;
    static final int FLUID = 0xff256984;
    static final int WORK = 0xff39725a;

    private JadeVisual() {}

    // Send only the icon ID and count. Never copy arbitrary stack components into Jade data.
    static void put(CompoundTag data, String role, ItemStack stack) {
        if (stack.isEmpty()) return;
        data.putString("FWIcon" + role, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        data.putInt("FWCount" + role, stack.getCount());
    }

    private static ItemStack stack(String key) {
        var id = ResourceLocation.tryParse(key);
        return id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.get(id).getDefaultInstance();
    }

    static void fire(ITooltip tooltip, Component label) {
        var helper = IElementHelper.get();
        tooltip.add(helper.sprite(ResourceLocation.withDefaultNamespace("container/furnace/lit_progress"), 10, 10));
        tooltip.append(helper.spacer(3, 0));
        tooltip.append(label);
    }

    static void row(ITooltip tooltip, String id, Component label) {
        ItemStack icon = stack(id);
        if (icon.isEmpty()) {
            tooltip.add(label);
            return;
        }
        var helper = IElementHelper.get();
        tooltip.add(helper.smallItem(icon));
        tooltip.append(helper.spacer(3, 0));
        tooltip.append(label);
    }

    static void ready(ITooltip tooltip, CompoundTag data) {
        String id = data.getString("FWIconOut");
        var label = Component.translatable("hint.firstworks.collect").withStyle(ChatFormatting.GREEN);
        if (!stack(id).isEmpty()) label = Component.literal(data.getInt("FWCountOut") + "× ")
                .append(stack(id).getHoverName()).append(" · ").append(label);
        row(tooltip, id, label);
    }

    static void recipe(ITooltip tooltip, CompoundTag data) {
        var input = stack(data.getString("FWIconIn"));
        var result = stack(data.getString("FWIconResult"));
        if (input.isEmpty() || result.isEmpty()) return;
        var helper = IElementHelper.get();
        tooltip.add(helper.smallItem(input));
        tooltip.append(Component.literal(" ×" + data.getInt("FWCountIn") + "  →  "));
        tooltip.append(helper.smallItem(result));
        tooltip.append(Component.literal(" ×" + data.getInt("FWCountResult") + " ")
                .append(result.getHoverName()).withStyle(ChatFormatting.GOLD));
    }

    static void meter(ITooltip tooltip, double value, double max, int color, Component label) {
        if (!(max > 0) || !Double.isFinite(value / max)) {
            tooltip.add(label);
            return;
        }
        var helper = IElementHelper.get();
        int width = Math.max(140, net.minecraft.client.Minecraft.getInstance().font.width(label) + 8);
        var bar = helper.progress((float) Math.clamp(value / max, 0, 1), label,
                helper.progressStyle().color(color).textColor(0xffffffff),
                BoxStyle.getTransparent(), false).size(new Vec2(width, 12));
        if (color == FLUID) bar.tag(STORAGE);
        tooltip.add(bar);
    }
}
