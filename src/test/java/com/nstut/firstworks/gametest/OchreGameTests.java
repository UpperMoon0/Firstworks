package com.nstut.firstworks.gametest;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.registry.ModBlocks;
import com.nstut.firstworks.content.barrel.BarrelBlock;
import com.nstut.firstworks.content.barrel.BarrelBlockEntity;
import com.nstut.firstworks.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import java.util.List;

@GameTestHolder(Firstworks.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OchreGameTests {
    @GameTest(template = "empty", timeoutTicks = 20)
    public static void knifeLeavesClayDropsAlone(GameTestHelper h) {
        var pos = h.absolutePos(new BlockPos(3, 2, 3));
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack knife = new ItemStack(ModItems.FLINT_KNIFE.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        Blocks.CLAY.playerDestroy(h.getLevel(), player, pos, Blocks.CLAY.defaultBlockState(), null, knife.copy());
        h.assertTrue(drops(h, pos).stream().allMatch(e -> e.getItem().is(Items.CLAY_BALL))
                && drops(h, pos).stream().mapToInt(e -> e.getItem().getCount()).sum() == 4, "Clay loot changed");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void washIronAndPersistTwoOutputs(GameTestHelper h) {
        var pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.BARREL.get());
        BarrelBlockEntity barrel = h.getBlockEntity(pos);
        h.assertTrue(barrel.addInputWater(1000), "Water rejected");
        var handler = barrel.getItemHandler(null);
        h.assertTrue(handler.insertItem(0, new ItemStack(Items.RAW_IRON, 4), false).isEmpty(), "Iron rejected");
        var sealed = barrel.getBlockState().setValue(BarrelBlock.SEALED, true);
        h.getLevel().setBlock(barrel.getBlockPos(), sealed, 3);
        var recipe = barrel.getActiveRecipe().orElseThrow().value();
        h.assertTrue(recipe.byproduct().is(ModItems.RAW_OCHRE.get()) && recipe.byproductChance() == .25F, "Wrong roll");
        for (int i = 0; i < recipe.duration(); i++) BarrelBlockEntity.tick(h.getLevel(), barrel.getBlockPos(), sealed, barrel);
        h.assertTrue(barrel.getOutput().is(ModItems.WASHED_IRON.get()) && barrel.getOutput().getCount() == 4
                && barrel.getTotalFluidAmount() == 0 && barrel.getIngredient().isEmpty(), "Incorrect washing yield");
        h.assertTrue(handler.extractItem(1, 4, false).isEmpty(), "Sealed output leaked");
        var tag = barrel.saveWithoutMetadata(h.getLevel().registryAccess());
        // Exercise both slots even when all four rolls missed.
        tag.put("Byproduct", new ItemStack(ModItems.RAW_OCHRE.get(), 2).save(h.getLevel().registryAccess()));
        barrel.loadWithComponents(tag, h.getLevel().registryAccess());
        h.getLevel().setBlock(barrel.getBlockPos(), sealed.setValue(BarrelBlock.SEALED, false), 3);
        h.assertTrue(!barrel.canInsert(barrel.getOutput()), "Washed iron must not be washable");
        h.assertTrue(handler.extractItem(2, 1, true).is(ModItems.RAW_OCHRE.get())
                && handler.extractItem(1, 4, false).getCount() == 4 && barrel.hasOutput(), "Outputs lost or linked");
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(barrel.takeOutput(player) && player.getInventory().countItem(ModItems.RAW_OCHRE.get()) == 2
                && !barrel.takeOutput(player), "Remaining byproduct must collect exactly once");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void shippedPigmentRecipesAreLoadedAndProduceVanillaDye(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var mortar = (com.nstut.firstworks.content.MortarGrindingRecipe) manager
                .byKey(Firstworks.id("grind_ochre")).orElseThrow().value();
        var quern = (com.nstut.firstworks.content.quern.QuernGrindingRecipe) manager
                .byKey(Firstworks.id("quern_ochre")).orElseThrow().value();
        h.assertTrue(mortar.result().is(ModItems.GROUND_OCHRE.get()) && mortar.result().getCount() == 2,
                "Mortar pigment yield");
        h.assertTrue(quern.inputCount() == 4 && quern.result().getCount() == 8 && quern.work() == 60,
                "Quern batch advantage");
        var input = net.minecraft.world.item.crafting.CraftingInput.of(1, 1,
                List.of(new ItemStack(ModItems.GROUND_OCHRE.get())));
        var recipe = manager.getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
        h.assertTrue(recipe.id().equals(Firstworks.id("red_dye_from_ochre"))
                && recipe.value().assemble(input, h.getLevel().registryAccess()).is(Items.RED_DYE),
                "Ground ochre is not a usable vanilla red dye recipe");
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 20)
    public static void groundOchreCraftsBindingsButRequiresHeatForIron(GameTestHelper h) {
        var materials = new java.util.ArrayList<ItemStack>();
        for (int i = 0; i < 9; i++)
            materials.add(i == 4 ? new ItemStack(Items.CHARCOAL) : new ItemStack(ModItems.GROUND_OCHRE.get()));
        var grid = net.minecraft.world.item.crafting.CraftingInput.of(3, 3, materials);
        h.assertTrue(h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                grid, h.getLevel()).isEmpty(), "A crafting grid must not reduce ochre to iron");
        var recovered = new ItemStack(ModItems.WASHED_IRON.get());
        var pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, ModBlocks.BARREL.get());
        BarrelBlockEntity barrel = h.getBlockEntity(pos);
        h.assertTrue(!barrel.canInsert(recovered), "Recovery must not give another washing roll");
        h.assertTrue(com.nstut.firstworks.Foundry.oreBillet("firstworks:washed_iron").equals("firstworks:cast_iron_billet"),
                "Washed iron must enter the normal iron casting route");
        var binder = craft(h, 3, List.of(new ItemStack(ModItems.RESIN.get()), new ItemStack(ModItems.TWINE.get()),
                new ItemStack(ModItems.GROUND_OCHRE.get())));
        h.assertTrue(binder.is(ModItems.HAFTING_COMPOUND.get()) && binder.getCount() == 3,
                "Ochre should increase the compound yield to three");
        h.succeed();
    }

    private static ItemStack craft(GameTestHelper h, int width, List<ItemStack> ingredients) {
        var input = net.minecraft.world.item.crafting.CraftingInput.of(width, ingredients.size() / width, ingredients);
        return h.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING,
                input, h.getLevel()).orElseThrow().value().assemble(input, h.getLevel().registryAccess());
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void actualMortarAndQuernProcessingConsumeRawAndYieldPigment(GameTestHelper h) {
        var mortarPos = new BlockPos(3, 1, 3);
        var quernPos = new BlockPos(6, 1, 3);
        h.setBlock(mortarPos, com.nstut.firstworks.registry.ModBlocks.MORTAR_AND_PESTLE.get());
        h.setBlock(quernPos, com.nstut.firstworks.registry.ModBlocks.QUERN.get());
        com.nstut.firstworks.content.mortar.MortarBlockEntity mortar = h.getBlockEntity(mortarPos);
        com.nstut.firstworks.content.quern.QuernBlockEntity quern = h.getBlockEntity(quernPos);
        var p = h.makeMockPlayer(GameType.SURVIVAL);
        var absolute = h.absolutePos(mortarPos);
        p.moveTo(absolute.getX() + 0.5, absolute.getY() + 0.65, absolute.getZ() + 0.5, 0, 90);
        p.setXRot(90);
        var raw = new ItemStack(ModItems.RAW_OCHRE.get());
        h.assertTrue(mortar.insert(raw, false) && raw.isEmpty(), "Mortar did not consume loaded raw");
        h.assertTrue(mortar.operate(p, "crush"), "First crush failed");
        var batch = new ItemStack(ModItems.RAW_OCHRE.get(), 4);
        for (int i = 0; i < 4; i++) quern.insert(batch, false);
        for (int i = 0; i < 12; i++) h.assertTrue(quern.work(), "Quern crank failed");
        h.assertTrue(batch.isEmpty() && quern.getInput().isEmpty()
                && quern.getOutput().is(ModItems.GROUND_OCHRE.get())
                && quern.getOutput().getCount() == 8, "Quern consumption or yield failed");
        h.runAtTickTime(5, () -> {
            h.assertTrue(mortar.operate(p, "crush"), "Second crush failed");
            p.moveTo(absolute.getX() + 0.74, absolute.getY() + 0.65, absolute.getZ() + 0.5, 0, 90);
            p.setXRot(90);
        });
        for (int tick = 6; tick < 54; tick++) {
            h.runAtTickTime(tick, () -> h.assertTrue(mortar.operate(p, "grind"), "Held grinding failed"));
        }
        h.runAtTickTime(54, () -> {
            h.assertTrue(mortar.getInput().isEmpty() && mortar.getOutput().is(ModItems.GROUND_OCHRE.get())
                    && mortar.getOutput().getCount() == 2, "Mortar consumption or yield failed");
            h.succeed();
        });
    }

    private static List<ItemEntity> drops(GameTestHelper h, BlockPos pos) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(0.5));
    }
}
