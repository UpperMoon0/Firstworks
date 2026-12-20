package com.nstut.firstworks;

import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/** Map common cues to this loader's sounds and server particle packets. */
final class StationEffects {
    private static SoundEvent sound(StationCue.Sound cue) {
        switch (cue) {
            case WOOL_PLACE: return SoundEvents.BLOCK_CLOTH_PLACE;
            case UI_LOOM_SELECT_PATTERN: return SoundEvents.BLOCK_CLOTH_HIT;
            case ITEM_PICKUP: return SoundEvents.ENTITY_ITEM_PICKUP;
            case GRAVEL_PLACE: return SoundEvents.BLOCK_GRAVEL_PLACE;
            case MUD_HIT: return SoundEvents.BLOCK_GRAVEL_HIT;
            case STONE_PLACE: return SoundEvents.BLOCK_STONE_PLACE;
            case GRINDSTONE_USE: return SoundEvents.BLOCK_STONE_HIT;
            case STONE_HIT: return SoundEvents.BLOCK_STONE_HIT;
            case PLAYER_LEVELUP: return SoundEvents.ENTITY_PLAYER_LEVELUP;
            case BRUSH_GENERIC: return SoundEvents.BLOCK_GRAVEL_HIT;
            case FLINTANDSTEEL_USE: return SoundEvents.ITEM_FLINTANDSTEEL_USE;
            case FIRECHARGE_USE: return SoundEvents.ITEM_FIRECHARGE_USE;
            case ANVIL_HIT: return SoundEvents.BLOCK_ANVIL_HIT;
            case WIND_CHARGE_BURST: return SoundEvents.BLOCK_FIRE_EXTINGUISH;
            default: throw new AssertionError(cue);
        }
    }

    static void play(World level, BlockPos pos, StationCue cue, ItemStack material) {
        if (!(level instanceof WorldServer)) return;
        WorldServer server = (WorldServer) level;
        float pitch = cue.pitch + (cue == StationCue.CRANK ? level.rand.nextFloat() * .1F : 0);
        level.playSound(null, pos, sound(cue.sound), SoundCategory.BLOCKS, cue.volume, pitch);
        net.minecraft.util.EnumFacing facing = cue == StationCue.BELLOWS
                ? level.getBlockState(pos).getValue(HeatStation.FACING) : null;
        cue.particles((type, x, y, z, n, dx, dy, dz, speed) -> {
            x += pos.getX();
            y += pos.getY();
            z += pos.getZ();
            if (type == StationCue.Particle.ITEM) {
                if (material.isEmpty()) return;
                ItemStack one = material.copy();
                one.setCount(1);
                server.spawnParticle(EnumParticleTypes.ITEM_CRACK,
                        x, y, z, n, dx, dy, dz, speed, net.minecraft.item.Item.getIdFromItem(one.getItem()), one.getMetadata());
            } else {
                server.spawnParticle(type == StationCue.Particle.CRIT ? EnumParticleTypes.CRIT
                                : type == StationCue.Particle.FLAME ? EnumParticleTypes.FLAME : EnumParticleTypes.CLOUD,
                        x, y, z, n, dx, dy, dz, speed);
            }
        }, facing == null ? 0 : facing.getXOffset(), facing == null ? 0 : facing.getZOffset());
    }
}
