package com.nstut.firstworks;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.oredict.OreDictionary;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class HotItems {
    static String forgeSignature(ItemStack stack) {
        return stack.getTagCompound() == null ? "" : stack.getTagCompound().getString("FirstworksForge");
    }

    static boolean hasHeat(ItemStack stack) {
        return !stack.isEmpty() && stack.getTagCompound() != null && stack.getTagCompound().hasKey("FirstworksCelsius");
    }

    static long heatedAt(ItemStack stack) {
        return stack.getTagCompound().getLong("FirstworksHeated");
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
        stack.getTagCompound().removeTag("FirstworksCelsius");
        stack.getTagCompound().removeTag("FirstworksHeated");
        stack.getTagCompound().removeTag("FirstworksMaximum");
        stack.getTagCompound().removeTag("FirstworksCapacity");
        stack.getTagCompound().removeTag("FirstworksRate");
        stack.getTagCompound().removeTag("FirstworksEndpoint");
        stack.getTagCompound().removeTag("FirstworksDimension");
        if (stack.getTagCompound().isEmpty()) stack.setTagCompound(null);
    }

    static int capacity(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getTagCompound().getInteger("FirstworksCapacity") : 0;
        return HeatInventory.validCapacity(saved);
    }

    static int maximum(ItemStack stack) {
        int saved = hasHeat(stack) ? stack.getTagCompound().getInteger("FirstworksMaximum") : 0;
        return saved > 20 && saved <= 5000 ? saved : PortSettings.active.maximum(WorkshopItems.INSTANCE.id(stack));
    }

    static HeatReadout readout(ItemStack stack, ManualRecipe forge, double degrees) {
        NBTTagCompound tag = stack.getTagCompound();
        double multiplier = tag == null ? 1 : tag.getDouble("FirstworksRate");
        double endpoint = tag == null ? 20 : tag.getDouble("FirstworksEndpoint");
        if (multiplier <= 0 || !Double.isFinite(multiplier) || multiplier > 200) multiplier = 1;
        double rate = hasHeat(stack) ? (maximum(stack) - 20.0) / capacity(stack) * multiplier : 0;
        return new HeatReadout(WorkshopItems.INSTANCE.id(stack), forge, degrees, rate, Math.max(20, endpoint));
    }

    static double heat(ItemStack stack, long now) {
        if (stack.isEmpty()) return 20;
        NBTTagCompound tag = stack.getTagCompound();
        return tag == null ? 20 : HeatInventory.cooled(tag.getDouble("FirstworksCelsius"), tag.getLong("FirstworksHeated"), now, maximum(stack), capacity(stack),
                tag.getDouble("FirstworksRate"), tag.getDouble("FirstworksEndpoint"));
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
        NBTTagCompound tag = stack.getTagCompound();
        return tag.getString("FirstworksDimension");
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
        NBTTagCompound tag = stack.getTagCompound();
        if (!checkpoint && dimension.equals(previous)
                && tag.getDouble("FirstworksRate") == rate && tag.getDouble("FirstworksEndpoint") == air.endpoint) return false;
        heat(stack, temperature, now, maximum(stack), capacity(stack), rate, air.endpoint, dimension);
        return true;
    }

    private static void heat(ItemStack stack, double value, long now, int maximum, int capacity,
                             double rate, double endpoint, String dimension) {
        if (stack.isEmpty() || !Double.isFinite(value)) return;
        double actual = Math.max(20, Math.min(maximum, value));
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        NBTTagCompound tag = stack.getTagCompound();
        tag.setDouble("FirstworksCelsius", actual);
        tag.setLong("FirstworksHeated", now);
        tag.setInteger("FirstworksMaximum", maximum);
        tag.setInteger("FirstworksCapacity", capacity);
        if (dimension.isEmpty()) {
            tag.removeTag("FirstworksRate");
            tag.removeTag("FirstworksEndpoint");
            tag.removeTag("FirstworksDimension");
        } else {
            tag.setDouble("FirstworksRate", rate);
            tag.setDouble("FirstworksEndpoint", endpoint);
            tag.setString("FirstworksDimension", dimension);
        }
    }

    static boolean tongs(ItemStack stack) {
        if (stack.isEmpty()) return false;
        String id = WorkshopItems.INSTANCE.id(stack);
        return "firstworks:primitive_tongs".equals(id) || "firstworks:copper_tongs".equals(id) || ToolTypes.matches(id, "tongs");
    }

    // 1.12 has no player in AnvilUpdateEvent and cancelling can leave an old result.
    // The anvil copies the left input. Return the right workpiece only on a committed repair.
    @SubscribeEvent public static void repair(net.minecraftforge.event.entity.player.AnvilRepairEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack right = event.getIngredientInput();
        if (player.world.isRemote || right.getItem() != event.getItemInput().getItem()) return;
        ItemStack workpiece = payload(right);
        if (workpiece.isEmpty()) return;
        if (!player.capabilities.isCreativeMode || player.inventory.getFirstEmptyStack() >= 0)
            player.inventory.addItemStackToInventory(workpiece);
        if (!workpiece.isEmpty()) player.dropItem(workpiece, false);
    }

    static ItemStack payload(ItemStack tongs) {
        return tongs(tongs) ? (tongs.hasTagCompound() ? new ItemStack(tongs.getTagCompound().getCompoundTag("FirstworksTongsPayload")) : ItemStack.EMPTY) : ItemStack.EMPTY;
    }
    static void savePayload(ItemStack tongs, ItemStack payload) {
        if (!tongs.hasTagCompound()) tongs.setTagCompound(new NBTTagCompound()); if (payload.isEmpty()) tongs.getTagCompound().removeTag("FirstworksTongsPayload"); else tongs.getTagCompound().setTag("FirstworksTongsPayload", payload.writeToNBT(new NBTTagCompound()));
    }
    static ItemStack equipped(EntityPlayer player) {
        if (tongs(player.getHeldItemMainhand()) && payload(player.getHeldItemMainhand()).isEmpty()) return player.getHeldItemMainhand();
        if (tongs(player.getHeldItemOffhand()) && payload(player.getHeldItemOffhand()).isEmpty()) return player.getHeldItemOffhand();
        if (tongs(player.getHeldItemMainhand())) return player.getHeldItemMainhand();
        return tongs(player.getHeldItemOffhand()) ? player.getHeldItemOffhand() : ItemStack.EMPTY;
    }
    static int workpieceCount(ItemStack source) {
        return HeatInventory.workpieceCount(forgeSignature(source), source.getCount());
    }
    static int capture(EntityPlayer player, ItemStack source) {
        ItemStack tool = equipped(player);
        if (tool.isEmpty() || tongs(source)) return 0;
        if (!payload(tool).isEmpty()) {
            if (PlayerFeedback.HEAT.due(player, player.world.getTotalWorldTime()))
                WorkDisplay.tooHot(player, source);
            return 0;
        }
        int count = workpieceCount(source);
        if (count <= 0 || count > source.getCount()) return 0;
        ItemStack offered = source.copy(); offered.setCount(count);
        ItemStack delivered = departure(player.world, player.getPosition(), offered, result -> count);
        if (delivered.isEmpty() || delivered.getCount() != count) return 0;
        savePayload(tool, delivered);
        return count;
    }
    static void discharge(EntityPlayer player, ItemStack stack, ItemStack remainder) {
        savePayload(stack, remainder);
        if (remainder.isEmpty()) {
        if (!player.isCreative()) stack.damageItem(1, player);
        }
    }

    static boolean protects(ItemStack stack) {
        if (stack.isEmpty()) return false;
        if (tongs(stack)) return true;
        for (int key : OreDictionary.getOreIDs(stack))
            if ("firstworksHeatProtection".equals(OreDictionary.getOreName(key))) return true;
        return false;
    }

    static boolean protectedByEquipment(EntityPlayer player) {
        if (tongs(player.getHeldItemMainhand()) && payload(player.getHeldItemMainhand()).isEmpty()) return true;
        if (protects(player.getHeldItemOffhand()) && (!tongs(player.getHeldItemOffhand()) || payload(player.getHeldItemOffhand()).isEmpty())) return true;
        for (ItemStack stack : player.getArmorInventoryList()) if (protects(stack)) return true;
        return false;
    }


    // Creative players can still use tongs even though bare hands are safe.
    static boolean hotForTongs(EntityPlayer player, ItemStack stack) {
        return heat(stack, player.world.getTotalWorldTime()) >= PortSettings.active.hotHandlingThresholdCelsius && PortSettings.active.requireHeatProtection;
    }

    static boolean hazardous(EntityPlayer player, ItemStack stack) {
        return !player.isCreative() && hotForTongs(player, stack);
    }

    @SubscribeEvent(priority = net.minecraftforge.fml.common.eventhandler.EventPriority.LOWEST)
    public static void before(EntityItemPickupEvent event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!player.world.isRemote && hotForTongs(player, event.getItem().getItem()) && !equipped(player).isEmpty()) {
            event.setCanceled(true);
            if (event.getItem().cannotPickup() || event.getItem().getOwner() != null && event.getItem().lifespan - event.getItem().getAge() > 200 && !event.getItem().getOwner().equals(player.getName())) return;
            ItemStack original = event.getItem().getItem();
            int taken = capture(player, original);
            if (taken > 0) {
                ItemStack rest = original.copy(); rest.shrink(taken);
                if (rest.isEmpty()) event.getItem().setDead(); else event.getItem().setItem(rest);
            }
            return;
        }
        if (hazardous(player, event.getItem().getItem()) && PortSettings.active.requireTongsForPickup && !protectedByEquipment(player)) {
            event.setCanceled(true);
            if (PlayerFeedback.HEAT.due(player, player.world.getTotalWorldTime()))
                WorkDisplay.tooHot(player, event.getItem().getItem());
        }
    }

    @SubscribeEvent
    public static void after(PlayerEvent.ItemPickupEvent event) {
        EntityPlayer player = event.player;
        if (hasHeat(event.getStack())) observe(player, false);
    }

    private static ItemStack observeCarried(net.minecraft.world.World level, ItemStack stack, long now, String dimension,
                                            double biome, boolean checkpoint, java.util.function.ToIntFunction<ItemStack> limit) {
        double degrees = carriedTemperature(stack, now, dimension, dimensionOf(stack));
        ItemStack treated = Treatments.observe(level, stack, CoolingProfiles.active.medium(CoolingProfiles.AIR),
                degrees, degrees, limit);
        carried(treated, now, dimension, biome, checkpoint);
        return treated;
    }

    static ItemStack departure(net.minecraft.world.World level, net.minecraft.util.math.BlockPos pos,
                               ItemStack source, java.util.function.ToIntFunction<ItemStack> limit) {
        ItemStack delivered = source.copy();
        if (hasHeat(delivered)) {
            long now = level.getTotalWorldTime();
            String dimension = Integer.toString(level.provider.getDimension());
            double biome = level.getBiome(pos).getDefaultTemperature();
            delivered = observeCarried(level, delivered, now, dimension, biome, true, limit);
        }
        return delivered;
    }

    static int collectAmount(EntityPlayer player, ProcessingSlots<ItemStack> slots, ItemStack source,
                             java.util.function.ToIntFunction<ItemStack> limit, java.util.function.Consumer<ItemStack> give) {
        if (!equipped(player).isEmpty() && hotForTongs(player, source)) return capture(player, source);
        int count = source.getCount();
        return collect(player, slots, source, limit, give) ? count : 0;
    }

    static boolean collect(EntityPlayer player, ProcessingSlots<ItemStack> slots, ItemStack source,
                           java.util.function.ToIntFunction<ItemStack> limit, java.util.function.Consumer<ItemStack> give) {
        long now = player.world.getTotalWorldTime();
        boolean hot = hazardous(player, source);
        if (hot && PortSettings.active.requireTongsForPickup && !protectedByEquipment(player)) {
            if (PlayerFeedback.HEAT.due(player, now))
                WorkDisplay.tooHot(player, source);
            return false;
        }
        // Resolve due treatment on a copy so a failed fit leaves the original batch intact.
        ItemStack delivered = departure(player.world, player.getPosition(), source, limit);
        if (!PlayerFeedback.fits(slots, delivered, player.inventory::getStackInSlot, player.getHeldItemOffhand())) {
            HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.inventory_full"));
            return false;
        }
        give.accept(delivered);
        return true;
    }

    static void observe(EntityPlayer player, boolean checkpoint) {
        if (player.world.isRemote) return;
        String dimension = null;
        double biome = 0;
        for (int i = 0; i < player.inventory.getSizeInventory(); i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            ItemStack outer = stack;
            if (tongs(outer)) stack = payload(outer);
            if (!hasHeat(stack)) continue;
            if (dimension == null) {
                dimension = Integer.toString(player.world.provider.getDimension());
                biome = player.world.getBiome(player.getPosition()).getDefaultTemperature();
            }
            long now = player.world.getTotalWorldTime();
            final int carryLimit = tongs(outer) ? workpieceCount(stack) : 64;
            ItemStack treated = observeCarried(player.world, stack, now, dimension, biome, checkpoint, result -> carryLimit);
            if (tongs(outer)) savePayload(outer, treated);
            else if (treated != stack) player.inventory.setInventorySlotContents(i, treated);
        }
    }

    static void burnInventory(EntityPlayer player) {
        if (player.world.isRemote || player.isCreative() || !PortSettings.active.requireHeatProtection || PortSettings.active.burnDamageMultiplier == 0) return;
        for (ItemStack armor : player.getArmorInventoryList()) if (protects(armor) && !tongs(armor)) return;
        double hottest = 20;
        for (int i=0;i<player.inventory.getSizeInventory();i++) {
            ItemStack stack = player.inventory.getStackInSlot(i);
            if (!tongs(stack) && hasHeat(stack)) hottest = Math.max(hottest,heat(stack,player.world.getTotalWorldTime()));
        }
        if (hottest >= PortSettings.active.hotHandlingThresholdCelsius) {
            float damage = (float)(PortSettings.active.burnDamageMultiplier * Math.min(8, 1 + (hottest-PortSettings.active.hotHandlingThresholdCelsius)/150));
            player.attackEntityFrom(net.minecraft.util.DamageSource.HOT_FLOOR,damage);
        }
    }

    @SubscribeEvent public static void tick(net.minecraftforge.fml.common.gameevent.TickEvent.PlayerTickEvent event) {
        if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) return;
        WorkDisplay.tick(event.player);
        boolean burn = event.player.ticksExisted % PortSettings.active.burnIntervalTicks == 0;
        if (burn || event.player.ticksExisted % 20 == 0) observe(event.player, false);
        if (burn) burnInventory(event.player);
    }

    @SubscribeEvent public static void arrived(PlayerEvent.PlayerChangedDimensionEvent event) {
        observe(event.player, false);
    }

    @SubscribeEvent public static void departing(net.minecraftforge.event.entity.EntityTravelToDimensionEvent event) {
        if (event.isCanceled()) return;
        if (event.getEntity() instanceof EntityPlayer) observe((EntityPlayer) event.getEntity(), true);
        else if (event.getEntity() instanceof net.minecraft.entity.item.EntityItem) {
            net.minecraft.entity.item.EntityItem item = (net.minecraft.entity.item.EntityItem) event.getEntity();
            if (!item.world.isRemote) coolPayloadDrop(item);
        }
    }
    @SubscribeEvent public static void unload(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickItem event) {
        EntityPlayer player = event.getEntityPlayer();
        ItemStack tool = event.getItemStack();
        ItemStack contents = payload(tool);
        if (!player.isSneaking() || contents.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(net.minecraft.util.EnumActionResult.SUCCESS);
        if (player.world.isRemote) return;
        observe(player, false);
        contents = payload(tool);
        boolean warn = hazardous(player, contents) && PortSettings.active.burnDamageMultiplier > 0;
        if (contents.getCount() > 1) {
            int slot = player.inventory.getFirstEmptyStack();
            if (slot < 0) { HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.inventory_full")); return; }
            player.inventory.setInventorySlotContents(slot, contents);
            contents = ItemStack.EMPTY;
        } else {
            // Creative inventory insertion discards the offered item when no slot can accept it.
            if (player.inventory.getFirstEmptyStack() < 0 && player.inventory.storeItemStack(contents) < 0) {
                HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.inventory_full"));
                return;
            }
            player.inventory.addItemStackToInventory(contents);
        }
        if (warn && contents.isEmpty()) HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.tongs.hot"));
        discharge(player, tool, contents);
    }

    static boolean coolPayloadDrop(net.minecraft.entity.item.EntityItem item) {
        ItemStack outer = item.getItem().copy();
        ItemStack contents = payload(outer);
        if (contents.isEmpty() || !hasHeat(contents)) return false;
        final int limit = workpieceCount(contents);
        ItemStack cooled = departure(item.world, item.getPosition(), contents, ignored -> limit);
        savePayload(outer, cooled);
        item.setItem(outer);
        return hasHeat(cooled);
    }

}
