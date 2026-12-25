package com.nstut.firstworks;

import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.tags.FluidTags;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

final class DroppedHeat {
    private static final QuenchEffects EFFECTS = new QuenchEffects();

    // These Forge versions have no per-entity post tick event. Keep only hot drops.
    private static final Set<ItemEntity> TRACKED = Collections.newSetFromMap(new WeakHashMap<>());

    public static void join(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity)) return;
        ItemEntity item = (ItemEntity) event.getEntity();
        Level level = item.level();
        if (!level.isClientSide() && (HotItems.heat(item.getItem(), level.getGameTime()) > 20 || HotItems.hasHeat(HotItems.payload(item.getItem())))) TRACKED.add(item);
    }

    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Level level = event.level;
        if (level.isClientSide()) return;
        TRACKED.removeIf(item -> !item.isAlive() || (item.level() == level && !observe(item)));
    }

    static boolean observe(ItemEntity item) {
        Level level = item.level();
        long now = level.getGameTime();
        if (HotItems.tongs(item.getItem())) return HotItems.coolPayloadDrop(item);
        if (!HotItems.hasHeat(item.getItem())) return false;
        if (HotItems.heatedAt(item.getItem()) == now) return true;
        double previous = HotItems.heat(item.getItem(), now - 1);
        BlockPos pos = item.blockPosition();
        if (!level.hasChunkAt(pos)) return true;
        CoolingProfiles.Profile contact = medium(item, level, pos);
        double value = contact.cool(previous, level.getBiome(pos).value().getBaseTemperature(), HotItems.maximum(item.getItem()), HotItems.capacity(item.getItem()));
        net.minecraft.world.item.ItemStack updated = item.getItem().copy();
        if (level instanceof net.minecraft.server.level.ServerLevel && EFFECTS.emit(level, pos.asLong(), now, contact, previous, value)) {
            net.minecraft.server.level.ServerLevel server = (net.minecraft.server.level.ServerLevel) level;
            server.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                    pos.getX() + .5, pos.getY() + .7, pos.getZ() + .5, 3, .15, .15, .15, .01);
            if (QuenchEffects.bubbles(contact))
                server.sendParticles(net.minecraft.core.particles.ParticleTypes.BUBBLE_POP,
                        pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5, 2, .1, .1, .1, .01);
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH,
                    net.minecraft.sounds.SoundSource.BLOCKS, .15F, 1.6F);
        }
        updated = Treatments.observe(level, updated, contact, previous, value, Integer.MAX_VALUE);
        if (value <= 20) HotItems.clear(updated);
        else HotItems.heat(updated, value, now, HotItems.maximum(item.getItem()));
        item.setItem(updated);
        return value > 20;
    }

    private static CoolingProfiles.Profile selectFluid(CoolingProfiles profiles, net.minecraft.world.level.material.FluidState fluid) {
        return profiles.fluid(fluid.is(FluidTags.LAVA), fluid.is(FluidTags.WATER),
                name -> fluid.is(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.FLUID, new net.minecraft.resources.ResourceLocation(name))));
    }

    private static CoolingProfiles.Profile medium(ItemEntity item, Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        double y = item.getY() - pos.getY();
        CoolingProfiles profiles = CoolingProfiles.active;
        if (!state.getFluidState().isEmpty() && y < state.getFluidState().getHeight(level, pos)) {
            return selectFluid(profiles, state.getFluidState());
        }
        if (block == Blocks.WATER_CAULDRON || block == Blocks.POWDER_SNOW_CAULDRON) {
            if (Exposure.submerged(item.getX() - pos.getX(), y, item.getZ() - pos.getZ(),
                    item.getBoundingBox().maxY - pos.getY(), state.getValue(LayeredCauldronBlock.LEVEL)))
                return block == Blocks.POWDER_SNOW_CAULDRON ? profiles.medium(CoolingProfiles.SNOW)
                        : selectFluid(profiles, net.minecraft.world.level.material.Fluids.WATER.defaultFluidState());
            return profiles.medium(CoolingProfiles.AIR);
        }
        if (block == Blocks.SNOW && y <= state.getValue(SnowLayerBlock.LAYERS) / 8.0) return profiles.medium(CoolingProfiles.SNOW);
        if (block == Blocks.POWDER_SNOW) return profiles.medium(CoolingProfiles.SNOW);
        if (y >= .0001) return profiles.medium(CoolingProfiles.AIR);
        BlockState below = level.getBlockState(pos.below());
        if (below.is(net.minecraft.tags.BlockTags.ICE)) return profiles.medium(CoolingProfiles.ICE);
        Block support = below.getBlock();
        if (support == Blocks.SNOW_BLOCK || support == Blocks.SNOW || support == Blocks.POWDER_SNOW)
            return profiles.medium(CoolingProfiles.SNOW);
        return profiles.medium(CoolingProfiles.AIR);
    }
}
