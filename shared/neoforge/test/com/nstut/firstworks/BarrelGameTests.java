package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@EventBusSubscriber(modid = "firstworks")
public final class BarrelGameTests {
    private static Identifier id(String path) { return Identifier.fromNamespaceAndPath("firstworks", path); }

    // Two source sets in one mod share a pack. Only a separate pack exercises tag merging.
    @SubscribeEvent
    public static void strings(net.neoforged.neoforge.event.AddPackFindersEvent event) {
        if (event.getPackType() == net.minecraft.server.packs.PackType.SERVER_DATA) {
            GeneratedPack.add(event, "test/strings", "String tag extension", java.util.Map.of(
                    Identifier.parse("c:tags/item/strings.json"),
                    "{\"values\":[\"minecraft:rabbit_hide\"]}".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        }
    }

    @SubscribeEvent
    public static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, registry -> {
            registry.register(id("carried"), BarrelGameTests::carried);
            registry.register(id("priority"), BarrelGameTests::priority);
            registry.register(id("batches"), BarrelGameTests::batches);
            registry.register(id("catalysts"), BarrelGameTests::catalysts);
            registry.register(id("treatments"), BarrelGameTests::treatments);
            registry.register(id("windows"), BarrelGameTests::windows);
            registry.register(id("heating"), BarrelGameTests::heating);
            registry.register(id("casting"), BarrelGameTests::casting);
            registry.register(id("ochre"), BarrelGameTests::ochre);
            registry.register(id("charcoal"), BarrelGameTests::charcoal);
            registry.register(id("animals"), BarrelGameTests::animals);
            registry.register(id("progression"), BarrelGameTests::progression);
            registry.register(id("resin"), BarrelGameTests::resin);
            registry.register(id("tannin"), BarrelGameTests::tannin);
            registry.register(id("scrape"), BarrelGameTests::scrape);
            registry.register(id("basket"), BarrelGameTests::basket);
            registry.register(id("fleece"), BarrelGameTests::fleece);
            registry.register(id("loom"), BarrelGameTests::loom);
            registry.register(id("manual_stations"), BarrelGameTests::stations);
            registry.register(id("tool_materials"), BarrelGameTests::tools);
            registry.register(id("clay_bucket"), BarrelGameTests::clayBucket);
            registry.register(id("held_work"), BarrelGameTests::heldWork);
            registry.register(id("station_automation"), BarrelGameTests::stationAutomation);
            registry.register(id("automation"), BarrelGameTests::automation);
            registry.register(id("quench"), BarrelGameTests::quench);
            registry.register(id("hot_pickup"), BarrelGameTests::hotPickup);
            registry.register(id("spindle"), BarrelGameTests::spindle);
            registry.register(id("handheld_mortar"), BarrelGameTests::handheldMortar);
            registry.register(id("datapack"), BarrelGameTests::datapack);
            registry.register(id("retting"), BarrelGameTests::retting);
            registry.register(id("barrel_variants"), BarrelGameTests::variants);
        });
    }

    @SubscribeEvent
    public static void tests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("workshop"));
        for (String name : new String[]{"progression", "animals", "charcoal", "ochre", "treatments", "catalysts", "batches", "priority", "carried", "windows", "heating", "casting", "resin", "tannin", "scrape", "basket", "fleece", "loom", "manual_stations", "clay_bucket", "held_work", "station_automation", "automation", "quench", "hot_pickup", "spindle", "handheld_mortar", "datapack", "retting", "barrel_variants", "tool_materials"}) {
            event.registerTest(id(name), new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                    new TestData<>(environment, id("empty"), 1250, 0, true)));
        }
    }

    private static void variants(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        for (String name : BarrelData.BLOCKS) {
            var block = BuiltInRegistries.BLOCK.getValue(id(name));
            helper.assertTrue(block instanceof WorkshopBarrel, name);
            helper.setBlock(pos, block);
            helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
            helper.assertTrue(block.asItem() != Items.AIR, "missing block item " + name);
        }
        helper.succeed();
    }

    private static void retting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("barrel")));
        var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 1000, "water transfer failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(
                BuiltInRegistries.ITEM.getValue(id("plant_fibre")), 4));
        for (int i = 0; i < 4; i++) helper.useBlock(pos, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "fibre not consumed");
        helper.useBlock(pos, player);
        helper.assertTrue(helper.getBlockState(pos).getValue(WorkshopBarrel.SEALED), "lid did not seal");
        helper.runAfterDelay(1198, () -> helper.assertTrue(barrel.slots.output.isEmpty(), "finished early"));
        helper.runAfterDelay(1202, () -> {
            helper.assertTrue(barrel.slots.process.water == 750, "wrong fluid cost");
            helper.assertTrue(barrel.slots.input.isEmpty(), "input still present");
            helper.assertTrue(barrel.slots.output.getCount() == 4 &&
                    barrel.slots.output.getItem() == BuiltInRegistries.ITEM.getValue(id("retted_fibre")), "wrong output");
            helper.useBlock(pos, player);
            helper.useBlock(pos, player);
            helper.assertTrue(barrel.slots.output.isEmpty(), "failed to collect");
            helper.succeed();
        });
    }

    private static void tools(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String material : new String[]{"bone", "flint", "copper"}) {
            int durability = material.equals("bone") ? 250 : material.equals("flint") ? 150 : 220;
            ItemStack repair = new ItemStack(material.equals("bone") ? Items.BONE :
                    material.equals("flint") ? Items.FLINT : Items.COPPER_INGOT);
            for (String tool : new String[]{"knife", "hoe", "axe", "sword", "pickaxe", "shovel"}) {
                if (material.equals("copper") && !tool.equals("knife")) continue;
                String name = material + "_" + tool;
                var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id(name)));
                helper.assertTrue(stack.getMaxDamage() == durability, name + " durability");
                helper.assertTrue(stack.isValidRepairItem(repair), name + " repair");
                helper.assertTrue(!stack.isValidRepairItem(new ItemStack(Items.STICK)), name + " invalid repair");
                helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(name))).isPresent(), name);
                if (tool.equals("knife")) {
                    String air = "minecraft:air";
                    String head = material.equals("copper") ? "minecraft:copper_ingot" : "minecraft:" + material;
                    String binding = material.equals("copper") ? "hafting_compound" : "crude_cordage";
                    for (String cord : material.equals("copper") ? new String[]{"firstworks:hafting_compound"}
                            : new String[]{"firstworks:rope", "firstworks:" + binding})
                        craft(helper, "firstworks:" + name, head, air, air, cord, air, air, "minecraft:stick", air, air);
                }
            }
        }
        helper.succeed();
    }

    private static void clayBucket(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String recipe : new String[]{"unfired_clay_bucket", "fire_clay_bucket", "fire_clay_bucket_from_smelting",
                "dough_from_clay_water", "mortar_bound_brick_block", "smelt_lime_from_large_shell", "smelt_crucible"}) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(recipe))).isPresent(), recipe);
        }
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("barrel")));
        var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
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

    private static void stations(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var plaster = BuiltInRegistries.BLOCK.getValue(id("plaster_block"));
        helper.assertTrue(plaster.asItem() != Items.AIR, "missing plaster block");
        helper.setBlock(pos, plaster);
        helper.assertTrue(helper.getBlockState(pos).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),
                "plaster mining tag");
        for (String recipe : new String[]{"plaster_block", "plaster_from_block"}) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(recipe))).isPresent(), recipe);
        }
        for (String name : ManualData.DYED_PLASTER) {
            var dyed = BuiltInRegistries.BLOCK.getValue(id(name));
            helper.assertTrue(dyed.asItem() != Items.AIR, "missing plaster block");
            helper.setBlock(pos, dyed);
            helper.assertTrue(helper.getBlockState(pos).is(net.minecraft.tags.BlockTags.MINEABLE_WITH_PICKAXE),
                    "plaster mining tag");
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(name))).isPresent(), name);
        }
        for (String name : ManualData.BLOCKS) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(name))).isPresent(), name);
            var block = BuiltInRegistries.BLOCK.getValue(id(name));
            helper.setBlock(pos, block);
            var station = helper.getBlockEntity(pos, ManualStationEntity.class);
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            var ingredient = switch (name) {
                case "brick_mold" -> Items.CLAY_BALL;
                case "quern" -> Items.WHEAT;
                case "pottery_wheel" -> BuiltInRegistries.ITEM.getValue(id("refractory_clay"));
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
            helper.assertTrue(station.slots.output.getItem() == BuiltInRegistries.ITEM.getValue(id(result)), name);
            helper.assertTrue(station.slots.output.getCount() == (name.equals("quern") ? 4 : 1), result);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ingredient, 3));
            helper.useBlock(pos, player);
            helper.assertTrue(station.slots.input.isEmpty() && station.slots.output.isEmpty()
                    && player.getMainHandItem().getCount() == 3, "collect while holding more " + name);
        }
        helper.succeed();
    }

    private static void loom(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String name : LoomData.BLOCKS) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(name))).isPresent(), name);
            var block = BuiltInRegistries.BLOCK.getValue(id(name));
            helper.assertTrue(block instanceof WeavingLoom && block.asItem() != Items.AIR, name);
            helper.setBlock(pos, block);
            helper.getBlockEntity(pos, WeavingLoomEntity.class);
        }
        var loom = helper.getBlockEntity(pos, WeavingLoomEntity.class);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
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
            helper.assertTrue(loom.slots.output.getItem() == BuiltInRegistries.ITEM.getValue(id("cloth")), "cloth");
            helper.assertTrue(loom.slots.input.getCount() == 1, "wrong string cost");
            var threads = loom.snapshot().parts(0, 0);
            helper.assertTrue(threads.length == 1 && "warp_a_3".equals(threads[0].model), "remaining warp");
            helper.useBlock(pos, player);
            helper.assertTrue(loom.slots.output.isEmpty(), "cloth collection");
            helper.succeed();
        });
    }

    @SuppressWarnings("unchecked")
    private static void fleece(GameTestHelper helper) {
        var sheepType = (EntityType<net.minecraft.world.entity.animal.sheep.Sheep>)
                BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:sheep"));
        var itemType = (EntityType<net.minecraft.world.entity.item.ItemEntity>)
                BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:item"));
        BlockPos pos = new BlockPos(1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var sheep = helper.spawn(sheepType, pos);
        sheep.setColor(DyeColor.RED);
        var knife = new ItemStack(BuiltInRegistries.ITEM.getValue(id("flint_knife")));
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        player.interactOn(sheep, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO);
        helper.assertTrue(sheep.isSheared() && knife.getDamageValue() == 8, "knife shearing cost");
        player.interactOn(sheep, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO);
        helper.assertTrue(knife.getDamageValue() == 8, "duplicate shearing");
        var drops = helper.getEntities(itemType, pos, 2);
        helper.assertTrue(drops.size() == 1, "expected one fleece drop");
        var raw = drops.get(0).getItem();
        var items = WorkshopItems.INSTANCE;
        helper.assertTrue(items.id(raw).equals(WorkshopCraft.RAW) && raw.getCount() == 1
                && items.color(raw) == DyeColor.RED.getId(), "red fleece");
        drops.get(0).discard();
        sheep.setSheared(false);
        var shears = new ItemStack(Items.SHEARS);
        player.setItemInHand(InteractionHand.MAIN_HAND, shears);
        player.interactOn(sheep, InteractionHand.MAIN_HAND, net.minecraft.world.phys.Vec3.ZERO);
        helper.assertTrue(sheep.isSheared() && shears.getDamageValue() == 1, "shears cost");
        var stack = helper.getEntities(itemType, pos, 2).get(0).getItem();
        helper.assertTrue(items.id(stack).equals(WorkshopCraft.RAW)
                && stack.getCount() >= 3 && stack.getCount() <= 5, "shears yield");
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (WorkshopCraft kind : WorkshopCraft.values()) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id(kind.recipeId()))).isPresent(), kind.id);
        }
        var red = items.fleece(WorkshopCraft.CLEAN, 1, DyeColor.RED.getId());
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 2,
                java.util.List.of(red, red.copy(), red.copy(), red.copy()));
        var recipe = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid,
                helper.getLevel()).orElseThrow().value();
        helper.assertTrue(recipe.assemble(grid).getItem() == BuiltInRegistries.ITEM.getValue(Identifier.parse("minecraft:red_wool")), "assembled wool");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static void basket(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var level = helper.getLevel();
        var block = (BasketBlock) BuiltInRegistries.BLOCK.getValue(id("basket"));
        helper.setBlock(pos, block);
        var basket = helper.getBlockEntity(pos, BasketEntity.class);
        helper.assertTrue(basket.getContainerSize() == 9 && basket.isEmpty(), "new basket");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var menu = basket.createMenu(1, player.getInventory(), player);
        helper.assertTrue(menu != null && menu.slots.size() == 45, "single row plus player inventory");
        for (int i = 0; i < 9; i++) basket.setItem(i, new ItemStack(Items.STICK, 64));
        int signal = block.getAnalogOutputSignal(helper.getBlockState(pos), level, helper.absolutePos(pos),
                net.minecraft.core.Direction.NORTH);
        helper.assertTrue(signal == 15, "full comparator");
        basket.clearContent();
        basket.setItem(8, new ItemStack(Items.STICK, 45));
        helper.destroyBlock(pos);
        var itemType = (EntityType<net.minecraft.world.entity.item.ItemEntity>)
                BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:item"));
        int drops = helper.getEntities(itemType, pos, 2).stream().map(e -> e.getItem())
                .filter(stack -> stack.getItem() == Items.STICK).mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(drops == 45, "basket removal dropped " + drops);
        helper.succeed();
    }

    private static void scrape(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var items = WorkshopItems.INSTANCE;
        var knife = items.create("firstworks:bone_knife");
        var hide = items.create("firstworks:soaked_hide");
        var recipes = helper.getLevel().getServer().getRecipeManager();
        var type = net.minecraft.world.item.crafting.RecipeType.CRAFTING;
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(hide, knife));
        var scrape = recipes.getRecipeFor(type, grid, helper.getLevel()).orElseThrow().value();
        helper.assertTrue(items.id(scrape.assemble(grid)).equals("firstworks:scraped_hide"), "scraping result");
        var remaining = scrape.getRemainingItems(grid);
        helper.assertTrue(remaining.get(0).isEmpty() && remaining.get(1).getDamageValue() == 1
                && knife.getDamageValue() == 0, "knife remainder");
        knife.setDamageValue(knife.getMaxDamage() - 1);
        helper.assertTrue(scrape.getRemainingItems(grid).get(1).isEmpty(), "last use should break knife");
        var water = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                net.minecraft.world.item.alchemy.Potions.WATER);
        var potion = net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.POTION,
                net.minecraft.world.item.alchemy.Potions.HEALING);
        var flour = items.create("firstworks:flour");
        var mix = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(water, flour));
        var dough = recipes.getRecipeFor(type, mix, helper.getLevel()).orElseThrow().value();
        helper.assertTrue(items.id(dough.assemble(mix)).equals("firstworks:dough"), "water bottle dough");
        mix = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(water, new ItemStack(Items.PAPER)));
        helper.assertTrue(dough.matches(mix, helper.getLevel()), "tagged flour rejected");
        var invalid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(potion, flour));
        helper.assertTrue(!dough.matches(invalid, helper.getLevel()), "healing potion accepted");
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("barrel")));
        var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, potion);
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 0, "healing potion added water");
        helper.assertTrue(barrel.getBlockState().getValue(WorkshopBarrel.SEALED) && !potion.isEmpty(),
                "unrelated item did not fall back to lid");
        helper.useBlock(pos, player);
        helper.assertTrue(!barrel.getBlockState().getValue(WorkshopBarrel.SEALED), "failed to reopen barrel");
        player.setItemInHand(InteractionHand.MAIN_HAND, water);
        helper.useBlock(pos, player);
        helper.assertTrue(barrel.slots.process.water == 250 && water.isEmpty(), "water bottle transfer");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static void tannin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var items = WorkshopItems.INSTANCE;
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.OAK_LOG);
        var actual = helper.absolutePos(pos);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(actual),
                net.minecraft.core.Direction.NORTH, actual, false);
        var axe = items.create("firstworks:flint_axe");
        player.setItemInHand(InteractionHand.MAIN_HAND, axe);
        axe.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        helper.assertTrue(helper.getBlockState(pos).getBlock() == net.minecraft.world.level.block.Blocks.STRIPPED_OAK_LOG,
                "axe did not strip oak");
        helper.runAfterDelay(2, () -> {
            var itemType = (EntityType<net.minecraft.world.entity.item.ItemEntity>)
                    BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:item"));
            var drops = helper.getEntities(itemType, pos, 2);
            helper.assertTrue(drops.size() == 1, "expected one bark stack, got " + drops.size());
            var bark = drops.get(0).getItem().copy();
            helper.assertTrue(items.id(bark).equals("firstworks:tree_bark") && bark.getCount() >= 1
                    && bark.getCount() <= 3, "wrong bark drop");
            String expectedWood = woodFixture() ? woodNamespace() + "smoked_oak" : "oak";
            helper.assertTrue(expectedWood.equals(bark.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA)
                    .copyTag().getStringOr("FirstworksWood", "")), "wrong bark family");
            drops.get(0).discard();
            helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("barrel")));
            var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            helper.useBlock(pos, player);
            bark.setCount(4);
            player.setItemInHand(InteractionHand.MAIN_HAND, bark);
            for (int i = 0; i < 4; i++) helper.useBlock(pos, player);
            helper.useBlock(pos, player);
            helper.assertTrue(helper.getBlockState(pos).getValue(WorkshopBarrel.SEALED), "open brewing barrel");
            for (int i = 0; i < 6000; i++) barrel.slots.tick(true);
            helper.assertTrue(barrel.slots.process.brewed == 1000 && barrel.slots.process.water == 0, "brewing");
            helper.useBlock(pos, player);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Firstworks.CLAY_BUCKET.get()));
            helper.useBlock(pos, player);
            helper.assertTrue(barrel.slots.process.brewed == 0, "could not drain tannin");
            helper.assertTrue(player.getInventory().contains(new ItemStack(Tannin.clay.get())), "clay tannin bucket");
            helper.assertTrue(Tannin.source.get().getBucket() == Tannin.bucket.get(), "native fluid bucket");
            helper.assertTrue(Tannin.source.get().defaultFluidState().createLegacyBlock().getFluidState().isSource(),
                    "source block");
            helper.succeed();
        });
    }

    private static void resin(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var knife = WorkshopItems.INSTANCE.create("firstworks:flint_knife");
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.SPRUCE_LOG);
        var actual = helper.absolutePos(pos);
        var south = net.minecraft.core.Direction.SOUTH;
        var scar = actual.relative(south);
        var hit = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(actual),
                south, actual, false);
        Runnable use = () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                        player, InteractionHand.MAIN_HAND, actual, hit));
        use.run();
        helper.assertTrue(knife.getDamageValue() == 0, "bare log accepted");
        var persistent = net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT;
        var leaves = net.minecraft.world.level.block.Blocks.SPRUCE_LEAVES.defaultBlockState();
        helper.setBlock(pos.above(), leaves.setValue(persistent, true));
        use.run();
        helper.assertTrue(knife.getDamageValue() == 0, "persistent leaves accepted");
        helper.setBlock(pos.above(), leaves.setValue(persistent, false));
        use.run();
        var state = level.getBlockState(scar);
        helper.assertTrue(state.getBlock() instanceof ResinScar && knife.getDamageValue() == 1, "living tree rejected");
        helper.assertTrue(state.getValue(ResinScar.FACING) == south.getOpposite(), "scar support");
        level.setBlock(scar, state.setValue(ResinScar.AGE, 3), 2);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.assertTrue(helper.absolutePos(pos.south()).equals(scar), "unexpected test rotation");
        helper.useBlock(pos.south(), player);
        helper.assertTrue(level.getBlockState(scar).getValue(ResinScar.AGE) == 0, "resin did not reset");
        var collector = WorkshopItems.INSTANCE.create("firstworks:resin_tap");
        player.setItemInHand(InteractionHand.MAIN_HAND, collector);
        var onScar = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(scar),
                south, scar, false);
        Runnable mount = () -> net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                        player, InteractionHand.MAIN_HAND, scar, onScar));
        mount.run();
        var mounted = level.getBlockState(scar);
        helper.assertTrue(mounted.getBlock() instanceof ResinTap && collector.isEmpty(), "tap installation failed");
        level.setBlock(scar, mounted.setValue(ResinTap.FILL, ResinCycle.CAPACITY), 2);
        mount.run();
        mount.run();
        helper.assertTrue(level.getBlockState(scar).getValue(ResinTap.FILL) == ResinCycle.DRY
                && player.getInventory().countItem(WorkshopItems.INSTANCE.create("firstworks:resin").getItem()) == 8,
                "full cup must pay once and dry out");
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        mount.run();
        helper.assertTrue(level.getBlockState(scar).getValue(ResinTap.FILL) == 0 && knife.getDamageValue() == 2,
                "knife did not refresh dry tap");
        helper.destroyBlock(pos);
        helper.assertTrue(level.getBlockState(scar).isAir(), "unsupported scar");
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.STONE);
        helper.setBlock(pos.above(), BuiltInRegistries.BLOCK.getValue(id("standing_torch")));
        var torch = helper.getBlockState(pos.above());
        var top = actual.above();
        var y = net.minecraft.core.Direction.Axis.Y;
        helper.assertTrue(torch.getLightEmission(level, top) == 14, "standing torch light");
        helper.assertTrue(torch.getShape(level, top).max(y) == 1.625, "torch outline");
        helper.assertTrue(torch.getCollisionShape(level, top).max(y) == 1.0, "torch collision");
        helper.destroyBlock(pos);
        helper.assertTrue(level.getBlockState(top).isAir(), "unsupported torch");
        helper.succeed();
    }

    private static void priority(GameTestHelper helper) {
        var level = helper.getLevel();
        var wheel = ProcessRecipe.select(level, "pottery_wheel", "minecraft:gold_nugget", 1);
        helper.assertTrue(wheel != null && "minecraft:diamond".equals(wheel.result), "workshop priority");
        var quern = ProcessRecipe.select(level, "quern", "minecraft:quartz", 1);
        helper.assertTrue(quern != null && "minecraft:emerald".equals(quern.result), "quern priority tie");
        helper.succeed();
    }

    private static void batches(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("kiln")));
        var kiln = helper.getBlockEntity(pos, HeatStationEntity.class);
        var slots = kiln.slots;
        var anvil = HeatInventory.Station.STONE_ANVIL;
        var now = helper.getLevel().getGameTime();
        var cooled = new ItemStack(Items.PRISMARINE_SHARD, 2);
        HotItems.heat(cooled, 900, now - 5000, 1100, 1200);
        var due = Treatments.observe(helper.getLevel(), cooled, new CoolingProfiles().medium(CoolingProfiles.ICE),
                900, 900, 64);
        helper.assertTrue(slots.insert(anvil, due, false) && slots.insert(anvil, due, false),
                "matching pending parts failed to merge");
        helper.assertTrue(HotItems.hasHeat(slots.input), "pending treatment lost its thermal record");
        var complete = Treatments.observe(helper.getLevel(), slots.take(), new CoolingProfiles().medium(CoolingProfiles.AIR),
                20, 20, 64);
        helper.assertTrue("processed".equals(Treatments.marker(complete)), "overdue merged treatment did not finish");
        var first = new ItemStack(Items.PRISMARINE_SHARD);
        var second = first.copy();
        HotItems.heat(first, 800, now, 1100, 1200);
        HotItems.heat(second, 600, now, 1100, 900);
        helper.assertTrue(slots.insert(anvil, first, false) && first.isEmpty(), "first shard");
        helper.assertTrue(!slots.strike("draw", now), "partial batch worked");
        helper.assertTrue(slots.insert(anvil, second, false) && second.isEmpty(), "second shard");
        helper.assertTrue(slots.heat(slots.input, now) == 600 && HotItems.capacity(slots.input) == 900,
                "combined heat must use cooler input and shorter window");
        helper.assertTrue(slots.strike("draw", now), "first strike");
        var anvilPos = pos.east();
        helper.setBlock(anvilPos, BuiltInRegistries.BLOCK.getValue(id("stone_anvil")));
        var bench = helper.getBlockEntity(anvilPos, HeatStationEntity.class);
        bench.slots.input = slots.take();
        var smith = helper.makeMockPlayer(GameType.SURVIVAL);
        var mainTongs = WorkshopItems.INSTANCE.create("firstworks:primitive_tongs");
        smith.setItemInHand(InteractionHand.MAIN_HAND, mainTongs);
        helper.useBlock(anvilPos, smith);
        helper.assertTrue(bench.slots.input.isEmpty() && HotItems.payload(mainTongs).getCount() == 2
                && slots.worked(HotItems.payload(mainTongs)) == 1 && mainTongs.getDamageValue() == 0,
                "main-hand tongs failed to retrieve an unfinished batch");
        var spare = WorkshopItems.INSTANCE.create("firstworks:primitive_tongs");
        smith.setItemInHand(InteractionHand.OFF_HAND, spare);
        helper.useBlock(pos, smith);
        helper.assertTrue(slots.input.getCount() == 2 && slots.worked(slots.input) == 1
                && HotItems.payload(mainTongs).isEmpty() && mainTongs.getDamageValue() == 1
                && HotItems.payload(spare).isEmpty() && spare.getDamageValue() == 0,
                "empty offhand tongs interfered with main-hand kiln insertion");
        var partial = slots.take();
        var profiles = new CoolingProfiles();
        var retained = Treatments.observe(helper.getLevel(), partial.copy(), profiles.medium(CoolingProfiles.ICE), 900, 899, 64);
        helper.assertTrue("processed".equals(Treatments.marker(retained)) && slots.worked(retained) == 1,
                "matching recipe lost progress");
        for (String medium : new String[]{CoolingProfiles.WATER, CoolingProfiles.SNOW}) {
            var rejected = Treatments.observe(helper.getLevel(), partial.copy(), profiles.medium(medium), 900, 899, 64);
            helper.assertTrue(Treatments.marker(rejected).isEmpty() && rejected.getCount() == 2
                    && rejected.getItem() == Items.PRISMARINE_SHARD, "changed a worked batch");
        }
        var stale = partial.copy();
        slots.remember(stale, slots.anvilRecipe(stale), 99);
        var invalid = Treatments.observe(helper.getLevel(), stale, profiles.medium(CoolingProfiles.ICE), 900, 899, 64);
        helper.assertTrue(Treatments.marker(invalid).isEmpty(), "invalid progress survived treatment");
        helper.assertTrue(!slots.insert(anvil, slots.copy(partial, 1), false), "split progress accepted");
        var top = helper.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK,
                helper.absolutePos(pos), net.minecraft.core.Direction.UP);
        var resource = net.neoforged.neoforge.transfer.item.ItemResource.of(partial);
        helper.assertTrue(top != null && top.isValid(0, resource), "whole workpiece validity");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(top.insert(0, resource, 1, tx) == 0, "partial batch accepted");
            helper.assertTrue(top.insert(0, resource, 2, tx) == 2, "whole batch reheat");
            tx.commit();
        }
        var automation = new StationSlots<ItemStack>(slots, () -> "kiln", () -> {});
        helper.assertTrue(automation.extract(0, 1, false, false) == 0, "automation split unfinished batch");
        helper.assertTrue(slots.insert(anvil, slots.take(), false) && slots.strike("bend", now + 1), "resume batch");
        helper.assertTrue(slots.take().getItem() == Items.PRISMARINE_CRYSTALS, "wrong batch result");
        helper.assertTrue(slots.insert(anvil, new ItemStack(Items.ECHO_SHARD), false), "overlap input");
        helper.assertTrue(!slots.strike("draw", now + 2) && slots.strike("flatten", now + 2), "priority action");
        helper.assertTrue(slots.strike("flatten", now + 3) && slots.take().getItem() == Items.DIAMOND, "priority result");
        helper.assertTrue(slots.insert(anvil, new ItemStack(Items.FLINT), false), "fallback input");
        helper.assertTrue(slots.strike("draw", now + 4) && !slots.strike("bend", now + 4), "manual tick limit");
        helper.assertTrue(slots.strike("flatten", now + 5) && slots.take().getItem() == Items.GRAVEL, "manual work");
        helper.succeed();
    }

    private static void catalysts(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("pottery_wheel")));
        var wheel = helper.getBlockEntity(pos, ManualStationEntity.class);
        var inventory = wheel.automation;
        var slots = wheel.slots;
        var stick = new ItemStack(Items.STICK, 3);
        var action = ManualInventory.Action.NONE;
        helper.assertTrue(inventory.insert(0, new ItemStack(Items.EMERALD), 1, false, false) == 1, "wheel input");
        helper.assertTrue(!slots.interact("pottery_wheel", ItemStack.EMPTY, false, false, action, 1, s -> {}),
                "missing catalyst allowed");
        helper.assertTrue(inventory.insert(1, new ItemStack(Items.FLINT), 1, false, false) == 0, "other station catalyst");
        helper.assertTrue(inventory.insert(2, stick, 1, false, false) == 0, "wheel accepted fuel");
        Runnable undo = inventory.snapshot();
        helper.assertTrue(inventory.insert(1, stick, 1, false, false) == 1, "catalyst insert");
        undo.run();
        helper.assertTrue(slots.catalyst.isEmpty(), "rolled back catalyst remained");
        slots.interact("pottery_wheel", stick, false, false, action, 2, s -> {});
        slots.interact("pottery_wheel", ItemStack.EMPTY, false, false, action, 3, s -> {});
        helper.assertTrue(slots.output.getItem() == Items.DIAMOND && slots.catalyst.getCount() == 1
                && stick.getCount() == 2, "reusable catalyst");
        inventory.extract(3, 1, false, false);
        inventory.insert(0, new ItemStack(Items.AMETHYST_SHARD), 1, false, false);
        slots.interact("pottery_wheel", ItemStack.EMPTY, false, false, action, 4, s -> {});
        helper.assertTrue(slots.output.getItem() == Items.DIAMOND, "specific catalyst lost priority");
        inventory.extract(3, 1, false, false);
        inventory.insert(0, new ItemStack(Items.GOLD_BLOCK), 1, false, false);
        helper.assertTrue(!slots.interact("pottery_wheel", ItemStack.EMPTY, false, false, action, 5, s -> {}),
                "insufficient catalyst");
        inventory.insert(1, stick, 2, false, false);
        slots.interact("pottery_wheel", ItemStack.EMPTY, false, false, action, 6, s -> {});
        helper.assertTrue(slots.output.getItem() == Items.IRON_INGOT && slots.catalyst.getCount() == 1, "consumption");
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("stone_anvil")));
        var anvil = ((HeatStationEntity) helper.getLevel().getBlockEntity(helper.absolutePos(pos))).slots;
        anvil.insert(HeatInventory.Station.STONE_ANVIL, new ItemStack(Items.COAL), false);
        helper.assertTrue(!anvil.strike("draw", 1), "missing anvil catalyst");
        var flint = new ItemStack(Items.FLINT, 2);
        anvil.insert(HeatInventory.Station.STONE_ANVIL, flint, false);
        anvil.insert(HeatInventory.Station.STONE_ANVIL, flint, false);
        helper.assertTrue(anvil.strike("draw", 2) && anvil.mold.isEmpty() && flint.isEmpty()
                && anvil.output.getItem() == Items.IRON_INGOT, "anvil catalyst consumption");
        helper.succeed();
    }

    private static void treatments(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("kiln")));
        var kiln = helper.getBlockEntity(pos, HeatStationEntity.class);
        var level = helper.getLevel();
        var water = new CoolingProfiles().medium(CoolingProfiles.WATER);
        var air = new CoolingProfiles().medium(CoolingProfiles.AIR);
        var iron = new ItemStack(Items.IRON_NUGGET, 4);
        HotItems.heat(iron, 900, 10);
        var selected = Treatments.observe(level, iron, water, 900, 897, 64);
        helper.assertTrue(selected.getItem() == Items.IRON_NUGGET && !Treatments.locked(selected), "early treatment");
        BlockPos wheelPos = new BlockPos(1, 1, 2);
        helper.setBlock(wheelPos, BuiltInRegistries.BLOCK.getValue(id("pottery_wheel")));
        var coolingWheel = helper.getBlockEntity(wheelPos, ManualStationEntity.class);
        checkProtectedUse(helper, wheelPos, coolingWheel);
        coolingWheel.slots.input = selected.copy();
        HotItems.heat(coolingWheel.slots.input, 790, level.getGameTime());
        coolingWheel.coolWheel();
        helper.assertTrue(coolingWheel.slots.input.getItem() == Items.GOLD_NUGGET
                && coolingWheel.slots.input.getCount() == 2, "wheel ignored pending cooling");
        var gold = Treatments.observe(level, selected.copy(), air, 801, 800, 64);
        helper.assertTrue(gold.getItem() == Items.GOLD_NUGGET && gold.getCount() == 2, "priority and batch size");
        helper.assertTrue(Treatments.locked(gold) && "quenched".equals(Treatments.marker(gold)), "lost lock or marker");
        HotItems.clear(gold);
        helper.assertTrue(Treatments.locked(gold) && !HotItems.hasHeat(gold), "cooling removed lock");
        var copper = new ItemStack(Items.COPPER_INGOT);
        HotItems.heat(copper, 900, 10);
        var locked = Treatments.observe(level, copper, water, 900, 898, 64);
        kiln.slots.heat(locked, 1050, 10);
        helper.assertTrue(Treatments.locked(locked) && HotItems.heat(locked, 10) == 900, "reheated locked item");
        var pending = new ItemStack(Items.COPPER_INGOT);
        HotItems.heat(pending, 900, level.getGameTime() - 5, 1100, 3600);
        kiln.slots.input = Treatments.observe(level, pending, water, 900, 900, 1);
        helper.assertTrue(!Treatments.locked(kiln.slots.input), "treatment completed before the threshold");
        kiln.slots.burn = 20;
        kiln.advance();
        helper.assertTrue(Treatments.locked(kiln.slots.input)
                && HotItems.heat(kiln.slots.input, level.getGameTime()) < 899 && kiln.slots.burn == 19,
                "kiln reheated a workpiece before resolving its pending treatment");
        kiln.slots.input = ItemStack.EMPTY;
        var emerald = new ItemStack(Items.EMERALD);
        HotItems.heat(emerald, 900, 10);
        var limited = Treatments.observe(level, emerald, water, 900, 898, 1);
        helper.assertTrue(limited.getItem() == Items.EMERALD && limited.getCount() == 1, "slot overflow");
        var expanded = Treatments.observe(level, emerald, water, 900, 898, 64);
        helper.assertTrue(expanded.getCount() == 2 && expanded.getItem() == Items.GOLD_NUGGET, "valid expansion");
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("crucible_furnace")));
        var furnace = helper.getBlockEntity(pos, HeatStationEntity.class);
        var mold = new ItemStack(BuiltInRegistries.ITEM.getValue(id("casting_mold")));
        long now = level.getGameTime();
        HotItems.heat(mold, 900, now - 1, 1100, 900);
        var snow = new CoolingProfiles().medium(CoolingProfiles.SNOW);
        furnace.slots.mold = Treatments.observe(level, mold, snow, 900, 900, 1);
        furnace.slots.output = furnace.slots.mold.copy();
        furnace.slots.fuel = furnace.slots.mold.copy();
        furnace.advance();
        helper.assertTrue(furnace.slots.mold.getItem() == mold.getItem() && furnace.slots.mold.getCount() == 1,
                "single catalyst slot expanded");
        for (var result : new ItemStack[]{furnace.slots.output, furnace.slots.fuel})
            helper.assertTrue(result.getItem() == Items.COPPER_INGOT && result.getCount() == 2 && Treatments.locked(result),
                    "station failed to apply pending treatment");
        helper.setBlock(pos, net.minecraft.world.level.block.Blocks.WATER_CAULDRON.defaultBlockState()
                .setValue(net.minecraft.world.level.block.LayeredCauldronBlock.LEVEL, 3));
        var at = helper.absolutePos(pos);
        HotItems.heat(copper, 900, now - 1);
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, at.getX() + .5, at.getY() + .4, at.getZ() + .5, copper);
        DroppedHeat.observe(drop);
        helper.assertTrue(Treatments.locked(drop.getItem()) && "custom_water".equals(Treatments.marker(drop.getItem())),
                "cauldron failed to apply the higher-priority water profile to dropped copper");
        var diamond = new ItemStack(Items.DIAMOND);
        diamond.set(net.minecraft.core.component.DataComponents.MAX_STACK_SIZE, 2);
        HotItems.heat(diamond, 900, now);
        var invalid = Treatments.observe(level, diamond, water, 900, 898, 64);
        helper.assertTrue(invalid.getItem() == Items.DIAMOND && Treatments.marker(invalid).isEmpty(),
                "damageable result accepted inherited stack size");
        var quartz = new ItemStack(Items.QUARTZ);
        HotItems.heat(quartz, 900, now);
        var decorated = Treatments.observe(level, quartz, water, 900, 898, 64);
        helper.assertTrue(decorated.getItem() == Items.AMETHYST_SHARD && decorated.getMaxStackSize() == 8
                && decorated.getHoverName().getString().equals("Tempered") && HotItems.hasHeat(decorated)
                && kiln.slots.worked(decorated) == 0, "component result lost heat or invented work");
        helper.succeed();
    }

    private static void windows(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("kiln")));
        var kiln = helper.getBlockEntity(pos, HeatStationEntity.class);
        ItemStack gold = new ItemStack(Items.GOLD_INGOT);
        helper.assertTrue(kiln.slots.capacity(gold) == 240, "longest matching window");
        helper.assertTrue(kiln.slots.capacity(new ItemStack(Items.BRICK)) == 0, "cold-only kiln input");
        kiln.slots.heat(gold, 500, 10);
        ItemStack result = new ItemStack(Items.GOLD_NUGGET);
        kiln.slots.copyHeat(gold.copy(), result, 10);
        helper.assertTrue(HotItems.capacity(result) == 240, "lost forged heat window");
        helper.assertTrue(HotItems.heat(result, 250) == 20, "forged stack did not cool");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COAL));
        helper.useBlock(pos, player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.PRISMARINE_CRYSTALS, 2));
        helper.useBlock(pos, player);
        helper.useBlock(pos, player);
        helper.assertTrue(kiln.slots.burn > 0 && player.getMainHandItem().getCount() == 1, "tagged igniter consumption");
        helper.assertTrue(WorkshopItems.tagged(new ItemStack(Items.BLAZE_ROD), "charcoal_igniters")
                && WorkshopItems.tagged(new ItemStack(Items.IRON_HOE), "resin_tapping_tools"), "missing tool tags");
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("stone_anvil")));
        var anvil = helper.getBlockEntity(pos, HeatStationEntity.class);
        helper.assertTrue(anvil.slots.insert(HeatInventory.Station.STONE_ANVIL, new ItemStack(Items.BRICK), false),
                "cold forging blocked");
        ItemStack hammer = new ItemStack(Items.IRON_AXE);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, hammer);
        anvil.interact(player, HeatInventory.Station.STONE_ANVIL, "draw");
        helper.assertTrue(hammer.getDamageValue() == 1 && !anvil.slots.output.isEmpty(), "tagged hammer did not strike");
        helper.assertTrue(!HotItems.hasHeat(anvil.slots.output), "cold forge output carries heat");
        helper.succeed();
    }

    private static void heating(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("kiln")));
        var kiln = helper.getBlockEntity(pos, HeatStationEntity.class);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack fuel = new ItemStack(Items.LAVA_BUCKET);
        player.setItemInHand(InteractionHand.MAIN_HAND, fuel);
        helper.useBlock(pos, player);
        helper.assertTrue(fuel.isEmpty() && kiln.slots.burn == 0, "fuel auto-lit");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FIRE_CHARGE, 2));
        helper.useBlock(pos, player);
        helper.useBlock(pos, player);
        helper.assertTrue(kiln.slots.burn == 20000 && kiln.slots.fuel.getItem() == Items.BUCKET,
                "lava fuel or container lost");
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "second ignition consumed charge");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COPPER_INGOT, 2));
        helper.useBlock(pos, player);
        helper.assertTrue(player.getMainHandItem().getCount() == 1 && kiln.slots.input.getCount() == 1
                && kiln.slots.space(HeatInventory.Station.KILN, player.getMainHandItem()) == 0,
                "kiln exceeded one workpiece");
        // The rejected second insertion falls through to collection, even with a nonempty hand.
        helper.useBlock(pos, player);
        helper.assertTrue(kiln.slots.input.isEmpty() && player.getInventory().countItem(Items.COPPER_INGOT) == 2,
                "kiln failed to return exactly one cold workpiece");
        helper.useBlock(pos, player);
        helper.assertTrue(kiln.slots.input.getCount() == 1, "kiln reload failed");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        helper.runAfterDelay(601, () -> {
            helper.assertTrue(helper.getBlockState(pos).getValue(HeatStation.LIGHT) == 12, "kiln heat light");
            helper.useBlock(pos, player);
            helper.assertTrue(!kiln.slots.input.isEmpty(), "unprotected hot collection");
            ItemStack tongs = new ItemStack(BuiltInRegistries.ITEM.getValue(id("primitive_tongs")));
            player.setItemInHand(InteractionHand.OFF_HAND, tongs);
            helper.useBlock(pos, player);
            helper.assertTrue(kiln.slots.input.isEmpty() && kiln.slots.burn > 0 && tongs.getDamageValue() == 0 && !HotItems.payload(tongs).isEmpty(),
                    "tongs or fuel lifetime");
            helper.succeed();
        });
    }

    private static void casting(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("crucible_furnace")));
        var furnace = helper.getBlockEntity(pos, HeatStationEntity.class);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        checkProtectedUse(helper, pos, null);
        for (ItemStack stack : new ItemStack[]{new ItemStack(Items.COAL), new ItemStack(Items.FLINT_AND_STEEL)}) {
            player.setItemInHand(InteractionHand.MAIN_HAND, stack);
            int count = stack.getCount();
            for (int i = 0; i < count; i++) helper.useBlock(pos, player);
        }
        helper.assertTrue(furnace.slots.burn == 1600 && player.getMainHandItem().getDamageValue() == 1,
                "coal duration or striker damage");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var bellows = BuiltInRegistries.BLOCK.getValue(id("bellows")).defaultBlockState();
        int food = player.getFoodData().getFoodLevel();
        helper.setBlock(pos.south(), bellows.setValue(HeatStation.FACING, net.minecraft.core.Direction.SOUTH));
        helper.useBlock(pos.south(), player);
        helper.assertTrue(furnace.slots.air.amount == 0 && player.getFoodData().getFoodLevel() == food, "backwards bellows");
        if (Boolean.getBoolean("firstworks.testJade")) {
            var data = new net.minecraft.nbt.CompoundTag();
            JadePlugin.collect(data, helper.getBlockEntity(pos.south(), HeatStationEntity.class));
            helper.assertTrue(data.getStringOr("firstworksLine1", "").equals("jade.firstworks.bellows.disconnected"),
                    "Jade bellows direction");
        }
        var pipe = BuiltInRegistries.BLOCK.getValue(id("tuyere"));
        helper.assertTrue(pipe.asItem() == BuiltInRegistries.ITEM.getValue(id("tuyere")), "Missing Air Pipe block item");
        helper.setBlock(pos.south(), pipe);
        helper.setBlock(pos.south().above(), pipe);
        var remote = pos.south().above().east();
        helper.setBlock(remote, bellows.setValue(HeatStation.FACING, net.minecraft.core.Direction.WEST));
        helper.useBlock(remote, player);
        helper.assertTrue(furnace.slots.air.amount == 250 && player.getFoodData().getFoodLevel() == food - 1,
                "Bellows failed to route through vertical elbow");
        helper.setBlock(pos.south(), net.minecraft.world.level.block.Blocks.AIR);
        helper.assertTrue(TuyereBlock.network(helper.getLevel(), helper.absolutePos(pos.south().above())).sinks.isEmpty(),
                "Removed pipe retained an outlet");
        furnace.slots.air.amount = 0;
        player.getFoodData().setFoodLevel(food);
        helper.setBlock(pos.south(), bellows.setValue(HeatStation.FACING, net.minecraft.core.Direction.NORTH));
        helper.useBlock(pos.south(), player);
        helper.useBlock(pos.south(), player);
        helper.assertTrue(furnace.slots.air.amount == 250 && player.getFoodData().getFoodLevel() == food - 1, "bellows cooldown");
        if (Boolean.getBoolean("firstworks.testJade")) {
            var data = new net.minecraft.nbt.CompoundTag();
            JadePlugin.collect(data, helper.getBlockEntity(pos.south(), HeatStationEntity.class));
            helper.assertTrue(data.getStringOr("firstworksLine0", "").equals("jade.firstworks.bellows.air_reserve|0|500"),
                    "Jade bellows direction");
            helper.assertTrue(data.getStringOr("firstworksLine1", "").equals("jade.firstworks.air.production|250"),
                    "Jade furnace air reserve");
        }
        helper.assertTrue(helper.getBlockEntity(pos.south(), HeatStationEntity.class).snapshot().step == 1,
                "backwards or rejected stroke animated");
        var vessel = pos.above();
        var target = pos.east();
        helper.setBlock(vessel, BuiltInRegistries.BLOCK.getValue(id("crucible")));
        helper.setBlock(vessel.east(), BuiltInRegistries.BLOCK.getValue(id("pouring_spout")).defaultBlockState()
                .setValue(CastingBlock.STAGE, 5));
        helper.setBlock(target, BuiltInRegistries.BLOCK.getValue(id("casting_mold")));
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RAW_COPPER, 3));
        for (int i = 0; i < 3; i++) helper.useBlock(vessel, player);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "Copper charge rejected");
        furnace.slots.temperature = 800;
        var state = helper.getBlockState(vessel);
        for (int i = 0; i < 5; i++) ((CastingBlock) state.getBlock()).tick(helper.getBlockState(vessel),
                helper.getLevel(), helper.absolutePos(vessel), helper.getLevel().getRandom());
        CastingEntity crucible = helper.getBlockEntity(vessel, CastingEntity.class);
        helper.assertTrue(Foundry.BILLET.equals(crucible.contents.item), "Crude billet missing");
        furnace.slots.temperature = 1100;
        ((CastingBlock) state.getBlock()).tick(helper.getBlockState(vessel), helper.getLevel(),
                helper.absolutePos(vessel), helper.getLevel().getRandom());
        CastingEntity mold = helper.getBlockEntity(target, CastingEntity.class);
        helper.assertTrue(crucible.contents.amount == 0 && mold.contents.amount == 144
                && Foundry.COPPER.equals(mold.contents.fluid), "Incorrect pour");
        helper.runAfterDelay(81, () -> {
            helper.useBlock(target, player);
            helper.assertTrue(mold.contents.amount == 0 && player.getInventory().countItem(Items.COPPER_INGOT) == 1,
                    "Ingot missing after cooling");
            helper.succeed();
        });
    }

    private static void ochre(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack knife = new ItemStack(BuiltInRegistries.ITEM.getValue(id("copper_knife")));
        var clay = net.minecraft.world.level.block.Blocks.CLAY;
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        var ochre = BuiltInRegistries.ITEM.getValue(id("raw_ochre"));
        clay.playerDestroy(helper.getLevel(), player, helper.absolutePos(pos), clay.defaultBlockState(), null, knife.copy());
        helper.assertItemEntityNotPresent(ochre, pos, 2);
        helper.assertItemEntityCountIs(Items.CLAY_BALL, pos, 2, 4);
        helper.assertTrue(knife.getDamageValue() == 0, "unexpected knife wear from loot");
        helper.succeed();
    }

    private static void charcoal(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var level = helper.getLevel();
        var logs = net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState();
        var dirt = net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState();
        for (int x = 0; x <= 3; x++) {
            for (int z = 0; z <= 3; z++) {
                for (int y = 0; y <= 2; y++) {
                    boolean log = y == 1 && x >= 1 && x <= 2 && z >= 1 && z <= 2;
                    helper.setBlock(new BlockPos(x, y, z), log ? logs : dirt);
                }
            }
        }
        helper.setBlock(pos.above(), net.minecraft.world.level.block.Blocks.AIR);
        var world = MoundData.view(level);
        BlockPos origin = helper.absolutePos(pos);
        var data = new CharcoalMounds();
        var start = new CharcoalMounds.Pos(origin.getX(), origin.getY(), origin.getZ());
        var opening = new CharcoalMounds.Pos(origin.getX(), origin.getY() + 1, origin.getZ());
        helper.assertTrue(data.ignite(world, start, opening, 0) == CharcoalMounds.Probe.LIT, "mound shell");
        helper.setBlock(pos.above(), dirt);
        data.tick(world, 1);
        data.tick(world, 6001);
        BlockPos pile = null;
        for (int x = 1; x <= 2; x++) {
            for (int z = 1; z <= 2; z++) {
                BlockPos candidate = new BlockPos(x, 1, z);
                if (helper.getBlockState(candidate).getBlock() instanceof CharcoalPile) pile = candidate;
                else helper.assertTrue(helper.getBlockState(candidate).isAir(), "unconsumed log");
            }
        }
        helper.assertTrue(pile != null && helper.getBlockState(pile).getValue(CharcoalPile.AMOUNT) == 3, "charcoal yield");
        helper.setBlock(pile.above(), net.minecraft.world.level.block.Blocks.AIR);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHARCOAL, 2));
        helper.useBlock(pile, player);
        helper.useBlock(pile, player);
        helper.assertTrue(helper.getBlockState(pile).getValue(CharcoalPile.AMOUNT) == 4
                && player.getMainHandItem().getCount() == 1, "pile capacity");
        level.destroyBlock(helper.absolutePos(pile), true, player);
        helper.assertItemEntityCountIs(Items.CHARCOAL, pile, 2, 4);
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static void animals(GameTestHelper helper) {
        var level = helper.getLevel();
        var cowType = (EntityType<net.minecraft.world.entity.animal.cow.Cow>)
                BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:cow"));
        var cow = helper.spawn(cowType, new BlockPos(1, 1, 1));
        var drops = new java.util.ArrayList<net.minecraft.world.entity.item.ItemEntity>();
        drops.add(new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(Items.LEATHER, 2)));
        var event = new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(
                cow, cow.damageSources().generic(), drops, false);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(drops.size() == 2, "cow loot count");
        var hide = drops.get(0).getItem();
        helper.assertTrue(hide.getItem() == BuiltInRegistries.ITEM.getValue(id("raw_hide")) && hide.getCount() == 2,
                "cow leather stack replacement");
        var bones = drops.get(1).getItem();
        helper.assertTrue(bones.getItem() == Items.BONE && bones.getCount() >= 1 && bones.getCount() <= 2, "cow bones");
        var pig = (net.minecraft.world.entity.LivingEntity) helper.spawn(BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:pig")), new BlockPos(2, 1, 1));
        drops.clear();
        drops.add(new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(Items.LEATHER)));
        drops.add(new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, hide.copy()));
        event = new net.neoforged.neoforge.event.entity.living.LivingDropsEvent(
                pig, pig.damageSources().generic(), drops, false);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(event);
        helper.assertTrue(drops.size() == 2 && drops.get(0).getItem().getItem() == hide.getItem()
                && drops.get(0).getItem().getCount() == 4 && drops.get(1).getItem().getItem() == Items.BONE
                && drops.get(1).getItem().getCount() == 6, "profile must replace leather and existing hides");
        helper.succeed();
    }

    private static void progression(GameTestHelper helper) {
        var recipes = helper.getLevel().getServer().getRecipeManager();
        for (String name : new String[]{"brick", "bricks", "white_bed", "black_bed", "white_wool_from_string",
                "copper_ingot_from_smelting_raw_copper", "copper_ingot_from_blasting_deepslate_copper_ore"}) {
            helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, Identifier.parse("minecraft:" + name))).isEmpty(), name);
        }
        helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, id("smelt_lime_from_small_shell"))).isEmpty(),
                "empty shell tag must not register a recipe");
        if (net.minecraft.SharedConstants.getCurrentVersion().name().equals("26.2")) {
            var bookGrid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(
                    new ItemStack(Items.BOOK), WorkshopItems.INSTANCE.create("firstworks:plant_fibre")));
            var book = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                    bookGrid, helper.getLevel()).orElseThrow().value().assemble(bookGrid);
            var content = book.get(net.minecraft.core.component.DataComponents.WRITTEN_BOOK_CONTENT);
            helper.assertTrue(book.getItem() == Items.WRITTEN_BOOK && content != null && content.pages().size() >= 298,
                    "field guide content");
        }
        String rock = "minecraft:cobblestone";
        String stick = "minecraft:stick";
        String air = "minecraft:air";
        String cord = "firstworks:crude_cordage";
        String dough = "firstworks:dough";
        String wheat = "minecraft:wheat";
        String iron = "minecraft:iron_ingot";
        String string = "minecraft:string", twine = "firstworks:twine";
        craft(helper, "firstworks:rope", string, twine, "minecraft:rabbit_hide", air, air, air, air, air, air);
        craft(helper, "firstworks:hand_spindle", "minecraft:flint", cord, air, air, stick, air, air, air, air);
        craft(helper, "firstworks:basket", stick, "firstworks:rope", stick, twine, air, string, stick, twine, stick);
        craft(helper, null, rock, rock, rock, rock, air, rock, rock, rock, rock);
        craft(helper, "minecraft:furnace", rock, rock, rock, rock, "firstworks:copper_fasteners", rock, rock, rock, rock);
        if (Boolean.getBoolean("firstworks.testSettings")) {
            craft(helper, "minecraft:stone_pickaxe", rock, rock, rock, air, stick, air, air, stick, air);
            craft(helper, null, rock, rock, rock, cord, stick, air, air, stick, air);
            craft(helper, "minecraft:bread", wheat, wheat, wheat, air, air, air, air, air, air);
            craft(helper, "minecraft:iron_pickaxe", iron, iron, iron, "firstworks:rope", stick, "firstworks:copper_fasteners", air, stick, air);
            helper.succeed();
            return;
        }
        craft(helper, null, rock, rock, rock, air, stick, air, air, stick, air);
        craft(helper, "minecraft:stone_pickaxe", rock, rock, rock, cord, stick, air, air, stick, air);
        craft(helper, null, air, iron, air, iron, air, air, air, air, air);
        craft(helper, "minecraft:shears", air, iron, air, iron, "firstworks:copper_fasteners", air, air, air, air);
        craft(helper, null, iron, iron, iron, "firstworks:rope", stick, air, air, stick, air);
        craft(helper, null, iron, iron, iron, cord, stick, air, air, stick, air);
        craft(helper, "minecraft:iron_pickaxe", iron, iron, iron, "firstworks:rope", stick, "firstworks:copper_fasteners", air, stick, air);
        craft(helper, null, wheat, wheat, wheat, air, air, air, air, air, air);
        craft(helper, "minecraft:bread", dough, dough, dough, air, air, air, air, air, air);
        craft(helper, "firstworks:dough", "minecraft:paper", "minecraft:paper", "minecraft:paper",
                "minecraft:water_bucket", air, air, air, air, air);
        String copper = "minecraft:copper_ingot";
        craft(helper, null, copper, copper, copper, air, stick, air, air, stick, air);
        craft(helper, "minecraft:copper_pickaxe", copper, copper, copper, "firstworks:rope", stick, "firstworks:copper_fasteners", air, stick, air);
        String milk = "minecraft:milk_bucket", sugar = "minecraft:sugar", flour = "firstworks:flour";
        for (String egg : new String[]{"minecraft:egg", "minecraft:blue_egg", "minecraft:brown_egg"})
            craft(helper, "minecraft:cake", milk, milk, milk, sugar, egg, sugar, flour, flour, flour);
        helper.succeed();
    }

    private static void checkProtectedUse(GameTestHelper helper, BlockPos pos, ManualStationEntity wheel) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.OFF_HAND, WorkshopItems.INSTANCE.create("firstworks:primitive_tongs"));
        var target = helper.absolutePos(pos);
        var click = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(target),
                net.minecraft.core.Direction.UP, target, false);
        var retrieve = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, target, click);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(retrieve);
        helper.assertTrue(retrieve.getUseBlock() == net.minecraft.util.TriState.TRUE, "sneak retrieval with tongs");
        if (wheel != null) {
            var clay = WorkshopItems.INSTANCE.create("firstworks:refractory_clay");
            player.setItemInHand(InteractionHand.MAIN_HAND, clay);
            for (int attempt = 0; attempt < 3; attempt++) {
                var hit = attempt == 0 ? click.withDirection(net.minecraft.core.Direction.NORTH) : click;
                if (attempt == 2) wheel.slots.input = clay.copy();
                var load = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, target, hit);
                net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(load);
                helper.assertTrue((load.getUseBlock() == net.minecraft.util.TriState.TRUE) == (attempt == 1), "wheel sneak load " + attempt);
            }
            wheel.slots.input = ItemStack.EMPTY;
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        }
        var denied = new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(player, InteractionHand.MAIN_HAND, target, click);
        denied.setUseBlock(net.minecraft.util.TriState.FALSE);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(denied);
        helper.assertTrue(denied.getUseBlock() == net.minecraft.util.TriState.FALSE, "overrode denied interaction");
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(false);
    }

    private static void craft(GameTestHelper helper, String result, String... names) {
        var level = helper.getLevel();
        var recipes = level.getServer().getRecipeManager();
        var stacks = java.util.Arrays.stream(names).map(name -> new ItemStack(
                BuiltInRegistries.ITEM.getValue(Identifier.parse(name)))).toList();
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, stacks);
        var match = recipes.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, grid, level);
        if (result == null) helper.assertTrue(match.isEmpty(), "unexpected recipe " + match);
        else {
            var output = match.orElseThrow(() -> new AssertionError("Missing craft " + result + " " + java.util.Arrays.toString(names))).value().assemble(grid);
            helper.assertTrue(output.getItem() == BuiltInRegistries.ITEM.getValue(Identifier.parse(result)), result);
        }
    }

    private static boolean woodFixture() {
        return Boolean.getBoolean("firstworks.testScripts") || Boolean.getBoolean("firstworks.testConfiguredWood");
    }

    private static String woodNamespace() {
        return Boolean.getBoolean("firstworks.testConfiguredWood") ? "packtest:" : "kubejs:";
    }

    private static void datapack(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(woodFixture()
                ? Identifier.parse(woodNamespace() + "smoked_oak_barrel") : id("barrel")));
        var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
        var slots = barrel.slots;
        var emerald = new ItemStack(Items.EMERALD, 3);
        helper.assertTrue(ProcessRecipe.capacity(helper.getLevel(), emerald) == 0
                && ProcessRecipe.batchLimit(helper.getLevel(), emerald) == 0, "plain item matched named anvil input");
        emerald.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Named input"));
        helper.assertTrue(ProcessRecipe.capacity(helper.getLevel(), emerald) == 777
                && ProcessRecipe.batchLimit(helper.getLevel(), emerald) == 3, "named anvil input ignored");
        var namedRecipe = ProcessRecipe.previewForge(helper.getLevel(), emerald);
        String signature = HeatInventory.signature(namedRecipe);
        helper.assertTrue(ProcessRecipe.liveBatch(helper.getLevel(), emerald, emerald.copy(), 3, 1, signature),
                "valid named forge batch rejected");
        helper.assertTrue(!ProcessRecipe.liveBatch(helper.getLevel(), emerald, new ItemStack(Items.EMERALD, 3), 3, 1, signature),
                "cooling stripped required name from a worked batch");
        var custom = ProcessRecipe.spin(helper.getLevel(), new ItemStack(Items.FLINT));
        helper.assertTrue(custom != null && custom.work == 32
                && ProcessRecipe.result(custom).getHoverName().getString().equals("Pack result"), "default spinning recipe");
        helper.assertTrue(ProcessRecipe.spin(helper.getLevel(), new ItemStack(Items.BRICK)) == null
                && ProcessRecipe.spin(helper.getLevel(), ProcessRecipe.result(custom)) == custom,
                "component ingredient accepted a plain brick or rejected the named one");
        var tanks = new BarrelFluids(barrel, null);
        var registry = helper.getLevel().registryAccess();
        var blockTag = new NativeIngredient(new com.google.gson.Gson().fromJson(
                "{type:'neoforge:block_tag',tag:'minecraft:logs'}", com.google.gson.JsonObject.class),
                registry.createSerializationContext(com.mojang.serialization.JsonOps.INSTANCE));
        helper.assertTrue(blockTag.matches(new ItemStack(Items.OAK_LOG)) && !blockTag.matches(new ItemStack(Items.DIRT)),
                "registered block tag ingredient");
        var plain = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA);
        var patch = net.minecraft.core.component.DataComponentPatch.builder()
                .set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Batch")).build();
        var lava = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.LAVA, patch);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(tanks.insert(0, lava, 500, tx) == 500, "tagged fluid insertion");
        }
        helper.assertTrue(slots.process.amount(false) == 0 && slots.process.inputData == null, "rolled back fluid remained");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(tanks.insert(0, lava, 500, tx) == 500, "committed fluid insertion");
            helper.assertTrue(tanks.insert(0, plain, 1, tx) == 0, "mixed component data");
            tx.commit();
        }
        barrel.handleUpdateTag(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registry, barrel.getUpdateTag(registry)));
        helper.assertTrue(barrel.display instanceof BarrelView surface && patch.equals(surface.surfaceData)
                && surface.fluid.equals("minecraft:lava") && surface.surfaceAmount == 500, "wrong fluid render data");
        var snapshot = barrel.saveCustomOnly(registry);
        slots.process.inputData = null;
        barrel.loadCustomOnly(net.minecraft.world.level.storage.TagValueInput.create(
                net.minecraft.util.ProblemReporter.DISCARDING, registry, snapshot));
        helper.assertTrue(tanks.getResource(0).equals(lava), "component patch lost on reload");
        slots.input = new ItemStack(Items.DIRT, 2);
        slots.tick(true);
        helper.assertTrue(slots.process.progress == 0, "wrong lid started open recipe");
        slots.tick(false);
        helper.assertTrue(slots.process.progress == 1 && slots.output.isEmpty(), "open recipe failed to start");
        slots.tick(false);
        helper.assertTrue(slots.input.isEmpty() && slots.output.getItem() == Items.BRICK && slots.output.getCount() == 2
                && slots.output.getHoverName().getString().equals("Pack result") && slots.process.amount(false) == 0
                && slots.process.brewed == 250, "item and fluid results did not commit together");
        var water = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(tanks.extract(1, water, 250, tx) == 250, "wrong output fluid");
            tx.commit();
        }
        slots.output = ItemStack.EMPTY;
        ItemStack input = new ItemStack(Items.DIRT, 2);
        helper.assertTrue(slots.insert(input, false) && slots.insert(input, false), "test recipe was ignored");
        helper.assertTrue(input.isEmpty() && slots.process.fill(1000), "failed to load test ingredients");
        slots.tick(true);
        helper.assertTrue(slots.output.isEmpty(), "test recipe finished early");
        if (Boolean.getBoolean("firstworks.testJade")) {
            var data = new net.minecraft.nbt.CompoundTag();
            JadePlugin.collect(data, barrel);
            helper.assertTrue(data.getStringOr("firstworksLine0", "").equals("jade.firstworks.barrel.fluid_capacity|1000|4000"),
                    "Jade server data should include shared fluid capacity");
        }
        slots.tick(true);
        helper.assertTrue(slots.output.getItem() == Items.GRAVEL && slots.output.getCount() == 3
                && slots.process.water == 875 && slots.input.isEmpty(), "datapack recipe did not control processing");
        if (Boolean.getBoolean("firstworks.testScripts")) {
            var data = barrel.getPersistentData();
            helper.assertTrue(data.getBooleanOr("FirstworksScriptStarted", false)
                    && data.getBooleanOr("FirstworksScriptCompleted", false), "missing script callbacks");
            slots.output = ItemStack.EMPTY;
            slots.input = new ItemStack(Items.SAND, 2);
            slots.tick(true);
            slots.tick(true);
            helper.assertTrue(data.getBooleanOr("FirstworksScriptCancelled", false), "missing cancellation callback");
            helper.assertTrue(slots.process.cancelled && slots.output.isEmpty() && slots.input.getCount() == 2
                    && slots.process.water == 875, "script cancellation consumed ingredients");
        }
        if (woodFixture()) {
            for (String kind : new String[]{"loom", "barrel"}) {
                var key = Identifier.parse(woodNamespace() + "smoked_oak_" + kind);
                var block = BuiltInRegistries.BLOCK.getValue(key);
                helper.assertTrue(block != null && block.asItem() != Items.AIR, "missing scripted " + kind);
                var group = id(kind + "s");
                helper.assertTrue(block.defaultBlockState().is(net.minecraft.tags.TagKey.create(Registries.BLOCK, group))
                        && new ItemStack(block).is(net.minecraft.tags.TagKey.create(Registries.ITEM, group)),
                        "missing family tags " + key);
                var recipes = helper.getLevel().getServer().getRecipeManager();
                var disabled = Identifier.parse(woodNamespace() + "decorative_" + kind);
                helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, key)).isPresent(), "missing recipe " + key);
                helper.assertTrue(recipes.byKey(ResourceKey.create(Registries.RECIPE, disabled)).isEmpty(), "unexpected recipe " + disabled);
                helper.setBlock(pos, block);
                var entity = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
                helper.assertTrue(entity != null && entity.getType().isValid(block.defaultBlockState())
                        && (kind.equals("loom") ? entity instanceof WeavingLoomEntity : entity instanceof WorkshopBarrelEntity),
                        "invalid scripted block entity " + kind);
            }
        }
        helper.succeed();
    }

    private static void handheldMortar(GameTestHelper helper) {
        var player=helper.makeMockPlayer(GameType.SURVIVAL);
        var level=helper.getLevel();
        var tool=BuiltInRegistries.ITEM.getValue(id("mortar_and_pestle"));
        helper.assertTrue(tool instanceof HandheldMortar,"mortar item was not registered with handheld use");
        var stack=new ItemStack(tool);
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        player.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.BONE,2));
        int duration=tool.getUseDuration(stack,player);
        tool.use(level,player,InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem(),"mortar refused valid input");
        tool.releaseUsing(stack,level,player,duration-2);
        player.stopUsingItem();
        helper.runAfterDelay(4,() -> {
            tool.use(level,player,InteractionHand.MAIN_HAND);
            tool.releaseUsing(stack,level,player,duration-2);
            player.stopUsingItem();
            helper.assertTrue(!stack.isDamaged(), "Mortar worn before completion");
            helper.assertTrue(player.getOffhandItem().getCount()==2,"pounding consumed input before grinding");
            tool.use(level,player,InteractionHand.MAIN_HAND);
        });
        for (int i=0;i<32;i++) {
            int sample=i;
            helper.runAfterDelay(5+i,() -> tool.onUseTick(level,player,stack,duration-7-sample));
        }
        helper.runAfterDelay(37,() -> {
            helper.assertTrue(stack.getMaxDamage() == 128 && stack.getDamageValue() == 1, "Mortar must wear once");
            var pos = helper.absolutePos(new BlockPos(1, 1, 1));
            player.setShiftKeyDown(true);
            var hit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(
                    pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5), net.minecraft.core.Direction.UP, pos, false);
            stack.useOn(new net.minecraft.world.item.context.UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            var drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(pos), level, pos, level.getBlockEntity(pos));
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(tool) && drops.get(0).getDamageValue() == 1,
                    "Placed mortar lost wear " + drops);
            helper.assertTrue(player.getOffhandItem().getCount()==1 && player.getInventory().countItem(Items.BONE_MEAL)==3 && !player.isUsingItem(),"handheld batch did not consume exactly one bone and produce three bone meal");
            helper.succeed();
        });
    }

    private static void spindle(GameTestHelper helper) {
        checkSpindle(helper, "hand_spindle", 32);
        checkSpindle(helper, "copper_spindle", 24);
        helper.succeed();
    }

    private static void checkSpindle(GameTestHelper helper, String name, int ticks) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var tool = BuiltInRegistries.ITEM.getValue(id(name));
        var fibre = BuiltInRegistries.ITEM.getValue(id("retted_fibre"));
        var twine = BuiltInRegistries.ITEM.getValue(id("twine"));
        var stack = new ItemStack(tool);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(fibre, 2));
        tool.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.isUsingItem(), "spindle refused valid input");
        int remaining = tool.getUseDuration(stack, player);
        for (int i = 0; i < ticks; i++) tool.onUseTick(helper.getLevel(), player, stack, remaining--);
        helper.assertTrue(player.getOffhandItem().getCount() == 2 && stack.getDamageValue() == 0, "spun early");
        tool.onUseTick(helper.getLevel(), player, stack, remaining);
        helper.assertTrue(player.getOffhandItem().isEmpty() && player.getInventory().countItem(twine) == 2
                && stack.getDamageValue() == 1 && !player.isUsingItem(), "spinning cost or output mismatch");
    }

    private static void carried(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var level = helper.getLevel();
        var billet = BuiltInRegistries.ITEM.getValue(id("cast_copper_billet"));
        var stack = new ItemStack(billet);
        HotItems.heat(stack, 500, 100, 1100, 3600);
        HotItems.carried(stack, 100, "minecraft:overworld", -.5, false);
        HotItems.carried(stack, 105, "minecraft:overworld", -.5, false);
        helper.assertTrue(HotItems.heatedAt(stack) == 100, "unchanged inventory observation reset clock");
        HotItems.carried(stack, 110, "minecraft:overworld", .5, false);
        helper.assertTrue(HotItems.heatedAt(stack) == 110, "biome change did not update cooling");
        HotItems.carried(stack, 120, "minecraft:overworld", -.5, true);
        var moved = stack.copy();
        HotItems.carried(moved, 90000, "minecraft:the_nether", 2, false);
        helper.assertTrue(Math.abs(HotItems.heat(moved, 90000) - 491) < .001, "world clock leaked across transfer");
        helper.assertTrue(Math.abs(HotItems.heat(moved, 90020) - 488) < .001, "new biome rate");
        HotItems.carried(moved, 95000, "minecraft:the_nether", 2, false);
        helper.assertTrue(!HotItems.hasHeat(moved), "stale carried heat");
        HotItems.heat(stack, 20, level.getGameTime());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        HotItems.observe(player, false);
        helper.assertTrue(!HotItems.hasHeat(player.getMainHandItem()), "cold inventory entry retained heat");
        helper.succeed();
    }

    private static void checkTongsRepair(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var recipe = net.minecraft.world.item.crafting.RepairItemRecipe.INSTANCE;
        for (int mask = 0; mask < 4; mask++) {
            ItemStack left = WorkshopItems.INSTANCE.create("firstworks:primitive_tongs");
            left.setDamageValue(40);
            ItemStack right = left.copy();
            if ((mask & 1) != 0) HotItems.savePayload(left, new ItemStack(Items.IRON_INGOT, 2));
            if ((mask & 2) != 0) HotItems.savePayload(right, new ItemStack(Items.GOLD_INGOT));
            var grid = net.minecraft.world.item.crafting.CraftingInput.of(2, 1, java.util.List.of(left, right));
            helper.assertTrue(recipe.matches(grid, helper.getLevel()) == (mask == 0), "Tongs crafting repair " + mask);
            for (var menu : java.util.List.of(new net.minecraft.world.inventory.AnvilMenu(1, player.getInventory()),
                    new net.minecraft.world.inventory.GrindstoneMenu(2, player.getInventory()))) {
                var previous = player.containerMenu;
                try {
                    player.containerMenu = menu;
                    ItemStack empty = left.copy();
                    HotItems.savePayload(empty, ItemStack.EMPTY);
                    menu.getSlot(0).set(empty.copy());
                    menu.getSlot(1).set(empty.copy());
                    if (menu.getSlot(2).getItem().isEmpty())
                        throw new AssertionError("Missing empty tongs repair " + menu.getClass().getSimpleName());
                    menu.getSlot(0).set(left.copy());
                    menu.getSlot(1).set(right.copy());
                    if (menu.getSlot(2).getItem().isEmpty() != (mask != 0))
                        throw new AssertionError("Tongs repair " + menu.getClass().getSimpleName() + " " + mask);
                } finally {
                    player.containerMenu = previous;
                }
            }
        }
    }

    private static void hotPickup(GameTestHelper helper) {
        checkTongsRepair(helper);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var level = helper.getLevel();
        var billet = BuiltInRegistries.ITEM.getValue(id("cast_copper_billet"));
        var smith = helper.makeMockPlayer(GameType.CREATIVE);
        smith.getAbilities().instabuild = true;
        var copperTool = new ItemStack(BuiltInRegistries.ITEM.getValue(id("copper_tongs")));
        smith.setItemInHand(InteractionHand.MAIN_HAND, copperTool);
        var pair = new ItemStack(billet, 2);
        HotItems.heat(pair, 900, level.getGameTime());
        var pile = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, pair);
        pile.setNoPickUpDelay();
        pile.playerTouch(smith);
        helper.assertTrue(!pile.isRemoved() && pile.getItem().getCount() == 1 && HotItems.payload(copperTool).is(billet),
                "Creative tongs bypassed hot drop");
        pile.playerTouch(smith);
        helper.assertTrue(!pile.isRemoved() && smith.getInventory().countItem(billet) == 0,
                "Full creative tongs swallowed another item");
        HotItems.discharge(smith, copperTool, ItemStack.EMPTY);
        helper.assertTrue(copperTool.getDamageValue() == 0, "Creative discharge wore tongs");

        var stack = new ItemStack(billet);
        HotItems.heat(stack, 500, level.getGameTime());
        var drop = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, stack);
        drop.setNoPickUpDelay();
        drop.playerTouch(player);
        helper.assertTrue(!drop.isRemoved() && player.getInventory().countItem(billet) == 0, "unsafe pickup");
        var tongs = new ItemStack(BuiltInRegistries.ITEM.getValue(id("primitive_tongs")));
        player.setItemInHand(InteractionHand.OFF_HAND, tongs);
        drop.playerTouch(player);
        helper.assertTrue(drop.isRemoved() && player.getInventory().countItem(billet) == 0 && HotItems.payload(tongs).is(billet), "protected pickup failed");
        helper.assertTrue(tongs.getDamageValue() == 0, "capture prematurely wore tongs");
        var another = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, HotItems.payload(tongs));
        another.setNoPickUpDelay();
        another.playerTouch(player);
        helper.assertTrue(!another.isRemoved() && HotItems.payload(tongs).getCount() == 1, "full tongs captured a second workpiece");
        var cold = new net.minecraft.world.entity.item.ItemEntity(level, 0, 0, 0, new ItemStack(billet));
        cold.setNoPickUpDelay();
        cold.playerTouch(player);
        helper.assertTrue(cold.isRemoved() && tongs.getDamageValue() == 0, "cold pickup wore tongs");
        var unloaded = HotItems.payload(tongs);
        player.getInventory().add(unloaded);
        HotItems.discharge(player, tongs, unloaded);
        helper.assertTrue(tongs.getDamageValue() == 1 && HotItems.payload(tongs).isEmpty(), "successful discharge did not wear exactly once");
        BlockPos wheelPos = new BlockPos(1, 1, 1);
        helper.setBlock(wheelPos, BuiltInRegistries.BLOCK.getValue(id("pottery_wheel")));
        var wheel = helper.getBlockEntity(wheelPos, ManualStationEntity.class);
        wheel.slots.output = new ItemStack(billet, 3);
        HotItems.heat(wheel.slots.output, 900, level.getGameTime());
        tongs.setDamageValue(tongs.getMaxDamage() - 1);
        wheel.interact(player, ItemStack.EMPTY, "pottery_wheel", ManualInventory.Action.NONE, level.getGameTime());
        helper.assertTrue(wheel.slots.output.getCount() == 2 && HotItems.payload(tongs).getCount() == 1,
                "pottery collection did not preserve remaining hot output");
        wheel.interact(player, new ItemStack(net.minecraft.world.item.Items.STICK), "pottery_wheel", ManualInventory.Action.NONE, level.getGameTime());
        helper.assertTrue(wheel.slots.output.getCount() == 2 && HotItems.payload(tongs).getCount() == 1 && !tongs.isEmpty(),
                "loaded last-use tongs were consumed or overfilled by pottery collection");
        var merged = new ItemStack(billet, 4);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, merged, tag -> tag.putString("FirstworksForge", "pack:recipe/subpath/2/flatten,draw"));
        helper.assertTrue(HotItems.workpieceCount(merged) == 2, "grip used entire merged forging stack instead of encoded batch");

        helper.succeed();
    }

    private static void quench(GameTestHelper helper) {
        var level = helper.getLevel();
        var billet = BuiltInRegistries.ITEM.getValue(id("cast_copper_billet"));
        BlockPos pos = new BlockPos(1, 1, 1);
        var at = helper.absolutePos(pos);
        long now = level.getGameTime();
        for (var medium : new net.minecraft.world.level.block.Block[]{net.minecraft.world.level.block.Blocks.WATER, net.minecraft.world.level.block.Blocks.ICE,
                net.minecraft.world.level.block.Blocks.SNOW_BLOCK, net.minecraft.world.level.block.Blocks.POWDER_SNOW, net.minecraft.world.level.block.Blocks.WATER_CAULDRON, net.minecraft.world.level.block.Blocks.POWDER_SNOW_CAULDRON}) {
            helper.setBlock(pos, medium);
            boolean solid = medium == net.minecraft.world.level.block.Blocks.ICE || medium == net.minecraft.world.level.block.Blocks.SNOW_BLOCK;
            var stack = new ItemStack(billet);
            HotItems.heat(stack, 500, now - 1);
            var drop = new net.minecraft.world.entity.item.ItemEntity(level,
                    at.getX() + .5, at.getY() + (solid ? 1 : .4), at.getZ() + .5, stack);
            DroppedHeat.observe(drop);
            DroppedHeat.observe(drop);
            // The test pack overrides the water tag for both exposed water and a filled cauldron.
            boolean water = medium == net.minecraft.world.level.block.Blocks.WATER
                    || medium == net.minecraft.world.level.block.Blocks.WATER_CAULDRON;
            double expected = water ? 495.5 : 497;
            helper.assertTrue(Math.abs(HotItems.heat(drop.getItem(), now) - expected) < .001, "cooling mismatch " + medium);
            HotItems.heat(drop.getItem(), 21, now - 1);
            DroppedHeat.observe(drop);
            helper.assertTrue(!HotItems.hasHeat(drop.getItem()), "expired heat retained " + medium);
        }
        helper.succeed();
    }

    private static void automation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("barrel")));
        var barrel = helper.getBlockEntity(pos, WorkshopBarrelEntity.class);
        var process = barrel.slots.process;
        var creative = helper.makeMockPlayer(GameType.CREATIVE);
        var original = new ItemStack(Items.BUCKET, 2);
        process.restore(2000, 0);
        for (int i = 0; i < 2; ++i)
            helper.assertTrue(barrel.creativeTransfer(creative, original, creative.getInventory()::placeItemBackInInventory),
                    "creative container did not fill");
        helper.assertTrue(creative.getInventory().countItem(Items.WATER_BUCKET) == 2
                && original.getCount() == 2 && process.water == 0, "creative duplicate fill lost a container " + creative.getInventory().countItem(Items.WATER_BUCKET)
                        + " water left " + process.water + " source " + original);
        var filled = new ItemStack(Items.WATER_BUCKET);
        helper.assertTrue(barrel.creativeTransfer(creative, filled, creative.getInventory()::placeItemBackInInventory)
                && process.water == 1000 && filled.is(Items.WATER_BUCKET)
                && creative.getInventory().countItem(Items.BUCKET) == 0, "creative pour changed source");
        process.restore(0, 0);
        if (Boolean.getBoolean("firstworks.testBuckets")) {
            optionalBuckets(helper, pos, barrel);
            process.restore(0, 0);
        }
        process.restoreTannin(0, 1000);
        var plant = BuiltInRegistries.ITEM.getValue(id("plant_fibre"));
        var retted = BuiltInRegistries.ITEM.getValue(id("retted_fibre"));
        barrel.slots.output = new ItemStack(retted, 4);
        process.progress = 47;
        var capability = net.neoforged.neoforge.capabilities.Capabilities.Fluid.BLOCK;
        var at = helper.absolutePos(pos);
        var level = helper.getLevel();
        var top = level.getCapability(capability, at, net.minecraft.core.Direction.UP);
        var bottom = level.getCapability(capability, at, net.minecraft.core.Direction.DOWN);
        var side = level.getCapability(capability, at, net.minecraft.core.Direction.WEST);
        var items = net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK;
        var in = level.getCapability(items, at, net.minecraft.core.Direction.UP);
        var out = level.getCapability(items, at, net.minecraft.core.Direction.DOWN);
        var raw = net.neoforged.neoforge.transfer.item.ItemResource.of(plant);
        var product = net.neoforged.neoforge.transfer.item.ItemResource.of(retted);
        var water = net.neoforged.neoforge.transfer.fluid.FluidResource.of(net.minecraft.world.level.material.Fluids.WATER);
        var tannin = net.neoforged.neoforge.transfer.fluid.FluidResource.of(Tannin.source.get());
        helper.assertTrue(top.size() == 1 && bottom.size() == 1 && side.size() == 2, "wrong exposed tanks");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(in.insert(0, raw, 4, tx) == 4 && in.insert(1, raw, 1, tx) == 0, "input routing");
            helper.assertTrue(out.extract(0, raw, 1, tx) == 0 && out.insert(0, raw, 1, tx) == 0, "bottom routing");
            helper.assertTrue(in.extract(1, product, 1, tx) == 0 && out.extract(1, product, 2, tx) == 2, "output routing");
            helper.assertTrue(top.insert(0, water, 4000, tx) == 3000, "capacity");
            helper.assertTrue(bottom.insert(0, water, 1, tx) == 0, "output accepted fluid");
            helper.assertTrue(bottom.extract(0, tannin, 1000, tx) == 1000, "missing output");
        }
        helper.assertTrue(barrel.slots.input.isEmpty() && barrel.slots.output.getCount() == 4, "item rollback");
        helper.assertTrue(process.progress == 47 && process.water == 0 && process.brewed == 1000, "rollback failed");
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(in.insert(0, raw, 4, tx) == 4 && out.extract(1, product, 2, tx) == 2, "item transfer");
            helper.assertTrue(side.insert(0, water, 4000, tx) == 3000, "side insert");
            tx.commit();
        }
        level.setBlockAndUpdate(at, level.getBlockState(at).setValue(WorkshopBarrel.SEALED, true));
        try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
            helper.assertTrue(in.insert(0, raw, 1, tx) == 0 && out.extract(1, product, 1, tx) == 0, "sealed item transfer");
            helper.assertTrue(side.extract(0, water, 1, tx) == 0 && bottom.extract(0, tannin, 1, tx) == 0, "sealed drain");
            tx.commit();
        }
        helper.assertTrue(barrel.slots.input.getCount() == 4 && barrel.slots.output.getCount() == 2, "lost items");
        helper.assertTrue(process.water == 3000 && process.brewed == 1000 && process.progress == 0, "lost fluid");
        helper.succeed();
    }

    private static void optionalBuckets(GameTestHelper helper, BlockPos pos, WorkshopBarrelEntity barrel) {
        for (String name : new String[]{"woodenbucket:wooden_bucket", "ceramicbucket:ceramic_bucket"}) {
            var bucket = BuiltInRegistries.ITEM.getValue(Identifier.parse(name));
            helper.assertTrue(bucket != null && bucket != Items.AIR, "required integration fixture missing " + name);
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            barrel.slots.process.restore(1000, 0);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bucket));
            helper.useBlock(pos, player);
            helper.assertTrue(barrel.slots.process.water == 0, "could not fill " + name);
            helper.assertTrue(player.getMainHandItem().getItem() == bucket, "lost filled " + name);
            helper.useBlock(pos, player);
            helper.assertTrue(barrel.slots.process.water == 1000, "could not empty " + name);
            helper.assertTrue(player.getInventory().countItem(bucket) == 1, "bucket count changed " + name);
            System.out.println("Verified Firstworks barrel round trip with " + name);
        }
    }

    private static void stationAutomation(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        var level = helper.getLevel();
        var at = helper.absolutePos(pos);
        for (String name : new String[]{"quern", "brick_mold", "mortar_and_pestle", "pottery_wheel", "loom",
                "kiln", "stone_anvil", "crucible_furnace"}) {
            helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id(name)));
            int expected = switch (name) {
                case "pottery_wheel", "kiln", "stone_anvil", "crucible_furnace" -> 4;
                default -> 2;
            };
            var cap = net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK;
            var top = level.getCapability(cap, at, net.minecraft.core.Direction.UP);
            helper.assertTrue(top != null && top.size() == expected, "station slots " + name);
            var eggs = net.neoforged.neoforge.transfer.item.ItemResource.of(Items.EGG);
            if (name.equals("mortar_and_pestle"))
                helper.assertTrue(top.getCapacityAsLong(0, eggs) == 16, "mortar exceeds egg stack limit");
            if (!name.equals("quern") && !name.equals("brick_mold")) continue;
            helper.assertTrue(top.getCapacityAsLong(0, eggs) == 17, name + " advertised batch capacity");
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                helper.assertTrue(top.insert(0, eggs, 16, tx) == 16, "first egg stack");
                helper.assertTrue(top.insert(0, eggs, 16, tx) == 1, "second egg stack");
                helper.assertTrue(top.getAmountAsLong(0) == 17, name + " batch across stacks");
            }
            helper.assertTrue(top.getAmountAsLong(0) == 0, name + " egg rollback");
            if (!name.equals("quern")) continue;
            var wheat = net.neoforged.neoforge.transfer.item.ItemResource.of(Items.WHEAT);
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                helper.assertTrue(top.insert(0, wheat, 64, tx) == 4, "wrong quern capacity");
            }
            helper.assertTrue(top.getAmountAsLong(0) == 0, "quern rollback");
            try (var tx = net.neoforged.neoforge.transfer.transaction.Transaction.openRoot()) {
                helper.assertTrue(top.insert(0, wheat, 64, tx) == 4, "quern insertion");
                tx.commit();
            }
            helper.assertTrue(top.getAmountAsLong(0) == 4, "quern commit");
        }
        helper.succeed();
    }

    private static void heldWork(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id("mortar_and_pestle")));
        var at = helper.absolutePos(pos);
        var mortar = (ManualStationEntity) helper.getLevel().getBlockEntity(at);
        mortar.slots.input = new ItemStack(Items.BONE);
        mortar.slots.activeRecipe = mortar.slots.active("mortar_and_pestle", "minecraft:bone", 1).recipeId;
        mortar.slots.progress = 2;
        var sample = new HeldWork(at, true);
        player.setPos(at.getX() + .75, at.getY() + 12, at.getZ() + .5);
        player.setXRot(90);
        sample.apply(player);
        helper.assertTrue(mortar.slots.progress == 2, "distant operation");
        player.setPos(at.getX() + .75, at.getY() + .5, at.getZ() + .5);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        sample.apply(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        new HeldWork(at, false).apply(player);
        helper.assertTrue(mortar.slots.progress == 2, "occupied hand or release progressed");
        sample.apply(player);
        sample.apply(player);
        helper.assertTrue(mortar.slots.progress == 3, "held sample should earn one tick");
        helper.setBlock(pos, BuiltInRegistries.BLOCK.getValue(id(LoomData.BLOCKS[0])));
        var loom = (WeavingLoomEntity) helper.getLevel().getBlockEntity(at);
        loom.slots.input = new ItemStack(Items.STRING, 4);
        player.setXRot(0);
        player.setYRot(0);
        player.setPos(at.getX() + .3, at.getY() + .55 - player.getEyeHeight(), at.getZ() + .01);
        new HeldWork(at, true, true).apply(player);
        helper.assertTrue(loom.slots.shuttle == .125F, "assisted grip did not advance one step");
        new HeldWork(at, true, true).apply(player);
        helper.assertTrue(loom.slots.shuttle == .125F, "assistance bypassed tick limit");
        helper.runAfterDelay(1, () -> {
            player.setPos(at.getX() + .7, at.getY() + .75 - player.getEyeHeight(), at.getZ() + .01);
            new HeldWork(at, true, false).apply(player);
            helper.assertTrue(loom.slots.shuttle == .25F, "grip lost through open loom frame");
            new HeldWork(at, false).apply(player);
            helper.runAfterDelay(1, () -> {
                new HeldWork(at, true, true).apply(player);
                helper.assertTrue(loom.slots.shuttle == .25F, "gap alone should not acquire grip");
                helper.succeed();
            });
        });
    }
}
