package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraft.item.Items;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class ViewerSmoke {
    static volatile boolean verified;
    private static boolean started;
    private static java.util.concurrent.CompletableFuture<Void> survival;
    private static int ticks;

    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getInstance();
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && client.player.tickCount > 40) {
            if (survival == null) {
                survival = new java.util.concurrent.CompletableFuture<>();
                final net.minecraft.server.MinecraftServer server = client.getSingleplayerServer();
                server.execute(() -> {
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
                    for (net.minecraft.block.BlockState state : block.getStateDefinition().getPossibleStates()) {
                        if (client.getBlockRenderer().getBlockModel(state) == client.getModelManager().getMissingModel())
                            throw new AssertionError("Missing scripted model " + state);
                    }
                }
                System.out.println("FIRSTWORKS_WOOD_MODELS_PASS");
            }
            try {
                net.minecraft.item.ItemStack ingot = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                HotItems.heat(ingot, 560, client.level.getGameTime(), 1100, 3600);
                boolean readable = ingot.getTooltipLines(client.player, net.minecraft.client.util.ITooltipFlag.TooltipFlags.NORMAL)
                        .stream().map(entry -> entry.getString())
                        .anyMatch(text -> text.contains("560") && text.contains("Workable") && text.contains("~10s"));
                if (!readable) throw new AssertionError("Missing translated heat window");
                System.out.println("FIRSTWORKS_HEAT_TOOLTIP_PASS");
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"), "PASS".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.stop();
        } else if (!started && client.screen instanceof net.minecraft.client.gui.screen.MainMenuScreen && ticks > 120) {
            started = true;
            String name = "Firstworks-" + System.currentTimeMillis();
            net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("level-seed", "101");
            client.createLevel(name, new net.minecraft.world.WorldSettings(name, net.minecraft.world.GameType.SURVIVAL,
                    false, net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.GameRules(),
                    net.minecraft.util.datafix.codec.DatapackCodec.DEFAULT), registries,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(registries, settings));
        }
    }

    private static void checkSurvival(net.minecraft.server.MinecraftServer server) {
        net.minecraft.entity.player.ServerPlayerEntity player = server.getPlayerList().getPlayers().get(0);
        if (player.isCreative()) throw new AssertionError("Expected survival");
        net.minecraft.world.server.ServerWorld level = server.overworld();
        BlockPos pos = player.blockPosition().above(3);
        for (String name : BarrelData.BLOCKS) {
            net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", name));
            level.setBlock(pos, block.defaultBlockState(), 3);
            if (!(level.getBlockEntity(pos) instanceof WorkshopBarrelEntity)) throw new AssertionError(name);
        }
        if (Boolean.getBoolean("firstworks.testScripts")) {
            for (String kind : new String[]{"loom", "barrel"}) {
                ResourceLocation key = new ResourceLocation("kubejs:smoked_oak_" + kind);
                net.minecraft.block.Block block = ForgeRegistries.BLOCKS.getValue(key);
                if (block == null || block.asItem() == Items.AIR) throw new AssertionError("Missing " + key);
                level.setBlock(pos, block.defaultBlockState(), 3);
                if (level.getBlockEntity(pos) == null || !level.getBlockEntity(pos).getType().isValid(block))
                    throw new AssertionError("No valid block entity for " + key);
                if (!server.getRecipeManager().byKey(key).isPresent()
                        || server.getRecipeManager().byKey(new ResourceLocation("kubejs:decorative_" + kind)).isPresent())
                    throw new AssertionError("Scripted recipe mismatch " + key);
            }
            System.out.println("FIRSTWORKS_WOOD_PASS");
        }
        WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(pos);
        java.util.function.Consumer<Boolean> lid = closed -> level.setBlock(pos,
                level.getBlockState(pos).setValue(WorkshopBarrel.SEALED, closed), 3);
        ItemStack bucket = new ItemStack(Items.WATER_BUCKET);
        player.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, bucket);
        barrel.interact(player, bucket, false, lid);
        if (!bucket.isEmpty() || barrel.slots.process.water != 1000) throw new AssertionError("Bucket transfer");
        ItemStack fibre = barrel.slots.create("firstworks:plant_fibre", 4);
        player.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, fibre);
        for (int i = 0; i < 4; ++i) barrel.interact(player, fibre, false, lid);
        if (!fibre.isEmpty() || barrel.slots.input.getCount() != 4) throw new AssertionError("Fibre insertion");
        player.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
        barrel.interact(player, ItemStack.EMPTY, false, lid);
        if (level.getBlockEntity(pos) != barrel || !level.getBlockState(pos).getValue(WorkshopBarrel.SEALED))
            throw new AssertionError("Sealing replaced barrel");
        for (int i = 0; i < 1199; ++i) barrel.tick();
        if (!barrel.slots.output.isEmpty()) throw new AssertionError("Early retting");
        barrel.tick();
        if (!barrel.slots.input.isEmpty() || barrel.slots.process.water != 750
                || barrel.slots.output.getCount() != 4 || !"firstworks:retted_fibre".equals(barrel.slots.id(barrel.slots.output)))
            throw new AssertionError("Retting result");
        if (Boolean.getBoolean("firstworks.testScripts")) {
            barrel.interact(player, ItemStack.EMPTY, true, lid);
            barrel.interact(player, ItemStack.EMPTY, false, lid);
            ItemStack sand = barrel.slots.create("minecraft:sand", 2);
            player.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, sand);
            barrel.interact(player, sand, false, lid);
            barrel.interact(player, sand, false, lid);
            player.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
            barrel.interact(player, ItemStack.EMPTY, false, lid);
            barrel.tick();
            if (!barrel.slots.cancelled || barrel.slots.input.getCount() != 2
                    || barrel.slots.process.water != 750 || !barrel.slots.output.isEmpty())
                throw new AssertionError("KubeJS completion or cancellation failed");
            System.out.println("FIRSTWORKS_SCRIPTS_PASS");
        }
        System.out.println("FIRSTWORKS_SURVIVAL_PASS");
    }
}
