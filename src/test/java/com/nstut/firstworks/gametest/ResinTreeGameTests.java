package com.nstut.firstworks.gametest;

import com.nstut.firstworks.ResinCycle;
import com.nstut.firstworks.ResinTap;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.ResinScarBlock;
import com.nstut.firstworks.content.ResinTreeSupport;
import com.nstut.firstworks.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ResinTreeGameTests {
    private static final String EMPTY = "empty";

    private ResinTreeGameTests() {}

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void resinTreesRequireConnectedLeafCanopy(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos root = new BlockPos(4, 1, 4);
        helper.setBlock(root, Blocks.SPRUCE_LOG);

        check(helper, !ResinTreeSupport.isLivingTree(level, helper.absolutePos(root)),
                "Isolated resin-tagged log was incorrectly treated as a living tree");

        helper.setBlock(root.above(), Blocks.SPRUCE_LOG);
        helper.setBlock(root.above(2), Blocks.SPRUCE_LEAVES);
        check(helper, ResinTreeSupport.isLivingTree(level, helper.absolutePos(root)),
                "Connected resin-tagged trunk with leaves was not recognized as a living tree");

        helper.setBlock(root.above(), Blocks.AIR);
        check(helper, !ResinTreeSupport.isLivingTree(level, helper.absolutePos(root)),
                "Disconnected canopy still qualified the resin log as a living tree");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void resinTreesRejectPlayerPlacedLeavesAndDeadScars(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos root = new BlockPos(4, 1, 4);
        helper.setBlock(root, Blocks.SPRUCE_LOG);
        helper.setBlock(root.above(), Blocks.SPRUCE_LOG);
        helper.setBlock(root.above(2), Blocks.SPRUCE_LEAVES.defaultBlockState()
                .setValue(BlockStateProperties.PERSISTENT, true));

        check(helper, !ResinTreeSupport.isLivingTree(level, helper.absolutePos(root)),
                "Player-placed persistent leaves incorrectly created a renewable resin tree");

        helper.setBlock(root.above(2), Blocks.SPRUCE_LEAVES.defaultBlockState()
                .setValue(BlockStateProperties.PERSISTENT, false));
        BlockPos scarPos = root.south();
        BlockState scar = ModBlocks.RESIN_SCAR.get().defaultBlockState()
                .setValue(ResinScarBlock.FACING, Direction.NORTH)
                .setValue(ResinScarBlock.AGE, 3);
        helper.setBlock(scarPos, scar);
        check(helper, ResinScarBlock.hasLivingSupport(scar, level, helper.absolutePos(scarPos)),
                "Mature resin scar did not recognize its living tree support");

        helper.setBlock(root.above(2), Blocks.AIR);
        check(helper, !ResinScarBlock.hasLivingSupport(scar, level, helper.absolutePos(scarPos)),
                "Resin scar remained renewable after its canopy was removed");

        helper.succeed();
    }

    @GameTest(template = EMPTY, timeoutTicks = 20)
    public static void mountedTapPreservesResinAndNeedsRecutting(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var trunk = helper.absolutePos(new BlockPos(4, 1, 4));
        var pos = trunk.south();
        level.setBlockAndUpdate(trunk, Blocks.SPRUCE_LOG.defaultBlockState());
        level.setBlockAndUpdate(trunk.above(), Blocks.SPRUCE_LEAVES.defaultBlockState());
        var tap = new ItemStack(ModItems.RESIN_TAP.get(), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, tap);
        java.util.function.Consumer<BlockPos> click = target -> NeoForge.EVENT_BUS.post(
                new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, target,
                        new BlockHitResult(Vec3.atCenterOf(target), Direction.SOUTH, target, false)));
        click.accept(trunk);
        check(helper, level.isEmptyBlock(pos) && tap.getCount() == 2, "Tap cut an unprepared tree");
        var knife = new ItemStack(ModItems.FLINT_KNIFE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        click.accept(trunk);
        var scar = level.getBlockState(pos);
        check(helper, scar.is(ModBlocks.RESIN_SCAR.get()), "Missing cut");
        level.setBlockAndUpdate(pos, scar.setValue(ResinScarBlock.AGE, 3));
        player.setItemInHand(InteractionHand.MAIN_HAND, tap);
        click.accept(pos);
        var mounted = level.getBlockState(pos);
        check(helper, mounted.is(ModBlocks.RESIN_TAP.get()) && mounted.getValue(ResinTap.FILL) == 1
                && tap.getCount() == 1 && mounted.getValue(ResinScarBlock.FACING) == Direction.NORTH, "Mount failed");
        var random = net.minecraft.util.RandomSource.create(77);
        for (int i = 0; i < 100; i++) level.getBlockState(pos).randomTick(level, pos, random);
        check(helper, level.getBlockState(pos).getValue(ResinTap.FILL) == ResinCycle.CAPACITY, "Cup failed to fill");
        click.accept(pos);
        click.accept(pos);
        check(helper, player.getInventory().countItem(ModItems.RESIN.get()) == 8 && tap.getCount() == 1
                && level.getBlockState(pos).getValue(ResinTap.FILL) == ResinCycle.DRY, "Full harvest paid incorrectly");
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        click.accept(pos);
        check(helper, level.getBlockState(pos).getValue(ResinTap.FILL) == 0 && knife.getDamageValue() == 2, "Recut failed");
        level.setBlockAndUpdate(pos, mounted.setValue(ResinTap.FILL, 5));
        player.setShiftKeyDown(true);
        click.accept(pos);
        check(helper, level.isEmptyBlock(pos), "Tap was not removed");
        var drops = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(1));
        check(helper, drops.stream().filter(e -> e.getItem().is(ModItems.RESIN_TAP.get()))
                .mapToInt(e -> e.getItem().getCount()).sum() == 1, "Wrong tap drop");
        check(helper, drops.stream().filter(e -> e.getItem().is(ModItems.RESIN.get()))
                .mapToInt(e -> e.getItem().getCount()).sum() == 5, "Wrong stored resin drop");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void fullCreativeInventoryDropsResinHarvest(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(pos.north(), Blocks.SPRUCE_LOG.defaultBlockState());
        level.setBlockAndUpdate(pos, ModBlocks.RESIN_TAP.get().defaultBlockState()
                .setValue(ResinScarBlock.FACING, Direction.NORTH).setValue(ResinTap.FILL, ResinCycle.CAPACITY));
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.getAbilities().instabuild = true;
        helper.assertTrue(player.hasInfiniteMaterials(), "Creative inventory must discard excess items");
        player.setPos(Vec3.atCenterOf(pos));
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Blocks.STONE, 64));
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, pos,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.SOUTH, pos, false)));
        int dropped = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new net.minecraft.world.phys.AABB(pos).inflate(2), e -> e.getItem().is(ModItems.RESIN.get()))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, dropped == ResinCycle.CAPACITY && level.getBlockState(pos).getValue(ResinTap.FILL) == ResinCycle.DRY,
                "Full creative inventory lost or duplicated the resin harvest");
        helper.succeed();
    }

    @GameTest(template = EMPTY)
    public static void resinScarRequiresPlacementPermission(GameTestHelper helper) {
        var level = helper.getLevel();
        var log = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(log, Blocks.SPRUCE_LOG.defaultBlockState());
        level.setBlockAndUpdate(log.above(), Blocks.SPRUCE_LEAVES.defaultBlockState());
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var knife = new ItemStack(ModItems.FLINT_KNIFE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        var hit = new BlockHitResult(Vec3.atCenterOf(log), Direction.SOUTH, log, false);
        player.getAbilities().mayBuild = false;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, log, hit));
        check(helper, level.isEmptyBlock(log.south()) && knife.getDamageValue() == 0,
                "Denied cut placed a scar or damaged the knife");
        player.getAbilities().mayBuild = true;
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, log, hit));
        check(helper, level.getBlockState(log.south()).is(ModBlocks.RESIN_SCAR.get()) && knife.getDamageValue() == 1,
                "Allowed cut should place a scar and use one durability");
        helper.succeed();
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        if (!condition) {
            helper.fail(message);
        }
    }
}
