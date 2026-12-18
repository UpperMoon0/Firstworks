package com.nstut.firstworks;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyManualTest {
    @BeforeClass public static void bootstrap() {
        Bootstrap.register();
        GameRegistry.registerTileEntity(BasketEntity.class, new ResourceLocation("firstworks", "basket"));
        GameRegistry.registerTileEntity(WeavingLoomEntity.class, new ResourceLocation("firstworks", "loom"));
        GameRegistry.registerTileEntity(ManualStationEntity.class, new ResourceLocation("firstworks", "manual_station"));
    }

    @Test public void mortarRestoresProgressAndUsesLegacyMetadata() {
        ManualStationEntity mortar = new ManualStationEntity();
        assertEquals("minecraft:coal", mortar.slots.id(new ItemStack(Items.COAL, 1, 0)));
        assertEquals("minecraft:charcoal", mortar.slots.id(new ItemStack(Items.COAL, 1, 1)));
        ItemStack bone = new ItemStack(Items.BONE);
        bone.setStackDisplayName("sample");
        assertTrue(use(mortar, bone, ManualInventory.Action.NONE, 0));
        assertTrue(bone.isEmpty());
        assertTrue(use(mortar, ItemStack.EMPTY, ManualInventory.Action.CRUSH, 1));
        assertTrue(use(mortar, ItemStack.EMPTY, ManualInventory.Action.CRUSH, 5));
        ManualStationEntity restored = new ManualStationEntity();
        restored.readFromNBT(mortar.writeToNBT(new NBTTagCompound()));
        assertEquals(2, restored.slots.progress);
        assertEquals("sample", restored.slots.input.getDisplayName());
        for (int i = 0; i < 32; i++) assertTrue(use(restored, ItemStack.EMPTY, ManualInventory.Action.GRIND, 6 + i));
        assertTrue(restored.slots.input.isEmpty());
        assertSame(Items.DYE, restored.slots.output.getItem());
        assertEquals(15, restored.slots.output.getMetadata());
        assertEquals(3, restored.slots.output.getCount());
    }

    private boolean use(ManualStationEntity mortar, ItemStack held, ManualInventory.Action action, long time) {
        return mortar.slots.interact("mortar_and_pestle", held, false, false, action, time, stack -> fail());
    }

    @Test public void partialLoomCrossingRetainsFractionAndStackAfterReload() {
        WeavingLoomEntity loom = new WeavingLoomEntity();
        assertTrue(loom.slots.insert(new ItemStack(Items.STRING, 7), false));
        java.util.UUID player = java.util.UUID.randomUUID();
        assertTrue(loom.slots.guide(player, 1, .3, .55, .28));
        assertTrue(loom.slots.guide(player, 2, .7, .55, .28));
        WeavingLoomEntity restored = new WeavingLoomEntity();
        restored.readFromNBT(loom.writeToNBT(new NBTTagCompound()));
        assertEquals(.125F, restored.slots.shuttle, 0);
        assertEquals(7, restored.slots.input.getCount());
        assertTrue(restored.slots.started);
        assertFalse(restored.slots.guide(player, 3, .7, .55, .28));
    }

    @Test public void basketRestoresLastSlotAndCustomStackName() {
        BasketEntity basket = new BasketEntity();
        assertEquals(9, basket.getSizeInventory());
        assertTrue(basket.isEmpty());
        basket.setInventorySlotContents(8, new ItemStack(Items.STICK, 45).setStackDisplayName("sample"));
        BasketEntity restored = new BasketEntity();
        restored.readFromNBT(basket.writeToNBT(new NBTTagCompound()));
        assertEquals(45, restored.getStackInSlot(8).getCount());
        assertEquals("sample", restored.getStackInSlot(8).getDisplayName());
        assertFalse(restored.isEmpty());
    }
}
