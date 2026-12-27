package com.nstut.firstworks;

import net.minecraft.item.ItemStack;
import net.minecraft.particles.ItemParticleData;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

/** Map common cues to this loader's sounds and server particle packets. */
final class StationEffects {
    private static SoundEvent sound(StationCue.Sound cue) {
        switch (cue) {
            case WOOL_PLACE: return SoundBank.CLOTH;
            case UI_LOOM_SELECT_PATTERN: return SoundBank.SHUTTLE;
            case ITEM_PICKUP: return SoundBank.COLLECT;
            case GRAVEL_PLACE: return SoundBank.LOAD_CLAY;
            case MUD_HIT: return SoundBank.CLAY;
            case STONE_PLACE: return SoundBank.STONE;
            case GRINDSTONE_USE: return SoundBank.GRIND;
            case STONE_HIT: return SoundBank.POUND;
            case PLAYER_LEVELUP: return SoundBank.FINISH;
            case BRUSH_GENERIC: return SoundBank.WHEEL;
            case FLINTANDSTEEL_USE: return SoundBank.IGNITE;
            case FIRECHARGE_USE: return SoundBank.CAST;
            case ANVIL_HIT: return SoundBank.HAMMER;
            case WIND_CHARGE_BURST: return SoundBank.BELLOWS;
            default: throw new AssertionError(cue);
        }
    }

    static void play(World level, BlockPos pos, StationCue cue, ItemStack material) {
        if (!(level instanceof ServerWorld)) return;
        ServerWorld server = (ServerWorld) level;
        float pitch = cue.pitch + (cue == StationCue.CRANK ? level.getRandom().nextFloat() * .1F : 0);
        level.playSound(null, pos, cue == StationCue.CRANK ? SoundBank.QUERN : sound(cue.sound), SoundCategory.BLOCKS, cue.volume, pitch);
        net.minecraft.util.Direction facing = cue == StationCue.BELLOWS
                ? level.getBlockState(pos).getValue(HeatStation.FACING) : null;
        cue.particles((type, x, y, z, n, dx, dy, dz, speed) -> {
            x += pos.getX();
            y += pos.getY();
            z += pos.getZ();
            if (type == StationCue.Particle.ITEM) {
                if (material.isEmpty()) return;
                ItemStack one = material.copy();
                one.setCount(1);
                server.sendParticles(new ItemParticleData(ParticleTypes.ITEM, one),
                        x, y, z, n, dx, dy, dz, speed);
            } else {
                server.sendParticles(type == StationCue.Particle.CRIT ? ParticleTypes.CRIT
                                : type == StationCue.Particle.FLAME ? ParticleTypes.FLAME : ParticleTypes.CLOUD,
                        x, y, z, n, dx, dy, dz, speed);
            }
        }, facing == null ? 0 : facing.getStepX(), facing == null ? 0 : facing.getStepZ());
    }
}
