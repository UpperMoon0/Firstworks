package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraft.init.Items;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

public final class ViewerSmoke {
    static volatile boolean verified;
    private static boolean started;
    private static java.util.concurrent.CompletableFuture<Void> survival;
    private static int ticks, joined;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getMinecraft();
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && ++joined > 40) {
            for (String name : Progression.REPLACE.keySet()) {
                net.minecraft.item.crafting.IRecipe route = net.minecraft.item.crafting.CraftingManager.getRecipe(
                        new net.minecraft.util.ResourceLocation("minecraft", name));
                if (route == null) throw new IllegalStateException("Missing progression recipe " + name);
            }
            for (String name : Progression.REMOVE) {
                net.minecraft.item.crafting.IRecipe route = net.minecraft.item.crafting.CraftingManager.getRecipe(
                        new net.minecraft.util.ResourceLocation("minecraft", name));
                if (!(route instanceof WorkshopRecipe.DisabledRoute) || route.canFit(3, 3))
                    throw new IllegalStateException("Unexpected active recipe " + name);
            }
            if (survival == null) {
                survival = new java.util.concurrent.CompletableFuture<>();
                final net.minecraft.server.MinecraftServer server = client.getIntegratedServer();
                server.addScheduledTask(() -> {
                    try {
                        checkSurvival(server);
                        survival.complete(null);
                    } catch (Throwable failure) {
                        survival.completeExceptionally(failure);
                    }
                });
                return;
            }
            if (!survival.isDone()) return;
            survival.join();
            if (Boolean.getBoolean("firstworks.testScripts")) {
                for (String kind : new String[]{"loom", "barrel"}) {
                    ResourceLocation key = new ResourceLocation("kubejs:smoked_oak_" + kind);
                    net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(key);
                    net.minecraft.client.renderer.BlockModelShapes models = client.getBlockRendererDispatcher().getBlockModelShapes();
                    for (net.minecraft.block.state.IBlockState state : block.getBlockState().getValidStates()) {
                        if (models.getModelForState(state) == models.getModelManager().getMissingModel())
                            throw new AssertionError("Missing scripted model " + state);
                    }
                }
                System.out.println("FIRSTWORKS_WOOD_MODELS_PASS");
            }
            try {
                net.minecraft.item.ItemStack ingot = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                HotItems.heat(ingot, 560, client.world.getTotalWorldTime(), 1100, 3600);
                boolean readable = ingot.getTooltip(client.player, net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL)
                        .stream().map(entry -> entry)
                        .anyMatch(text -> text.contains("560") && text.contains("Workable") && text.contains("~10s"));
                if (!readable) throw new AssertionError("Missing translated heat window");
                System.out.println("FIRSTWORKS_HEAT_TOOLTIP_PASS");
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"), "PASS".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.shutdown();
        } else if (!started && client.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu && ticks > 120) {
            started = true;
            String name = "Firstworks-" + System.currentTimeMillis();
            client.launchIntegratedServer(name, name, new net.minecraft.world.WorldSettings(101L,
                    net.minecraft.world.GameType.SURVIVAL, false, false, net.minecraft.world.WorldType.FLAT));
        }
    }

    private static void checkSurvival(net.minecraft.server.MinecraftServer server) {
        net.minecraft.entity.player.EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
        if (player.isCreative()) throw new AssertionError("Expected survival");
        net.minecraft.world.WorldServer level = server.getWorld(0);
        BlockPos pos = player.getPosition().up(3);
        for (String name : BarrelData.BLOCKS) {
            net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", name));
            level.setBlockState(pos, block.getDefaultState(), 3);
            if (!(level.getTileEntity(pos) instanceof WorkshopBarrelEntity)) throw new AssertionError(name);
        }
        if (Boolean.getBoolean("firstworks.testScripts")) {
            for (String kind : new String[]{"loom", "barrel"}) {
                ResourceLocation key = new ResourceLocation("kubejs:smoked_oak_" + kind);
                net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(key);
                if (block == null || !ForgeRegistries.RECIPES.containsKey(key) || !ForgeRegistries.ITEMS.containsKey(key))
                    throw new AssertionError("Missing scripted wood " + key);
                int slabSlot = kind.equals("loom") ? 3 : 0;
                if (ForgeRegistries.RECIPES.getValue(key).getIngredients().get(slabSlot).getMatchingStacks()[0].getMetadata() != 1)
                    throw new AssertionError("Wrong slab metadata " + key);
                level.setBlockState(pos, block.getDefaultState(), 3);
                if (level.getTileEntity(pos) == null) throw new AssertionError("Missing tile " + key);
            }
            net.minecraft.block.Block log = net.minecraft.init.Blocks.LOG;
            if (!ScriptWood.wood(log.getStateFromMeta(4), "oak").equals("kubejs:smoked_oak")
                    || !ScriptWood.wood(log.getStateFromMeta(1), "spruce").equals("spruce"))
                throw new AssertionError("Wrong scripted log species");
            System.out.println("FIRSTWORKS_WOOD_PASS");
        }
        WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(pos);
        java.util.function.Consumer<Boolean> lid = closed -> level.setBlockState(pos,
                level.getBlockState(pos).withProperty(WorkshopBarrel.SEALED, closed), 3);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, bucket);
        barrel.interact(player, bucket, false, lid);
        if (!bucket.isEmpty() || barrel.slots.process.water != 1000) throw new AssertionError("Bucket transfer");
        ItemStack fibre = barrel.slots.create("firstworks:plant_fibre", 4);
        player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, fibre);
        for (int i = 0; i < 4; ++i) barrel.interact(player, fibre, false, lid);
        if (!fibre.isEmpty() || barrel.slots.input.getCount() != 4) throw new AssertionError("Fibre insertion");
        player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
        barrel.interact(player, ItemStack.EMPTY, false, lid);
        if (level.getTileEntity(pos) != barrel || !level.getBlockState(pos).getValue(WorkshopBarrel.SEALED))
            throw new AssertionError("Sealing replaced barrel");
        for (int i = 0; i < 1199; ++i) barrel.update();
        if (!barrel.slots.output.isEmpty()) throw new AssertionError("Early retting");
        barrel.update();
        if (!barrel.slots.input.isEmpty() || barrel.slots.process.water != 750
                || barrel.slots.output.getCount() != 4 || !"firstworks:retted_fibre".equals(barrel.slots.id(barrel.slots.output)))
            throw new AssertionError("Retting result");
        if (Boolean.getBoolean("firstworks.testScripts")) {
            barrel.interact(player, ItemStack.EMPTY, true, lid);
            barrel.interact(player, ItemStack.EMPTY, false, lid);
            ItemStack sand = barrel.slots.create("minecraft:sand", 2);
            player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, sand);
            barrel.interact(player, sand, false, lid);
            barrel.interact(player, sand, false, lid);
            player.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
            barrel.interact(player, ItemStack.EMPTY, false, lid);
            barrel.update();
            if (!barrel.slots.cancelled || barrel.slots.input.getCount() != 2
                    || barrel.slots.process.water != 750 || !barrel.slots.output.isEmpty())
                throw new AssertionError("KubeJS completion or cancellation failed");
            System.out.println("FIRSTWORKS_SCRIPTS_PASS");
        }
        System.out.println("FIRSTWORKS_SURVIVAL_PASS");
    }
}
