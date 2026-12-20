package com.nstut.firstworks;

import com.nstut.firstworks.CharcoalMounds.Material;
import com.nstut.firstworks.CharcoalMounds.Pos;
import com.nstut.firstworks.CharcoalMounds.Probe;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;

public final class MoundData extends WorldSavedData {
    private final CharcoalMounds mounds = new CharcoalMounds();
    private static final String ID = "firstworks_charcoal_mounds";

    MoundData() { super(ID); }

    static MoundData get(ServerWorld level) {
        return level.getDataStorage().computeIfAbsent(MoundData::new, ID);
    }

    @Override public void load(CompoundNBT tag) { mounds.load(tag.getIntArray("charges")); }

    @Override public CompoundNBT save(CompoundNBT tag) {
        tag.putIntArray("charges", mounds.save());
        return tag;
    }

    private static final net.minecraft.tags.ITag.INamedTag<Block> WOODS = BlockTags.createOptional(new ResourceLocation("firstworks", "charcoal_woods"));

    private static final net.minecraft.tags.ITag.INamedTag<Block> SEALANTS = BlockTags.createOptional(new ResourceLocation("firstworks", "charcoal_sealants"));

    static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, MoundData::onIgnite);
        MinecraftForge.EVENT_BUS.addListener(MoundData::tick);
    }

    private static Pos point(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    private static BlockPos block(Pos p) { return new BlockPos(p.x, p.y, p.z); }

    static CharcoalMounds.World view(ServerWorld level) {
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

    static Probe ignite(ServerWorld level, BlockPos pos, Direction face) {
        MoundData data = get(level);
        Probe result = data.mounds.ignite(view(level), point(pos), point(pos.relative(face)), level.getGameTime());
        if (result == Probe.LIT) data.setDirty();
        return result;
    }

    public static void onIgnite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof ServerWorld) || event.getFace() == null) return;
        ItemStack held = event.getItemStack();
        if (held.getItem() != Items.FLINT_AND_STEEL && !"firstworks:fire_starter".equals(WorkshopItems.INSTANCE.id(held))) return;
        PlayerEntity player = event.getPlayer();
        Probe result = ignite((ServerWorld) event.getWorld(), event.getPos(), event.getFace());
        if (result == Probe.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(ActionResultType.SUCCESS);
        if (result == Probe.LIT && !player.isCreative())
            held.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(event.getHand()));
    }

    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof ServerWorld)) return;
        ServerWorld level = (ServerWorld) event.world;
        MoundData data = get(level);
        if (!data.mounds.empty() && data.mounds.tick(view(level), level.getGameTime())) data.setDirty();
        if (!data.mounds.empty() && level.getGameTime() % 10 == 0) MoundInfo.inspect(level, data.mounds);
    }
}
