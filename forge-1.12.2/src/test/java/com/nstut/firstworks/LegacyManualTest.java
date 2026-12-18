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
}
