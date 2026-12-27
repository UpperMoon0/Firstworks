package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import com.nstut.firstworks.content.brick_mold.BrickMoldBlockEntity;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Set;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PrimitiveStationGameTests {
    @GameTest(template = "empty")
    public static void recoverHide(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.BARREL.get());
        BarrelBlockEntity barrel = h.getBlockEntity(pos);
        var flesh = new ItemStack(Items.ROTTEN_FLESH, 8);
        for (int i = 0; i < 8; i++) h.assertTrue(barrel.insertIngredient(flesh, false), "Flesh rejected");
        h.assertTrue(flesh.isEmpty() && barrel.addInputWater(1000), "Water or flesh mismatch");
        var sealed = barrel.getBlockState().setValue(BarrelBlock.SEALED, true);
        h.setBlock(pos, sealed);
        barrel.onLidChanged(true);
        for (int i = 0; i < 6000; i++) BarrelBlockEntity.tick(h.getLevel(), barrel.getBlockPos(), sealed, barrel);
        h.assertTrue(barrel.getOutput().is(ModItems.RAW_HIDE.get()) && barrel.getOutput().getCount() == 1
                && barrel.getIngredient().isEmpty() && barrel.getTotalFluidAmount() == 0, "Hide batch mismatch");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var next = new ItemStack(Items.ROTTEN_FLESH, 8);
        player.setItemInHand(InteractionHand.MAIN_HAND, next);
        var at = barrel.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        for (int i = 0; i < 2; i++)
            barrel.getBlockState().useItemOn(next, h.getLevel(), player, InteractionHand.MAIN_HAND, hit);
        h.assertTrue(next.getCount() == 8 && barrel.getIngredient().isEmpty() && barrel.getOutput().isEmpty()
                && player.getInventory().countItem(ModItems.RAW_HIDE.get()) == 1, "Open and collect before reloading");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void repeatedMoldingNeverChargesClayForCollection(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.BRICK_MOLD.get());
        BrickMoldBlockEntity mold = h.getBlockEntity(pos);
        var at = mold.getBlockPos();
        var hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.UP, at, false);
        for (var hand : InteractionHand.values()) {
            for (boolean refractory : new boolean[]{false, true}) {
                var player = h.makeMockPlayer(GameType.SURVIVAL);
                var clay = new ItemStack(refractory ? ModItems.REFRACTORY_CLAY.get() : Items.CLAY_BALL, 3);
                var brick = refractory ? ModItems.UNFIRED_REFRACTORY_BRICK.get() : ModItems.UNFIRED_CLAY_BRICK.get();
                player.setItemInHand(hand, clay);
                for (int batch = 1; batch <= 2; batch++) {
                    for (int click = 1; click <= 4; click++) {
                        var result = mold.getBlockState().useItemOn(clay, h.getLevel(), player, hand, hit);
                        h.assertTrue(result.consumesAction(), "Mold let the click reach the held item");
                        h.assertTrue(clay.getCount() == 3 - batch, "Only loading may consume clay");
                        h.assertTrue(mold.getInput().getCount() == (click <= 2 ? 1 : 0)
                                && mold.getOutput().getCount() == (click == 3 ? 1 : 0)
                                && mold.getPressProgress() == (click == 4 ? 0 : click - 1), "Wrong mold step " + click);
                        h.assertTrue(player.getInventory().countItem(brick) == (click == 4 ? batch : batch - 1),
                                "Lost or duplicated a finished brick");
                    }
                }
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void openAndPressOnce(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        var absolute = h.absolutePos(pos);
        var hit = new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var hand : InteractionHand.values()) {
            for (var stack : List.of(ItemStack.EMPTY, new ItemStack(Items.WATER_BUCKET), new ItemStack(Items.CLAY_BALL, 3))) {
                var before = stack.copy();
                player.setItemInHand(hand, stack);
                h.setBlock(pos, ModBlocks.BARREL.get().defaultBlockState().setValue(BarrelBlock.SEALED, true));
                BarrelBlockEntity barrel = h.getBlockEntity(pos);
                barrel.getBlockState().useItemOn(stack, h.getLevel(), player, hand, hit);
                h.assertTrue(!barrel.getBlockState().getValue(BarrelBlock.SEALED) && barrel.getTotalFluidAmount() == 0,
                        "Must only open the barrel");
                h.setBlock(pos, ModBlocks.BRICK_MOLD.get());
                BrickMoldBlockEntity mold = h.getBlockEntity(pos);
                h.assertTrue(mold.insert(new ItemStack(Items.CLAY_BALL), false), "Clay insertion failed");
                mold.getBlockState().useItemOn(stack, h.getLevel(), player, hand, hit);
                h.assertTrue(mold.getPressProgress() == 1 && ItemStack.matches(player.getItemInHand(hand), before),
                        "Expected exactly one press with unchanged hand");
            }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void primitiveToolsRecoverStations(GameTestHelper h) {
        var stone = Set.of(ModBlocks.CRUCIBLE.get(), ModBlocks.CASTING_MOLD.get(), ModBlocks.CASTING_CHANNEL.get(),
                ModBlocks.POURING_SPOUT.get(), ModBlocks.TUYERE.get(), ModBlocks.KILN.get(), ModBlocks.STONE_ANVIL.get(), ModBlocks.CRUCIBLE_FURNACE.get(),
                ModBlocks.POTTERY_WHEEL.get(), ModBlocks.QUERN.get(), ModBlocks.MORTAR_AND_PESTLE.get(),
                ModBlocks.PLASTER_BLOCK.get());
        var pos = new BlockPos(3, 1, 3);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        for (var entry : ModBlocks.BLOCKS.getEntries()) {
            Block block = entry.get();
            if (block == ModBlocks.RESIN_SCAR.get() || block == ModBlocks.TANNIN_SOLUTION.get()
                    || block == ModBlocks.CHARCOAL_PILE.get() || block == ModBlocks.STANDING_TORCH.get()) continue;
            boolean rock = stone.contains(block) || entry.getId().getPath().endsWith("_plaster_block");
            h.setBlock(pos, block);
            var state = h.getBlockState(pos);
            h.assertTrue(state.is(rock ? BlockTags.MINEABLE_WITH_PICKAXE : BlockTags.MINEABLE_WITH_AXE), "Tag " + block);
            for (var tool : rock ? List.of(ModItems.FLINT_PICKAXE.get(), ModItems.BONE_PICKAXE.get())
                    : List.of(ModItems.FLINT_AXE.get(), ModItems.BONE_AXE.get())) {
                var stack = new ItemStack(tool);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                h.assertTrue(stack.getDestroySpeed(state) > 1 && player.hasCorrectToolForDrops(state), "Tool " + block);
                var drops = Block.getDrops(state, h.getLevel(), h.absolutePos(pos),
                        h.getLevel().getBlockEntity(h.absolutePos(pos)), player, stack);
                h.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == 1,
                        "Drop " + block);
            }
        }
        h.succeed();
    }
}
