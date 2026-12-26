package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.quern.QuernBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;
import com.nstut.firstworks.content.workshop.WorkshopRecipeInput;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import com.nstut.firstworks.registry.ModRecipes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WorkshopSelectionGameTests {
    private static final String EMPTY = "empty";

    private WorkshopSelectionGameTests() {}

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void catalystSpecificRecipeWinsEqualBatchTie(GameTestHelper helper) {
        BlockPos wheelPos = new BlockPos(4, 1, 4);
        helper.setBlock(wheelPos, ModBlocks.POTTERY_WHEEL.get());
        WorkshopBlockEntity wheel = helper.getBlockEntity(wheelPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        check(helper, wheel.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.AMETHYST_SHARD), false).isEmpty(),
                "Pottery Wheel rejected catalyst-selection test input");
        check(helper, wheel.getItemHandler(null)
                .insertItem(1, new ItemStack(Items.STICK), false).isEmpty(),
                "Pottery Wheel rejected catalyst-selection test catalyst");

        var selected = wheel.activeRecipe().orElseThrow(
                () -> new IllegalStateException("No workshop recipe selected for catalyst precedence test"));
        check(helper, selected.id().getPath().equals("gametest_z_catalyst_specific"),
                "Catalyst-free fallback shadowed an equally sized catalyst-specific recipe");
        check(helper, selected.value().result().is(Items.DIAMOND),
                "Catalyst-specific recipe did not provide the expected result");

        check(helper, wheel.work(player), "Pottery Wheel refused catalyst-specific recipe work");
        check(helper, wheel.getOutput().is(Items.DIAMOND),
                "Pottery Wheel completed the wrong equal-batch workshop recipe");
        var next = new ItemStack(Items.AMETHYST_SHARD, 2);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, next);
        var at = wheel.getBlockPos();
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(at),
                net.minecraft.core.Direction.UP, at, false);
        wheel.getBlockState().useItemOn(next, helper.getLevel(), player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        check(helper, wheel.getOutput().isEmpty() && next.getCount() == 2
                && player.getInventory().countItem(Items.DIAMOND) == 1, "Wheel loaded before collection");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void potteryBatchGestureNeverMultipliesCatalystOnlyItems(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos wheelPos = new BlockPos(10, 1, 4);
        helper.setBlock(wheelPos, ModBlocks.POTTERY_WHEEL.get());
        WorkshopBlockEntity wheel = helper.getBlockEntity(wheelPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHER_STAR, 5));
        player.setShiftKeyDown(true);

        BlockPos absoluteWheelPos = helper.absolutePos(wheelPos);
        BlockHitResult outerRingHit = new BlockHitResult(
                new Vec3(absoluteWheelPos.getX() + 0.92D,
                        absoluteWheelPos.getY() + 0.90D,
                        absoluteWheelPos.getZ() + 0.50D),
                Direction.UP, absoluteWheelPos, false);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(
                com.nstut.firstworks.registry.ModItems.REFRACTORY_CLAY.get(), 3));
        var gesture = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                player, InteractionHand.MAIN_HAND, absoluteWheelPos, outerRingHit);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(gesture);
        check(helper, gesture.getUseBlock() == net.neoforged.neoforge.common.util.TriState.TRUE,
                "Sneaking with a wheel ingredient skipped block use");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NETHER_STAR, 5));
        level.getBlockState(absoluteWheelPos).useItemOn(
                player.getMainHandItem(), level, player, InteractionHand.MAIN_HAND, outerRingHit);
        player.setShiftKeyDown(false);

        check(helper, wheel.getInput().isEmpty(),
                "Pottery Wheel outer-ring batch gesture routed a catalyst-only item into primary input");
        check(helper, wheel.getCatalyst().is(Items.NETHER_STAR) && wheel.getCatalyst().getCount() == 1,
                "Pottery Wheel outer-ring batch gesture multiplied a catalyst-only item");
        check(helper, player.getMainHandItem().getCount() == 4,
                "Pottery Wheel consumed more than one catalyst-only item from the held stack");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void workshopKubeJsLifecycleCancellationAndCompletionAreBehavioral(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        BlockPos cancelPos = new BlockPos(2, 1, 12);
        helper.setBlock(cancelPos, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity cancelled = helper.getBlockEntity(cancelPos);
        check(helper, cancelled.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.LAPIS_LAZULI), false).isEmpty(),
                "KubeJS cancellation test recipe input was rejected");
        check(helper, cancelled.getItemHandler(null)
                .insertItem(2, new ItemStack(Items.COAL), false).isEmpty(),
                "KubeJS cancellation test fuel was rejected");
        check(helper, cancelled.stoke(160), "KubeJS cancellation test furnace could not be stoked");
        check(helper, cancelled.ignite(), "Explicit ignition failed");

        tickHeated(level, helper.absolutePos(cancelPos), cancelled, 1);
        check(helper, cancelled.getStokeTicks() == 179,
                "KubeJS workshop start listener did not execute exactly once on first start attempt");
        check(helper, cancelled.getProgress() == 0 && !cancelled.isRunning(),
                "Cancelled KubeJS workshop start advanced progress or entered running state");
        check(helper, cancelled.getFuel().isEmpty() && cancelled.getBurnTicks() > 0,
                "Ignition did not pay for fire independently of cancelled recipe processing");

        tickHeated(level, helper.absolutePos(cancelPos), cancelled, 4);
        check(helper, cancelled.getStokeTicks() == 175,
                "Cancelled ticking workshop start retriggered instead of remaining latched");
        check(helper, cancelled.getProgress() == 0 && cancelled.getFuel().isEmpty(),
                "Cancelled ticking workshop changed progress or fuel on later ticks");

        BlockPos completePos = new BlockPos(8, 1, 12);
        helper.setBlock(completePos, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity completed = helper.getBlockEntity(completePos);
        check(helper, completed.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.PRISMARINE_CRYSTALS), false).isEmpty(),
                "KubeJS completion test recipe input was rejected");
        check(helper, completed.getItemHandler(null)
                .insertItem(2, new ItemStack(Items.COAL), false).isEmpty(),
                "KubeJS completion test fuel was rejected");
        check(helper, completed.stoke(160), "KubeJS completion test furnace could not be stoked");
        check(helper, completed.ignite(), "Explicit ignition failed");

        tickHeated(level, helper.absolutePos(completePos), completed, 1);
        check(helper, completed.getOutput().is(Items.EMERALD),
                "KubeJS completion test recipe produced the wrong output");
        check(helper, completed.getStokeTicks() == 196,
                "KubeJS workshop completion listener did not fire exactly once");

        tickHeated(level, helper.absolutePos(completePos), completed, 1);
        check(helper, completed.getOutput().is(Items.EMERALD),
                "Completed workshop output changed on the following tick");
        check(helper, completed.getStokeTicks() == 195,
                "KubeJS workshop completion listener fired more than once for one completion");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void tagBackedCrucibleFuelAndWorkshopPriorityAreBehavioral(GameTestHelper helper) {
        BlockPos furnacePos = new BlockPos(2, 1, 2);
        helper.setBlock(furnacePos, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity furnace = helper.getBlockEntity(furnacePos);
        ItemStack taggedFuel = new ItemStack(Items.COAL);
        check(helper, furnace.canInsertFuel(taggedFuel),
                "Crucible Furnace rejected a fuel from #firstworks:crucible_furnace_fuels");
        check(helper, furnace.getItemHandler(null).insertItem(2, taggedFuel.copy(), false).isEmpty(),
                "Automation rejected a fuel from #firstworks:crucible_furnace_fuels");
        check(helper, furnace.getFuel().is(Items.COAL),
                "Tagged Crucible Furnace fuel was not stored in the reserve slot");

        BlockPos wheelPos = new BlockPos(6, 1, 2);
        helper.setBlock(wheelPos, ModBlocks.POTTERY_WHEEL.get());
        WorkshopBlockEntity wheel = helper.getBlockEntity(wheelPos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        check(helper, wheel.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.GOLD_NUGGET), false).isEmpty(),
                "Pottery Wheel rejected overlapping priority-test input");
        var selected = wheel.activeRecipe().orElseThrow(
                () -> new IllegalStateException("No workshop recipe selected for priority test"));
        check(helper, selected.value().priority() == 10,
                "Workshop did not prefer the highest-priority overlapping recipe");
        check(helper, selected.id().getPath().equals("gametest_workshop_priority_high"),
                "Workshop priority selected the wrong recipe id");
        check(helper, wheel.work(player), "Pottery Wheel refused the selected priority recipe");
        check(helper, wheel.getOutput().is(Items.DIAMOND),
                "Workshop priority recipe produced the wrong output");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void standardRecipeManagerHonorsWorkshopStationAndCatalyst(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var recipes = level.getRecipeManager();

        var wrongStation = recipes.getRecipeFor(
                ModRecipes.WORKSHOP_PROCESSING_TYPE.get(),
                new WorkshopRecipeInput(WorkshopRecipe.STONE_ANVIL,
                        new ItemStack(Items.EMERALD), new ItemStack(Items.STICK)),
                level);
        check(helper, wrongStation.isEmpty(),
                "RecipeManager matched a Pottery Wheel workshop recipe at the Stone Anvil station");

        var missingCatalyst = recipes.getRecipeFor(
                ModRecipes.WORKSHOP_PROCESSING_TYPE.get(),
                new WorkshopRecipeInput(WorkshopRecipe.POTTERY_WHEEL,
                        new ItemStack(Items.EMERALD), ItemStack.EMPTY),
                level);
        check(helper, missingCatalyst.isEmpty(),
                "RecipeManager matched a catalyst-required workshop recipe without its catalyst");

        var matched = recipes.getRecipeFor(
                ModRecipes.WORKSHOP_PROCESSING_TYPE.get(),
                new WorkshopRecipeInput(WorkshopRecipe.POTTERY_WHEEL,
                        new ItemStack(Items.EMERALD), new ItemStack(Items.STICK)),
                level);
        check(helper, matched.isPresent() && matched.get().id().getPath().equals("gametest_required_catalyst"),
                "RecipeManager did not match the complete workshop station/input/catalyst state");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void quernPriorityAndRecipeIdTieBreakAreBehavioral(GameTestHelper helper) {
        BlockPos quernPos = new BlockPos(2, 1, 8);
        helper.setBlock(quernPos, ModBlocks.QUERN.get());
        QuernBlockEntity quern = helper.getBlockEntity(quernPos);

        var selected = quern.findRecipeForIngredient(new ItemStack(Items.QUARTZ)).orElseThrow(
                () -> new IllegalStateException("No overlapping quern recipe loaded for priority test"));
        check(helper, selected.value().priority() == 10,
                "Quern did not prefer the highest-priority overlapping recipe");
        check(helper, selected.id().getPath().equals("gametest_quern_priority_tie_z"),
                "Quern priority ties did not resolve deterministically by recipe id");
        check(helper, selected.value().result().is(Items.EMERALD),
                "Quern selected the wrong result after priority/id ordering");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void bellowsPressesRefreshBoundedBoostWithoutBanking(GameTestHelper helper) {
        BlockPos bellowsPos = new BlockPos(5, 1, 4);
        BlockPos furnacePos = bellowsPos.east();
        helper.setBlock(furnacePos, ModBlocks.CRUCIBLE_FURNACE.get());
        helper.setBlock(bellowsPos,
                ModBlocks.BELLOWS.get().defaultBlockState().setValue(BellowsBlock.FACING, Direction.EAST));
        WorkshopBlockEntity furnace = helper.getBlockEntity(furnacePos);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);

        furnace.insertFuel(new ItemStack(Items.CHARCOAL), false);
        furnace.ignite();
        player.getFoodData().setFoodLevel(20);
        helper.useBlock(bellowsPos, player);
        int firstPress = furnace.getStokeTicks();
        check(helper, firstPress == 900,
                "First Bellows press did not add one full airflow pulse");

        helper.useBlock(bellowsPos, player);
        check(helper, furnace.getStokeTicks() == 900,
                "Cooldown press stacked the boost");

        for (int i = 0; i < 6; i++) {
            helper.useBlock(bellowsPos, player);
        }
        check(helper, furnace.getStokeTicks() == 900,
                "Repeated clicks stacked Bellows boost duration");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void stableHeatedAutomationPreservesProgressAndFuel(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos furnacePos = new BlockPos(8, 1, 4);
        helper.setBlock(furnacePos, ModBlocks.CRUCIBLE_FURNACE.get());
        WorkshopBlockEntity furnace = helper.getBlockEntity(furnacePos);

        check(helper, furnace.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.RAW_COPPER, 3), false).isEmpty(),
                "Crucible Furnace rejected initial raw copper batch");
        check(helper, furnace.getItemHandler(null)
                .insertItem(1, new ItemStack(ModItems.CASTING_MOLD.get()), false).isEmpty(),
                "Crucible Furnace rejected initial casting mold");
        check(helper, furnace.getItemHandler(null)
                .insertItem(2, new ItemStack(Items.CHARCOAL, 2), false).isEmpty(),
                "Crucible Furnace rejected initial fuel reserve");
        check(helper, furnace.stoke(160), "Crucible Furnace could not be stoked for automation test");
        check(helper, furnace.ignite(), "Explicit ignition failed");

        tickHeated(level, helper.absolutePos(furnacePos), furnace, 20);
        int progressBeforeTopUps = furnace.getProgress();
        int fuelBeforeTopUps = furnace.getFuel().getCount();
        check(helper, progressBeforeTopUps == 20,
                "Crucible Furnace did not reach expected running progress before automation top-ups");
        check(helper, furnace.isRunning(), "Crucible Furnace was not running before automation top-ups");
        check(helper, fuelBeforeTopUps == 1,
                "Crucible Furnace did not consume exactly one fuel item when starting");

        check(helper, furnace.getItemHandler(null)
                .insertItem(0, new ItemStack(Items.RAW_COPPER), false).isEmpty(),
                "Crucible Furnace rejected same-recipe input top-up while running");
        check(helper, furnace.getProgress() == progressBeforeTopUps,
                "Same-recipe input top-up reset active Crucible Furnace progress");
        check(helper, furnace.isRunning(),
                "Same-recipe input top-up cleared Crucible Furnace running state");
        check(helper, furnace.getFuel().getCount() == fuelBeforeTopUps,
                "Same-recipe input top-up consumed extra fuel");

        check(helper, furnace.getItemHandler(null)
                .insertItem(1, new ItemStack(ModItems.CASTING_MOLD.get()), false).getCount() == 1,
                "Crucible Furnace accepted a second mold while running");
        check(helper, furnace.getProgress() == progressBeforeTopUps,
                "Same-recipe catalyst top-up reset active Crucible Furnace progress");
        check(helper, furnace.isRunning(),
                "Same-recipe catalyst top-up cleared Crucible Furnace running state");
        check(helper, furnace.getFuel().getCount() == fuelBeforeTopUps,
                "Same-recipe catalyst top-up consumed extra fuel");

        tickHeated(level, helper.absolutePos(furnacePos), furnace, 1);
        check(helper, furnace.getProgress() == progressBeforeTopUps + 1,
                "Crucible Furnace failed to continue from preserved progress after automation top-ups");
        check(helper, furnace.getFuel().getCount() == fuelBeforeTopUps,
                "Crucible Furnace consumed another fuel item after stable automation top-ups");

        helper.succeed();
    }

    private static void tickHeated(ServerLevel level, BlockPos pos, WorkshopBlockEntity workshop, int ticks) {
        ThermalTestSupport.tickHot(level, pos, workshop, ticks);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }
}
