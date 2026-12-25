package com.nstut.firstworks;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.block.*;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid = "firstworks")
public final class DroppedHeat {
    private static final QuenchEffects EFFECTS = new QuenchEffects();

    // These Forge versions have no per-entity post tick event. Keep only hot drops.
    private static final Set<EntityItem> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());

    @SubscribeEvent
    public static void join(EntityJoinWorldEvent event) {
        if (!(event.getEntity() instanceof EntityItem)) return;
        EntityItem item = (EntityItem) event.getEntity();
        World level = item.world;
        if (!level.isRemote && (HotItems.heat(item.getItem(), level.getTotalWorldTime()) > 20 || HotItems.hasHeat(HotItems.payload(item.getItem())))) TRACKED.add(item);
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        World level = event.world;
        if (level.isRemote) return;
        TRACKED.removeIf(item -> item.isDead || (item.world == level && !observe(item)));
    }

    static boolean observe(EntityItem item) {
        World level = item.world;
        long now = level.getTotalWorldTime();
        if (HotItems.tongs(item.getItem())) return HotItems.coolPayloadDrop(item);
        if (!HotItems.hasHeat(item.getItem())) return false;
        if (HotItems.heatedAt(item.getItem()) == now) return true;
        double previous = HotItems.heat(item.getItem(), now - 1);
        BlockPos pos = new BlockPos(item.posX, item.posY, item.posZ);
        if (!level.isBlockLoaded(pos)) return true;
        CoolingProfiles.Profile contact = medium(item, level, pos);
        double value = contact.cool(previous, level.getBiome(pos).getDefaultTemperature(), HotItems.maximum(item.getItem()), HotItems.capacity(item.getItem()));
        net.minecraft.item.ItemStack updated = item.getItem().copy();
        if (level instanceof net.minecraft.world.WorldServer && EFFECTS.emit(level, pos.toLong(), now, contact, previous, value)) {
            net.minecraft.world.WorldServer server = (net.minecraft.world.WorldServer) level;
            server.spawnParticle(net.minecraft.util.EnumParticleTypes.CLOUD,
                    pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 3, .15, .15, .15, .01);
            if (QuenchEffects.bubbles(contact))
                server.spawnParticle(net.minecraft.util.EnumParticleTypes.WATER_BUBBLE,
                        pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 2, .1, .1, .1, .01);
            level.playSound(null, pos, net.minecraft.init.SoundEvents.BLOCK_FIRE_EXTINGUISH,
                    net.minecraft.util.SoundCategory.BLOCKS, .15F, 1.6F);
        }
        updated = Treatments.observe(level, updated, contact, previous, value, Integer.MAX_VALUE);
        if (value <= 20) HotItems.clear(updated);
        else HotItems.heat(updated, value, now, HotItems.maximum(item.getItem()));
        item.setItem(updated);
        return value > 20;
    }

    private static CoolingProfiles.Profile selectFluid(CoolingProfiles profiles, String id) {
        LegacyProcesses recipes = LegacyProcesses.active;
        return profiles.fluid(recipes.tagged("minecraft:lava", id), recipes.tagged(CoolingProfiles.WATER, id),
                tag -> recipes.tagged(tag, id));
    }

    private static CoolingProfiles.Profile medium(EntityItem item, World level, BlockPos pos) {
        IBlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        double y = item.posY - pos.getY();
        CoolingProfiles profiles = CoolingProfiles.active;
        if ((block == Blocks.WATER || block == Blocks.FLOWING_WATER)
                && y < 1 - BlockLiquid.getLiquidHeightPercent(state.getValue(BlockLiquid.LEVEL))) return selectFluid(profiles, CoolingProfiles.WATER);
        if (block == Blocks.LAVA || block == Blocks.FLOWING_LAVA) return profiles.medium(CoolingProfiles.AIR);
        if (block instanceof net.minecraftforge.fluids.IFluidBlock) {
            net.minecraftforge.fluids.IFluidBlock fluid = (net.minecraftforge.fluids.IFluidBlock) block;
            if (Exposure.insideFluid(y, fluid.getFilledPercentage(level, pos)))
                return selectFluid(profiles, BarrelFluids.id(fluid.getFluid()));
        }
        if (block == Blocks.CAULDRON) {
            if (Exposure.submerged(item.posX - pos.getX(), y, item.posZ - pos.getZ(),
                    item.getEntityBoundingBox().maxY - pos.getY(), state.getValue(BlockCauldron.LEVEL)))
                return selectFluid(profiles, CoolingProfiles.WATER);
            return profiles.medium(CoolingProfiles.AIR);
        }
        if (block == Blocks.SNOW_LAYER && y <= state.getValue(BlockSnow.LAYERS) / 8.0) return profiles.medium(CoolingProfiles.SNOW);
        if (y >= .0001) return profiles.medium(CoolingProfiles.AIR);
        Block support = level.getBlockState(pos.down()).getBlock();
        if (support == Blocks.ICE || support == Blocks.PACKED_ICE || support == Blocks.FROSTED_ICE)
            return profiles.medium(CoolingProfiles.ICE);
        if (support == Blocks.SNOW || support == Blocks.SNOW_LAYER)
            return profiles.medium(CoolingProfiles.SNOW);
        return profiles.medium(CoolingProfiles.AIR);
    }
}
