package com.nstut.firstworks;

import com.mojang.serialization.Codec;
import com.nstut.firstworks.CharcoalMounds.Material;
import com.nstut.firstworks.CharcoalMounds.Pos;
import com.nstut.firstworks.CharcoalMounds.Probe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

public final class MoundData extends SavedData {
    private final CharcoalMounds mounds = new CharcoalMounds();
    private static final SavedDataType<MoundData> TYPE = new SavedDataType<>(
            Identifier.parse("firstworks:charcoal_mounds"), MoundData::new,
            Codec.INT_STREAM.xmap(values -> {
                MoundData data = new MoundData();
                data.mounds.load(values.toArray());
                return data;
            }, data -> java.util.Arrays.stream(data.mounds.save())).fieldOf("charges").codec());

    CharcoalMounds.Status status(BlockPos pos, long now) {
        return mounds.status(point(pos), now);
    }

    static MoundData get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    private static final TagKey<Block> WOODS = TagKey.create(Registries.BLOCK, Identifier.parse("firstworks:charcoal_woods"));

    private static final TagKey<Block> SEALANTS = TagKey.create(Registries.BLOCK, Identifier.parse("firstworks:charcoal_sealants"));

    static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, MoundData::onIgnite);
        NeoForge.EVENT_BUS.addListener(MoundData::tick);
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
        if (held.getItem() != Items.FLINT_AND_STEEL && !"firstworks:fire_starter".equals(WorkshopItems.INSTANCE.id(held))) return;
        Player player = event.getEntity();
        Probe result = ignite((ServerLevel) event.getLevel(), event.getPos(), event.getFace());
        if (result == Probe.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (result == Probe.LIT && !player.hasInfiniteMaterials())
            held.hurtAndBreak(1, player, event.getHand());
    }

    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel)) return;
        ServerLevel level = (ServerLevel) event.getLevel();
        MoundData data = get(level);
        if (!data.mounds.empty() && data.mounds.tick(view(level), level.getGameTime())) data.setDirty();
    }
}
