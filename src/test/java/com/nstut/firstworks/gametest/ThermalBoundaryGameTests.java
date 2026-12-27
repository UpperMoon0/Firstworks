package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.compat.jade.WorkshopProgressProvider;
import com.nstut.firstworks.content.workshop.*;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModDataComponents;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import snownee.jade.api.BlockAccessor;

import java.lang.reflect.Proxy;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ThermalBoundaryGameTests {
    private static final BlockPos POS = new BlockPos(3, 1, 3);

    private static BlockAccessor inspecting(WorkshopBlockEntity station, Player player) {
        return (BlockAccessor) Proxy.newProxyInstance(BlockAccessor.class.getClassLoader(),
                new Class<?>[]{BlockAccessor.class}, (proxy, method, args) ->
                        method.getName().equals("getPlayer") ? player : station);
    }

    private static WorkshopBlockEntity burningKiln(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(POS);
        kiln.insertFuel(new ItemStack(Items.COAL), false);
        var billet = new ItemStack(ModItems.CAST_COPPER_BILLET.get());
        ItemHeat.setTemperature(billet, h.getLevel(), 1050, 3600);
        h.assertTrue(kiln.ignite() && kiln.insert(billet, false), "Kiln setup failed");
        return kiln;
    }

    private static void checkStorage(GameTestHelper h, ItemStack extracted, BlockPos source) {
        h.setBlock(POS.east(), Blocks.CHEST);
        ChestBlockEntity chest = h.getBlockEntity(POS.east());
        chest.setItem(0, extracted);
        var stack = chest.getItem(0);
        var heat = stack.get(ModDataComponents.HEAT.get());
        var treatment = stack.get(ModDataComponents.COOLING_TREATMENT.get());
        double rate = CoolingSystem.ambientMultiplier(h.getLevel(), source);
        h.assertTrue(heat != null && heat.medium().equals("firstworks:air") && heat.multiplier() == rate,
                "Immediate storage missed ambient cooling");
        h.assertTrue(treatment != null && treatment.recipe().equals("firstworks:gametest_kiln_air"),
                "Air treatment was not selected at extraction");
        double initial = ItemHeat.celsius(stack, h.getLevel());
        h.runAfterDelay(8, () -> {
            double expected = initial - 8 * ItemHeat.coolingRate(stack);
            h.assertTrue(Math.abs(ItemHeat.celsius(chest.getItem(0), h.getLevel()) - expected) < 0.001,
                    "Stored billet lost the extraction cooling rate");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void kilnManualExtractionSamplesAirBeforeStorage(GameTestHelper h) {
        var kiln = burningKiln(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var before = kiln.getInput().copy();
        kiln.takeStored(player);
        h.assertTrue(ItemStack.matches(kiln.getInput(), before), "Blocked pickup changed the kiln");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        kiln.takeStored(player);
        h.assertTrue(kiln.getInput().isEmpty() && !TongsItem.held(player.getOffhandItem()).isEmpty(), "Pickup failed");
        checkStorage(h, TongsItem.held(player.getOffhandItem()), player.blockPosition());
    }

    @GameTest(template = "empty")
    public static void kilnAutoExtractionSamplesAirBeforeStorage(GameTestHelper h) {
        var kiln = burningKiln(h);
        var handler = kiln.getItemHandler(null);
        var before = kiln.getInput().copy();
        var preview = handler.extractItem(0, 1, true);
        h.assertTrue(ItemStack.matches(kiln.getInput(), before), "Simulation changed the kiln");
        var extracted = handler.extractItem(0, 1, false);
        h.assertTrue(ItemStack.matches(preview, extracted) && kiln.getInput().isEmpty(), "Extraction disagreed with preview");
        checkStorage(h, extracted, kiln.getBlockPos());
    }

    @GameTest(template = "empty")
    public static void jadeRetainsMoldAndFuelAfterOutputPickup(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity furnace = h.getBlockEntity(POS);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var accessor = inspecting(furnace, player);
        var data = new CompoundTag();
        var handler = furnace.getItemHandler(null);
        h.assertTrue(handler.insertItem(1, new ItemStack(ModItems.CASTING_MOLD.get()), false).isEmpty()
                && furnace.insertFuel(new ItemStack(Items.COAL), false), "Failed to load crucible");
        var regs = h.getLevel().registryAccess();
        var saved = furnace.saveWithoutMetadata(regs);
        saved.put("Output", new ItemStack(ModItems.CAST_COPPER_BILLET.get()).save(regs));
        furnace.loadWithComponents(saved, regs);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.contains("FirstworksWorkshopOutput") && furnace.takeOutput(player), "No output to collect");
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.contains("FirstworksWorkshopOutput") && !data.contains("FirstworksWorkshopInput")
                && data.getString("FirstworksWorkshopCatalyst").equals(ModItems.CASTING_MOLD.get().getDescriptionId())
                && data.getInt("FirstworksWorkshopCatalystCount") == 1
                && data.getInt("FWCountFuel") == 1 && data.getLong("FuelSeconds") == 80, "Expected only the mold and fuel");
        furnace.takeStored(player);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.contains("FirstworksWorkshopCatalyst") && !data.contains("FirstworksWorkshopCatalystCount")
                && data.getInt("FWCountFuel") == 1 && data.getLong("FuelSeconds") == 80, "Stale catalyst after removal");
        h.assertTrue(furnace.ignite() && furnace.insertFuel(new ItemStack(Items.STICK), false), "Failed to queue stick");
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getLong("FuelSeconds") == 85 && !data.getBoolean("NeedsIgnition"), "Expected coal plus a stick");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void jadeWarnsForHotCatalystWithColdWorkpiece(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        var star = new ItemStack(Items.NETHER_STAR);
        ItemHeat.setTemperature(star, h.getLevel(), 900, 3600);
        h.assertTrue(anvil.insert(new ItemStack(Items.COPPER_INGOT), false) && anvil.insert(star, false),
                "Catalyst recipe setup failed");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var accessor = inspecting(anvil, player);
        var data = new CompoundTag();
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        anvil.takeStored(player);
        h.assertTrue(anvil.getCatalyst().is(Items.NETHER_STAR) && data.getBoolean("NeedsProtection")
                && !data.getBoolean("Protected"), "Blocked catalyst pickup was advertised as safe");
        h.assertTrue(data.getDouble("ItemTemperature") == 20 && data.getDouble("CollectionTemperature") == 900
                && data.getString("CollectionItem").equals(Items.NETHER_STAR.getDescriptionId()),
                "Jade confused the workpiece and collection temperatures");
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getBoolean("Protected") && !data.getBoolean("NeedsProtection")
                && tongs.getDamageValue() == 0, "Inspecting the hot catalyst ignored or wore tongs");
        anvil.takeStored(player);
        h.assertTrue(TongsItem.held(tongs).is(Items.NETHER_STAR) && tongs.getDamageValue() == 0,
                "Protected retrieval did not return the catalyst");
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.getBoolean("Protected") && !data.getBoolean("NeedsProtection")
                && !data.contains("CollectionItem"), "Jade retained the previous catalyst warning");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void jadeFollowsOutputCatalystThenInput(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        var copper = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(copper, h.getLevel(), 800, 3600);
        h.assertTrue(anvil.insert(copper, false) && anvil.insert(new ItemStack(Items.NETHER_STAR), false),
                "Catalyst recipe setup failed");
        var regs = h.getLevel().registryAccess();
        var saved = anvil.saveWithoutMetadata(regs);
        var output = new ItemStack(Items.GOLD_INGOT);
        ItemHeat.setTemperature(output, h.getLevel(), 700, 3600);
        saved.put("Output", output.save(regs));
        anvil.loadWithComponents(saved, regs);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var accessor = inspecting(anvil, player);
        var data = new CompoundTag();
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getBoolean("NeedsProtection") && data.getDouble("ItemTemperature") == 700,
                "A cold catalyst hid the hot output warning");
        anvil.getItemHandler(null).extractItem(3, 1, false);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.getBoolean("NeedsProtection") && data.getDouble("ItemTemperature") == 800,
                "A hot input incorrectly blocked cold catalyst collection");
        anvil.takeStored(player);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(player.getMainHandItem().is(Items.NETHER_STAR) && data.getBoolean("NeedsProtection"),
                "Jade did not switch to the hot input after catalyst pickup");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void jadeChecksTheInspectingPlayersProtection(GameTestHelper h) {
        var kiln = burningKiln(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var data = new CompoundTag();
        var accessor = inspecting(kiln, player);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getBoolean("NeedsProtection") && !data.getBoolean("Protected"), "Missing heat warning");
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.getBoolean("NeedsProtection") && data.getBoolean("Protected")
                && tongs.getDamageValue() == 0, "Jade ignored or consumed tongs");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.getBoolean("NeedsProtection") && data.getBoolean("Protected"), "Tagged armor ignored");
        var creative = h.makeMockPlayer(GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        WorkshopProgressProvider.INSTANCE.appendServerData(data, inspecting(kiln, creative));
        h.assertTrue(!data.getBoolean("NeedsProtection") && data.getBoolean("Protected"), "Creative player warned");
        h.succeed();
    }

    private static ItemStack quench(GameTestHelper h, ItemStack stack) {
        return CoolingSystem.observe(stack, h.getLevel(), h.absolutePos(POS),
                CoolingProfiles.select(Fluids.WATER.defaultFluidState()));
    }

    @GameTest(template = "empty")
    public static void transformationChecksInheritedLimitAtEntryAndCompletion(GameTestHelper h) {
        var limited = new ItemStack(Items.EMERALD, 2);
        limited.set(DataComponents.MAX_STACK_SIZE, 2);
        ItemHeat.setTemperature(limited, h.getLevel(), 900, 3600);
        var changed = limited.copy();
        changed.set(DataComponents.MAX_STACK_SIZE, 4);
        var valid = changed.copy();
        quench(h, limited);
        quench(h, changed);
        quench(h, valid);
        h.assertTrue(limited.get(ModDataComponents.COOLING_TREATMENT.get()).recipe().isEmpty(),
                "An impossible transformation claimed the batch");
        h.assertTrue(!changed.get(ModDataComponents.COOLING_TREATMENT.get()).recipe().isEmpty(),
                "Valid treatment was not selected");
        changed.set(DataComponents.MAX_STACK_SIZE, 2);
        h.runAtTickTime(5, () -> {
            for (var input : new ItemStack[]{limited, changed}) {
                var result = quench(h, input);
                h.assertTrue(result.is(Items.EMERALD) && result.getCount() == 2 && result.getMaxStackSize() == 2
                        && !result.has(ModDataComponents.THERMAL_MARKER.get()), "Overflow consumed or changed input");
            }
            var result = quench(h, valid);
            h.assertTrue(result.is(Items.GOLD_NUGGET) && result.getCount() == 4 && result.getMaxStackSize() == 4,
                    "Exact fit was rejected");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void explicitResultLimitOverridesInheritedLimit(GameTestHelper h) {
        var input = new ItemStack(Items.LAPIS_LAZULI, 2);
        input.set(DataComponents.MAX_STACK_SIZE, 2);
        ItemHeat.setTemperature(input, h.getLevel(), 900, 3600);
        quench(h, input);
        h.runAtTickTime(5, () -> {
            var result = quench(h, input);
            h.assertTrue(result.is(Items.GOLD_NUGGET) && result.getCount() == 4 && result.getMaxStackSize() == 4,
                    "Explicit result components did not override the input limit");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void jadeDistinguishesResidualHeatFromKilnCapacity(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(POS);
        kiln.insertFuel(new ItemStack(Items.COAL), false);
        h.assertTrue(kiln.ignite(), "Kiln did not ignite");
        var accessor = inspecting(kiln, h.makeMockPlayer(GameType.SURVIVAL));
        var data = new CompoundTag();
        var level = h.getLevel();
        var ingot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(ingot, level, 800, 3600);
        h.assertTrue(kiln.insert(ingot, false), "Kiln rejected copper");
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(!data.getBoolean("KilnCannotHeat"), "Ordinary copper cannot heat");
        kiln.getInput().set(ModDataComponents.BLOCK_REHEATING.get(), true);
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getBoolean("KilnCannotHeat"), "Locked copper received heating advice");

        // Restore a kiln whose treatment already transformed the input into a hot, unheatable item.
        var saved = kiln.saveWithoutMetadata(level.registryAccess());
        var result = new ItemStack(Items.STICK);
        ItemHeat.setTemperature(result, level, 800, 3600);
        saved.put("Input", result.saveOptional(level.registryAccess()));
        kiln.loadWithComponents(saved, level.registryAccess());
        data = new CompoundTag();
        WorkshopProgressProvider.INSTANCE.appendServerData(data, accessor);
        h.assertTrue(data.getBoolean("KilnCannotHeat") && !data.getBoolean("ReheatingBlocked")
                && data.getBoolean("Heatable") && data.getDouble("ItemTemperature") == 800
                && data.getInt("BurnTicks") > 0, "Retained heat was mistaken for kiln capacity");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void burningKilnCompletesOverdueTreatmentBeforeHeating(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(POS);
        kiln.insertFuel(new ItemStack(Items.COAL), false);
        h.assertTrue(kiln.ignite(), "Kiln did not ignite");
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, h.getLevel(), 900, 3600);
        quench(h, hot);
        h.runAtTickTime(5, () -> {
            h.assertTrue(ItemHeat.celsius(hot, h.getLevel()) < 899 && kiln.insert(hot, false), "Expected overdue input");
        });
        h.runAtTickTime(10, () -> {
            var input = kiln.getInput();
            h.assertTrue(CoolingTreatmentState.blocksReheating(input)
                    && input.get(ModDataComponents.COOLING_TREATMENT.get()).finished()
                    && ItemHeat.celsius(input, h.getLevel()) <= 885, "Burning kiln bypassed cooling lock");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void lockedAssemblyRetainsLowerHeatWithoutPermittingReheat(GameTestHelper h) {
        h.setBlock(POS, ModBlocks.STONE_ANVIL.get());
        WorkshopBlockEntity anvil = h.getBlockEntity(POS);
        for (int temperature : new int[]{900, 800}) {
            var part = new ItemStack(Items.PRISMARINE_SHARD);
            ItemHeat.setTemperature(part, h.getLevel(), temperature, 1200);
            part.set(ModDataComponents.BLOCK_REHEATING.get(), true);
            h.assertTrue(anvil.insert(part, false), "Assembly rejected matching locked components");
        }
        var batch = anvil.getInput();
        ItemHeat.setTemperature(batch, h.getLevel(), 1000, 1200);
        h.assertTrue(batch.getCount() == 2 && CoolingTreatmentState.blocksReheating(batch)
                && ItemHeat.celsius(batch, h.getLevel()) == 800, "Incorrect locked batch heat");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void droppedProfileChangesDirtyEntityDataOnce(GameTestHelper h) {
        h.setBlock(POS, Blocks.WATER);
        var pos = h.absolutePos(POS);
        var hot = new ItemStack(Items.COPPER_INGOT);
        ItemHeat.setTemperature(hot, h.getLevel(), 900, 3600);
        var entity = new ItemEntity(h.getLevel(), pos.getX() + 0.5, pos.getY() + 0.1, pos.getZ() + 0.5, hot);
        var event = new EntityTickEvent.Post(entity);
        entity.getEntityData().packDirty();
        CoolingEvents.itemTick(event);
        h.assertTrue(entity.getItem().get(ModDataComponents.HEAT.get()).medium().equals("firstworks:water")
                && entity.getEntityData().isDirty(), "Water profile was not synchronized");
        entity.getEntityData().packDirty();
        CoolingEvents.itemTick(event);
        h.assertTrue(!entity.getEntityData().isDirty(), "Unchanged profile caused redundant synchronization");
        h.setBlock(POS, Blocks.AIR);
        CoolingEvents.itemTick(event);
        h.assertTrue(entity.getEntityData().isDirty(), "Leaving water was not synchronized");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dormantNetherStorageNormalizesOnlyExpiredHeat(GameTestHelper h) {
        var nether = h.getLevel().getServer().getLevel(Level.NETHER);
        h.assertTrue(nether != null, "Nether fixture missing");
        var stored = new ItemStack(Items.COPPER_INGOT);
        var plain = stored.copy();
        ItemHeat.setTemperature(stored, nether, 900, 1);
        h.assertTrue(!ItemStack.isSameItemSameComponents(plain, stored), "Hot ingot merged");
        h.runAtTickTime(5, () -> {
            h.assertTrue(ItemHeat.celsius(stored, nether) == 20 && ItemStack.isSameItemSameComponents(stored, plain),
                    "Cold Nether ingot did not merge");
            h.succeed();
        });
    }
}
