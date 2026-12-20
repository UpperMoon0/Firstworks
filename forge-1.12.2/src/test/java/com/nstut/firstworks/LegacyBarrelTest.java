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
            net.minecraft.nbt.NBTTagCompound data = new net.minecraft.nbt.NBTTagCompound();
            data.setInteger("Batch", 7);
            assertEquals(550, barrel.slots.process.transfer(false, "minecraft:lava", true, 550, true, data));
            barrel.slots.tick(false);
            WorkshopBarrelEntity restored = reload(barrel);
            assertEquals(1, restored.slots.process.progress);
            assertTrue(restored.slots.tick(false));
            WorkshopBarrelEntity done = reload(restored);
            assertEquals("minecraft:lava", done.slots.process.fluid(false));
            assertEquals(50, done.slots.process.amount(false));
            assertEquals(data, done.slots.process.inputData);
            assertNotSame(data, done.slots.process.inputData);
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

    @Test public void namedAnvilRecipeChecksStackBeforeHeating() throws Exception {
        String name = "gametest_extended_named_anvil.json";
        java.nio.file.Files.copy(java.nio.file.Paths.get("../forge-1.20.1/src/test/resources/data/firstworks/recipes", name),
                config.getRoot().toPath().resolve(name));
        LegacyProcesses recipes = new LegacyProcesses(config.getRoot());
        ItemStack input = new ItemStack(net.minecraft.init.Items.EMERALD, 3);
        assertEquals(0, recipes.batchLimit(input));
        assertEquals(0, recipes.capacity(input));
        input.setStackDisplayName("Named input");
        assertEquals(3, recipes.batchLimit(input));
        assertEquals(777, recipes.capacity(input));
    }

    @Test public void configuredFluidTagIncludesOptionalIds() throws Exception {
        java.io.File folder = config.newFolder("processing");
        java.nio.file.Files.write(config.getRoot().toPath().resolve("fluid_tags.json"),
                "{'pack:hot':['minecraft:lava','optional:molten']}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String file = "gametest_extended_barrel_processing.json";
        String json = new String(java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(
                "../forge-1.20.1/src/test/resources/data/firstworks/recipes", file)), java.nio.charset.StandardCharsets.UTF_8);
        java.nio.file.Files.write(folder.toPath().resolve(file), json.replace("#minecraft:lava", "#pack:hot")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        LegacyProcesses saved = LegacyProcesses.active;
        try {
            LegacyProcesses.active = new LegacyProcesses(folder);
            WorkshopBarrelEntity barrel = new WorkshopBarrelEntity();
            barrel.slots.input = new ItemStack(net.minecraft.init.Items.FLINT, 2);
            barrel.slots.process.transfer(false, "minecraft:lava", true, 500, true);
            barrel.slots.tick(false);
            assertEquals(1, barrel.slots.process.progress);
        } finally {
            LegacyProcesses.active = saved;
        }
    }
}
