package com.nstut.firstworks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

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

    static void play(Level level, BlockPos pos, StationCue cue, ItemStack material) {
        if (!(level instanceof ServerLevel)) return;
        ServerLevel server = (ServerLevel) level;
        float pitch = cue.pitch + (cue == StationCue.CRANK ? level.getRandom().nextFloat() * .1F : 0);
        level.playSound(null, pos, cue == StationCue.CRANK ? SoundBank.QUERN : sound(cue.sound), SoundSource.BLOCKS, cue.volume, pitch);
        net.minecraft.core.Direction facing = cue == StationCue.BELLOWS
                ? level.getBlockState(pos).getValue(HeatStation.FACING) : null;
        cue.particles((type, x, y, z, n, dx, dy, dz, speed) -> {
            x += pos.getX();
            y += pos.getY();
            z += pos.getZ();
            if (type == StationCue.Particle.ITEM) {
                if (material.isEmpty()) return;
                ItemStack one = material.copy();
                one.setCount(1);
                server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(one)),
                        x, y, z, n, dx, dy, dz, speed);
            } else {
                server.sendParticles(type == StationCue.Particle.CRIT ? ParticleTypes.CRIT
                                : type == StationCue.Particle.FLAME ? ParticleTypes.SMALL_FLAME : ParticleTypes.CLOUD,
                        x, y, z, n, dx, dy, dz, speed);
            }
        }, facing == null ? 0 : facing.getStepX(), facing == null ? 0 : facing.getStepZ());
    }
}
