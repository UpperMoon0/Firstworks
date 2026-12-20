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

    private static boolean tongs(ItemStack stack) {
        return !stack.isEmpty() && "firstworks:primitive_tongs".equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    static boolean protects(ItemStack stack) {
        if (stack.isEmpty()) return false;
        return stack.is(TagKey.create(Registries.ITEM, Identifier.parse("firstworks:heat_protection")));
    }

    static boolean protectedByEquipment(Player player) {
        if (protects(player.getOffhandItem())) return true;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET})
            if (protects(player.getItemBySlot(slot))) return true;
        return false;
    }

    static void wear(Player player) {
        ItemStack stack = player.getOffhandItem();
        if (!tongs(stack) || !protects(stack)) return;
        if (!player.hasInfiniteMaterials()) stack.hurtAndBreak(1, player, stack == player.getOffhandItem() ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    private static boolean hazardous(Player player, ItemStack stack) {
        return !player.hasInfiniteMaterials() && heat(stack, player.level().getGameTime()) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
    }

    static void register() {
        NeoForge.EVENT_BUS.addListener(HotItems::tick);
        NeoForge.EVENT_BUS.addListener(HotItems::arrived);
        NeoForge.EVENT_BUS.addListener(HotItems::departing);
        NeoForge.EVENT_BUS.addListener(HotItems::before);
        NeoForge.EVENT_BUS.addListener(HotItems::after);
        NeoForge.EVENT_BUS.addListener(DroppedHeat::tick);
    }

    static void before(ItemEntityPickupEvent.Pre event) {
        Player player = event.getPlayer();
        if (hazardous(player, event.getItemEntity().getItem()) && !protectedByEquipment(player)) {
            event.setCanPickup(TriState.FALSE);
            if (PlayerFeedback.HEAT.due(player, player.level().getGameTime()))
                HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.heat_protection"));
        }
    }

    static void after(ItemEntityPickupEvent.Post event) {
        if (event.getCurrentStack().getCount() < event.getOriginalStack().getCount()
                && hazardous(event.getPlayer(), event.getOriginalStack())) wear(event.getPlayer());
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

    static boolean collect(Player player, ProcessingSlots<ItemStack> slots, ItemStack source,
                           java.util.function.ToIntFunction<ItemStack> limit, java.util.function.Consumer<ItemStack> give) {
        long now = player.level().getGameTime();
        boolean hot = hazardous(player, source);
        if (hot && !protectedByEquipment(player)) {
            if (PlayerFeedback.HEAT.due(player, now))
                HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.heat_protection"));
            return false;
        }
        // Resolve due treatment on a copy so a failed fit leaves the original batch intact.
        ItemStack delivered = departure(player.level(), player.blockPosition(), source, limit);
        if (!PlayerFeedback.fits(slots, delivered, player.getInventory()::getItem, player.getOffhandItem())) {
            HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable("hint.firstworks.inventory_full"));
            return false;
        }
        give.accept(delivered);
        if (hot) wear(player);
        return true;
    }

    static void observe(Player player, boolean checkpoint) {
        if (player.level().isClientSide()) return;
        String dimension = null;
        double biome = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!hasHeat(stack)) continue;
            if (dimension == null) {
                dimension = player.level().dimension().identifier().toString();
                biome = player.level().getBiome(player.blockPosition()).value().getBaseTemperature();
            }
            long now = player.level().getGameTime();
            ItemStack treated = observeCarried(player.level(), stack, now, dimension, biome, checkpoint, result -> 64);
            if (treated != stack) player.getInventory().setItem(i, treated);
        }
    }

    public static void tick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) {
        if (event.getEntity().tickCount % 20 == 0) observe(event.getEntity(), false);
    }

    public static void arrived(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        observe(event.getEntity(), false);
    }

    public static void departing(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof Player)
            observe((Player) event.getEntity(), true);
    }
}
