package com.nstut.firstworks.mixin;

import com.nstut.firstworks.TongsItem;
import net.minecraft.inventory.container.GrindstoneContainer;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Forge 1.16 lacks GrindstoneEvent and checks only the first tool for repairability. */
@Mixin(value = GrindstoneContainer.class, remap = false)
abstract class TongsGrindstone {
    @Inject(method = {"createResult", "func_217010_e"}, at = @At("HEAD"), cancellable = true, require = 1)
    private void firstworks$protectPayload(CallbackInfo callback) {
        GrindstoneContainer menu = (GrindstoneContainer) (Object) this;
        if (!TongsItem.loadedPair(menu.getSlot(0).getItem(), menu.getSlot(1).getItem())) return;
        menu.getSlot(2).set(ItemStack.EMPTY);
        menu.broadcastChanges();
        callback.cancel();
    }
}
