package com.nstut.firstworks;

import com.nstut.firstworks.CharcoalMounds.Material;
import com.nstut.firstworks.CharcoalMounds.Pos;
import com.nstut.firstworks.CharcoalMounds.Probe;
import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

@Mod.EventBusSubscriber(modid = "firstworks")
public final class MoundData extends WorldSavedData {
    private final CharcoalMounds mounds = new CharcoalMounds();
    private static final String ID = "firstworks_charcoal_mounds";

    public MoundData(String name) { super(name); }

    static MoundData get(WorldServer level) {
        MoundData data = (MoundData) level.getPerWorldStorage().getOrLoadData(MoundData.class, ID);
        if (data == null) {
            data = new MoundData(ID);
            level.getPerWorldStorage().setData(ID, data);
        }
        return data;
    }

    @Override public void readFromNBT(NBTTagCompound tag) { mounds.load(tag.getIntArray("charges")); }

    @Override public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setIntArray("charges", mounds.save());
        return tag;
    }

    private static Pos point(BlockPos p) { return new Pos(p.getX(), p.getY(), p.getZ()); }

    private static BlockPos block(Pos p) { return new BlockPos(p.x, p.y, p.z); }

    static CharcoalMounds.World view(WorldServer level) {
        return new CharcoalMounds.World() {
            public Material read(Pos p) {
                BlockPos pos = block(p);
                if (!level.isBlockLoaded(pos)) return Material.UNLOADED;
                Block b = level.getBlockState(pos).getBlock();
                if (b == Blocks.LOG || b == Blocks.LOG2 || b instanceof BarkHarvest) return Material.LOG;
                if (b == Blocks.DIRT || b == Blocks.GRASS || b == Blocks.CLAY) return Material.SEAL;
                return Material.OTHER;
            }
            public void remove(Pos p) { level.setBlockToAir(block(p)); }
            public void pile(Pos p, int amount) {
                level.setBlockState(block(p), Firstworks.PILE.getDefaultState().withProperty(CharcoalPile.AMOUNT, amount), 3);
            }
        };
    }

    static Probe ignite(WorldServer level, BlockPos pos, EnumFacing face) {
        MoundData data = get(level);
        Probe result = data.mounds.ignite(view(level), point(pos), point(pos.offset(face)), level.getTotalWorldTime());
        if (result == Probe.LIT) data.markDirty();
        return result;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onIgnite(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getWorld() instanceof WorldServer) || event.getFace() == null) return;
        ItemStack held = event.getItemStack();
        if (held.getItem() != Items.FLINT_AND_STEEL && !"firstworks:fire_starter".equals(WorkshopItems.INSTANCE.id(held))) return;
        EntityPlayer player = event.getEntityPlayer();
        Probe result = ignite((WorldServer) event.getWorld(), event.getPos(), event.getFace());
        if (result == Probe.PASS) return;
        event.setCanceled(true);
        event.setCancellationResult(EnumActionResult.SUCCESS);
        if (result == Probe.LIT && !player.isCreative())
            held.damageItem(1, player);
    }

    @SubscribeEvent
    public static void tick(TickEvent.WorldTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.world instanceof WorldServer)) return;
        WorldServer level = (WorldServer) event.world;
        MoundData data = get(level);
        if (!data.mounds.empty() && data.mounds.tick(view(level), level.getTotalWorldTime())) data.markDirty();
    }
}
