package com.nstut.firstworks;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.client.event.ScreenEvent;

@Mod.EventBusSubscriber(modid = "firstworks", value = Dist.CLIENT)
public final class ViewerSmoke {
    private static TitleScreen title;
    private static boolean started;
    private static boolean dedicatedComplete;
    private static int ticks;
    private static int stage;
    private static net.minecraft.core.BlockPos testPos;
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
            testPos = new net.minecraft.core.BlockPos(Integer.parseInt(data.get(1)), Integer.parseInt(data.get(2)),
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
            var level = server.overworld();
            ManualStationEntity mortar = (ManualStationEntity) level.getBlockEntity(testPos.south());
            if (setup) {
                mortar.slots.input = WorkshopItems.INSTANCE.create("minecraft:bone");
                mortar.slots.activeRecipe = mortar.slots.active("mortar_and_pestle", "minecraft:bone", 1).recipeId;
                mortar.slots.progress = 2;
                server.getPlayerList().getPlayers().get(0).connection.teleport(
                        testPos.getX() + .75, testPos.getY() + 1, testPos.getZ() + 1.5, 0, 90);
            }
            grindProgress = mortar.slots.progress;
            net.minecraft.core.BlockPos tank = testPos.east(3);
            if (setup) {
                level.setBlock(tank, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:barrel")).defaultBlockState().setValue(WorkshopBarrel.SEALED, true), 3);
                level.setBlock(tank.above(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(), 3);
                level.setBlock(tank.below(), net.minecraft.world.level.block.Blocks.HOPPER.defaultBlockState(), 3);
                ((net.minecraft.world.Container) level.getBlockEntity(tank.above())).setItem(0,
                        WorkshopItems.INSTANCE.create("firstworks:plant_fibre"));
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(tank);
                WorkshopProbe.barrel(barrel.slots, () -> {
                    level.setBlock(tank.east(), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
                    level.setBlock(tank.east(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                }, () -> level.getBlockState(tank).getValue(WorkshopBarrel.SEALED), () -> {
                    net.minecraft.world.entity.player.Player tester = server.getPlayerList().getPlayers().get(0);
                    net.minecraft.world.item.ItemStack mainBefore = tester.getMainHandItem();
                    net.minecraft.world.item.ItemStack offBefore = tester.getOffhandItem();
                    try {
                        tester.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, WorkshopItems.INSTANCE.create("minecraft:cobblestone"));
                        tester.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, WorkshopItems.INSTANCE.create("minecraft:water_bucket"));
                        barrel.interact(tester, tester.getMainHandItem(), false,
                                lid -> { throw new AssertionError("offhand unexpectedly changed lid"); });
                    } finally {
                        tester.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, mainBefore);
                        tester.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, offBefore);
                    }
                });
                barrel.slots.output = WorkshopItems.INSTANCE.create("firstworks:retted_fibre");
                barrel.inventoryChanged();
                hopperStart = level.getGameTime();
            }
            if (!hopperPassed) {
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getBlockEntity(tank);
                net.minecraft.world.Container upper = (net.minecraft.world.Container) level.getBlockEntity(tank.above());
                net.minecraft.world.Container lower = (net.minecraft.world.Container) level.getBlockEntity(tank.below());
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
                net.minecraft.core.BlockPos at = testPos.south().above(5);
                if (scene == 1) {
                    level.setBlock(at, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:charcoal_pile"))
                            .defaultBlockState().setValue(CharcoalPile.AMOUNT, 4), 3);
                    server.getPlayerList().getPlayers().get(0).connection.teleport(
                            at.getX() + .5, at.getY() - 1, at.getZ() - 1.5, 0, 8);
                } else if (scene == 41) {
                    level.setBlock(at.south(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:crucible_furnace")).defaultBlockState(), 3);
                    level.setBlock(at, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:bellows"))
                            .defaultBlockState().setValue(HeatStation.FACING, net.minecraft.core.Direction.SOUTH), 3);
                }
                return;
            }
            if (weaving > 0) {
                net.minecraft.core.BlockPos at = testPos.south().above(5);
                if (weaving == 1) {
                    level.setBlock(at.north(2).below(2), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), 3);
                    level.setBlock(at, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:loom")).defaultBlockState(), 3);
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
            net.minecraft.client.Screenshot.grab(new java.io.File("."), name, client.getMainRenderTarget(), message -> {});
        }
        if (inputTicks < 15) return false;
        boolean down = MouseProbe.physical && org.lwjgl.glfw.GLFW.glfwGetMouseButton(client.getWindow().getWindow(), 1) == org.lwjgl.glfw.GLFW.GLFW_PRESS;
        MouseProbe.observe(down, grindProgress, weaving, gripped, text -> client.player.displayClientMessage(net.minecraft.network.chat.Component.literal(text), true));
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
                if (client.getModelManager().getModel(new net.minecraft.resources.ResourceLocation("firstworks", "block/" + part))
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
                            var level = server.overworld();
                            HeldWork.CHANNEL.send(net.minecraftforge.network.PacketDistributor.PLAYER.with(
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
            testPos = new net.minecraft.core.BlockPos(testPos.getX(), 181, testPos.getZ());
        int action = reopening ? -1 : stage++;
        update = new java.util.concurrent.CompletableFuture<>();
        server.execute(() -> {
            try {
                var level = server.overworld();
                if (action == 0) {
                    var recipes = server.getRecipeManager();
                    boolean illustrated = recipes.byKey(new net.minecraft.resources.ResourceLocation("firstworks:field_guide")).isPresent();
                    boolean plain = recipes.byKey(new net.minecraft.resources.ResourceLocation("firstworks:field_guide_plain")).isPresent();
                    if (plain == illustrated || illustrated != Boolean.getBoolean("firstworks.testGuide"))
                        throw new AssertionError("Unexpected guides: illustrated=" + illustrated + " plain=" + plain);
                }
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
                    level.setBlock(testPos.west(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:pottery_wheel")).defaultBlockState(), 3);
                    level.setBlock(testPos.north(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:quern")).defaultBlockState(), 3);
                    level.setBlock(testPos.south(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:mortar_and_pestle")).defaultBlockState(), 3);
                    level.setBlock(testPos, net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:brick_mold")).defaultBlockState(), 3);
                    level.setBlock(testPos.east(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:kiln")).defaultBlockState(), 3);
                    level.setBlock(testPos.west().south(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:loom")).defaultBlockState(), 3);
                    level.setBlock(testPos.west().north(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:barrel")).defaultBlockState(), 3);
                    level.setBlock(testPos.east().north(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:bellows")).defaultBlockState(), 3);
                    level.setBlock(testPos.east().north().north(), net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(new net.minecraft.resources.ResourceLocation("firstworks:crucible_furnace")).defaultBlockState(), 3);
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
                    mold.slots.input = net.minecraft.world.item.ItemStack.EMPTY;
                    kiln.slots.input = net.minecraft.world.item.ItemStack.EMPTY;
                    loom.slots.restore(0, 0, 0, false);
                    loom.slots.input = net.minecraft.world.item.ItemStack.EMPTY;
                    furnace.slots.mold = net.minecraft.world.item.ItemStack.EMPTY;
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
                    var treatment = WorkshopItems.INSTANCE.create("minecraft:prismarine_shard");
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

    @SubscribeEvent public static void opening(ScreenEvent.Opening event) {
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        if (event.getNewScreen() instanceof net.minecraft.client.gui.screens.DisconnectedScreen) Minecraft.getInstance().stop();
        if (event.getNewScreen() != null) System.out.println("Firstworks viewer screen " + event.getNewScreen().getClass().getName());
        if (event.getNewScreen() instanceof TitleScreen menu) title = menu;
    }

    private static boolean simulatedUse;

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void resetBinding(TickEvent.ClientTickEvent event) {
        if (!simulatedUse) return;
        Minecraft client = Minecraft.getInstance();
        client.options.keyUse.setDown(false);
        simulatedUse = false;
    }

    // A slow frame can dispatch more ticks before the main loop exits.
    private static boolean finished;

    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void tick(TickEvent.ClientTickEvent event) {
        if (finished || event.phase != TickEvent.Phase.END) return;
        if (!Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getInstance();
        if (System.getenv("FIRSTWORKS_SERVER_PORT") != null) {
            if (dedicatedComplete) return;
            if (++ticks > 7200) throw new IllegalStateException("Dedicated connection timed out");
            if (!started && title != null && ticks > 120) {
                started = true;
                int port = Integer.parseInt(System.getenv("FIRSTWORKS_SERVER_PORT"));
                String address = "127.0.0.1:" + port;
                net.minecraft.client.gui.screens.ConnectScreen.startConnecting(title, client,
                        net.minecraft.client.multiplayer.resolver.ServerAddress.parseString(address),
                        new net.minecraft.client.multiplayer.ServerData("Firstworks", address, false), false);
            }
            if (client.player == null || client.level == null || !verified) return;
            net.minecraft.core.BlockPos pos = new net.minecraft.core.BlockPos(0, 181, 0);
            if (!(client.level.getBlockEntity(pos) instanceof WorkshopBarrelEntity)) return;
            if (!"firstworks:cherry_barrel".equals(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(client.level.getBlockState(pos).getBlock()).toString())) throw new AssertionError("Wrong dedicated barrel");
            try {
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"),
                        "DEDICATED".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            dedicatedComplete = true;
            System.out.println("FIRSTWORKS_DEDICATED_PASS " + System.getenv("FIRSTWORKS_SERVER_PORT"));
            finished = true;
            client.stop();
            return;
        }
        if (++ticks > 3600) throw new IllegalStateException("JEI world check timed out");
        if (verified && client.player != null && client.player.tickCount > 40) {
            if (!checkDisplay(client) || !checkInput(client)) return;
            try {
                net.minecraft.world.item.ItemStack ingot = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                HotItems.heat(ingot, 560, client.level.getGameTime(), 1100, 3600);
                boolean readable = ingot.getTooltipLines(client.player, net.minecraft.world.item.TooltipFlag.NORMAL)
                        .stream().map(entry -> entry.getString())
                        .anyMatch(text -> text.contains("560") && text.contains("Workable") && text.contains("~10s"));
                if (!readable) throw new AssertionError("Missing translated heat window");
                System.out.println("FIRSTWORKS_HEAT_TOOLTIP_PASS");
                var hot = client.getItemRenderer().getModel(ingot, client.level, client.player, 0);
                var cold = client.getItemRenderer().getModel(WorkshopItems.INSTANCE.create(HeatData.INGOT), client.level, client.player, 0);
                var passes = hot.getRenderPasses(ingot, false);
                if (passes.size() != 2 || cold.getRenderPasses(ingot, false).size() != 1)
                    throw new AssertionError("Invalid heat overlay passes");
                var random = net.minecraft.util.RandomSource.create();
                var base = passes.get(0).getQuads(null, null, random);
                var glow = passes.get(1).getQuads(null, null, random);
                if (base.isEmpty() || glow.size() != base.size() || glow.get(0).getSprite() != base.get(0).getSprite()
                        || glow.get(0).getVertices()[3] == base.get(0).getVertices()[3])
                    throw new AssertionError("Missing tinted heat geometry");
                System.out.println("FIRSTWORKS_HEAT_MODEL_PASS");
                var partModel = client.getModelManager().getModel(new net.minecraft.resources.ResourceLocation("firstworks", "block/woven_cloth"));
                var fabric = client.getItemRenderer().getModel(WorkshopItems.INSTANCE.create("firstworks:cloth"), client.level, null, 0).getParticleIcon();
                var woven = new FabricModel(partModel, fabric).getQuads(null, null, random).get(0);
                if (woven.getSprite() != fabric || woven.getTintIndex() != 0)
                    throw new AssertionError("Missing vanilla loom output sprite or tint");
                woven = new FabricModel(partModel, fabric).getQuads(null, null,
                        random, net.minecraftforge.client.model.data.ModelData.EMPTY, null).get(0);
                if (woven.getSprite() != fabric || woven.getTintIndex() != 0)
                    throw new AssertionError("Missing loom output sprite or tint");
                System.out.println("FIRSTWORKS_FABRIC_PASS");
                GuideProbe.check();
                var bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
                int oak = WorkshopColors.barkColor(bark, 119);
                bark.getOrCreateTag().putString("FirstworksWood", "birch");
                if (oak == WorkshopColors.barkColor(bark, 119)) throw new AssertionError("Birch bark used oak texture");
                if (!"Birch Tree Bark".equals(bark.getHoverName().getString())) throw new AssertionError("Wrong birch bark name");
                System.out.println("FIRSTWORKS_BARK_PASS");
                checkCreative(client);
                if (Boolean.getBoolean("firstworks.testWood")) {
                    for (String path : new String[]{"blockstates/smoked_oak_loom", "models/block/smoked_oak_loom_8",
                            "models/block/smoked_oak_barrel_sealed", "models/item/smoked_oak_barrel"}) {
                        var resource = new net.minecraft.resources.ResourceLocation("kubejs:" + path + ".json");
                        if (client.getResourceManager().getResource(resource).isEmpty())
                            throw new AssertionError("Missing scripted wood asset " + path);
                    }
                    System.out.println("FIRSTWORKS_WOOD_ASSETS_PASS");
                }
                JadeProbe.check(fields -> JadePlugin.translate(fields).getString());
                boolean namedPreview = FirstworksJei.displays().stream().anyMatch(row ->
                        row.data.station.equals("stone_anvil") && row.input.getCount() == 3 && row.extra.getCount() == 2
                        && row.input.getHoverName().getString().equals("Named input")
                        && row.extra.getHoverName().getString().equals("Named catalyst"));
                if (!namedPreview) throw new AssertionError("JEI lost named ingredient or catalyst");
                verifyLegacyStack();
                java.nio.file.Files.writeString(java.nio.file.Path.of("viewer.result"), "PASS");
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            finished = true;
            client.stop();
        } else if (!started && title != null && ticks > 120) {
            started = true;
            if (reopening) {
                loadCheckpoint();
                client.createWorldOpenFlows().loadLevel(title, worldId);
                return;
            }
            var settings = new LevelSettings("Firstworks JEI test", GameType.CREATIVE,
                    false, net.minecraft.world.Difficulty.NORMAL, true, new net.minecraft.world.level.GameRules(),
                    WorldDataConfiguration.DEFAULT);
            client.createWorldOpenFlows().createFreshLevel(worldId, settings,
                    new WorldOptions(101L, false, false), WorldPresets::createNormalWorldDimensions);
        }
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
        net.minecraft.world.item.ItemStack sample = StackPatch.apply(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.POTION), patch);
        net.minecraft.nbt.CompoundTag data = sample.getTag();
        if (!sample.getHoverName().getString().contains("Sample")
                || !data.getCompound("display").getString("Name").contains("bold")
                || !data.getCompound("display").getList("Lore", 8).getString(0).contains("Gold")
                || !data.getList("AttributeModifiers", 10).getCompound(0).hasUUID("UUID")
                || data.getList("CustomPotionEffects", 10).getCompound(0).getByte("Id") != 1)
            throw new AssertionError("Legacy text, modifier or potion conversion failed: " + data);
    }

    private static void checkCreative(Minecraft client) {
        var tab = CreativeGroup.tab.get();
        tab.buildContents(new net.minecraft.world.item.CreativeModeTab.ItemDisplayParameters(
                client.level.enabledFeatures(), false, client.level.registryAccess()));
        if (!tab.hasSearchBar() || !CreativeEntries.ICON.equals(WorkshopItems.INSTANCE.id(tab.getIconItem())))
            throw new AssertionError("Missing creative search bar or barrel icon");
        for (java.util.Collection<net.minecraft.world.item.ItemStack> stacks : java.util.List.of(tab.getDisplayItems(), tab.getSearchTabDisplayItems())) {
            WorkshopProbe.creative(stacks, WorkshopItems.INSTANCE::id, WorkshopItems.INSTANCE::appearance,
                    Boolean.getBoolean("firstworks.testWood"));
        }
        int textileRows = TextileRecipes.displays().size();
        if (textileRows != 32) throw new AssertionError("Expected 32 JEI textile rows, got " + textileRows);
        System.out.println("FIRSTWORKS_CREATIVE_PASS");
    }
}
