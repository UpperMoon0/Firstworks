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
        net.minecraft.server.MinecraftServer server = client.getIntegratedServer();
        final boolean setup = inputTicks == 1;
        final int weaving = loomStart == 0 ? 0 : inputTicks - loomStart;
        server.addScheduledTask(() -> {
            net.minecraft.world.WorldServer level = server.getWorld(0);
            ManualStationEntity mortar = (ManualStationEntity) level.getTileEntity(testPos.south());
            if (setup) {
                server.getPlayerList().getPlayers().get(0).setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, ItemStack.EMPTY);
                net.minecraft.entity.player.EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
                player.sendContainerToPlayer(player.inventoryContainer);
                mortar.slots.input = WorkshopItems.INSTANCE.create("minecraft:bone");
                mortar.slots.activeRecipe = mortar.slots.active("mortar_and_pestle", "minecraft:bone", 1).recipeId;
                mortar.slots.progress = 2;
                server.getPlayerList().getPlayers().get(0).connection.setPlayerLocation(
                        testPos.getX() + .75, testPos.getY() + 1, testPos.getZ() + 1.5, 0, 90);
            }
            grindProgress = mortar.slots.progress;
            net.minecraft.util.math.BlockPos tank = testPos.east(3);
            if (setup) {
                level.setBlockState(tank, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "barrel")).getDefaultState().withProperty(WorkshopBarrel.SEALED, true), 3);
                level.setBlockState(tank.up(), net.minecraft.init.Blocks.HOPPER.getDefaultState(), 3);
                level.setBlockState(tank.down(), net.minecraft.init.Blocks.HOPPER.getDefaultState(), 3);
                ((net.minecraft.inventory.IInventory) level.getTileEntity(tank.up())).setInventorySlotContents(0,
                        WorkshopItems.INSTANCE.create("firstworks:plant_fibre"));
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(tank);
                WorkshopProbe.barrel(barrel.slots, () -> {
                    level.setBlockState(tank.east(), net.minecraft.init.Blocks.REDSTONE_BLOCK.getDefaultState(), 3);
                    level.setBlockState(tank.east(), net.minecraft.init.Blocks.AIR.getDefaultState(), 3);
                }, () -> level.getBlockState(tank).getValue(WorkshopBarrel.SEALED), () -> {
                    net.minecraft.entity.player.EntityPlayer tester = server.getPlayerList().getPlayers().get(0);
                    net.minecraft.item.ItemStack mainBefore = tester.getHeldItemMainhand();
                    net.minecraft.item.ItemStack offBefore = tester.getHeldItemOffhand();
                    try {
                        tester.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, WorkshopItems.INSTANCE.create("minecraft:cobblestone"));
                        tester.setHeldItem(net.minecraft.util.EnumHand.OFF_HAND, WorkshopItems.INSTANCE.create("minecraft:water_bucket"));
                        barrel.interact(tester, tester.getHeldItemMainhand(), false,
                                lid -> { throw new AssertionError("offhand unexpectedly changed lid"); });
                    } finally {
                        tester.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, mainBefore);
                        tester.setHeldItem(net.minecraft.util.EnumHand.OFF_HAND, offBefore);
                    }
                });
                barrel.slots.output = WorkshopItems.INSTANCE.create("firstworks:retted_fibre");
                barrel.inventoryChanged();
                hopperStart = level.getTotalWorldTime();
            }
            if (!hopperPassed) {
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(tank);
                net.minecraft.inventory.IInventory upper = (net.minecraft.inventory.IInventory) level.getTileEntity(tank.up());
                net.minecraft.inventory.IInventory lower = (net.minecraft.inventory.IInventory) level.getTileEntity(tank.down());
                if (barrel.locked()) {
                    if (!barrel.slots.input.isEmpty() || barrel.slots.output.isEmpty()
                            || upper.getStackInSlot(0).isEmpty() || !lower.getStackInSlot(0).isEmpty()) leaked = true;
                    if (level.getTotalWorldTime() - hopperStart >= 12)
                        level.setBlockState(tank, level.getBlockState(tank).withProperty(WorkshopBarrel.SEALED, false), 3);
                } else if (upper.getStackInSlot(0).isEmpty() && barrel.slots.output.isEmpty()
                        && barrel.slots.input.getCount() == 1 && lower.getStackInSlot(0).getCount() == 1
                        && "firstworks:plant_fibre".equals(barrel.slots.id(barrel.slots.input))
                        && "firstworks:retted_fibre".equals(barrel.slots.id(lower.getStackInSlot(0)))) {
                    hopperPassed = true;
                    System.out.println("FIRSTWORKS_HOPPER_PASS");
                }
            }
            if (weaving > 0) {
                net.minecraft.util.math.BlockPos at = testPos.south().up(5);
                if (weaving == 1) {
                    level.setBlockState(at.north(2).down(2), net.minecraft.init.Blocks.STONE.getDefaultState(), 3);
                    level.setBlockState(at, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "loom")).getDefaultState(), 3);
                    WeavingLoomEntity loom = (WeavingLoomEntity) level.getTileEntity(at);
                    loom.slots.input = loom.slots.create("minecraft:string", LoomData.COST);
                    loom.inventoryChanged();
                    server.getPlayerList().getPlayers().get(0).connection.setPlayerLocation(
                            at.getX() + .42, at.getY() - 1, at.getZ() - 1.5, 0, 2);
                }
                WeavingLoomEntity loom = (WeavingLoomEntity) level.getTileEntity(at);
                boolean owner = loom.slots.gripping(server.getPlayerList().getPlayers().get(0).getUniqueID());
                if (weaving == 24) {
                    LoomAim aim = WeavingLoom.track(level, at, level.getBlockState(at), server.getPlayerList().getPlayers().get(0));
                    System.out.println("Firstworks track " + at + " aim " + (aim == null ? "none" : aim.across + "," + aim.height)
                            + " owner " + owner + " step " + loom.slots.shuttle);
                }
                if (owner && loom.slots.shuttle > 0) gripped = true;
                if (gripped && !owner) released = true;
            }
        });
        if (weaving == 24) System.out.println("Firstworks cursor " + client.objectMouseOver);
        if (weaving == 14 && !MouseProbe.physical) {
            WeavingLoomEntity loom = (WeavingLoomEntity) client.world.getTileEntity(testPos.south().up(5));
            MouseProbe.checkShuttle(loom);
        }
        String name = MouseProbe.frame(inputTicks, releasedAt, weaving);
        if (name != null) {
            net.minecraft.util.ScreenShotHelper.saveScreenshot(new java.io.File("."), name, client.displayWidth, client.displayHeight, client.getFramebuffer());
        }
        if (inputTicks < 15) return false;
        boolean down = MouseProbe.physical && org.lwjgl.input.Mouse.isButtonDown(1);
        MouseProbe.observe(down, grindProgress, weaving, gripped, text -> client.player.sendStatusMessage(new net.minecraft.util.text.TextComponentString(text), true));
        if (grindProgress >= 6 && releasedAt == 0 && !down) releasedAt = inputTicks;
        if (releasedAt == 0 || weaving >= 15 && !gripped) {
            if (MouseProbe.physical) return false;
            net.minecraft.client.settings.KeyBinding.setKeyBindState(client.gameSettings.keyBindUseItem.getKeyCode(), true);
            simulatedUse = true;
            return false;
        }
        if (inputTicks == releasedAt + 6) stoppedAt = grindProgress;
        if (inputTicks < releasedAt + 16) return false;
        if (stoppedAt < 6 || stoppedAt != grindProgress) throw new AssertionError("Grinding after release");
        if (loomStart == 0) loomStart = inputTicks;
        if (leaked) throw new AssertionError("Sealed barrel allowed hopper transfer");
        if (!released || !hopperPassed || down) return false;
        MouseProbe.verify(down);
        System.out.println("FIRSTWORKS_INPUT_PASS grind=" + grindProgress + " loom=grip,move,release");
        return true;
    }

    private static int stoppedAt;

    private static boolean checkDisplay(Minecraft client) {
        if (stage == 4) return true;
        if (stage == 0 && !reopening) {
            for (String part : StationView.PARTS) {
                net.minecraft.client.renderer.block.model.ModelManager manager =
                        client.getBlockRendererDispatcher().getBlockModelShapes().getModelManager();
                if (manager.getModel(new net.minecraft.client.renderer.block.model.ModelResourceLocation(
                        "firstworks:" + part, "inventory")) == manager.getMissingModel())
                    throw new AssertionError("Missing station part " + part);
            }
            if (!StationRenderer.hasStage("firstworks:forge_workpieces/test")
                    || StationRenderer.hasStage("firstworks:forge_workpieces/absent"))
                throw new AssertionError("Stage model discovery or missing fallback");
            NativeIngredient ore = new NativeIngredient(new com.google.gson.Gson().fromJson(
                    "{type:'forge:ore_dict',ore:'string'}", com.google.gson.JsonObject.class));
            if (!ore.matches(WorkshopItems.INSTANCE.create("firstworks:twine"))
                    || ore.matches(new net.minecraft.item.ItemStack(net.minecraft.init.Items.FLINT)))
                throw new AssertionError("Forge ingredient factory ignored ore dictionary");
            System.out.println("FIRSTWORKS_STAGE_PASS");
            System.out.println("FIRSTWORKS_PART_MODELS_PASS");
        }
        if (update != null) {
            if (!update.isDone()) return false;
            update.join();
            if (!(client.world.getTileEntity(testPos) instanceof ManualStationEntity)
                    || !(client.world.getTileEntity(testPos.east()) instanceof HeatStationEntity)) return false;
            ManualStationEntity mold = (ManualStationEntity) client.world.getTileEntity(testPos);
            HeatStationEntity kiln = (HeatStationEntity) client.world.getTileEntity(testPos.east());
            WeavingLoomEntity loom = (WeavingLoomEntity) client.world.getTileEntity(testPos.west().south());
            WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) client.world.getTileEntity(testPos.west().north());
            HeatStationEntity bellows = (HeatStationEntity) client.world.getTileEntity(testPos.east().north());
            HeatStationEntity furnace = (HeatStationEntity) client.world.getTileEntity(testPos.east().north().north());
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
        net.minecraft.server.MinecraftServer server = client.getIntegratedServer();
        if (testPos == null) testPos = client.player.getPosition().offset(client.player.getHorizontalFacing(), 3);
        if (stage == 0 && "true".equals(System.getenv("FIRSTWORKS_INPUT")))
            testPos = new net.minecraft.util.math.BlockPos(testPos.getX(), 181, testPos.getZ());
        int action = reopening ? -1 : stage++;
        update = new java.util.concurrent.CompletableFuture<>();
        server.addScheduledTask(() -> {
            try {
                net.minecraft.world.WorldServer level = server.getWorld(0);
                if (reopening) {
                    ManualStationEntity mold = (ManualStationEntity) level.getTileEntity(testPos);
                    HeatStationEntity kiln = (HeatStationEntity) level.getTileEntity(testPos.east());
                    WeavingLoomEntity loom = (WeavingLoomEntity) level.getTileEntity(testPos.west().south());
                    WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(testPos.west().north());
                    HeatStationEntity bellows = (HeatStationEntity) level.getTileEntity(testPos.east().north());
                    HeatStationEntity furnace = (HeatStationEntity) level.getTileEntity(testPos.east().north().north());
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
                    level.setBlockState(testPos.west(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "pottery_wheel")).getDefaultState(), 3);
                    level.setBlockState(testPos.north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "quern")).getDefaultState(), 3);
                    level.setBlockState(testPos.south(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "mortar_and_pestle")).getDefaultState(), 3);
                    level.setBlockState(testPos, ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "brick_mold")).getDefaultState(), 3);
                    level.setBlockState(testPos.east(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "kiln")).getDefaultState(), 3);
                    level.setBlockState(testPos.west().south(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "loom")).getDefaultState(), 3);
                    level.setBlockState(testPos.west().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "barrel")).getDefaultState(), 3);
                    level.setBlockState(testPos.east().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "bellows")).getDefaultState(), 3);
                    level.setBlockState(testPos.east().north().north(), ForgeRegistries.BLOCKS.getValue(new ResourceLocation("firstworks", "crucible_furnace")).getDefaultState(), 3);
                }
                ManualStationEntity mold = (ManualStationEntity) level.getTileEntity(testPos);
                HeatStationEntity kiln = (HeatStationEntity) level.getTileEntity(testPos.east());
                WeavingLoomEntity loom = (WeavingLoomEntity) level.getTileEntity(testPos.west().south());
                WorkshopBarrelEntity barrel = (WorkshopBarrelEntity) level.getTileEntity(testPos.west().north());
                HeatStationEntity bellows = (HeatStationEntity) level.getTileEntity(testPos.east().north());
                HeatStationEntity furnace = (HeatStationEntity) level.getTileEntity(testPos.east().north().north());
                if (action == 0) {
                    mold.slots.input = WorkshopItems.INSTANCE.create("minecraft:clay_ball");
                    furnace.slots.mold = WorkshopItems.INSTANCE.create("firstworks:casting_mold");
                    furnace.slots.burn = 200;
                    loom.slots.input = loom.slots.create("minecraft:string", LoomData.COST);
                    kiln.slots.input = WorkshopItems.INSTANCE.create(HeatData.INGOT);
                    HotItems.heat(kiln.slots.input, 900, level.getTotalWorldTime());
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
                    level.setBlockState(testPos.west().north(), level.getBlockState(testPos.west().north())
                            .withProperty(WorkshopBarrel.SEALED, action == 1), 3);
                }
                if (action == 1 && "true".equals(System.getenv("FIRSTWORKS_RELOAD"))) {
                    ItemStack treatment = WorkshopItems.INSTANCE.create("minecraft:prismarine_shard");
                    treatment.setCount(2);
                    HotItems.heat(treatment, 900, level.getTotalWorldTime(), 1100, 3600);
                    treatment = Treatments.observe(level, treatment, CoolingProfiles.active.medium(CoolingProfiles.ICE), 900, 900, 64);
                    if (!Treatments.marker(treatment).isEmpty()) throw new AssertionError("Early cooling treatment");
                    server.reload();
                    treatment = Treatments.observe(level, treatment, CoolingProfiles.active.medium(CoolingProfiles.ICE), 899, 899, 64);
                    if (treatment.getCount() != 2 || !"processed".equals(Treatments.marker(treatment)))
                        throw new AssertionError("Lost pending cooling treatment during reload");
                    System.out.println("FIRSTWORKS_TREATMENT_RELOAD_PASS");
                    if (loom.slots.recipe("minecraft:string") == null)
                        throw new AssertionError("Missing startup recipe after vanilla reload");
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
    private static int ticks, joined;

    private static boolean simulatedUse;

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public static void resetBinding(TickEvent.ClientTickEvent event) {
        if (!simulatedUse) return;
        Minecraft client = Minecraft.getMinecraft();
        net.minecraft.client.settings.KeyBinding.setKeyBindState(client.gameSettings.keyBindUseItem.getKeyCode(), false);
        simulatedUse = false;
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.HIGHEST)
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !Boolean.getBoolean("firstworks.testViewer")) return;
        Minecraft client = Minecraft.getMinecraft();
        if (System.getenv("FIRSTWORKS_SERVER_PORT") != null) {
            if (dedicatedComplete) return;
            if (++ticks > 7200) throw new IllegalStateException("Dedicated connection timed out");
            if (!started && client.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu && ticks > 120) {
                started = true;
                int port = Integer.parseInt(System.getenv("FIRSTWORKS_SERVER_PORT"));
                client.displayGuiScreen(new net.minecraft.client.multiplayer.GuiConnecting(
                        client.currentScreen, client, "127.0.0.1", port));
            }
            if (client.player == null || client.world == null || !verified) return;
            net.minecraft.util.math.BlockPos pos = new net.minecraft.util.math.BlockPos(0, 181, 0);
            if (!(client.world.getTileEntity(pos) instanceof WorkshopBarrelEntity)) return;
            if (!"firstworks:cherry_barrel".equals(client.world.getBlockState(pos).getBlock().getRegistryName().toString())) throw new AssertionError("Wrong dedicated barrel");
            try {
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"),
                        "DEDICATED".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException failure) {
                throw new java.io.UncheckedIOException(failure);
            }
            dedicatedComplete = true;
            System.out.println("FIRSTWORKS_DEDICATED_PASS " + System.getenv("FIRSTWORKS_SERVER_PORT"));
            client.shutdown();
            return;
        }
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
            if (!checkDisplay(client) || !checkInput(client)) return;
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
                net.minecraft.client.renderer.block.model.IBakedModel hot = client.getRenderItem().getItemModelWithOverrides(ingot, client.world, client.player);
                net.minecraft.client.renderer.block.model.IBakedModel cold = client.getRenderItem().getItemModelWithOverrides(WorkshopItems.INSTANCE.create(HeatData.INGOT), client.world, client.player);
                if (!(hot instanceof HotModel) || cold instanceof HotModel)
                    throw new AssertionError("Unexpected hot/cold model selection " + hot.getClass() + " / " + cold.getClass());
                if (!hot.isBuiltInRenderer() || cold.isBuiltInRenderer())
                    throw new AssertionError("Expected a separate emissive pass only for heated items");
                client.getRenderItem().renderItemAndEffectIntoGUI(ingot, -32, -32);
                System.out.println("FIRSTWORKS_HEAT_MODEL_PASS");
                net.minecraft.client.renderer.block.model.IBakedModel partModel = client.getBlockRendererDispatcher()
                        .getBlockModelShapes().getModelManager().getModel(new net.minecraft.client.renderer.block.model.ModelResourceLocation(
                                "firstworks:woven_cloth", "inventory"));
                net.minecraft.client.renderer.texture.TextureAtlasSprite fabric = client.getRenderItem()
                        .getItemModelWithOverrides(WorkshopItems.INSTANCE.create("firstworks:cloth"), client.world, null).getParticleTexture();
                net.minecraft.client.renderer.block.model.BakedQuad woven = new FabricModel(partModel, fabric).getQuads(null, null, 0L).get(0);
                if (woven.getSprite() != fabric || woven.getTintIndex() != 0)
                    throw new AssertionError("Missing loom output sprite or tint");
                System.out.println("FIRSTWORKS_FABRIC_PASS");
                GuideProbe.check();
                net.minecraft.item.ItemStack bark = WorkshopItems.INSTANCE.create("firstworks:tree_bark");
                int oak = WorkshopColors.barkColor(bark, 119);
                net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
                tag.setString("FirstworksWood", "birch");
                bark.setTagCompound(tag);
                if (oak == WorkshopColors.barkColor(bark, 119)) throw new AssertionError("Birch bark used oak texture");
                if (!"Birch Tree Bark".equals(bark.getDisplayName())) throw new AssertionError("Wrong birch bark name");
                System.out.println("FIRSTWORKS_BARK_PASS");
                checkCreative(client);
                ProcessIngredient named = new ProcessIngredient(new com.google.gson.Gson().fromJson(
                        "{type:'neoforge:components',items:'minecraft:emerald',components:{'minecraft:custom_name':'Named input'}}",
                        com.google.gson.JsonObject.class));
                named.bind(json -> new StackPatch(new CoolingPatch(json)), NativeIngredient::new);
                ItemStack preview = FirstworksJei.previews(named, "minecraft:emerald", 3).get(0);
                if (preview.getCount() != 3 || !preview.getDisplayName().equals("Named input"))
                    throw new AssertionError("JEI lost named ingredient");
                verifyLegacyStack();
                java.nio.file.Files.write(java.nio.file.Paths.get("viewer.result"), "PASS".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
            System.out.println("FIRSTWORKS_VIEWER_PASS");
            client.shutdown();
        } else if (!started && client.currentScreen instanceof net.minecraft.client.gui.GuiMainMenu && ticks > 120) {
            started = true;
            if (reopening) {
                loadCheckpoint();
                client.launchIntegratedServer(worldId, worldId, null);
                return;
            }
            String name = worldId;
            client.launchIntegratedServer(name, name, new net.minecraft.world.WorldSettings(101L,
                    net.minecraft.world.GameType.SURVIVAL, false, false, net.minecraft.world.WorldType.FLAT));
        }
    }

    private static void checkFinish(net.minecraft.entity.player.EntityPlayerMP player, String wood, ItemStack dye) {
        ItemStack material = new ItemStack(net.minecraft.init.Blocks.PLANKS);
        for (String part : new String[]{"boards", "slats"}) {
            ResourceLocation id = new ResourceLocation("firstworks", wood + "_" + part);
            net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(player.inventoryContainer, 3, 3);
            boolean boards = part.equals("boards");
            for (int slot : boards ? new int[]{1, 3, 5, 7} : new int[]{0, 1, 2})
                grid.setInventorySlotContents(slot, material.copy());
            if (boards) grid.setInventorySlotContents(4, dye);
            net.minecraft.item.crafting.IRecipe recipe = net.minecraft.item.crafting.CraftingManager.getRecipe(id);
            if (!recipe.matches(grid, player.world)) throw new AssertionError("Cannot craft " + id);
            material = recipe.getCraftingResult(grid);
            if (!id.equals(material.getItem().getRegistryName()) || material.getCount() != (boards ? 4 : 6))
                throw new AssertionError("Wrong yield for " + id);
            material.setCount(1);
        }
        checkWood(player, wood, "firstworks:" + wood + "_boards", "firstworks:" + wood + "_slats", 0);
    }

    private static void checkWood(net.minecraft.entity.player.EntityPlayerMP player, String wood, String boards, String slats, int meta) {
        ItemStack plank = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(boards)), 1, meta);
        ItemStack slab = new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(slats)), 1, meta);
        if (plank.isEmpty() || slab.isEmpty()) throw new AssertionError(boards + " / " + slats);
        for (String kind : new String[]{"barrel", "loom"}) {
            ResourceLocation id = new ResourceLocation("firstworks", wood + "_" + kind);
            net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(player.inventoryContainer, 3, 3);
            String pattern = kind.equals("barrel") ? "SPSPRPSPS" : "PRPSPSP P";
            for (int i = 0; i < pattern.length(); i++) {
                char c = pattern.charAt(i);
                if (c != ' ') grid.setInventorySlotContents(i, c == 'R' ? WorkshopItems.INSTANCE.create("firstworks:rope") : (c == 'P' ? plank : slab).copy());
            }
            net.minecraft.item.crafting.IRecipe recipe = net.minecraft.item.crafting.CraftingManager.getRecipe(id);
            if (!recipe.matches(grid, player.world) || !id.equals(recipe.getCraftingResult(grid).getItem().getRegistryName()))
                throw new AssertionError(boards + " did not craft " + id);
            grid.setInventorySlotContents(pattern.indexOf('P'), new ItemStack(net.minecraft.init.Blocks.PLANKS));
            if (recipe.matches(grid, player.world)) throw new AssertionError("Wrong plank accepted by " + id);
            grid.setInventorySlotContents(pattern.indexOf('P'), plank.copy());
            grid.setInventorySlotContents(pattern.indexOf('S'), new ItemStack(net.minecraft.init.Blocks.WOODEN_SLAB));
            if (recipe.matches(grid, player.world)) throw new AssertionError("Wrong slab accepted by " + id);
        }
    }

    private static void checkTongsRepair(net.minecraft.entity.player.EntityPlayer player) {
        net.minecraft.item.crafting.RecipeRepairItem recipe = new net.minecraft.item.crafting.RecipeRepairItem();
        for (int mask = 0; mask < 4; mask++) {
            ItemStack left = WorkshopItems.INSTANCE.create("firstworks:primitive_tongs");
            left.setItemDamage(40);
            ItemStack right = left.copy();
            if ((mask & 1) != 0) HotItems.savePayload(left, new ItemStack(Items.IRON_INGOT, 2));
            if ((mask & 2) != 0) HotItems.savePayload(right, new ItemStack(Items.GOLD_INGOT));
            net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(player.inventoryContainer, 2, 1);
            grid.setInventorySlotContents(0, left);
            grid.setInventorySlotContents(1, right);
            java.util.List<ItemStack> rest = recipe.getRemainingItems(grid);
            if (rest.get(0).getCount() != ((mask & 1) != 0 ? 2 : 0)
                    || rest.get(1).getCount() != ((mask & 2) != 0 ? 1 : 0)
                    || !rest.get(0).isEmpty() && rest.get(0).getItem() != Items.IRON_INGOT
                    || !rest.get(1).isEmpty() && rest.get(1).getItem() != Items.GOLD_INGOT)
                throw new AssertionError("Lost crafting workpiece " + mask);
            net.minecraft.inventory.ContainerRepair anvil = new net.minecraft.inventory.ContainerRepair(player.inventory, player.world, player);
            anvil.getSlot(0).putStack(left);
            anvil.getSlot(1).putStack(right);
            if (anvil.getSlot(2).getStack().isEmpty()
                    || HotItems.payload(anvil.getSlot(2).getStack()).getCount() != ((mask & 1) != 0 ? 2 : 0))
                throw new AssertionError("Lost left anvil workpiece " + mask);
            net.minecraftforge.common.util.FakePlayer recipient = new net.minecraftforge.common.util.FakePlayer(
                    (net.minecraft.world.WorldServer) player.world,
                    new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "TongsRepair"));
            net.minecraftforge.common.ForgeHooks.onAnvilRepair(recipient, anvil.getSlot(2).getStack(), left, right);
            ItemStack returned = recipient.inventory.getStackInSlot(0);
            if (returned.getCount() != ((mask & 2) != 0 ? 1 : 0)
                    || !returned.isEmpty() && returned.getItem() != Items.GOLD_INGOT)
                throw new AssertionError("Lost right anvil workpiece " + mask);
        }
    }

    private static void checkSurvival(net.minecraft.server.MinecraftServer server) {
        boolean richGuide = net.minecraft.item.crafting.CraftingManager.getRecipe(new net.minecraft.util.ResourceLocation("firstworks", "field_guide")) != null;
        boolean plainGuide = net.minecraft.item.crafting.CraftingManager.getRecipe(new net.minecraft.util.ResourceLocation("firstworks", "field_guide_plain")) != null;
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
                    || PrimitiveTools.COPPER.getRepairItemStack().getItem() != ingot.getItem())
                throw new AssertionError("Wrong copper repair item");
            if (!ViewerCategories.copperCharge(rawId, ingotId)
                    || !ingotId.equals(LegacyProcesses.active.select("stone_anvil", "firstworks:annealed_copper_billet", 1).result)
                    || !"firstworks:copper_plate".equals(LegacyProcesses.active.select("stone_anvil", ingotId, 1, "", 0, null, null, false, "flatten").result)
                    || !"firstworks:copper_fasteners".equals(LegacyProcesses.active.select("stone_anvil", ingotId, 1, "", 0, null, null, false, "draw").result))
                throw new AssertionError("Copper processing provider mismatch");
            ResourceLocation key = new ResourceLocation("firstworks:copper_knife");
            if (!ForgeRegistries.RECIPES.getValue(key).getIngredients().stream().anyMatch(ingredient -> ingredient.apply(ingot)))
                throw new AssertionError("Copper knife provider mismatch");
            System.out.println("FIRSTWORKS_COPPER_PROVIDER_PASS");
        }
        net.minecraft.entity.player.EntityPlayerMP player = server.getPlayerList().getPlayers().get(0);
        ItemStack extraHammer = new ItemStack(net.minecraft.init.Items.IRON_AXE);
        ItemStack extraIgniter = new ItemStack(net.minecraft.init.Items.PRISMARINE_CRYSTALS);
        net.minecraftforge.oredict.OreDictionary.registerOre("firstworksHammer", extraHammer);
        net.minecraftforge.oredict.OreDictionary.registerOre("firstworksWorkstationIgniter", extraIgniter);
        if (!WorkshopItems.tagged(extraHammer, "hammers") || !WorkshopItems.igniter(extraIgniter)
                || WorkshopItems.tagged(extraIgniter, "hammers"))
            throw new AssertionError("Custom tool lookup failed");
        System.out.println("FIRSTWORKS_TOOL_ROLES_PASS");
        if (player.isCreative()) throw new AssertionError("Expected survival");
        net.minecraft.world.WorldServer level = server.getWorld(0);
        BlockPos pos = player.getPosition().up(3);
        ItemStack string = new ItemStack(net.minecraft.init.Items.STRING);
        ItemStack twine = WorkshopItems.INSTANCE.create("firstworks:twine");
        ItemStack stick = new ItemStack(net.minecraft.init.Items.STICK);
        for (String key : new String[]{"basket", "rope"}) {
            ResourceLocation id = new ResourceLocation("firstworks", key);
            net.minecraft.inventory.InventoryCrafting grid = new net.minecraft.inventory.InventoryCrafting(player.inventoryContainer, 3, 3);
            ItemStack[] ingredients = key.equals("basket")
                    ? new ItemStack[]{stick, WorkshopItems.INSTANCE.create("firstworks:rope"), stick,
                            string, ItemStack.EMPTY, twine, stick, string, stick}
                    : new ItemStack[]{string, twine, string};
            for (int slot = 0; slot < ingredients.length; slot++) grid.setInventorySlotContents(slot, ingredients[slot].copy());
            if (!net.minecraft.item.crafting.CraftingManager.getRecipe(id).matches(grid, player.world))
                throw new AssertionError("Mixed string recipe failed " + id);
        }
        checkFinish(player, "bamboo", new ItemStack(net.minecraft.init.Items.DYE, 1, 11));
        checkFinish(player, "cherry", new ItemStack(net.minecraft.init.Items.DYE, 1, 9));
        checkFinish(player, "mangrove", new ItemStack(net.minecraft.init.Items.DYE, 1, 1));
        checkFinish(player, "crimson", new ItemStack(net.minecraft.init.Items.DYE, 1, 5));
        checkFinish(player, "warped", new ItemStack(net.minecraft.init.Items.DYE, 1, 6));
        if (Boolean.getBoolean("firstworks.testBackports")) {
            checkWood(player, "cherry", "biomesoplenty:planks_0", "biomesoplenty:wood_slab_0", 1);
            checkWood(player, "mangrove", "biomesoplenty:planks_0", "biomesoplenty:wood_slab_0", 6);
            checkWood(player, "cherry", "suikecherry:cherry_planks", "suikecherry:cherry_slab", 0);
            System.out.println("FIRSTWORKS_BACKPORTS_PASS");
        }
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
            if (!barrel.slots.process.cancelled || barrel.slots.input.getCount() != 2
                    || barrel.slots.process.water != 750 || !barrel.slots.output.isEmpty())
                throw new AssertionError("KubeJS completion or cancellation failed");
            System.out.println("FIRSTWORKS_SCRIPTS_PASS");
        }
        System.out.println("FIRSTWORKS_SURVIVAL_PASS");
    }

    private static void verifyLegacyStack() {
        StackPatch map = new StackPatch(new CoolingPatch(new com.google.gson.Gson().fromJson(
                "{'minecraft:map_id':34}", com.google.gson.JsonObject.class)));
        if (StackPatch.apply(new ItemStack(Items.FILLED_MAP), map).getMetadata() != 34)
            throw new AssertionError("Map metadata lost");
        String json = "{'minecraft:custom_name':{text:'Sample',bold:true},'minecraft:lore':[{text:'Gold',color:'gold'}],"
                + "'minecraft:attribute_modifiers':{modifiers:[{id:'test:bonus',type:'minecraft:generic.attack_damage',"
                + "amount:2,operation:'add_value',slot:'mainhand'}]},'minecraft:potion_contents':{potion:'minecraft:water',"
                + "custom_effects:[{id:'minecraft:speed',duration:80,amplifier:1}]}}";
        StackPatch patch = new StackPatch(new CoolingPatch(new com.google.gson.Gson().fromJson(json, com.google.gson.JsonObject.class)));
        net.minecraft.item.ItemStack sample = StackPatch.apply(new net.minecraft.item.ItemStack(net.minecraft.init.Items.POTIONITEM), patch);
        net.minecraft.nbt.NBTTagCompound data = sample.getTagCompound();
        if (!sample.getDisplayName().contains("Sample")
                || !data.getCompoundTag("display").getString("Name").contains("\u00a7l")
                || !data.getCompoundTag("display").getTagList("Lore", 8).getStringTagAt(0).contains("Gold")
                || !data.getTagList("AttributeModifiers", 10).getCompoundTagAt(0).hasUniqueId("UUID")
                || data.getTagList("CustomPotionEffects", 10).getCompoundTagAt(0).getByte("Id") != 1)
            throw new AssertionError("Legacy text, modifier or potion conversion failed: " + data);
    }

    private static void checkCreative(Minecraft client) {
        net.minecraft.util.NonNullList<ItemStack> entries = net.minecraft.util.NonNullList.create();
        net.minecraft.util.NonNullList<ItemStack> search = net.minecraft.util.NonNullList.create();
        CreativeGroup.TAB.displayAllRelevantItems(entries);
        net.minecraft.creativetab.CreativeTabs.SEARCH.displayAllRelevantItems(search);
        if (!CreativeGroup.TAB.hasSearchBar() || !CreativeEntries.ICON.equals(WorkshopItems.INSTANCE.id(CreativeGroup.TAB.createIcon())))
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
