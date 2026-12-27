package com.nstut.firstworks;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.minecraft.util.TriState;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;

final class HotItems {
    static String forgeSignature(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getStringOr("FirstworksForge", "");
    }

    static boolean hasHeat(ItemStack stack) {
        return !stack.isEmpty() && stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                .contains("FirstworksCelsius");
    }

    static long heatedAt(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLongOr("FirstworksHeated", Long.MIN_VALUE);
    }

    static void clear(ItemStack stack) {
        Treatments.reset(stack);
        removeTemperature(stack);
    }

    static void prepareMerge(ItemStack stack, boolean cold) {
        if (!Treatments.keepForMerge(stack, cold)) Treatments.reset(stack);
        if (hasHeat(stack)) removeTemperature(stack);
    }

    private static void removeTemperature(ItemStack stack) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.remove("FirstworksCelsius");
            tag.remove("FirstworksHeated");
            tag.remove("FirstworksMaximum");
            tag.remove("FirstworksCapacity");
            tag.remove("FirstworksRate");
            tag.remove("FirstworksEndpoint");
            tag.remove("FirstworksDimension");
        });
    }

    static int capacity(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("FirstworksCapacity", 0) : 0;
        return HeatInventory.validCapacity(saved);
    }

    static int maximum(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getIntOr("FirstworksMaximum", 0) : 0;
        return saved > 20 && saved <= 5000 ? saved : PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack));
    }

    static HeatReadout readout(ItemStack stack, ManualRecipe forge, double degrees) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        double multiplier = tag == null ? 1 : tag.getDoubleOr("FirstworksRate", 1);
        double endpoint = tag == null ? 20 : tag.getDoubleOr("FirstworksEndpoint", 20);
        if (multiplier <= 0 || !Double.isFinite(multiplier) || multiplier > 200) multiplier = 1;
        double rate = hasHeat(stack) ? (maximum(stack) - 20.0) / capacity(stack) * multiplier : 0;
        return new HeatReadout(WorkshopItems.INSTANCE.id(stack), forge, degrees, rate, Math.max(20, endpoint));
    }

    static double heat(ItemStack stack, long now) {
        if (stack.isEmpty()) return 20;
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag == null ? 20 : HeatInventory.cooled(tag.getDoubleOr("FirstworksCelsius", 20), tag.getLongOr("FirstworksHeated", now), now, maximum(stack), capacity(stack),
                tag.getDoubleOr("FirstworksRate", 1), tag.getDoubleOr("FirstworksEndpoint", 20));
    }
    static void heat(ItemStack stack, double value, long now) {
        heat(stack, value, now, PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack)));
    }

    static void heat(ItemStack stack, double value, long now, int maximum) {
        heat(stack, value, now, maximum, capacity(stack));
    }

    static void heat(ItemStack stack, double value, long now, int maximum, int capacity) {
        heat(stack, value, now, maximum, capacity, 1, 20, "");
    }

    private static String dimensionOf(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return tag.getStringOr("FirstworksDimension", "");
    }

    private static double carriedTemperature(ItemStack stack, long now, String dimension, String previous) {
        boolean changed = !previous.isEmpty() && !dimension.equals(previous);
        // A departure checkpoint stores the source temperature. Never subtract two different world clocks.
        return heat(stack, changed ? heatedAt(stack) : now);
    }

    static boolean carried(ItemStack stack, long now, String dimension, double biome, boolean checkpoint) {
        if (!hasHeat(stack)) return false;
        String previous = dimensionOf(stack);
        double temperature = carriedTemperature(stack, now, dimension, previous);
        if (temperature <= 20) {
            clear(stack);
            return true;
        }
        CoolingProfiles.Profile air = CoolingProfiles.active.medium(CoolingProfiles.AIR);
        double rate = air.multiplier * Exposure.multiplier(false, biome);
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!checkpoint && dimension.equals(previous)
                && tag.getDoubleOr("FirstworksRate", 1) == rate && tag.getDoubleOr("FirstworksEndpoint", 20) == air.endpoint) return false;
        heat(stack, temperature, now, maximum(stack), capacity(stack), rate, air.endpoint, dimension);
        return true;
    }

    private static void heat(ItemStack stack, double value, long now, int maximum, int capacity,
                             double rate, double endpoint, String dimension) {
        if (stack.isEmpty() || !Double.isFinite(value)) return;
        double actual = Math.max(20, Math.min(maximum, value));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putDouble("FirstworksCelsius", actual);
            tag.putLong("FirstworksHeated", now);
            tag.putInt("FirstworksMaximum", maximum);
            tag.putInt("FirstworksCapacity", capacity);
            if (dimension.isEmpty()) {
                tag.remove("FirstworksRate");
                tag.remove("FirstworksEndpoint");
                tag.remove("FirstworksDimension");
            } else {
                tag.putDouble("FirstworksRate", rate);
                tag.putDouble("FirstworksEndpoint", endpoint);
                tag.putString("FirstworksDimension", dimension);
            }
        });
    }

    static boolean tongs(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String id = WorkshopItems.INSTANCE.id(stack);
        return "firstworks:primitive_tongs".equals(id) || "firstworks:copper_tongs".equals(id) || ToolTypes.matches(id, "tongs");
    }

    static ItemStack payload(ItemStack tongs) {
        return tongs(tongs) ? (tongs.getOrDefault(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyOne()) : ItemStack.EMPTY;
    }
    static void savePayload(ItemStack tongs, ItemStack payload) {
        if (payload.isEmpty()) tongs.remove(DataComponents.CONTAINER); else tongs.set(DataComponents.CONTAINER, net.minecraft.world.item.component.ItemContainerContents.fromItems(java.util.Collections.singletonList(payload.copy())));
    }
    static ItemStack equipped(Player player) {
        if (tongs(player.getMainHandItem()) && payload(player.getMainHandItem()).isEmpty()) return player.getMainHandItem();
        if (tongs(player.getOffhandItem()) && payload(player.getOffhandItem()).isEmpty()) return player.getOffhandItem();
        if (tongs(player.getMainHandItem())) return player.getMainHandItem();
        return tongs(player.getOffhandItem()) ? player.getOffhandItem() : ItemStack.EMPTY;
    }
    static int workpieceCount(ItemStack source) {
        return HeatInventory.workpieceCount(forgeSignature(source), source.getCount());
    }
    static int capture(Player player, ItemStack source) {
        ItemStack tool = equipped(player);
        if (tool.isEmpty() || tongs(source)) return 0;
        if (!payload(tool).isEmpty()) {
            if (PlayerFeedback.HEAT.due(player, player.level().getGameTime()))
                WorkDisplay.tooHot(player, source);
            return 0;
        }
        int count = workpieceCount(source);
        if (count <= 0 || count > source.getCount()) return 0;
        ItemStack offered = source.copy(); offered.setCount(count);
        ItemStack delivered = departure(player.level(), player.blockPosition(), offered, result -> count);
        if (delivered.isEmpty() || delivered.getCount() != count) return 0;
        savePayload(tool, delivered);
        return count;
    }
    static void discharge(Player player, ItemStack stack, ItemStack remainder) {
        savePayload(stack, remainder);
        if (remainder.isEmpty()) {
        if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(1, player, stack == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
        }
    }

    static boolean protects(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (tongs(stack)) return true;
        return stack.is(TagKey.create(Registries.ITEM, Identifier.parse("firstworks:heat_protection")));
    }

    static boolean protectedByEquipment(Player player) {
        if (tongs(player.getMainHandItem()) && payload(player.getMainHandItem()).isEmpty()) return true;
        if (protects(player.getOffhandItem()) && (!tongs(player.getOffhandItem()) || payload(player.getOffhandItem()).isEmpty())) return true;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (protects(player.getItemBySlot(slot))) return true;
        return false;
    }


    // Creative players can still use tongs even though bare hands are safe.
    static boolean hotForTongs(Player player, ItemStack stack) {
        return heat(stack, player.level().getGameTime()) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
    }

    static boolean hazardous(Player player, ItemStack stack) {
        return !player.hasInfiniteMaterials() && hotForTongs(player, stack);
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AnvilUpdateEvent event) -> {
            if (!TongsItem.loadedPair(event.getLeft(), event.getRight())) return;
            event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.GrindstoneEvent.OnPlaceItem event) -> {
            if (TongsItem.loadedPair(event.getTopItem(), event.getBottomItem())) event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(HotItems::tick);
        NeoForge.EVENT_BUS.addListener(HotItems::unload);
        NeoForge.EVENT_BUS.addListener(HotItems::arrived);
        NeoForge.EVENT_BUS.addListener(HotItems::departing);
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, HotItems::before);
        NeoForge.EVENT_BUS.addListener(HotItems::after);
        NeoForge.EVENT_BUS.addListener(DroppedHeat::tick);
    }

    static void before(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        if (event.canPickup() == TriState.FALSE) return;
        if (!player.level().isClientSide() && hotForTongs(player, event.getItemEntity().getItem()) && !equipped(player).isEmpty()) {
            event.setCanPickup(TriState.FALSE);
            if (event.getItemEntity().hasPickUpDelay() || event.getItemEntity().getTarget() != null && !event.getItemEntity().getTarget().equals(player.getUUID())) return;
            ItemStack original = event.getItemEntity().getItem();
            int taken = capture(player, original);
            if (taken > 0) {
                ItemStack rest = original.copy(); rest.shrink(taken);
                if (rest.isEmpty()) event.getItemEntity().discard(); else event.getItemEntity().setItem(rest);
            }
            return;
        }
        if (hazardous(player, event.getItemEntity().getItem()) && PortSettings.active.requireTongsForPickup && !protectedByEquipment(player)) {
            event.setCanPickup(TriState.FALSE);
            if (PlayerFeedback.HEAT.due(player, player.level().getGameTime()))
                WorkDisplay.tooHot(player, event.getItemEntity().getItem());
        }
    }

    static void after(ItemEntityPickupEvent.Post event) {
        if (hasHeat(event.getOriginalStack())) observe(event.getPlayer(), false);
    }

    private static ItemStack observeCarried(net.minecraft.world.level.Level level, ItemStack stack, long now, String dimension,
                                            double biome, boolean checkpoint, java.util.function.ToIntFunction<ItemStack> limit) {
        double degrees = carriedTemperature(stack, now, dimension, dimensionOf(stack));
        ItemStack treated = Treatments.observe(level, stack, CoolingProfiles.active.medium(CoolingProfiles.AIR),
                degrees, degrees, limit);
        carried(treated, now, dimension, biome, checkpoint);
        return treated;
    }

    static ItemStack departure(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos pos,
                               ItemStack source, java.util.function.ToIntFunction<ItemStack> limit) {
        ItemStack delivered = source.copy();
        if (hasHeat(delivered)) {
            long now = level.getGameTime();
            String dimension = level.dimension().identifier().toString();
            double biome = level.getBiome(pos).value().getBaseTemperature();
            delivered = observeCarried(level, delivered, now, dimension, biome, true, limit);
        }
        return delivered;
    }

    static int collectAmount(Player player, ProcessingSlots<ItemStack> slots, ItemStack source,
                             java.util.function.ToIntFunction<ItemStack> limit, java.util.function.Consumer<ItemStack> give) {
        if (!equipped(player).isEmpty() && hotForTongs(player, source)) return capture(player, source);
        int count = source.getCount();
        return collect(player, slots, source, limit, give) ? count : 0;
    }

    static boolean collect(Player player, ProcessingSlots<ItemStack> slots, ItemStack source,
                           java.util.function.ToIntFunction<ItemStack> limit, java.util.function.Consumer<ItemStack> give) {
        long now = player.level().getGameTime();
        boolean hot = hazardous(player, source);
        if (hot && PortSettings.active.requireTongsForPickup && !protectedByEquipment(player)) {
            if (PlayerFeedback.HEAT.due(player, now))
                WorkDisplay.tooHot(player, source);
            return false;
        }
        // Resolve due treatment on a copy so a failed fit leaves the original batch intact.
        ItemStack delivered = departure(player.level(), player.blockPosition(), source, limit);
        if (!PlayerFeedback.fits(slots, delivered, player.getInventory()::getItem, player.getOffhandItem())) {
            HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.inventory_full"));
            return false;
        }
        give.accept(delivered);
        return true;
    }

    static void observe(Player player, boolean checkpoint) {
        if (player.level().isClientSide()) return;
        String dimension = null;
        double biome = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            ItemStack outer = stack;
            if (tongs(outer)) stack = payload(outer);
            if (!hasHeat(stack)) continue;
            if (dimension == null) {
                dimension = player.level().dimension().identifier().toString();
                biome = player.level().getBiome(player.blockPosition()).value().getBaseTemperature();
            }
            long now = player.level().getGameTime();
            final int carryLimit = tongs(outer) ? workpieceCount(stack) : 64;
            ItemStack treated = observeCarried(player.level(), stack, now, dimension, biome, checkpoint, result -> carryLimit);
            if (tongs(outer)) savePayload(outer, treated);
            else if (treated != stack) player.getInventory().setItem(i, treated);
        }
    }

    static void burnInventory(Player player) {
        if (player.level().isClientSide() || player.hasInfiniteMaterials() || !PortSettings.active.requireHeatProtection || PortSettings.active.burnDamageMultiplier == 0) return;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) if (protects(player.getItemBySlot(slot)) && !tongs(player.getItemBySlot(slot))) return;
        double hottest = 20;
        for (int i=0;i<player.getInventory().getContainerSize();i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!tongs(stack) && hasHeat(stack)) hottest = Math.max(hottest,heat(stack,player.level().getGameTime()));
        }
        if (hottest >= PortSettings.active.hotHandlingThresholdCelsius) {
            float damage = (float)(PortSettings.active.burnDamageMultiplier * Math.min(8, 1 + (hottest-PortSettings.active.hotHandlingThresholdCelsius)/150));
            player.hurtServer((net.minecraft.server.level.ServerLevel)player.level(),player.damageSources().hotFloor(),damage);
        }
    }

    public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        WorkDisplay.tick(event.getEntity());
        boolean burn = event.getEntity().tickCount % PortSettings.active.burnIntervalTicks == 0;
        if (burn || event.getEntity().tickCount % 20 == 0) observe(event.getEntity(), false);
        if (burn) burnInventory(event.getEntity());
    }

    public static void arrived(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        observe(event.getEntity(), false);
    }

    public static void departing(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        if (event.isCanceled()) return;
        if (event.getEntity() instanceof Player) observe((Player) event.getEntity(), true);
        else if (event.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity) {
            net.minecraft.world.entity.item.ItemEntity item = (net.minecraft.world.entity.item.ItemEntity) event.getEntity();
            if (!item.level().isClientSide()) coolPayloadDrop(item);
        }
    }
    public static void unload(net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack tool = event.getItemStack();
        ItemStack contents = payload(tool);
        if (!player.isShiftKeyDown() || contents.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        if (player.level().isClientSide()) return;
        observe(player, false);
        contents = payload(tool);
        boolean warn = hazardous(player, contents) && PortSettings.active.burnDamageMultiplier > 0;
        if (contents.getCount() > 1) {
            int slot = player.getInventory().getFreeSlot();
            if (slot < 0) { HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.inventory_full")); return; }
            player.getInventory().setItem(slot, contents);
            contents = ItemStack.EMPTY;
        } else {
            // Creative inventory insertion discards the offered item when no slot can accept it.
            if (player.getInventory().getFreeSlot() < 0 && player.getInventory().getSlotWithRemainingSpace(contents) < 0) {
                HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.inventory_full"));
                return;
            }
            player.getInventory().add(contents);
        }
        if (warn && contents.isEmpty()) HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.tongs.hot"));
        discharge(player, tool, contents);
    }

    static boolean coolPayloadDrop(net.minecraft.world.entity.item.ItemEntity item) {
        ItemStack outer = item.getItem().copy();
        ItemStack contents = payload(outer);
        if (contents.isEmpty() || !hasHeat(contents)) return false;
        final int limit = workpieceCount(contents);
        ItemStack cooled = departure(item.level(), item.blockPosition(), contents, ignored -> limit);
        savePayload(outer, cooled);
        item.setItem(outer);
        return hasHeat(cooled);
    }

}
