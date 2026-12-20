package com.nstut.firstworks;

import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.fml.common.registry.GameRegistry;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyBarrelTest {
    private static Item plant;
    private static Item retted;

    @BeforeClass public static void bootstrap() {
        Bootstrap.register();
        GameRegistry.registerTileEntity(WorkshopBarrelEntity.class, new ResourceLocation("firstworks", "barrel"));
        plant = new Item().setRegistryName("firstworks", "plant_fibre");
        retted = new Item().setRegistryName("firstworks", "retted_fibre");
        ForgeRegistries.ITEMS.register(plant);
        ForgeRegistries.ITEMS.register(retted);
    }

    @Test public void reloadBeforeAndAfterRettingPreservesStacksAndWater() {
        WorkshopBarrelEntity barrel = new WorkshopBarrelEntity();
        ItemStack stack = new ItemStack(plant, 9);
        stack.setStackDisplayName("fibre sample");
        for (int i = 0; i < 9; i++) assertTrue(barrel.slots.insert(stack, false));
        assertTrue(stack.isEmpty());
        assertTrue(barrel.slots.process.fill(1000));
        for (int i = 0; i < 1199; i++) barrel.slots.tick(true);
        WorkshopBarrelEntity restored = reload(barrel);
        assertEquals(1199, restored.slots.process.progress);
        assertTrue(restored.slots.tick(true));
        WorkshopBarrelEntity done = reload(restored);
        assertEquals(1, done.slots.input.getCount());
        assertEquals("fibre sample", done.slots.input.getDisplayName());
        assertSame(retted, done.slots.output.getItem());
        assertEquals(8, done.slots.output.getCount());
        assertEquals(500, done.slots.process.water);
        assertEquals(0, done.slots.process.progress);
    }

    @Test public void tanninOutputAndInputSurviveReloadWithoutCoalescing() {
        WorkshopBarrelEntity barrel = new WorkshopBarrelEntity();
        barrel.slots.process.restoreTannin(750, 2000);
        WorkshopBarrelEntity restored = reload(barrel);
        assertEquals(750, restored.slots.process.tannin);
        assertEquals(2000, restored.slots.process.brewed);
        assertEquals(1250, restored.slots.process.freeSpace());
        assertTrue(restored.slots.process.drainTannin(1000));
        assertEquals(750, restored.slots.process.tannin);
        assertEquals(1000, restored.slots.process.brewed);
    }

    @org.junit.Rule public org.junit.rules.TemporaryFolder config = new org.junit.rules.TemporaryFolder();

    @Test public void openFluidRecipeResumesWithBothOutputKinds() throws Exception {
        String file = "gametest_extended_barrel_processing.json";
        java.nio.file.Files.copy(java.nio.file.Paths.get("../forge-1.20.1/src/test/resources/data/firstworks/recipes", file),
                config.getRoot().toPath().resolve(file));
        LegacyProcesses saved = LegacyProcesses.active;
        try {
            LegacyProcesses.active = new LegacyProcesses(config.getRoot());
            WorkshopBarrelEntity barrel = new WorkshopBarrelEntity();
            barrel.slots.input = new ItemStack(net.minecraft.init.Items.FLINT, 2);
            assertEquals(550, barrel.slots.process.transfer(false, "minecraft:lava", true, 550, true));
            barrel.slots.tick(false);
            WorkshopBarrelEntity restored = reload(barrel);
            assertEquals(1, restored.slots.process.progress);
            assertTrue(restored.slots.tick(false));
            WorkshopBarrelEntity done = reload(restored);
            assertEquals("minecraft:lava", done.slots.process.fluid(false));
            assertEquals(50, done.slots.process.amount(false));
            assertEquals("minecraft:water", done.slots.process.fluid(true));
            assertEquals(250, done.slots.process.amount(true));
            assertEquals("Pack result", done.slots.output.getDisplayName());
            assertEquals(2, done.slots.output.getCount());
        } finally {
            LegacyProcesses.active = saved;
        }
    }

    private static WorkshopBarrelEntity reload(WorkshopBarrelEntity entity) {
        WorkshopBarrelEntity restored = new WorkshopBarrelEntity();
        restored.readFromNBT(entity.writeToNBT(new NBTTagCompound()));
        return restored;
    }
}
