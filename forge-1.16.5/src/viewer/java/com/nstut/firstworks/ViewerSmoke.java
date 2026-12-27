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

    // Separate client JVMs ensure these assertions exercise the save, not the first session's objects.
    private static final boolean reopening = "read".equals(System.getenv("FIRSTWORKS_RESTART"));
    private static final boolean checkpoint = "write".equals(System.getenv("FIRSTWORKS_RESTART"));
    private static final java.nio.file.Path marker = java.nio.file.Paths.get("firstworks-restart.txt");
    private static String worldId = "Firstworks-" + System.currentTimeMillis();

    private static void saveCheckpoint() {
        try {
            java.nio.file.Files.write(marker, java.util.Arrays.asList(worldId, String.valueOf(testPos.getX()),
                    String.valueOf(testPos.getY()), String.valueOf(testPos.getZ())));
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
        System.out.println("FIRSTWORKS_RESTART_SAVED " + worldId);
    }

    private static void loadCheckpoint() {
        try {
            java.util.List<String> data = java.nio.file.Files.readAllLines(marker);
            if (data.size() != 4 || !data.get(0).matches("Firstworks-[0-9]+"))
                throw new AssertionError("Invalid world checkpoint");
            worldId = data.get(0);
            testPos = new net.minecraft.util.math.BlockPos(Integer.parseInt(data.get(1)), Integer.parseInt(data.get(2)),
                    Integer.parseInt(data.get(3)));
            stage = 2;
        } catch (java.io.IOException failure) {
            throw new java.io.UncheckedIOException(failure);
        }
    }


    private static long hopperStart;
    private static volatile boolean hopperPassed, leaked;
    private static volatile int grindProgress;
    private static volatile boolean gripped, released;
    private static int loomStart;
    private static int inputTicks, releasedAt;

    // Exercise the real binding and packet path without letting vanilla startUseItem grind for us.
    private static boolean checkInput(Minecraft client) {
        if (!"true".equals(System.getenv("FIRSTWORKS_INPUT"))) return true;
        if (++inputTicks > (MouseProbe.physical ? 1800 : 300)) throw new AssertionError("Input timed out at grind=" + grindProgress + ", grip=" + gripped + ", release=" + released + ", hopper=" + hopperPassed);
        net.minecraft.server.MinecraftServer server = client.getSingleplayerServer();
        final boolean setup = inputTicks == 1;
        final int scene = JadeProbe.scene(released);
        final int weaving = loomStart == 0 ? 0 : inputTicks - loomStart;
        server.execute(() -> {
            net.minecraft.world.server.ServerWorld level = server.overworld();
            ManualStationEntity mortar = (ManualStationEntity) level.getBlockEntity(testPos.south());
            if (setup) {
                server.getPlayerList().getPlayers().get(0).setItemInHand(net.minecraft.util.Hand.MAIN_HAND, ItemStack.EMPTY);
                net.minecraft.entity.player.ServerPlayerEntity player = server.getPlayerList().getPlayers().get(0);
                player.refreshContainer(player.inventoryMenu);
                mortar.slots.input = WorkshopItems.INSTANCE.create("minecraft:bone");
                mortar.slots.activeRecipe = mortar.slots.active("mortar_and_pestle", "minecraft:bone", 1).recipeId;
                mortar.slots.progress = 2;
                server.getPlayerList().getPlayers().get(0).connection.teleport(
                        testPos.getX() + .75, testPos.getY() + 1, testPos.getZ() + 1.5, 0, 90);
            }
            grindProgress = mortar.slots.progress;
            net.minecraft.util.math.BlockPos tank = testPos.east(3);
            if (setup) {
                level.setBlock(tank, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "barrel")).defaultBlockState().setValue(WorkshopBarrel.SEALED, true), 3);
                level.setBlock(tank.above(), net.minecraft.block.Blocks.HOPPER.defaultBlockState(), 3);
                level.setBlock(tank.below(), net.minecraft.block.Blocks.HOPPER.defaultBlockState(), 3);
                ((net.minecraft.inventory.IInventory) level.getBlockEntity(tank.above())).setItem(0,
                        WorkshopItems.INSTANCE.create("firstworks:plant_fibre"));
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(tank);
                WorkshopProbe.barrel(barrel.slots, () -> {
                    level.setBlock(tank.east(), net.minecraft.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    level.setBlock(tank.east(), net.minecraft.block.Blocks.AIR.defaultBlockState(), 3);
                }, () -> level.getBlockState(tank).getValue(WorkshopBarrel.SEALED), () -> {
                    net.minecraft.entity.player.PlayerEntity tester = server.getPlayerList().getPlayers().get(0);
                    net.minecraft.item.ItemStack mainBefore = tester.getMainHandItem();
                    net.minecraft.item.ItemStack offBefore = tester.getOffhandItem();
                    try {
                        tester.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, WorkshopItems.INSTANCE.create("minecraft:cobblestone"));
                        tester.setItemInHand(net.minecraft.util.Hand.OFF_HAND, WorkshopItems.INSTANCE.create("minecraft:water_bucket"));
                        barrel.interact(tester, tester.getMainHandItem(), false,
                                lid -> { throw new AssertionError("offhand unexpectedly changed lid"); });
                    } finally {
                        tester.setItemInHand(net.minecraft.util.Hand.MAIN_HAND, mainBefore);
                        tester.setItemInHand(net.minecraft.util.Hand.OFF_HAND, offBefore);
                    }
                });
                barrel.slots.output = WorkshopItems.INSTANCE.create("firstworks:retted_fibre");
                barrel.inventoryChanged();
                hopperStart = level.getGameTime();
            }
            if (!hopperPassed) {
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(tank);
                net.minecraft.inventory.IInventory upper = (net.minecraft.inventory.IInventory) level.getBlockEntity(tank.above());
                net.minecraft.inventory.IInventory lower = (net.minecraft.inventory.IInventory) level.getBlockEntity(tank.below());
                if (barrel.locked()) {
                    if (!barrel.slots.input.isEmpty() || barrel.slots.output.isEmpty()
                            || upper.getItem(0).isEmpty() || !lower.getItem(0).isEmpty()) leaked = true;
                    if (level.getGameTime() - hopperStart >= 12)
                        level.setBlock(tank, level.getBlockState(tank).setValue(WorkshopBarrel.SEALED, false), 3);
                } else if (upper.getItem(0).isEmpty() && barrel.slots.output.isEmpty()
                        && barrel.slots.input.getCount() == 1 && lower.getItem(0).getCount() == 1
                        && "firstworks:plant_fibre".equals(barrel.slots.id(barrel.slots.input))
                        && "firstworks:retted_fibre".equals(barrel.slots.id(lower.getItem(0)))) {
                    hopperPassed = true;
                    System.out.println("FIRSTWORKS_HOPPER_PASS");
                }
            }
            if (scene > 0) {
                net.minecraft.util.math.BlockPos at = testPos.south().above(5);
                if (scene == 1) {
                    level.setBlock(at, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "charcoal_pile"))
                            .defaultBlockState().setValue(CharcoalPile.AMOUNT, 4), 3);
                    server.getPlayerList().getPlayers().get(0).connection.teleport(
                            at.getX() + .5, at.getY() - 1, at.getZ() - 1.5, 0, 8);
                } else if (scene == 41) {
                    level.setBlock(at.south(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "crucible_furnace")).defaultBlockState(), 3);
                    level.setBlock(at, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "bellows"))
                            .defaultBlockState().setValue(HeatStation.FACING, net.minecraft.util.Direction.SOUTH), 3);
                }
                return;
            }
            if (weaving > 0) {
                net.minecraft.util.math.BlockPos at = testPos.south().above(5);
                if (weaving == 1) {
                    level.setBlock(at.north(2).below(2), net.minecraft.block.Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(at, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "loom")).defaultBlockState(), 3);
                    WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(at);
                    loom.slots.input = loom.slots.create("minecraft:string", LoomData.COST);
                    loom.inventoryChanged();
                    server.getPlayerList().getPlayers().get(0).connection.teleport(
                            at.getX() + .42, at.getY() - 1, at.getZ() - 1.5, 0, 2);
                }
                WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(at);
                boolean owner = loom.slots.gripping(server.getPlayerList().getPlayers().get(0).getUUID());
                if (weaving == 24) {
                    LoomAim aim = WeavingLoom.track(level, at, level.getBlockState(at), server.getPlayerList().getPlayers().get(0));
                    System.out.println("Firstworks track " + at + " aim " + (aim == null ? "none" : aim.across + "," + aim.height)
                            + " owner " + owner + " step " + loom.slots.shuttle);
                }
                if (owner && loom.slots.shuttle > 0) gripped = true;
                if (gripped && !owner) released = true;
            }
        });
        if (weaving == 24) System.out.println("Firstworks cursor " + client.hitResult);
        if (weaving == 14 && !MouseProbe.physical) {
            WeavingLoomEntity loom = (WeavingLoomEntity) client.level.getBlockEntity(testPos.south().above(5));
            MouseProbe.checkShuttle(loom);
        }
        String name = JadeProbe.frame(MouseProbe.frame(inputTicks, releasedAt, weaving));
        if (name != null) {
            net.minecraft.util.ScreenShotHelper.grab(new java.io.File("."), name, client.getWindow().getWidth(), client.getWindow().getHeight(), client.getMainRenderTarget(), message -> {});
        }
        if (inputTicks < 15) return false;
        boolean down = MouseProbe.physical && org.lwjgl.glfw.GLFW.glfwGetMouseButton(client.getWindow().getWindow(), 1) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        MouseProbe.observe(down, grindProgress, weaving, gripped, text -> client.player.displayClientMessage(new net.minecraft.util.text.StringTextComponent(text), true));
        if (grindProgress >= 6 && releasedAt == 0 && !down) releasedAt = inputTicks;
        if (releasedAt == 0 || weaving >= 15 && !gripped) {
            if (MouseProbe.physical) return false;
            client.options.keyUse.setDown(true);
            simulatedUse = true;
            return false;
        }
        if (inputTicks == releasedAt + 6) stoppedAt = grindProgress;
        if (inputTicks < releasedAt + 16) return false;
        if (stoppedAt < 6 || stoppedAt != grindProgress) throw new AssertionError("Grinding after release");
        if (loomStart == 0) loomStart = inputTicks;
        if (leaked) throw new AssertionError("Sealed barrel allowed hopper transfer");
        if (!released || !hopperPassed || down) return false;
        if (JadeProbe.pending()) return false;
        MouseProbe.verify(down);
        System.out.println("FIRSTWORKS_INPUT_PASS grind=" + grindProgress + " loom=grip,move,release");
        return true;
    }

    private static int stoppedAt;

    private static boolean checkDisplay(Minecraft client) {
        if (stage == 4) return true;
        if (stage == 0 && !reopening) {
            for (String part : StationView.PARTS) {
                if (client.getModelManager().getModel(new net.minecraft.util.ResourceLocation("firstworks", "block/" + part))
                        == client.getModelManager().getMissingModel())
                    throw new AssertionError("Missing station part " + part);
            }
            if (!StationRenderer.hasStage("firstworks:forge_workpieces/test")
                    || StationRenderer.hasStage("firstworks:forge_workpieces/absent"))
                throw new AssertionError("Stage model discovery or missing fallback");
            System.out.println("FIRSTWORKS_STAGE_PASS");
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
            if (stage == 2 && HeldWorkClient.parts(loom, 1).length != 6)
                throw new AssertionError("Missing cloth, weft, beater or shuttle");
            if (stage == 2 && !"warp_b_12".equals(loom.parts(0)[0].model)) return false;
            if (stage == 2 && !"firstworks:cloth".equals(WorkshopItems.INSTANCE.id(loom.secondary)))
                throw new AssertionError("Missing woven output material");
            if (barrel == null) return false;
            if (stage == 2) {
                if (!barrel.visible.isEmpty() || !barrel.secondary.isEmpty() || barrel.parts(0).length != 0) return false;
            } else if (!"firstworks:tree_bark".equals(barrel.display.item)
                    || !"birch".equals(WorkshopItems.INSTANCE.appearance(barrel.visible))
                    || !"e".equals(WorkshopItems.INSTANCE.appearance(barrel.secondary)) || barrel.display.step != 1000
                    || barrel.parts(0).length != 1 || !"barrel_water".equals(barrel.parts(0)[0].model)) return false;
            if (bellows == null || furnace == null || bellows.parts(0).length != 2
                    || bellows.display.step != (stage == 1 || reopening ? 0 : 1)
                    || furnace.parts(0).length != (stage == 3 ? 0 : 1)) return false;
            if (stage == 1) {
                StationReadout info = MoundInfo.current(client.level, testPos);
                if (info == null) {
                    // Refresh at the production cadence after the station chunks become visible.
                    if (ticks % 10 == 0) {
                        net.minecraft.server.MinecraftServer server = client.getSingleplayerServer();
                        server.execute(() -> {
                            net.minecraft.world.server.ServerWorld level = server.overworld();
                            HeldWork.CHANNEL.send(net.minecraftforge.fml.network.PacketDistributor.PLAYER.with(
                                    () -> server.getPlayerList().getPlayers().get(0)),
                                    new MoundInfo(level.dimension().location(), testPos, level.getGameTime(), true, 4, 2, 6000));
                        });
                    }
                    return false;
                }
                if (info.lines.stream().noneMatch(row -> "jade.firstworks.charcoal_mound.logs".equals(row[0])
                        && "4".equals(row[1]))
                        || info.lines.stream().noneMatch(row -> "jade.firstworks.charcoal_mound.expected_yield".equals(row[0])
                        && "2".equals(row[1]))
                        || MoundInfo.current(client.level, testPos.east()) != null)
                    throw new AssertionError("Wrong mound tooltip data");
                System.out.println("FIRSTWORKS_MOUND_PACKET_PASS");
            }
            if (stage == 3) {
                if (!mold.visible.isEmpty() || !kiln.visible.isEmpty()) return false;
                System.out.println("FIRSTWORKS_STATION_DISPLAY_PASS");
                stage++;
                return true;
            }
            if (!"minecraft:clay_ball".equals(mold.display.item) || mold.visible.isEmpty()
                    || mold.display.total != 2 || mold.display.step != stage - 1
                    || kiln.visible.isEmpty() || (!reopening && kiln.display.glow <= 0)) return false;
            if (reopening) {
                System.out.println("FIRSTWORKS_RESTART_PASS " + worldId);
                stage = 4;
                return true;
            }
            if (checkpoint && stage == 2) {
                saveCheckpoint();
                stage = 4;
                return true;
            }
        }
        net.minecraft.server.MinecraftServer server = client.getSingleplayerServer();
        if (testPos == null) testPos = client.player.blockPosition().relative(client.player.getDirection(), 3);
        if (stage == 0 && "true".equals(System.getenv("FIRSTWORKS_INPUT")))
            testPos = new net.minecraft.util.math.BlockPos(testPos.getX(), 181, testPos.getZ());
        int action = reopening ? -1 : stage++;
        update = new java.util.concurrent.CompletableFuture<>();
        server.execute(() -> {
            try {
                net.minecraft.world.server.ServerWorld level = server.overworld();

                if (reopening) {
                    ManualStationEntity mold = (ManualStationEntity) level.getBlockEntity(testPos);
                    HeatStationEntity kiln = (HeatStationEntity) level.getBlockEntity(testPos.east());
                    WeavingLoomEntity loom = (WeavingLoomEntity) level.getBlockEntity(testPos.west().south());
                    WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(testPos.west().north());
                    HeatStationEntity bellows = (HeatStationEntity) level.getBlockEntity(testPos.east().north());
                    HeatStationEntity furnace = (HeatStationEntity) level.getBlockEntity(testPos.east().north().north());
                    if (!barrel.locked() || barrel.slots.process.water != 1000
                            || !"birch".equals(barrel.slots.appearance(barrel.slots.input))
                            || !"e".equals(barrel.slots.appearance(barrel.slots.output))
                            || mold.slots.progress != 1 || mold.slots.input.getCount() != 1
                            || !loom.slots.started || loom.slots.passes != 1 || loom.slots.shuttle != .5F
                            || loom.slots.input.getCount() != LoomData.COST
                            || kiln.slots.input.getCount() != 1 || furnace.slots.mold.getCount() != 1
                            || bellows.snapshot().step != 0)
                        throw new AssertionError("Saved workshop changed on reopen " + worldId);
                    update.complete(null);
                    return;
                }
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
                    Airflow.Grid airGrid = new Airflow.Grid();
                    Airflow.Tank airPump = new Airflow.Tank();
                    airGrid.sinks.add(furnace.slots.air);
                    if (!airGrid.pump(airPump, 0, 20, 250, 500, 100, 250)) throw new AssertionError("Bellows rejected");
                    bellows.press();
                    if (airGrid.pump(airPump, 0, 20, 250, 500, 100, 250)) throw new AssertionError("Cooldown ignored");
                    loom.slots.activeRecipe = loom.slots.forStack(loom.slots.input).recipeId;
                    loom.slots.started = true;
                    loom.slots.passes = 1;
                    loom.slots.shuttle = .5F;
                    mold.slots.activeRecipe = mold.slots.active("brick_mold", "minecraft:clay_ball", 1).recipeId;
                    mold.slots.progress = 1;
                } else {
                    mold.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    kiln.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    loom.slots.restore(0, 0, 0, false);
                    loom.slots.input = net.minecraft.item.ItemStack.EMPTY;
                    furnace.slots.mold = net.minecraft.item.ItemStack.EMPTY;
                    mold.slots.progress = 0;
                }
                if (action == 0) {
                    barrel.slots.input = WorkshopItems.INSTANCE.display("firstworks:tree_bark", "birch");
                    barrel.slots.output = WorkshopItems.INSTANCE.fleece(WorkshopCraft.CLEAN, 1, 14);
                    barrel.slots.process.fill(1000);
                } else {
                    level.setBlock(testPos.west().north(), level.getBlockState(testPos.west().north())
                            .setValue(WorkshopBarrel.SEALED, action == 1), 3);
                }
                if (action == 1 && "true".equals(System.getenv("FIRSTWORKS_RELOAD"))) {
                    ManualRecipe before = loom.slots.recipe("minecraft:string");
                    ManualRecipe press = mold.slots.active("brick_mold", "minecraft:clay_ball", 1);
                    ItemStack treatment = WorkshopItems.INSTANCE.create("minecraft:prismarine_shard");
                    treatment.setCount(2);
                    HotItems.heat(treatment, 900, level.getGameTime(), 1100, 3600);
                    treatment = Treatments.observe(level, treatment, CoolingProfiles.active.medium(CoolingProfiles.ICE), 900, 900, 64);
                    if (!Treatments.marker(treatment).isEmpty()) throw new AssertionError("Early cooling treatment");
                    server.reloadResources(server.getPackRepository().getSelectedIds()).join();
                    treatment = Treatments.observe(level, treatment, CoolingProfiles.active.medium(CoolingProfiles.ICE), 899, 899, 64);
                    if (treatment.getCount() != 2 || !"processed".equals(Treatments.marker(treatment)))
                        throw new AssertionError("Lost pending cooling treatment during reload");
                    System.out.println("FIRSTWORKS_TREATMENT_RELOAD_PASS");
                    ManualRecipe after = loom.slots.recipe("minecraft:string");
                    ManualRecipe newPress = mold.slots.active("brick_mold", "minecraft:clay_ball", 1);
                    if (before == null || after == null || before == after || !before.recipeId.equals(after.recipeId)
                            || press == null || newPress == null || press == newPress || !press.recipeId.equals(newPress.recipeId))
                        throw new AssertionError("Station lookup did not switch to the reloaded recipes");
                    if (!barrel.locked() || barrel.slots.process.water != 1000 || mold.slots.progress != 1
                            || !loom.slots.started || loom.slots.passes != 1 || loom.slots.shuttle != .5F)
                        throw new AssertionError("Live reload changed active work");
                    System.out.println("FIRSTWORKS_RELOAD_PASS");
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
    private static boolean dedicatedComplete;
    private static java.util.concurrent.CompletableFuture<Void> survival;
    private static int ticks;

    private static boolean simulatedUse;

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void resetBinding(TickEvent.ClientTickEvent event) {
        if (!simulatedUse) return;
        Minecraft client = Minecraft.getInstance();
        client.options.keyUse.setDown(false);
        simulatedUse = false;
    }

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getInstance();
        // Worldgen mods can trigger vanilla's experimental settings prompt on a new test save.
        if (started && !reopening && Boolean.getBoolean("firstworks.testBackports")
                && client.screen instanceof net.minecraft.client.gui.screen.ConfirmScreen
                && client.screen.getTitle() instanceof net.minecraft.util.text.TranslationTextComponent
                && "selectWorld.backupQuestion.experimental".equals(
                    ((net.minecraft.util.text.TranslationTextComponent) client.screen.getTitle()).getKey())) {
            for (net.minecraft.client.gui.IGuiEventListener child : client.screen.children()) {
                if (child instanceof net.minecraft.client.gui.widget.button.Button) {
                    ((net.minecraft.client.gui.widget.button.Button) child).onPress();
                    return;
                }
            }
        }
        if (System.getenv("FIRSTWORKS_SERVER_PORT") != null) {
            if (dedicatedComplete) return;
            if (++ticks > 7200) throw new IllegalStateException("Dedicated connection timed out");
            if (!started && client.screen instanceof net.minecraft.client.gui.screen.MainMenuScreen && ticks > 120) {
                started = true;
                int port = Integer.parseInt(System.getenv("FIRSTWORKS_SERVER_PORT"));
                client.setScreen(new net.minecraft.client.gui.screen.ConnectingScreen(
                        client.screen, client, "127.0.0.1", port));
            }
            if (client.player == null || client.level == null || !verified) return;
            net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(0, 181, 0);
            if (!(client.level.getBlockEntity(pos) instanceof WorkshopBarrelEntity)) return;
            if (!"firstworks:cherry_barrel".equals(client.level.getBlockState(pos).getBlock().getRegistryName().toString())) throw new AssertionError("Wrong dedicated barrel");
            try {
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"),
                        "DEDICATED".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            dedicatedComplete = true;
            System.out.println("FIRSTWORKS_DEDICATED_PASS " + System.getenv("FIRSTWORKS_SERVER_PORT"));
            client.stop();
            return;
        }
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out at " + client.screen);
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
            if (!checkDisplay(client) || !checkInput(client)) return;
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
                net.minecraft.client.renderer.model.IBakedModel hot = client.getItemRenderer().getModel(ingot, client.level, client.player);
                net.minecraft.client.renderer.model.IBakedModel cold = client.getItemRenderer().getModel(WorkshopItems.INSTANCE.create(HeatData.INGOT), client.level, client.player);
                if (!(hot instanceof HotModel) || cold instanceof HotModel)
                    throw new AssertionError("Unexpected hot/cold model selection");
                int[] vertices = hot.getQuads(null, null, new java.util.Random(0)).get(0).getVertices();
                int[] plain = cold.getQuads(null, null, new java.util.Random(0)).get(0).getVertices();
                if (!hot.isLayered() || hot.getLayerModels(ingot, true).size() != 2
                        || hot.getLayerModels(ingot, true).get(0).getFirst() != cold
                        || vertices[3] == plain[3] || vertices[3] != 0x643785ff)
                    throw new AssertionError("Missing heat tint");
                System.out.println("FIRSTWORKS_HEAT_MODEL_PASS");
                net.minecraft.client.renderer.model.IBakedModel partModel = client.getModelManager()
                        .getModel(new net.minecraft.util.ResourceLocation("firstworks", "block/woven_cloth"));
                net.minecraft.client.renderer.texture.TextureAtlasSprite fabric = client.getItemRenderer()
                        .getModel(WorkshopItems.INSTANCE.create("firstworks:cloth"), client.level, null).getParticleIcon();
                net.minecraft.client.renderer.model.BakedQuad woven = new FabricModel(partModel, fabric)
                        .getQuads(null, null, new java.util.Random(0)).get(0);
                if (woven.getSprite() != fabric || woven.getTintIndex() != 0)
                    throw new AssertionError("Missing vanilla loom output sprite or tint");
                woven = new FabricModel(partModel, fabric).getQuads(null, null,
                        new java.util.Random(0), net.minecraftforge.client.model.data.EmptyModelData.INSTANCE).get(0);
                if (woven.getSprite() != fabric || woven.getTintIndex() != 0)
                    throw new AssertionError("Missing loom output sprite or tint");
                System.out.println("FIRSTWORKS_FABRIC_PASS");
                GuideProbe.check();
                net.minecraft.item.ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
                int oak = WorkshopColors.barkColor(bark, 119);
                bark.getOrCreateTag().putString("FirstworksWood", "birch");
                if (oak == WorkshopColors.barkColor(bark, 119)) throw new AssertionError("Birch bark used oak texture");
                if (!"Birch Tree Bark".equals(bark.getHoverName().getString())) throw new AssertionError("Wrong birch bark name");
                System.out.println("FIRSTWORKS_BARK_PASS");
                checkCreative(client);
                boolean grotto = Boolean.getBoolean("firstworks.testGrotto");
                if (grotto && (!grottoRecipes || client.player == null || client.player.tickCount < 20))
                    throw new AssertionError("Grotto player session did not complete");
                JadeProbe.check(fields -> JadePlugin.translate(fields).getString());
                boolean namedPreview = FirstworksJei.displays().stream().anyMatch(row ->
                        row.data.station.equals("stone_anvil") && row.input.getCount() == 3 && row.extra.getCount() == 2
                        && row.input.getHoverName().getString().equals("Named input")
                        && row.extra.getHoverName().getString().equals("Named catalyst"));
                if (!namedPreview) throw new AssertionError("JEI lost named ingredient or catalyst");
                verifyLegacyStack();
                if (grotto) System.out.println("FIRSTWORKS_GROTTO_PLAYER_PASS");
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"),
                        (grotto ? "GROTTO_PLAYER" : "PASS").getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.stop();
        } else if (!started && client.screen instanceof net.minecraft.client.gui.screen.MainMenuScreen && ticks > 120) {
            started = true;
            if (reopening) {
                loadCheckpoint();
                client.loadLevel(worldId);
                return;
            }
            String name = worldId;
            java.nio.file.Path pack = java.nio.file.Paths.get("saves", name, "datapacks", "firstworks-tools");
            java.nio.file.Path tags = pack.resolve("data/firstworks/tags/items");
            try {
                java.nio.file.Files.createDirectories(tags);
                java.nio.file.Files.write(pack.resolve("pack.mcmeta"),
                        "{\"pack\":{\"pack_format\":6,\"description\":\"Firstworks test tools\"}}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                for (String tag : new String[]{"hammers", "workstation_igniters", "resin_tapping_tools", "charcoal_igniters"}) {
                    try (java.io.InputStream in = ViewerSmoke.class.getResourceAsStream("/firstworks-tool-pack/" + tag + ".json")) {
                        java.nio.file.Files.copy(in, tags.resolve(tag + ".json"));
                    }
                }
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            net.minecraft.util.registry.DynamicRegistries.Impl registries = net.minecraft.util.registry.DynamicRegistries.builtin();
            java.util.Properties settings = new java.util.Properties();
            settings.setProperty("level-seed", "101");
            client.createLevel(name, new net.minecraft.world.WorldSettings(name, net.minecraft.world.GameType.SURVIVAL,
                    false, net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.GameRules(),
                    new net.minecraft.util.datafix.codec.DatapackCodec(java.util.Arrays.asList("vanilla", "file/firstworks-tools"), java.util.Collections.emptyList())), registries,
                    net.minecraft.world.gen.settings.DimensionGeneratorSettings.create(registries, settings));
        }
    }

    private static void checkFinish(net.minecraft.entity.player.ServerPlayerEntity player, String wood, ItemStack dye) {
        ItemStack material = new ItemStack(net.minecraft.item.Items.OAK_PLANKS);
        for (String part : new String[]{"boards", "slats"}) {
            ResourceLocation id = new ResourceLocation("firstworks", wood + "_" + part);
            net.minecraft.inventory.CraftingInventory grid = new net.minecraft.inventory.CraftingInventory(player.inventoryMenu, 3, 3);
            boolean boards = part.equals("boards");
            for (int slot : boards ? new int[]{1, 3, 5, 7} : new int[]{0, 1, 2})
                grid.setItem(slot, material.copy());
            if (boards) grid.setItem(4, dye);
            net.minecraft.item.crafting.ICraftingRecipe recipe = (net.minecraft.item.crafting.ICraftingRecipe)
                    player.getServer().getRecipeManager().byKey(id).get();
            if (!recipe.matches(grid, player.level)) throw new AssertionError("Cannot craft " + id);
            material = recipe.assemble(grid);
            if (!id.equals(material.getItem().getRegistryName()) || material.getCount() != (boards ? 4 : 6))
                throw new AssertionError("Wrong yield for " + id);
            material.setCount(1);
        }
        WoodProbe.checkWood(player.getServer().overworld(), player.inventoryMenu, wood, "firstworks:" + wood + "_boards", "firstworks:" + wood + "_slats");
    }

    private static volatile boolean grottoRecipes;

    private static void checkTongsRepair(net.minecraft.entity.player.PlayerEntity player) {
        net.minecraft.item.crafting.RepairItemRecipe recipe = new net.minecraft.item.crafting.RepairItemRecipe(new ResourceLocation("repair_item"));
        for (int mask = 0; mask < 4; mask++) {
            ItemStack left = WorkshopItems.INSTANCE.create("firstworks:primitive_tongs");
            left.setDamageValue(40);
            ItemStack right = left.copy();
            if ((mask & 1) != 0) HotItems.savePayload(left, new ItemStack(Items.IRON_INGOT, 2));
            if ((mask & 2) != 0) HotItems.savePayload(right, new ItemStack(Items.GOLD_INGOT));
            net.minecraft.inventory.CraftingInventory grid = new net.minecraft.inventory.CraftingInventory(player.inventoryMenu, 2, 1);
            grid.setItem(0, left);
            grid.setItem(1, right);
            java.util.List<ItemStack> rest = recipe.getRemainingItems(grid);
            if (rest.get(0).getCount() != ((mask & 1) != 0 ? 2 : 0)
                    || rest.get(1).getCount() != ((mask & 2) != 0 ? 1 : 0)
                    || !rest.get(0).isEmpty() && rest.get(0).getItem() != Items.IRON_INGOT
                    || !rest.get(1).isEmpty() && rest.get(1).getItem() != Items.GOLD_INGOT)
                throw new AssertionError("Lost crafting workpiece " + mask);
            for (net.minecraft.inventory.container.Container menu : new net.minecraft.inventory.container.Container[]{
                    new net.minecraft.inventory.container.RepairContainer(1, player.inventory),
                    new net.minecraft.inventory.container.GrindstoneContainer(2, player.inventory)}) {
                net.minecraft.inventory.container.Container previous = player.containerMenu;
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

    private static void checkSurvival(net.minecraft.server.MinecraftServer server) {
        boolean richGuide = server.getRecipeManager().byKey(new net.minecraft.util.ResourceLocation("firstworks", "field_guide")).isPresent();
        boolean plainGuide = server.getRecipeManager().byKey(new net.minecraft.util.ResourceLocation("firstworks", "field_guide_plain")).isPresent();
        if (richGuide == plainGuide || richGuide != Boolean.getBoolean("firstworks.testGuide"))
            throw new AssertionError("Unexpected guides: illustrated=" + richGuide + " plain=" + plainGuide);

        checkTongsRepair(server.getPlayerList().getPlayers().get(0));
        if (Boolean.getBoolean("firstworks.testCopper")) {
            if (CopperSupply.active.generateOre || ForgeRegistries.BLOCKS.containsKey(new ResourceLocation("firstworks:copper_ore")))
                throw new AssertionError("Unexpected copper ore");
            for (String id : new String[]{"copper_ore", "raw_copper", "copper_ingot"})
                if (ForgeRegistries.ITEMS.containsKey(new ResourceLocation("firstworks", id)))
                    throw new AssertionError("Unexpected copper item " + id);
            String rawId = "minecraft:prismarine_shard", ingotId = "minecraft:gold_ingot";
            ItemStack ingot = WorkshopItems.INSTANCE.create(ingotId);
            if (!ingotId.equals(HeatData.INGOT) || !rawId.equals(HeatData.RAW)
                    || !PrimitiveTier.COPPER.getRepairIngredient().test(ingot))
                throw new AssertionError("Wrong copper repair item");
            if (!ViewerCategories.copperCharge(rawId, ingotId)
                    || !ingotId.equals(ProcessRecipe.select(server.overworld(), "stone_anvil", "firstworks:annealed_copper_billet", 1).result)
                    || !"firstworks:copper_plate".equals(ProcessRecipe.select(server.overworld(), "stone_anvil", ingotId, 1, "", 0, null, null, false, "flatten").result)
                    || !"firstworks:copper_fasteners".equals(ProcessRecipe.select(server.overworld(), "stone_anvil", ingotId, 1, "", 0, null, null, false, "draw").result))
                throw new AssertionError("Copper processing provider mismatch");
            ResourceLocation key = new ResourceLocation("firstworks:copper_knife");
            java.util.List<net.minecraft.item.crafting.Ingredient> ingredients =
                    server.getRecipeManager().byKey(key).get().getIngredients();
            for (ItemStack expected : new ItemStack[]{ingot,
                    WorkshopItems.INSTANCE.create("firstworks:hafting_compound")})
                if (ingredients.stream().noneMatch(ingredient -> ingredient.test(expected)))
                    throw new AssertionError("Copper knife ingredient mismatch " + expected);
            System.out.println("FIRSTWORKS_COPPER_PROVIDER_PASS");
        } else if (CopperSupply.active.registers("copper_ore")) {
            net.minecraft.block.Block ore = ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks:copper_ore"));
            ItemStack pick = new ItemStack(net.minecraft.item.Items.IRON_PICKAXE);
            java.util.List<ItemStack> drops = net.minecraft.block.Block.getDrops(ore.defaultBlockState(), server.overworld(),
                    net.minecraft.util.math.BlockPos.ZERO, null, null, pick);
            if (drops.size() != 1 || !CopperSupply.RAW.equals(WorkshopItems.INSTANCE.id(drops.get(0)))
                    || drops.get(0).getCount() < 2 || drops.get(0).getCount() > 5)
                throw new AssertionError("Copper ore drops " + drops);
            pick.enchant(net.minecraft.enchantment.Enchantments.SILK_TOUCH, 1);
            drops = net.minecraft.block.Block.getDrops(ore.defaultBlockState(), server.overworld(),
                    net.minecraft.util.math.BlockPos.ZERO, null, null, pick);
            if (drops.size() != 1 || drops.get(0).getItem() != ore.asItem() || drops.get(0).getCount() != 1)
                throw new AssertionError("Copper Silk Touch drops " + drops);
            System.out.println("FIRSTWORKS_COPPER_DROPS_PASS");
        }
        net.minecraft.entity.player.ServerPlayerEntity player = server.getPlayerList().getPlayers().get(0);
        ItemStack extraHammer = new ItemStack(net.minecraft.item.Items.IRON_AXE);
        ItemStack extraIgniter = new ItemStack(net.minecraft.item.Items.PRISMARINE_CRYSTALS);
        if (!WorkshopItems.tagged(extraHammer, "hammers") || !WorkshopItems.igniter(extraIgniter)
                || WorkshopItems.tagged(extraIgniter, "hammers"))
            throw new AssertionError("Custom tool lookup failed");
        System.out.println("FIRSTWORKS_TOOL_ROLES_PASS");
        if (player.isCreative()) throw new AssertionError("Expected survival");
        net.minecraft.world.server.ServerWorld level = server.overworld();
        ItemStack string = new ItemStack(net.minecraft.item.Items.STRING);
        ItemStack twine = WorkshopItems.INSTANCE.create("firstworks:twine");
        ItemStack stick = new ItemStack(net.minecraft.item.Items.STICK);
        for (String key : new String[]{"basket", "rope"}) {
            ResourceLocation id = new ResourceLocation("firstworks", key);
            net.minecraft.inventory.CraftingInventory grid = new net.minecraft.inventory.CraftingInventory(player.inventoryMenu, 3, 3);
            ItemStack[] ingredients = key.equals("basket")
                    ? new ItemStack[]{stick, WorkshopItems.INSTANCE.create("firstworks:rope"), stick,
                            string, ItemStack.EMPTY, twine, stick, string, stick}
                    : new ItemStack[]{string, twine, string};
            for (int slot = 0; slot < ingredients.length; slot++) grid.setItem(slot, ingredients[slot].copy());
            net.minecraft.item.crafting.ICraftingRecipe recipe = (net.minecraft.item.crafting.ICraftingRecipe)
                    player.getServer().getRecipeManager().byKey(id).get();
            if (!recipe.matches(grid, player.level))
                throw new AssertionError("Mixed string recipe failed " + id);
        }
        checkFinish(player, "bamboo", new ItemStack(net.minecraft.item.Items.YELLOW_DYE));
        checkFinish(player, "cherry", new ItemStack(net.minecraft.item.Items.PINK_DYE));
        checkFinish(player, "mangrove", new ItemStack(net.minecraft.item.Items.RED_DYE));
        if (Boolean.getBoolean("firstworks.testGrotto")) {
            WoodProbe.checkWood(player.getServer().overworld(), player.inventoryMenu, "cherry",
                    "cherryblossomgrotto:cherry_blossom_planks", "cherryblossomgrotto:cherry_blossom_slab");
            grottoRecipes = true;
            System.out.println("FIRSTWORKS_GROTTO_RECIPES_PASS");
        }
        if (Boolean.getBoolean("firstworks.testBackports")) {
            WoodProbe.checkWood(player.getServer().overworld(), player.inventoryMenu, "cherry", "biomesoplenty:cherry_planks", "biomesoplenty:cherry_slab");
            WoodProbe.checkWood(player.getServer().overworld(), player.inventoryMenu, "cherry", "futurecherry:cherry_planks", "futurecherry:cherry_slab");
            System.out.println("FIRSTWORKS_BACKPORTS_PASS");
        }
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
                ResourceLocation group = new ResourceLocation("firstworks", kind + "s");
                if (!net.minecraft.tags.BlockTags.getAllTags().getTagOrEmpty(group).contains(block)
                        || !net.minecraft.tags.ItemTags.getAllTags().getTagOrEmpty(group).contains(block.asItem()))
                    throw new AssertionError("Missing family tags " + key);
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
        barrel.slots.input = new ItemStack(Items.FLINT, 2);
        BarrelFluids tanks = new BarrelFluids(barrel, null);
        net.minecraftforge.fluids.capability.IFluidHandler.FluidAction execute =
                net.minecraftforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        net.minecraftforge.fluids.FluidStack lava = new net.minecraftforge.fluids.FluidStack(net.minecraft.fluid.Fluids.LAVA, 500);
        lava.getOrCreateTag().putInt("Batch", 7);
        if (tanks.fill(lava, execute) != 500) throw new AssertionError("Custom barrel input");
        lava.getOrCreateTag().putInt("Batch", 8);
        if (tanks.fill(lava, execute) != 0 || !tanks.drain(lava, execute).isEmpty()
                || tanks.getFluidInTank(0).getOrCreateTag().getInt("Batch") != 7)
            throw new AssertionError("Mixed or aliased fluid tags");
        net.minecraft.nbt.CompoundNBT update = barrel.getUpdateTag();
        if (!"minecraft:lava".equals(update.getString("SurfaceFluid"))
                || update.getCompound("SurfaceData").getInt("Batch") != 7)
            throw new AssertionError("Missing visible fluid tag");
        NativeIngredient nbt = new NativeIngredient(new com.google.gson.Gson().fromJson(
                "{type:'forge:nbt',item:'minecraft:flint',nbt:{Batch:7}}", com.google.gson.JsonObject.class));
        ItemStack sample = new ItemStack(Items.FLINT);
        if (nbt.matches(sample)) throw new AssertionError("Ignored native predicate");
        sample.getOrCreateTag().putInt("Batch", 7);
        if (!nbt.matches(sample)) throw new AssertionError("Native ingredient rejected matching stack");
        barrel.slots.tick(false);
        barrel.slots.tick(false);
        if (!barrel.slots.input.isEmpty() || barrel.slots.output.getCount() != 2
                || !"Pack result".equals(barrel.slots.output.getHoverName().getString())
                || ProcessRecipe.spin(level, barrel.slots.output) == null
                || ProcessRecipe.spin(level, new ItemStack(Items.BRICK)) != null
                || tanks.drain(250, execute).getFluid() != net.minecraft.fluid.Fluids.WATER)
            throw new AssertionError("Extended barrel or spindle recipe");
        barrel.slots.output = ItemStack.EMPTY;
        ItemStack emerald = new ItemStack(Items.EMERALD, 3);
        if (ProcessRecipe.capacity(level, emerald) != 0 || ProcessRecipe.batchLimit(level, emerald) != 0)
            throw new AssertionError("Plain input accepted by named anvil recipe");
        emerald.setHoverName(new net.minecraft.util.text.StringTextComponent("Named input"));
        if (ProcessRecipe.capacity(level, emerald) != 777 || ProcessRecipe.batchLimit(level, emerald) != 3)
            throw new AssertionError("Named input rejected by anvil recipe");
        System.out.println("FIRSTWORKS_EXTENDED_RECIPE_PASS");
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
            if (!barrel.slots.process.cancelled || barrel.slots.input.getCount() != 2
                    || barrel.slots.process.water != 750 || !barrel.slots.output.isEmpty())
                throw new AssertionError("KubeJS completion or cancellation failed");
            System.out.println("FIRSTWORKS_SCRIPTS_PASS");
        }
        System.out.println("FIRSTWORKS_SURVIVAL_PASS");
    }

    private static void verifyLegacyStack() {
        ProcessIngredient tagged = new ProcessIngredient(new com.google.gson.Gson().fromJson(
                "{type:'forge:nbt',item:'minecraft:flint',nbt:{Batch:7}}", com.google.gson.JsonObject.class));
        tagged.bind(json -> new StackPatch(new CoolingPatch(json)), NativeIngredient::new);
        if (FirstworksJei.previews(tagged, "minecraft:flint", 2).get(0).getOrCreateTag().getInt("Batch") != 7)
            throw new AssertionError("JEI lost native ingredient data");
        String json = "{'minecraft:custom_name':{text:'Sample',bold:true},'minecraft:lore':[{text:'Gold',color:'gold'}],"
                + "'minecraft:attribute_modifiers':{modifiers:[{id:'test:bonus',type:'minecraft:generic.attack_damage',"
                + "amount:2,operation:'add_value',slot:'mainhand'}]},'minecraft:potion_contents':{potion:'minecraft:water',"
                + "custom_effects:[{id:'minecraft:speed',duration:80,amplifier:1}]}}";
        StackPatch patch = new StackPatch(new CoolingPatch(new com.google.gson.Gson().fromJson(json, com.google.gson.JsonObject.class)));
        net.minecraft.item.ItemStack sample = StackPatch.apply(new net.minecraft.item.ItemStack(net.minecraft.item.Items.POTION), patch);
        net.minecraft.nbt.CompoundNBT data = sample.getTag();
        if (!sample.getHoverName().getString().contains("Sample")
                || !data.getCompound("display").getString("Name").contains("bold")
                || !data.getCompound("display").getList("Lore", 8).getString(0).contains("Gold")
                || !data.getList("AttributeModifiers", 10).getCompound(0).hasUUID("UUID")
                || data.getList("CustomPotionEffects", 10).getCompound(0).getByte("Id") != 1)
            throw new AssertionError("Legacy text, modifier or potion conversion failed: " + data);
    }

    private static void checkCreative(Minecraft client) {
        net.minecraft.util.NonNullList<ItemStack> entries = net.minecraft.util.NonNullList.create();
        net.minecraft.util.NonNullList<ItemStack> search = net.minecraft.util.NonNullList.create();
        CreativeGroup.TAB.fillItemList(entries);
        net.minecraft.item.ItemGroup.TAB_SEARCH.fillItemList(search);
        if (!CreativeGroup.TAB.hasSearchBar() || !CreativeEntries.ICON.equals(WorkshopItems.INSTANCE.id(CreativeGroup.TAB.makeIcon())))
            throw new AssertionError("Missing creative search bar or barrel icon");
        for (java.util.Collection<ItemStack> stacks : java.util.Arrays.asList(entries, search)) {
            WorkshopProbe.creative(stacks, WorkshopItems.INSTANCE::id, WorkshopItems.INSTANCE::appearance,
                    Boolean.getBoolean("firstworks.testScripts"));
        }
        int textileRows = TextileRecipes.displays().size();
        if (textileRows != 32) throw new AssertionError("Expected 32 JEI textile rows, got " + textileRows);
        System.out.println("FIRSTWORKS_CREATIVE_PASS");
    }
}
