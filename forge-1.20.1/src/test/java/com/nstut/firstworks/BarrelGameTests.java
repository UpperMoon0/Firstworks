package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("firstworks")
@PrefixGameTestTemplate(false)
public final class BarrelGameTests {
    private static ResourceLocation id(String path) { return new ResourceLocation("firstworks", path); }

    @GameTest(template = "empty")
    public static void variants(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (String name : BarrelData.BLOCKS) {
            var block = BuiltInRegistries.BLOCK.get(id(name));
            helper.assertTrue(block instanceof WorkshopBarrel, name);
            helper.setBlock(pos, block);
            helper.assertTrue(helper.getBlockEntity(pos) instanceof WorkshopBarrelEntity, name);
            helper.assertTrue(block.asItem() != Items.AIR, "missing block item " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 1250)
    public static void retting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.get(id("barrel")));
        var barrel = (WorkshopBarrelEntity) helper.getBlockEntity(pos);
        var player = helper.makeMockSurvivalPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 1000, "water transfer failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(
                BuiltInRegistries.ITEM.get(id("plant_fibre")), 4));
        for (int i = 0; i < 4; i++) helper.useBlock(pos, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "fibre not consumed");
        helper.useBlock(pos, player);
        helper.assertTrue(helper.getBlockState(pos).getValue(WorkshopBarrel.SEALED), "lid did not seal");
        helper.runAfterDelay(1198, () -> helper.assertTrue(barrel.slots.output.isEmpty(), "finished early"));
        helper.runAfterDelay(1202, () -> {
            helper.assertTrue(barrel.slots.process.water == 750, "wrong fluid cost");
            helper.assertTrue(barrel.slots.input.isEmpty(), "input still present");
            helper.assertTrue(barrel.slots.output.getCount() == 4 &&
                    barrel.slots.output.getItem() == BuiltInRegistries.ITEM.get(id("retted_fibre")), "wrong output");
            helper.useBlock(pos, player);
            helper.useBlock(pos, player);
            helper.assertTrue(barrel.slots.output.isEmpty(), "failed to collect");
            helper.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void tools(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String material : new String[]{"bone", "flint", "copper"}) {
            int durability = material.equals("bone") ? 250 : material.equals("flint") ? 150 : 220;
            ItemStack repair = new ItemStack(material.equals("bone") ? Items.BONE :
                    material.equals("flint") ? Items.FLINT : Items.COPPER_INGOT);
            for (String tool : new String[]{"knife", "hoe", "axe", "sword", "pickaxe", "shovel"}) {
                if (material.equals("copper") && !tool.equals("knife")) continue;
                String name = material + "_" + tool;
                var stack = new ItemStack(BuiltInRegistries.ITEM.get(id(name)));
                helper.assertTrue(stack.getMaxDamage() == durability, name + " durability");
                helper.assertTrue(stack.getItem().isValidRepairItem(stack, repair), name + " repair");
                helper.assertTrue(!stack.getItem().isValidRepairItem(stack, new ItemStack(Items.STICK)), name + " invalid repair");
                String binding = material.equals("copper") ? "hafting_compound" : "crude_cordage";
                for (String recipe : new String[]{name, name + "_from_" + binding}) {
                    helper.assertTrue(recipes.byKey(id(recipe)).isPresent(), recipe);
                }
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void clayBucket(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String recipe : new String[]{"unfired_clay_bucket", "fire_clay_bucket", "fire_clay_bucket_from_smelting",
                "dough_from_clay_water", "mortar_bound_brick_block", "smelt_lime_from_large_shell", "smelt_crucible"}) {
            helper.assertTrue(recipes.byKey(id(recipe)).isPresent(), recipe);
        }
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.get(id("barrel")));
        var barrel = (WorkshopBarrelEntity) helper.getBlockEntity(pos);
        var player = helper.makeMockSurvivalPlayer();
        var full = Firstworks.WATER_CLAY_BUCKET.get();
        var empty = Firstworks.CLAY_BUCKET.get();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(full));
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 1000, "failed to fill from clay bucket");
        helper.assertTrue(player.getInventory().countItem(empty) == 1, "did not return clay bucket");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(empty));
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 0, "failed to drain into clay bucket");
        helper.assertTrue(player.getInventory().countItem(full) == 1, "lost water clay bucket");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void stations(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var plaster = BuiltInRegistries.BLOCK.get(id("plaster_block"));
        helper.assertTrue(plaster.asItem() != Items.AIR, "missing plaster block");
        helper.setBlock(pos, plaster);
        helper.assertTrue(helper.getBlockState(pos).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),
                "plaster mining tag");
        for (String recipe : new String[]{"plaster_block", "plaster_from_block"}) {
            helper.assertTrue(recipes.byKey(id(recipe)).isPresent(), recipe);
        }
        for (String name : ManualData.BLOCKS) {
            helper.assertTrue(recipes.byKey(id(name)).isPresent(), name);
            var block = BuiltInRegistries.BLOCK.get(id(name));
            helper.setBlock(pos, block);
            var station = (ManualStationEntity) helper.getBlockEntity(pos);
            var player = helper.makeMockSurvivalPlayer();
            var ingredient = switch (name) {
                case "brick_mold" -> Items.CLAY_BALL;
                case "quern" -> Items.WHEAT;
                case "pottery_wheel" -> BuiltInRegistries.ITEM.get(id("refractory_clay"));
                default -> Items.BONE;
            };
            int count = name.equals("quern") ? 4 : name.equals("pottery_wheel") ? 3 : 1;
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ingredient, count));
            for (int i = 0; i < count; i++) helper.useBlock(pos, player);
            helper.assertTrue(player.getMainHandItem().isEmpty(), "input consumption " + name);
            helper.assertTrue(station.slots.input.getCount() == count, "input count " + name);
            if (name.equals("mortar_and_pestle")) continue;
            int actions = name.equals("quern") ? 12 : name.equals("pottery_wheel") ? 8 : 2;
            for (int i = 1; i < actions; i++) helper.useBlock(pos, player);
            helper.assertTrue(station.slots.output.isEmpty(), "finished early " + name);
            helper.useBlock(pos, player);
            String result = name.equals("quern") ? "flour" : name.equals("pottery_wheel")
                    ? "unfired_crucible" : "unfired_clay_brick";
            helper.assertTrue(station.slots.output.getItem() == BuiltInRegistries.ITEM.get(id(result)), name);
            helper.assertTrue(station.slots.output.getCount() == (name.equals("quern") ? 4 : 1), result);
            helper.useBlock(pos, player);
            helper.assertTrue(station.slots.input.isEmpty() && station.slots.output.isEmpty(), "collection " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void loom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String name : LoomData.BLOCKS) {
            helper.assertTrue(recipes.byKey(id(name)).isPresent(), name);
            var block = BuiltInRegistries.BLOCK.get(id(name));
            helper.assertTrue(block instanceof WeavingLoom && block.asItem() != Items.AIR, name);
            helper.setBlock(pos, block);
            helper.assertTrue(helper.getBlockEntity(pos) instanceof WeavingLoomEntity, name);
        }
        var loom = (WeavingLoomEntity) helper.getBlockEntity(pos);
        var player = helper.makeMockSurvivalPlayer();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STRING, 5));
        helper.useBlock(pos, player);
        helper.assertTrue(loom.slots.input.getCount() == 5 && player.getMainHandItem().isEmpty(), "loom insertion");
        // Drive the server handler directly. Physical aim and the client use key are separate client checks.
        loom.guide(player, 0, .3, .55, .28);
        for (int pass = 0; pass < 4; pass++) {
            double end = pass % 2 == 0 ? .7 : .3;
            for (int i = 1; i <= 8; i++) {
                int sample = pass * 15 + i;
                helper.runAfterDelay(sample, () -> loom.guide(player, sample, end, .55, .28));
            }
        }
        helper.runAfterDelay(56, () -> helper.assertTrue(loom.slots.output.isEmpty(), "finished before packing"));
        helper.runAfterDelay(61, () -> {
            helper.assertTrue(loom.slots.output.getItem() == BuiltInRegistries.ITEM.get(id("cloth")), "cloth");
            helper.assertTrue(loom.slots.input.getCount() == 1, "wrong string cost");
            helper.useBlock(pos, player);
            helper.assertTrue(loom.slots.output.isEmpty(), "cloth collection");
            helper.succeed();
        });
    }
}
