package com.nstut.firstworks;

import net.minecraft.world.item.ItemStack;

final class ScriptHooks {
    static boolean fire(Object owner, String action, boolean start, String id, ItemStack input, ItemStack result, ItemStack catalyst) {
        if (id == null || !net.minecraftforge.fml.ModList.get().isLoaded("kubejs")) return false;
        return WorkshopScriptEvent.send(owner, action, start, id, input, result, catalyst);
    }
}
