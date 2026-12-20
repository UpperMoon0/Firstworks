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
    private static int stage;
    private static net.minecraft.util.math.BlockPos testPos;
    private static java.util.concurrent.CompletableFuture<Void> update;

    private static boolean checkDisplay(Minecraft client) {
        if (stage == 4) return true;
        if (stage == 0) {
            for (String part : StationView.PARTS) {
                if (client.getModelManager().getModel(new net.minecraft.util.ResourceLocation("firstworks", "block/" + part))
                        == client.getModelManager().getMissingModel())
                    throw new AssertionError("Missing station part " + part);
            }
            System.out.println("FIRSTWORKS_PART_MODELS_PASS");
        }
        if (update != null) {
            if (!update.isDone()) return false;
            update.join();
            if (!(client.level.getBlockEntity(testPos) instanceof ManualStationEntity)
                    || !(client.level.getBlockEntity(testPos.east()) instanceof HeatStationEntity)) return false;
            ManualStationEntity mold = (ManualStationEntity) client.level.getBlockEntity(testPos);
            HeatStationEntity kiln = (HeatStationEntity) client.level.getBlockEntity(testPos.east());
            WeavingLoomEntity loom = (WeavingLoomEntity) client.level.getBlockEntity(testPos.west().south());
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) client.level.getBlockEntity(testPos.west().north());
            HeatStationEntity bellows = (HeatStationEntity) client.level.getBlockEntity(testPos.east().north());
            HeatStationEntity furnace = (HeatStationEntity) client.level.getBlockEntity(testPos.east().north().north());
            if (loom == null || loom.parts(0).length != (stage == 1 ? 1 : stage == 2 ? 3 : 0)) return false;
            if (stage == 2 && !"warp_b_12".equals(loom.parts(0)[0].model)) return false;
            if (barrel == null) return false;
            if (stage == 2) {
                if (!barrel.visible.isEmpty() || barrel.parts(0).length != 0) return false;
            } else if (!"minecraft:clay_ball".equals(barrel.display.item) || barrel.display.step != 1000
                    || barrel.parts(0).length != 1 || !"barrel_water".equals(barrel.parts(0)[0].model)) return false;
            if (bellows == null || furnace == null || bellows.parts(0).length != 2
                    || bellows.display.step != (stage == 1 ? 0 : 1)
                    || furnace.parts(0).length != (stage == 3 ? 0 : 1)) return false;
            if (stage == 3) {
                if (!mold.visible.isEmpty() || !kiln.visible.isEmpty()) return false;
                System.out.println("FIRSTWORKS_STATION_DISPLAY_PASS");
                stage++;
                return true;
            }
            if (!"minecraft:clay_ball".equals(mold.display.item) || mold.visible.isEmpty()
                    || mold.display.total != 2 || mold.display.step != stage - 1
                    || kiln.visible.isEmpty() || kiln.display.glow <= 0) return false;
        }
        net.minecraft.server.MinecraftServer server = client.getSingleplayerServer();
        if (testPos == null) testPos = client.player.blockPosition().relative(client.player.getDirection(), 3);
        int action = stage++;
        update = new java.util.concurrent.CompletableFuture<>();
        server.execute(() -> {
            try {
                net.minecraft.world.server.ServerWorld level = server.overworld();
                if (action == 0) {
                    level.setBlock(testPos.west(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "pottery_wheel")).defaultBlockState(), 3);
                    level.setBlock(testPos.north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "quern")).defaultBlockState(), 3);
                    level.setBlock(testPos.south(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "mortar_and_pestle")).defaultBlockState(), 3);
                    level.setBlock(testPos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "brick_mold")).defaultBlockState(), 3);
                    level.setBlock(testPos.east(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "kiln")).defaultBlockState(), 3);
                    level.setBlock(testPos.west().south(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "loom")).defaultBlockState(), 3);
                    level.setBlock(testPos.west().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "barrel")).defaultBlockState(), 3);
                    level.setBlock(testPos.east().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "bellows")).defaultBlockState(), 3);
                    level.setBlock(testPos.east().north().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "crucible_furnace")).defaultBlockState(), 3);
                }
                ManualStationEntity mold = (ManualStationEntity) level.getBlockEntity(testPos);
                HeatStationEntity kiln = (HeatStationEntity) level.getBlockEntity(testPos.east());
                WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(testPos.west().south());
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(testPos.west().north());
                HeatStationEntity bellows = (HeatStationEntity) level.getBlockEntity(testPos.east().north());
                HeatStationEntity furnace = (HeatStationEntity) level.getBlockEntity(testPos.east().north().north());
                if (action == 0) {
                    mold.slots.input = WorkshopItems.INSTANCE.create("minecraft:clay_ball");
                    furnace.slots.mold = WorkshopItems.INSTANCE.create("firstworks:casting_mold");
                    furnace.slots.burn = 200;
                    loom.slots.input = loom.slots.create("minecraft:string", LoomData.COST);
                    kiln.slots.input = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                    HotItems.heat(kiln.slots.input, 900, level.getGameTime());
                } else if (action == 1) {
                    if (!furnace.slots.blow(0)) throw new AssertionError("Bellows rejected");
                    bellows.press();
                    if (furnace.slots.blow(0)) throw new AssertionError("Cooldown ignored");
                    loom.slots.passes = 1;
                    loom.slots.shuttle = .5F;
                    mold.slots.progress = 1;
                } else {
                    mold.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    kiln.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    loom.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    furnace.slots.mold = net.minecraft.item.ItemStack.EMPTY;
                    mold.slots.progress = 0;
                }
                if (action == 0) {
                    barrel.slots.input = WorkshopItems.INSTANCE.create("minecraft:clay_ball");
                    barrel.slots.process.fill(1000);
                } else {
                    level.setBlock(testPos.west().north(), level.getBlockState(testPos.west().north())
                            .setValue(WorkshopBarrel.SEALED, action == 1), 3);
                }
                loom.inventoryChanged();
                barrel.inventoryChanged();
                furnace.inventoryChanged();
                mold.inventoryChanged();
                kiln.inventoryChanged();
                update.complete(null);
            } catch (Throwable error) {
                update.completeExceptionally(error);
            }
        });
        return false;
    }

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
            if (!checkDisplay(client)) return;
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
