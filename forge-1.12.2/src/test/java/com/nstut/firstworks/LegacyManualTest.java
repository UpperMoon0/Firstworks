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
        GameRegistry.registerTileEntity(HeatStationEntity.class, new ResourceLocation("firstworks", "thermal_station"));
        GameRegistry.registerTileEntity(SmokerEntity.class, new ResourceLocation("firstworks", "smoker"));
        GameRegistry.registerTileEntity(CampfireEntity.class, new ResourceLocation("firstworks", "campfire"));
        GameRegistry.registerTileEntity(BasketEntity.class, new ResourceLocation("firstworks", "basket"));
        GameRegistry.registerTileEntity(WeavingLoomEntity.class, new ResourceLocation("firstworks", "loom"));
        GameRegistry.registerTileEntity(ManualStationEntity.class, new ResourceLocation("firstworks", "manual_station"));
    }

    @Test public void mergingStripsTemperatureButKeepsPendingTreatmentsDistinct() {
        ItemStack a = new ItemStack(Items.IRON_INGOT);
        HotItems.heat(a, 900, 10);
        a.getTagCompound().setString("FirstworksMedium", "water");
        a.getTagCompound().setString("FirstworksTreatment", "example:first");
        ItemStack b = a.copy();
        b.getTagCompound().setString("FirstworksTreatment", "example:second");
        HotItems.prepareMerge(a, false);
        HotItems.prepareMerge(b, false);
        assertFalse(HotItems.hasHeat(a));
        assertFalse(ItemStack.areItemStackTagsEqual(a, b));
        assertFalse(ItemStack.areItemStackTagsEqual(b, a));
        b.getTagCompound().setBoolean("FirstworksFinished", true);
        HotItems.prepareMerge(b, true);
        assertFalse(Treatments.keepForMerge(b, true));
        assertTrue(Treatments.keepForMerge(a, true));
    }

    @Test public void masonryRespectsVanillaBrickSmeltingSwitch() {
        java.util.Map<ItemStack, ItemStack> recipes = new java.util.HashMap<>(
                net.minecraft.item.crafting.FurnaceRecipes.instance().getSmeltingList());
        java.util.Properties options = new java.util.Properties();
        options.setProperty("enableMasonryProgression", "false");
        LegacyCooking.applyMasonry(new PortSettings(options), recipes);
        assertTrue(recipes.entrySet().stream().anyMatch(entry -> entry.getKey().getItem() == Items.CLAY_BALL
                && entry.getValue().getItem() == Items.BRICK));
        int original = recipes.size();
        LegacyCooking.applyMasonry(new PortSettings(new java.util.Properties()), recipes);
        assertEquals(original - 1, recipes.size());
        assertFalse(recipes.entrySet().stream().anyMatch(entry -> entry.getKey().getItem() == Items.CLAY_BALL
                && entry.getValue().getItem() == Items.BRICK));
    }

    @Test public void wheelRoundTripKeepsCatalystCountNameAndInputSeparate() {
        ManualStationEntity original = new ManualStationEntity();
        original.slots.input = new ItemStack(Items.EMERALD);
        original.slots.catalyst = new ItemStack(Items.STICK, 3);
        original.slots.catalyst.setStackDisplayName("tool");
        ManualStationEntity after = new ManualStationEntity();
        after.readFromNBT(original.writeToNBT(new NBTTagCompound()));
        assertSame(Items.EMERALD, after.slots.input.getItem());
        assertSame(Items.STICK, after.slots.catalyst.getItem());
        assertEquals(3, after.slots.catalyst.getCount());
        assertEquals("tool", after.slots.catalyst.getDisplayName());
        assertTrue(after.slots.output.isEmpty());
    }

    @Test public void savedStrikesCannotMoveToAnotherRecipeOrChangedSequence() {
        HeatStationEntity station = new HeatStationEntity();
        ManualRecipe plan = new ManualRecipe("stone_anvil", "minecraft:iron_ingot", 2, "minecraft:brick", 1, 0, 2);
        plan.recipeId = "pack:work";
        plan.actions = new String[]{"draw", "bend"};
        ItemStack stack = new ItemStack(Items.IRON_INGOT, 2);
        station.slots.remember(stack, plan, 1);
        ItemStack saved = new ItemStack(stack.writeToNBT(new NBTTagCompound()));
        assertTrue(station.slots.matchesProgress(saved, plan));
        plan.recipeId = "pack:other";
        assertFalse(station.slots.matchesProgress(saved, plan));
        plan.recipeId = "pack:work";
        plan.actions[1] = "flatten";
        assertFalse(station.slots.matchesProgress(saved, plan));
        plan.actions[1] = "bend";
        saved.shrink(1);
        assertFalse(station.slots.matchesProgress(saved, plan));
    }

    @Test public void carriedHeatKeepsSourceClockAcrossSaveAndDimensionChange() {
        ItemStack sample = new ItemStack(Items.IRON_INGOT);
        sample.setStackDisplayName("marker");
        HotItems.heat(sample, 500, 100, 1100, 120);
        HotItems.carried(sample, 100, "0", -.5, false);
        HotItems.carried(sample, 110, "0", -.5, true);
        ItemStack moved = new ItemStack(sample.writeToNBT(new NBTTagCompound()));
        HotItems.carried(moved, 1, "-1", 2, false);
        assertEquals(320, HotItems.heat(moved, 1), .001);
        assertEquals(275, HotItems.heat(moved, 11), .001);
        HotItems.carried(moved, 100, "-1", 2, false);
        assertFalse(HotItems.hasHeat(moved));
        assertEquals("marker", moved.getDisplayName());
    }

    @Test public void heatInventoryRoundTripRetainsWorkFuelAndTemperature() {
        HeatStationEntity original = new HeatStationEntity();
        original.slots.input = new ItemStack(Items.IRON_INGOT);
        original.slots.input.setStackDisplayName("sample");
        original.slots.input.getTagCompound().setInteger("FirstworksWorked", 2);
        // Vanilla iron is not heatable by default. Seed an already heated stack from a pack.
        assertEquals(0, original.slots.capacity(original.slots.input));
        HotItems.heat(original.slots.input, 600, 100, 1250, 3600);
        original.slots.fuel = new ItemStack(Items.LAVA_BUCKET);
        assertTrue(original.slots.ignite());
        original.slots.mold = new ItemStack(Items.BRICK);
        original.slots.progress = 23;
        original.slots.activeRecipe = "example:casting";
        original.slots.temperature = 1487.5;
        original.slots.air.amount = 220;
        original.slots.air.fraction = 13;
        original.slots.air.lastPump = 100;
        HeatStationEntity restored = new HeatStationEntity();
        restored.readFromNBT(original.writeToNBT(new NBTTagCompound()));
        assertEquals("sample", restored.slots.input.getDisplayName());
        assertEquals(2, restored.slots.worked(restored.slots.input));
        assertEquals(600 - (1250 - 20) * 100 / 3600.0, restored.slots.heat(restored.slots.input, 200), 0.001);
        assertEquals(20000, restored.slots.burn);
        assertSame(Items.BUCKET, restored.slots.fuel.getItem());
        assertSame(Items.BRICK, restored.slots.mold.getItem());
        assertEquals(23, restored.slots.progress);
        assertEquals("example:casting", restored.slots.activeRecipe);
        assertEquals(1487.5, restored.slots.temperature, 0);
        assertEquals(220, restored.slots.air.amount);
        assertEquals(13, restored.slots.air.fraction);
        assertEquals(100, restored.slots.air.lastPump);
    }

    @Test public void oreRollsTwoToFiveBeforeFortune() {
        CopperOre ore = new CopperOre();
        java.util.Random rng = new java.util.Random(27);
        java.util.Set<Integer> values = new java.util.TreeSet<>();
        for (int n = 0; n < 100; n++) values.add(ore.quantityDropped(rng));
        assertEquals(java.util.Arrays.asList(2, 3, 4, 5), new java.util.ArrayList<>(values));
    }

    @Test public void campfireRetainsFourSlotsAndCoolsWhileExtinguished() {
        CampfireEntity fire = new CampfireEntity();
        ItemStack held = new ItemStack(Items.POTATO, 5);
        for (int i = 0; i < 4; i++) assertTrue(fire.insert(held, false));
        assertFalse(fire.insert(held, false));
        assertEquals(1, held.getCount());
        for (int i = 0; i < 599; i++) assertTrue(fire.advance(3, true).isEmpty());
        fire.advance(3, false);
        CampfireEntity restored = new CampfireEntity();
        restored.readFromNBT(fire.writeToNBT(new NBTTagCompound()));
        assertEquals(597, restored.progress[3]);
        assertTrue(restored.advance(3, true).isEmpty());
        assertTrue(restored.advance(3, true).isEmpty());
        assertSame(Items.BAKED_POTATO, restored.advance(3, true).getItem());
        assertTrue(restored.advance(3, true).isEmpty());
        assertSame(Items.POTATO, restored.slots.get(0).getItem());
    }

    @Test public void campfireReadsIndexedClayAndOptionalMineralRecipes() {
        net.minecraft.item.Item clay = new net.minecraft.item.Item().setRegistryName("firstworks", "unfired_clay_brick");
        net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS.register(clay);
        LegacyCooking recipe = LegacyCooking.campfire(new ItemStack(clay));
        assertEquals(400, recipe.duration);
        assertSame(Items.BRICK, recipe.result().getItem());
        assertNull(LegacyCooking.campfire(new ItemStack(Items.QUARTZ)));
        net.minecraftforge.oredict.OreDictionary.registerOre("firstworksLimeMineral", Items.QUARTZ);
        LegacyCooking mineral = LegacyCooking.campfire(new ItemStack(Items.QUARTZ));
        assertEquals(540, mineral.duration);
        assertEquals(2, mineral.count);
        assertEquals("firstworks:lime", mineral.output);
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

    @Test public void smokerRetainsHeatAndCooksDoughAtDoubleSpeed() {
        net.minecraft.item.Item dough = new net.minecraft.item.Item().setRegistryName("firstworks", "dough");
        net.minecraftforge.fml.common.registry.ForgeRegistries.ITEMS.register(dough);
        SmokerEntity smoker = new SmokerEntity();
        assertFalse(smoker.isItemValidForSlot(0, new ItemStack(Items.IRON_INGOT)));
        smoker.setInventorySlotContents(0, new ItemStack(dough, 2));
        smoker.setInventorySlotContents(1, new ItemStack(Items.COAL));
        for (int i = 0; i < 99; i++) smoker.advance();
        assertTrue(smoker.getStackInSlot(2).isEmpty());
        SmokerEntity restored = new SmokerEntity();
        restored.readFromNBT(smoker.writeToNBT(new NBTTagCompound()));
        assertEquals(800, restored.getField(1));
        assertEquals(99, restored.getField(2));
        restored.advance();
        assertSame(Items.BREAD, restored.getStackInSlot(2).getItem());
        assertEquals(1, restored.getStackInSlot(0).getCount());
        restored.setInventorySlotContents(2, new ItemStack(Items.BREAD, 64));
        for (int i = 0; i < 110; i++) restored.advance();
        assertEquals(1, restored.getStackInSlot(0).getCount());
        assertEquals(64, restored.getStackInSlot(2).getCount());
    }
}
