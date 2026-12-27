package com.nstut.firstworks.gametest;

import com.nstut.firstworks.CastingBlock;
import com.nstut.firstworks.CastingEntity;
import com.nstut.firstworks.Foundry;
import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.workshop.*;
import com.nstut.firstworks.registry.*;
import com.nstut.firstworks.GameplayEvents;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorkshopIgnitionGameTests {
    @GameTest(template = "empty")
    public static void barkSwitchPreservesStrippingAndWear(GameTestHelper h) {
        var setting = com.nstut.firstworks.FirstworksConfig.ENABLE_BARK_DROPS;
        boolean original = setting.get();
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var axe = new ItemStack(Items.IRON_AXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        var pos = new BlockPos(3, 2, 3);
        var worldPos = h.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(worldPos), Direction.NORTH, worldPos, false);
        try {
            for (boolean enabled : new boolean[]{false, true}) {
                setting.set(enabled);
                h.setBlock(pos, Blocks.OAK_LOG);
                int damage = axe.getDamageValue();
                axe.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                h.assertTrue(h.getBlockState(pos).is(Blocks.STRIPPED_OAK_LOG), "Stripping blocked");
                h.assertTrue(axe.getDamageValue() == damage + 1, "Stripping changed axe wear");
                var drops = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(worldPos), item -> item.getItem().is(ModItems.TREE_BARK.get()));
                h.assertTrue(drops.size() == (enabled ? 1 : 0), "Unexpected bark drops with enableBarkDrops=" + enabled);
            }
        } finally {
            setting.set(original);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void airPipelineTransfersAndSplits(GameTestHelper h) {
        var pos = new BlockPos(3, 2, 3);
        h.setBlock(pos, ModBlocks.TUYERE.get());
        h.setBlock(pos.east(), ModBlocks.TUYERE.get());
        var cap = net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK;
        var a = h.getLevel().getCapability(cap, h.absolutePos(pos), Direction.UP);
        var b = h.getLevel().getCapability(cap, h.absolutePos(pos.east()), Direction.UP);
        var simulate = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var execute = net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        var air = new net.neoforged.neoforge.fluids.FluidStack(ModFluids.air.get(), 250);
        var water = new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER, 250);
        h.assertTrue(a != null && b != null && a.fill(water, execute) == 0, "Invalid air ports");
        h.assertTrue(a.fill(air, simulate) == 200 && b.getFluidInTank(0).isEmpty(), "Simulation mutated pipe");
        h.assertTrue(a.fill(air, execute) == 200 && b.drain(40, simulate).getAmount() == 40
                && b.drain(40, execute).getAmount() == 40 && a.getFluidInTank(0).getAmount() == 160, "Air lost in transfer");
        var automation = com.nstut.firstworks.FirstworksConfig.ENABLE_AIR_AUTOMATION;
        boolean enabled = automation.get();
        try {
            automation.set(false);
            automation.clearCache(); // Simulate the world restart boundary while retaining the old handler.
            h.assertTrue(!a.isFluidValid(0, air) && a.fill(air, simulate) == 0 && a.fill(air, execute) == 0
                    && b.drain(40, simulate).isEmpty() && b.drain(air, execute).isEmpty()
                    && b.drain(40, execute).isEmpty(), "Cached handler bypassed disabled automation");
        } finally {
            automation.set(enabled);
            automation.clearCache();
        }
        h.assertTrue(a.getFluidInTank(0).getAmount() == 160, "Disabling automation changed stored air");
        var saved = h.getBlockEntity(pos.east()).saveWithoutMetadata(h.getLevel().registryAccess());
        h.setBlock(pos.east(), Blocks.AIR);
        h.assertTrue(a.getTankCapacity(0) == 100 && a.getFluidInTank(0).getAmount() == 100, "Broken pipe retained");
        h.setBlock(pos.east(), ModBlocks.TUYERE.get());
        h.getBlockEntity(pos.east()).loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(a.drain(250, execute).getAmount() == 160 && a.getFluidInTank(0).isEmpty(), "Reload duplicated air");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void crucibleSocketsFollowAttachedSpouts(GameTestHelper h) {
        var pos = new BlockPos(3, 2, 3);
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        var taps = new BlockPos[]{pos.north(), pos.east(), pos.south(), pos.west()};
        String[] sides = {"north", "east", "south", "west"};
        var spout = ModBlocks.POURING_SPOUT.get().defaultBlockState();
        for (int i = 0; i < 4; i++) {
            h.setBlock(taps[i], spout.setValue(CastingBlock.STAGE, (i + 2) % 4));
            h.assertTrue(!connected(h, pos, sides[i]), "Spout lip falsely connected to crucible");
            for (int stage = i; stage < 16; stage += 4) {
                h.setBlock(taps[i], spout.setValue(CastingBlock.STAGE, stage));
                h.assertTrue(connected(h, pos, sides[i]), "Missing socket at spout stage " + stage);
            }
        }
        for (int i = 0; i < 4; i++) {
            h.assertTrue(connected(h, pos, sides[i]), "Other sockets disappeared");
            h.setBlock(taps[i], Blocks.AIR);
            h.assertTrue(!connected(h, pos, sides[i]), "Detached spout left a socket behind");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void castingConnectionsFollowOnlyTheOpenLip(GameTestHelper h) {
        var tap = new BlockPos(3, 2, 3);
        var spout = ModBlocks.POURING_SPOUT.get().defaultBlockState().setValue(CastingBlock.STAGE, 1);
        h.setBlock(tap, spout);
        h.setBlock(tap.east(), ModBlocks.CASTING_CHANNEL.get());
        h.setBlock(tap.north(), ModBlocks.CASTING_CHANNEL.get());
        h.setBlock(tap.east(2), ModBlocks.CASTING_MOLD.get());
        h.assertTrue(connected(h, tap, "east") && connected(h, tap.east(), "west"), "No outlet bridge");
        h.assertTrue(!connected(h, tap, "north") && !connected(h, tap.north(), "south"), "Side leaked");
        h.assertTrue(connected(h, tap.east(), "east") && connected(h, tap.east(2), "west"), "Mold wall stayed shut");
        h.setBlock(tap.east(), Blocks.AIR);
        h.assertTrue(!connected(h, tap, "east") && !connected(h, tap.east(2), "west"), "Stale inlets");
        h.setBlock(tap.east(), ModBlocks.CASTING_MOLD.get());
        h.assertTrue(connected(h, tap, "east") && connected(h, tap.east(), "west"), "Direct mold connection missing");
        h.assertTrue(!connected(h, tap.east(2), "west"), "Two molds connected");
        h.succeed();
    }

    private static boolean connected(GameTestHelper h, BlockPos pos, String side) {
        var state = h.getBlockState(pos);
        var property = (net.minecraft.world.level.block.state.properties.BooleanProperty)
                state.getBlock().getStateDefinition().getProperty(side);
        return state.getValue(property);
    }

    @GameTest(template = "empty")
    public static void crucibleTakesAndReturnsWholeOchreCharge(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        CastingEntity vessel = h.getBlockEntity(pos);
        var powder = ModItems.GROUND_OCHRE.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(powder, 7));
        h.useBlock(pos, player);
        h.assertTrue(player.getMainHandItem().getCount() == 7 && vessel.contents.item.isEmpty(), "Partial batch accepted");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(powder, 16));
        h.useBlock(pos, player);
        h.useBlock(pos, player);
        h.assertTrue(player.getMainHandItem().getCount() == 8 && vessel.contents.item.equals("firstworks:ground_ochre"),
                "Crucible should take exactly one powder batch");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        h.useBlock(pos, player);
        h.assertTrue(player.getInventory().countItem(powder) == 8 && vessel.contents.item.isEmpty(),
                "Removing an unheated charge should return all eight portions");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void partialOchreReturnDropsOnlyTheRemainder(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(Vec3.atCenterOf(h.absolutePos(pos)));
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        var powder = ModItems.GROUND_OCHRE.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(powder, 8));
        h.useBlock(pos, player);
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PRIMITIVE_TONGS.get()));
        player.getInventory().setItem(10, new ItemStack(powder, 63));
        h.useBlock(pos, player);
        int dropped = h.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(h.absolutePos(pos)).inflate(2), e -> e.getItem().is(powder))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        h.assertTrue(player.getInventory().countItem(powder) == 64 && dropped == 7,
                "A partially accepted ochre charge should return one portion and drop seven");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void moltenBucketsAndCastingProgression(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        CastingEntity vessel = h.getBlockEntity(pos);
        for (String metal : new String[]{"iron", "gold", "copper"}) {
            String fluid = "firstworks:molten_" + metal;
            ItemStack filled = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                    Firstworks.id("molten_" + metal + "_bucket")));
            h.assertTrue(!filled.isEmpty() && filled.getMaxStackSize() == 1, "Missing metal bucket");
            player.setItemInHand(InteractionHand.MAIN_HAND, filled);
            h.useBlock(pos, player);
            h.assertTrue(vessel.contents.amount == 1000 && fluid.equals(vessel.contents.fluid), "Wrong fluid or volume");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CLAY_BUCKET.get()));
            h.useBlock(pos, player);
            h.assertTrue(player.getMainHandItem().isEmpty() && vessel.contents.amount == 1000, "Clay should shatter without draining");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
            h.useBlock(pos, player);
            h.assertTrue(vessel.contents.amount == 0 && player.getInventory().countItem(
                    net.minecraft.core.registries.BuiltInRegistries.ITEM.get(Firstworks.id("molten_" + metal + "_bucket"))) == 1,
                    "Metal bucket did not round trip");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void crucibleChargesFromLoadedOffhandTongs(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        var tongs = new ItemStack(ModItems.PRIMITIVE_TONGS.get());
        var billet = new ItemStack(ModItems.CAST_IRON_BILLET.get());
        ItemHeat.setTemperature(billet, h.getLevel(), 800, 3600);
        TongsItem.store(tongs, billet);
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var worldPos = h.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(worldPos), Direction.UP, worldPos, false);
        var result = h.getBlockState(pos).useItemOn(player.getMainHandItem(), h.getLevel(), player,
                InteractionHand.MAIN_HAND, hit);
        CastingEntity vessel = h.getBlockEntity(pos);
        h.assertTrue(result.consumesAction() && vessel.contents.item.equals("firstworks:cast_iron_billet"),
                "Empty main-hand use did not charge the crucible from offhand tongs");
        h.assertTrue(player.getMainHandItem().isEmpty() && player.getOffhandItem() == tongs
                && TongsItem.held(tongs).isEmpty() && tongs.getDamageValue() == 1,
                "Offhand tongs must release the billet and wear exactly once");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void crucibleRejectsModifiedChargesButAcceptsHeatedBillets(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.setBlock(pos, ModBlocks.CRUCIBLE.get());
        var name = net.minecraft.core.component.DataComponents.CUSTOM_NAME;
        ItemStack ore = new ItemStack(Items.RAW_GOLD);
        ore.set(name, net.minecraft.network.chat.Component.literal("Prospector"));
        player.setItemInHand(InteractionHand.MAIN_HAND, ore);
        h.useBlock(pos, player);
        CastingEntity vessel = h.getBlockEntity(pos);
        h.assertTrue(vessel.contents.item.isEmpty() && player.getMainHandItem().has(name)
                && player.getMainHandItem().getCount() == 1, "Named ore was consumed or stripped");
        ItemStack billet = new ItemStack(ModItems.CAST_IRON_BILLET.get());
        ItemHeat.setTemperature(billet, h.getLevel(), 800, 3600);
        var treatment = ModDataComponents.COOLING_TREATMENT.get();
        billet.set(treatment, new CoolingTreatmentState("firstworks:air", "example:slow_cool", 300, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, billet);
        h.useBlock(pos, player);
        h.assertTrue(vessel.contents.item.isEmpty() && player.getMainHandItem().has(treatment),
                "Crucible cleared an unfinished cooling treatment");
        billet.set(treatment, new CoolingTreatmentState("firstworks:air", "", 20, false));
        h.useBlock(pos, player);
        h.assertTrue(vessel.contents.item.equals("firstworks:cast_iron_billet") && player.getMainHandItem().isEmpty(),
                "Heat alone must not block a charge");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void waterSurvivesPickupAndRejectsMixing(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var block = ModBlocks.CRUCIBLE.get();
        h.setBlock(pos, block);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        h.useBlock(pos, player);
        CastingEntity vessel = h.getBlockEntity(pos);
        h.assertTrue(vessel.contents.amount == 1000 && !vessel.contents.glow, "Water volume or glow incorrect");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.LAVA_BUCKET));
        h.useBlock(pos, player);
        h.assertTrue(player.getMainHandItem().is(Items.LAVA_BUCKET) && vessel.contents.amount == 1000,
                "Incompatible fluid consumed");
        var drops = net.minecraft.world.level.block.Block.getDrops(h.getBlockState(pos), h.getLevel(), h.absolutePos(pos), vessel);
        h.setBlock(pos, Blocks.AIR);
        h.setBlock(pos, block);
        block.setPlacedBy(h.getLevel(), h.absolutePos(pos), h.getBlockState(pos), player, drops.getFirst());
        CastingEntity restored = h.getBlockEntity(pos);
        h.assertTrue(restored.contents.amount == 1000 && restored.contents.fluid.equals("minecraft:water"),
                "Picking up a filled crucible lost its fluid");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        h.useBlock(pos, player);
        h.assertTrue(restored.contents.amount == 0 && player.getInventory().countItem(Items.WATER_BUCKET) == 1,
                "Water bucket did not round trip");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void separateSmelterCastsThroughLoadedChannel(GameTestHelper h) {
        var base = new BlockPos(2, 1, 2);
        var vessel = base.above();
        var mold = base.east(2);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.setBlock(base, ModBlocks.CRUCIBLE_FURNACE.get());
        h.setBlock(vessel, ModBlocks.CRUCIBLE.get());
        h.setBlock(base.east(), ModBlocks.CASTING_CHANNEL.get());
        h.setBlock(mold, ModBlocks.CASTING_MOLD.get());
        h.setBlock(vessel.east(), ModBlocks.POURING_SPOUT.get().defaultBlockState().setValue(CastingBlock.STAGE, 1));
        WorkshopBlockEntity heat = h.getBlockEntity(base);
        heat.insertFuel(new ItemStack(Items.COAL), false);
        h.assertTrue(heat.ignite(), "Smelter needs fuel, not air");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_COPPER, 3));
        for (int i = 0; i < 3; i++) h.useBlock(vessel, player);
        h.assertTrue(player.getMainHandItem().isEmpty(), "Charge did not consume exactly three copper");
        for (int i = 0; i < 800; i++)
            WorkshopBlockEntity.serverTick(h.getLevel(), h.absolutePos(base), h.getBlockState(base), heat);
        for (int i = 0; i < 6; i++) process(h, vessel);
        CastingEntity pot = h.getBlockEntity(vessel);
        h.assertTrue(Foundry.BILLET.equals(pot.contents.item) && pot.contents.amount == 0, "First billet requires no air");
        h.assertTrue(heat.stoke(900), "Lit Smelter rejected air");
        for (int i = 0; i < 500; i++)
            WorkshopBlockEntity.serverTick(h.getLevel(), h.absolutePos(base), h.getBlockState(base), heat);
        process(h, vessel);
        h.assertTrue(pot.contents.amount == 144 && Foundry.COPPER.equals(pot.contents.fluid), "Closed tap lost melt");
        h.useBlock(vessel.east(), player);
        process(h, vessel);
        CastingEntity target = h.getBlockEntity(mold);
        h.assertTrue(target.contents.amount == 144 && pot.contents.amount == 0, "Channel failed to transfer one ingot");
        for (int i = 0; i < 4; i++) process(h, mold);
        h.useBlock(mold, player);
        h.assertTrue(player.getInventory().countItem(Items.COPPER_INGOT) == 1 && target.contents.amount == 0,
                "Ingot must collect once");

        // Reuse the empty mold and branch from the landing channel to a second mold.
        h.setBlock(base.east().south(), ModBlocks.CASTING_CHANNEL.get());
        h.setBlock(mold.south(), ModBlocks.CASTING_MOLD.get());
        player.getInventory().selected = 1; // Keep the first ingot in slot zero.
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAST_COPPER_BILLET.get(), 2));
        h.useBlock(vessel, player);
        h.useBlock(vessel, player);
        process(h, vessel);
        CastingEntity fork = h.getBlockEntity(base.east());
        CastingEntity second = h.getBlockEntity(mold.south());
        h.assertTrue(pot.contents.amount == 0 && target.contents.amount == 144 && second.contents.amount == 144,
                "One pour must fill both empty molds");
        h.assertTrue(fork.contents.flow == 6, "Landing channel must display east and south together");
        for (int i = 0; i < 4; i++) {
            process(h, mold);
            process(h, mold.south());
        }
        h.useBlock(mold, player);
        h.useBlock(mold.south(), player);
        h.useBlock(mold, player);
        h.useBlock(mold.south(), player);
        h.assertTrue(player.getInventory().countItem(Items.COPPER_INGOT) == 3
                && target.contents.amount == 0 && second.contents.amount == 0, "Both casts should be collectible once");

        player.getInventory().selected = 2;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_GOLD, 2));
        h.useBlock(vessel, player);
        h.useBlock(vessel, player);
        h.assertTrue(player.getMainHandItem().isEmpty() && "minecraft:raw_gold".equals(pot.contents.item),
                "Crucible must accept two pieces of raw gold as a direct melting charge");
        process(h, vessel);
        h.assertTrue(Foundry.GOLD.equals(pot.contents.fluid) && pot.contents.amount == 288,
                "The previous copper stream must block gold until it clears");
        // The test advances mold cooling manually. Advance the independent stream timers too.
        process(h, vessel.east());
        process(h, base.east());
        process(h, base.east().south());
        process(h, vessel);
        h.assertTrue(pot.contents.amount == 0 && Foundry.GOLD.equals(target.contents.fluid)
                && Foundry.GOLD.equals(second.contents.fluid), "Gold should melt into both molds without a billet");
        for (int i = 0; i < 4; i++) {
            process(h, mold);
            process(h, mold.south());
        }
        h.useBlock(mold, player);
        h.useBlock(mold.south(), player);
        h.assertTrue(player.getInventory().countItem(Items.GOLD_INGOT) == 2, "Gold cast yield");

        h.useBlock(vessel.east(), player); // Close the tap before accumulating a bucket.
        player.getInventory().selected = 3;
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_IRON));
        h.useBlock(vessel, player);
        for (int i = 0; i < 6; i++) process(h, vessel);
        h.assertTrue(Foundry.IRON.equals(pot.contents.fluid) && pot.contents.amount == 144,
                "One raw iron should smelt and melt under forced air");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.CAST_IRON_BILLET.get(), 6));
        for (int i = 0; i < 6; i++) h.useBlock(vessel, player);
        h.assertTrue(player.getMainHandItem().isEmpty() && pot.contents.amount == 1008,
                "Hot crucible must accept matching billets beyond the four-solid limit");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BUCKET));
        h.useBlock(vessel, player);
        h.assertTrue(pot.contents.amount == 8 && Foundry.IRON.equals(pot.contents.fluid),
                "Filling a bucket must preserve the remaining 8 mB");
        h.succeed();
    }

    private static void process(GameTestHelper h, BlockPos p) {
        var state = h.getBlockState(p);
        ((CastingBlock) state.getBlock()).tick(state, h.getLevel(), h.absolutePos(p), h.getLevel().random);
    }

    @GameTest(template = "empty")
    public static void tuyereBranchesShareOneStrokeAndDisconnect(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        int food = player.getFoodData().getFoodLevel();
        int cost = com.nstut.firstworks.FirstworksConfig.BELLOWS_FOOD_COST.get();
        var center = new BlockPos(3, 1, 3);
        var pipe = ModBlocks.TUYERE.get();
        h.assertTrue(pipe.asItem() == ModItems.TUYERE.get(), "Fired TuyÃ¨re must place the pipe");
        var facing = com.nstut.firstworks.content.BellowsBlock.FACING;
        var bellows = ModBlocks.BELLOWS.get().defaultBlockState();
        h.setBlock(center.west(), bellows.setValue(facing, Direction.EAST));
        h.setBlock(center.north(), bellows.setValue(facing, Direction.SOUTH));
        h.setBlock(center, pipe);
        h.setBlock(center.above(), pipe);
        h.setBlock(center.east(), pipe);
        h.setBlock(center.east().above(), pipe);
        var west = (net.minecraft.world.level.block.state.properties.BooleanProperty)
                pipe.getStateDefinition().getProperty("west");
        h.setBlock(center.west(), bellows.setValue(facing, Direction.WEST));
        h.assertTrue(!h.getBlockState(center).getValue(west), "Backwards nozzle connected");
        h.setBlock(center.west(), bellows.setValue(facing, Direction.EAST));
        h.assertTrue(h.getBlockState(center).getValue(west), "Nozzle rotation failed to reconnect");
        var near = center.south();
        var far = center.east().above().east();
        h.setBlock(near, ModBlocks.CRUCIBLE_FURNACE.get());
        h.setBlock(far, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity first = h.getBlockEntity(near);
        WorkshopBlockEntity second = h.getBlockEntity(far);
        h.assertTrue(!first.isHot(), "Unlit smelter reported heat");
        for (var furnace : new WorkshopBlockEntity[]{first, second}) {
            furnace.insertFuel(new ItemStack(Items.CHARCOAL), false);
            h.assertTrue(furnace.ignite(), "Furnace ignition failed");
        }
        var outlets = com.nstut.firstworks.TuyereBlock.network(h.getLevel(), h.absolutePos(center)).sinks;
        h.assertTrue(outlets.size() == 2, "Loop duplicated or missed an outlet");
        h.useBlock(center.west(), player);
        h.assertTrue(first.getAirAmount() == 125 && second.getAirAmount() == 125
                && player.getFoodData().getFoodLevel() == food - cost, "A stroke must split between active outlets");
        h.useBlock(center.north(), player);
        h.assertTrue(first.getAirAmount() == 250 && second.getAirAmount() == 250 && player.getFoodData().getFoodLevel() == food - 2 * cost,
                "Second Bellows failed to reach the other branch");
        h.setBlock(center, Blocks.AIR);
        h.assertTrue(com.nstut.firstworks.TuyereBlock.network(h.getLevel(), h.absolutePos(center)).sinks.isEmpty(),
                "Broken network still connected");
        h.useBlock(center.west(), player);
        h.assertTrue(player.getFoodData().getFoodLevel() == food - 2 * cost, "Disconnected blow cost food");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void playerIgnitionCostsAndBothHands(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.KILN.get());
        WorkshopBlockEntity kiln = h.getBlockEntity(pos);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hit = new BlockHitResult(Vec3.atCenterOf(kiln.getBlockPos()), Direction.NORTH, kiln.getBlockPos(), false);
        var flint = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.OFF_HAND, flint);
        h.assertTrue(kiln.getBlockState().useWithoutItem(h.getLevel(), player, hit) == InteractionResult.PASS,
                "Empty main hand swallowed offhand ignition");
        kiln.getBlockState().useItemOn(flint, h.getLevel(), player, InteractionHand.OFF_HAND, hit);
        h.assertTrue(flint.getDamageValue() == 0 && kiln.getBurnTicks() == 0, "Failed ignition cost durability");
        kiln.insert(new ItemStack(Items.COPPER_INGOT), false);
        kiln.insertFuel(new ItemStack(Items.STICK), false);
        kiln.loadWithComponents(kiln.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        tick(h, kiln, 5);
        h.assertTrue(kiln.getBurnTicks() == 0 && kiln.getForgeHeat() == 0 && kiln.getFuel().getCount() == 1,
                "Fuel insertion magically lit kiln");
        kiln.getBlockState().useItemOn(flint, h.getLevel(), player, InteractionHand.OFF_HAND, hit);
        h.assertTrue(flint.getDamageValue() == 1 && kiln.getBurnTicks() > 0, "Offhand flint did not ignite with one durability");
        kiln.getBlockState().useItemOn(flint, h.getLevel(), player, InteractionHand.OFF_HAND, hit);
        h.assertTrue(flint.getDamageValue() == 1, "Redundant ignition consumed durability");
        int burn = kiln.getBurnTicks();
        var saved = kiln.saveWithoutMetadata(h.getLevel().registryAccess());
        kiln.loadWithComponents(saved, h.getLevel().registryAccess());
        h.assertTrue(kiln.getBurnTicks() == burn, "Reload lost burning state");
        kiln.insertFuel(new ItemStack(Items.STICK), false);
        tick(h, kiln, burn);
        h.assertTrue(kiln.getBurnTicks() > 0 && kiln.getFuel().isEmpty(), "Live fire did not catch queued fuel");
        tick(h, kiln, kiln.getBurnTicks());
        kiln.insertFuel(new ItemStack(Items.STICK), false);
        tick(h, kiln, 2);
        h.assertTrue(kiln.getBurnTicks() == 0 && kiln.getFuel().getCount() == 1, "Cold kiln relit on refill");
        var starter = new ItemStack(ModItems.FIRE_STARTER.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, starter);
        h.assertTrue(starter.getMaxDamage() == 4, "Fire Starter durability");
        for (int use = 1; use <= 4; use++) {
            kiln.getBlockState().useItemOn(starter, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
            h.assertTrue(kiln.getBurnTicks() > 0, "Starter failed to ignite");
            if (use < 4) {
                kiln.getBlockState().useItemOn(starter, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
                h.assertTrue(starter.getDamageValue() == use, "Redundant ignition cost durability");
            } else {
                h.assertTrue(starter.isEmpty(), "Fourth ignition did not break starter");
            }
            tick(h, kiln, kiln.getBurnTicks());
            kiln.insertFuel(new ItemStack(Items.STICK), false);
        }
        var tagged = new ItemStack(Items.BLAZE_ROD, 2);
        h.assertTrue(WorkshopIgnition.isIgniter(tagged), "Datapack igniter fallback was ignored");
        player.setItemInHand(InteractionHand.MAIN_HAND, tagged);
        kiln.getBlockState().useItemOn(tagged, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(tagged.getCount() == 1 && kiln.getBurnTicks() > 0, "Tagged ignition did not consume one item");
        tick(h, kiln, kiln.getBurnTicks());
        kiln.insertFuel(new ItemStack(Items.STICK), false);
        var charge = new ItemStack(Items.FIRE_CHARGE, 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, charge);
        kiln.getBlockState().useItemOn(charge, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(charge.getCount() == 1 && kiln.getBurnTicks() > 0, "Fire charge ignition failed");
        tick(h, kiln, kiln.getBurnTicks());
        kiln.insertFuel(new ItemStack(Items.STICK), false);
        player.getAbilities().instabuild = true;
        kiln.getBlockState().useItemOn(charge, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(charge.getCount() == 1 && kiln.getBurnTicks() > 0, "Creative ignition consumed an item");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bothFireboxesUseNativeFurnaceValues(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        for (var block : new net.minecraft.world.level.block.Block[]{ModBlocks.KILN.get(), ModBlocks.CRUCIBLE_FURNACE.get()}) {
            for (var item : new net.minecraft.world.item.Item[]{Items.STICK, Items.OAK_PLANKS, Items.COAL_BLOCK, Items.LAVA_BUCKET}) {
                h.setBlock(pos, block);
                WorkshopBlockEntity station = h.getBlockEntity(pos);
                var fuel = new ItemStack(item);
                int expected = fuel.getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING);
                h.assertTrue(expected > 0 && station.insertFuel(fuel, false) && station.ignite(), "Fuel rejected " + item);
                h.assertTrue(station.getBurnTicks() == expected, "Wrong duration for " + item);
                if (item == Items.LAVA_BUCKET) h.assertTrue(station.getFuel().is(Items.BUCKET), "Missing empty bucket");
                h.setBlock(pos, Blocks.AIR);
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void airAndFuelNeverIgniteCrucibleAndAirLossOnlyPausesWork(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity furnace = h.getBlockEntity(pos);
        furnace.getItemHandler(null).insertItem(0, new ItemStack(Items.RAW_COPPER, 3), false);
        furnace.getItemHandler(null).insertItem(1, new ItemStack(ModItems.CASTING_MOLD.get()), false);
        furnace.insertFuel(new ItemStack(Items.CHARCOAL), false);
        furnace.stoke(200);
        tick(h, furnace, 5);
        h.assertTrue(furnace.getProgress() == 0 && !furnace.isHot() && furnace.getFuel().getCount() == 1,
                "Bellows and fuel magically ignited crucible");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var tool = new ItemStack(Items.FLINT_AND_STEEL);
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        var hit = new BlockHitResult(Vec3.atCenterOf(furnace.getBlockPos()), Direction.NORTH, furnace.getBlockPos(), false);
        furnace.getBlockState().useItemOn(tool, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        tick(h, furnace, 2);
        h.assertTrue(furnace.getProgress() == 0 && furnace.getFuel().isEmpty() && furnace.isHot(), "Explicit crucible ignition failed");
        h.assertTrue(furnace.getProgress() == 0, "Cold fire bypassed required temperature");
        tick(h, furnace, 780);
        furnace.stoke(900);
        tick(h, furnace, 300);
        int progress = furnace.getProgress();
        h.assertTrue(progress > 0, "Boosted fire did not heat enough to cast");
        var saved = furnace.saveWithoutMetadata(h.getLevel().registryAccess());
        double beforeLoss = furnace.getTemperature();
        saved.putInt("Air", 0);
        furnace.loadWithComponents(saved, h.getLevel().registryAccess());
        tick(h, furnace, 1);
        h.assertTrue(furnace.getProgress() >= progress && furnace.isHot() && furnace.getTemperature() > 800 && furnace.getTemperature() < beforeLoss,
                "Air loss should cool the smelter gradually");
        furnace.stoke(900);
        tick(h, furnace, 20);
        h.assertTrue(furnace.getProgress() > progress && furnace.isHot(), "Fresh boost did not resume work");
        furnace.getBlockState().useItemOn(tool, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(tool.getDamageValue() == 1, "Live fire consumed duplicate ignition durability");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void moundConsumesExactlyOneFireCharge(GameTestHelper h) {
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var hand = InteractionHand.MAIN_HAND;
        var charge = new ItemStack(Items.FIRE_CHARGE, 2);
        player.setItemInHand(hand, charge);
        var pos = new BlockPos(3, 2, 3);
        var absolute = h.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            var log = pos.offset(x, 0, z);
            h.setBlock(log, Blocks.OAK_LOG);
            for (var face : Direction.values()) {
                var neighbor = log.relative(face);
                if (!neighbor.equals(pos.above()) && h.getBlockState(neighbor).isAir()) h.setBlock(neighbor, Blocks.DIRT);
            }
        }
        for (int i = 0; i < 2; i++) {
            var event = new PlayerInteractEvent.RightClickBlock(player, hand, absolute, hit);
            GameplayEvents.igniteCharcoalMound(event);
            h.assertTrue(event.isCanceled() && charge.getCount() == 1, "Mound must consume exactly one charge");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void starterFireAndMound(GameTestHelper h) {
        // Vanilla fire placement charges durability only for a ServerPlayer.
        var player = new net.neoforged.neoforge.common.util.FakePlayer(h.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "StarterTest"));
        var starter = new ItemStack(ModItems.FIRE_STARTER.get());
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, starter);
        var pos = new BlockPos(3, 2, 3);
        var absolute = h.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        h.setBlock(pos, Blocks.STONE);
        h.setBlock(pos.above(), Blocks.STONE);
        var use = new UseOnContext(player, hand, hit);
        starter.getItem().useOn(use);
        h.assertTrue(starter.getDamageValue() == 0, "Blocked fire cost durability");
        h.setBlock(pos.above(), Blocks.AIR);
        starter.getItem().useOn(use);
        h.assertTrue(starter.getDamageValue() == 1 && h.getBlockState(pos.above()).is(Blocks.FIRE), "Fire ignition");
        h.setBlock(pos.above(), Blocks.AIR);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 2; z++) {
            var log = pos.offset(x, 0, z);
            h.setBlock(log, Blocks.OAK_LOG);
            for (var face : Direction.values()) {
                var neighbor = log.relative(face);
                if (!neighbor.equals(pos.above()) && h.getBlockState(neighbor).isAir()) h.setBlock(neighbor, Blocks.DIRT);
            }
        }
        for (int i = 0; i < 2; i++) {
            var event = new PlayerInteractEvent.RightClickBlock(player, hand, absolute, hit);
            GameplayEvents.igniteCharcoalMound(event);
            h.assertTrue(event.isCanceled() && starter.getDamageValue() == 2, "Mound must ignite only once");
        }
        player.getAbilities().instabuild = true;
        WorkshopIgnition.consume(starter, player, hand);
        h.assertTrue(starter.getDamageValue() == 2, "Creative wear");
        h.succeed();
    }

    private static void tick(GameTestHelper h, WorkshopBlockEntity station, int count) {
        for (int i = 0; i < count; i++) WorkshopBlockEntity.serverTick(h.getLevel(), station.getBlockPos(), station.getBlockState(), station);
    }
}
