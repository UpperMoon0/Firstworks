package com.nstut.firstworks;

import net.minecraft.core.particles.ParticleTypes;
import com.nstut.firstworks.CharcoalMounds.Material;
import com.nstut.firstworks.CharcoalMounds.Pos;
import com.nstut.firstworks.CharcoalMounds.Probe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class MoundData extends SavedData {
    private final CharcoalMounds mounds = new CharcoalMounds();
    private static final String ID = "firstworks_charcoal_mounds";

    static MoundData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(MoundData::load, MoundData::new, ID);
    }

    private static MoundData load(CompoundTag tag) {
        MoundData data = new MoundData();
        data.mounds.load(tag.getIntArray("charges"));
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag) {
        tag.putIntArray("charges", mounds.save());
        return tag;
    }

    private static final TagKey<Block> WOODS = BlockTags.create(new ResourceLocation("firstworks", "charcoal_woods"));

    private static final TagKey<Block> SEALANTS = BlockTags.create(new ResourceLocation("firstworks", "charcoal_sealants"));

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, MoundData::onIgnite);
        MinecraftForge.EVENT_BUS.addListener(MoundData::tick);
    }

    private static Pos point(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    private static BlockPos block(Pos p) { return new BlockPos(p.x, p.y, p.z); }

    static CharcoalMounds.World view(ServerLevel level) {
        return new CharcoalMounds.World() {
            public Material read(Pos p) {
                BlockPos pos = block(p);
                if (!level.hasChunkAt(pos)) return Material.UNLOADED;
                BlockState state = level.getBlockState(pos);
                if (state.is(WOODS)) return Material.LOG;
                if (state.is(SEALANTS)) return Material.SEAL;
                return Material.OTHER;
            }
            public void sound(Pos p, CharcoalMounds.Sound cue, float volume, float pitch) {
                net.minecraft.sounds.SoundEvent sound;
                switch (cue) {
                    case IGNITE: sound = SoundBank.IGNITE; break;
                    case FIRE: sound = SoundBank.FIRE; break;
                    case SEAL: sound = SoundBank.SMOTHER; break;
                    case GRAVEL: sound = SoundBank.LOAD_CLAY; break;
                    case EXTINGUISH: sound = SoundBank.QUENCH; break;
                    case BREAK: sound = SoundBank.SPLINTER; break;
                    case CRACKLE: sound = SoundBank.FIRE; break;
                    default: throw new AssertionError(cue);
                }
                level.playSound(null, block(p), sound, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch);
            }
            public void particles(CharcoalMounds.Particle cue, double x, double y, double z,
                                  int count, double width, double height, double speed) {
                net.minecraft.core.particles.ParticleOptions particle;
                switch (cue) {
                    case COSY: particle = ParticleTypes.CAMPFIRE_COSY_SMOKE; break;
                    case FLAME: particle = ParticleTypes.FLAME; break;
                    case SMALL_FLAME: particle = ParticleTypes.SMALL_FLAME; break;
                    case SIGNAL: particle = ParticleTypes.CAMPFIRE_SIGNAL_SMOKE; break;
                    case SMOKE: particle = ParticleTypes.SMOKE; break;
                    case ASH: particle = ParticleTypes.ASH; break;
                    default: throw new AssertionError(cue);
                }
                level.sendParticles(particle, x, y, z, count, width, height, width, speed);
            }
            public void remove(Pos p) { level.removeBlock(block(p), false); }
            public void pile(Pos p, int amount) {
                level.setBlock(block(p), CharcoalPile.PILE.get().defaultBlockState().setValue(CharcoalPile.AMOUNT, amount), 3);
            }
        };
    }

    static Probe ignite(ServerLevel level, BlockPos pos, Direction face) {
        MoundData data = get(level);
        Probe result = data.mounds.ignite(view(level), point(pos), point(pos.relative(face)), level.getGameTime());
        if (result == Probe.LIT) data.setDirty();
        return result;
    }

    public static void onIgnite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getLevel() instanceof ServerLevel) || event.getFace() == null) return;
        ItemStack held = event.getItemStack();
        if (!WorkshopItems.tagged(held, "charcoal_igniters") && !(held.getItem() instanceof net.minecraft.world.item.FlintAndSteelItem)) return;
        Player player = event.getEntity();
        Probe result = ignite((ServerLevel) event.getLevel(), event.getPos(), event.getFace());
        if (result == Probe.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (result != Probe.LIT) {
            HeatStationEntity.feedback(player, net.minecraft.network.chat.Component.translatable(result.key(), result.arguments()));
            return;
        }
        if (!player.isCreative()) {
            if (held.isDamageableItem()) held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
            else held.shrink(1);
        }
    }

    public static void tick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.level;
        MoundData data = get(level);
        if (!data.mounds.empty() && data.mounds.tick(view(level), level.getGameTime())) data.setDirty();
        if (!data.mounds.empty() && level.getGameTime() % 10 == 0) MoundInfo.inspect(level, data.mounds);
    }
}
