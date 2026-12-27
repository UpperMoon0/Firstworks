package com.nstut.firstworks;

import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.block.properties.PropertyInteger;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import static com.nstut.firstworks.Foundry.*;

public final class CastingBlock extends net.minecraft.block.BlockContainer {
    @Override public CastingEntity createNewTileEntity(World level, int meta) { return new CastingEntity(); }
    @Override public net.minecraft.util.EnumBlockRenderType getRenderType(IBlockState state) { return net.minecraft.util.EnumBlockRenderType.MODEL; }
    static final String[] PARTS = {"crucible", "casting_mold", "casting_channel", "pouring_spout"};
    static boolean isPart(String id) { return java.util.Arrays.asList(PARTS).contains(id); }
    static boolean placing(ItemStack stack) {
        return !stack.isEmpty() && Block.getBlockFromItem(stack.getItem()) instanceof CastingBlock;
    }

    public static final PropertyInteger STAGE = PropertyInteger.create("stage", 0, 15);
    private static final EnumFacing[] DIR = {EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.DOWN, EnumFacing.UP};
    private static final PropertyBool[] LINK = new PropertyBool[6];
    static {
        for (int j = 0; j < 6; j++) LINK[j] = PropertyBool.create(DIR[j].getName());
    }
    final int part;

    public CastingBlock(String id) {
        super(Material.ROCK);
        setSoundType(SoundBank.MASONRY);
        setHardness(1);
        setRegistryName("firstworks", id);
        setTranslationKey("firstworks." + id);
        IBlockState state = blockState.getBaseState();
        part = java.util.Arrays.asList(PARTS).indexOf(id);
        for (PropertyBool link : LINK) state = state.withProperty(link, false);
        setDefaultState(state.withProperty(STAGE, 0));
    }

    static int links(IBlockState state) {
        int result = 0;
        for (int j = 0; j < 5; j++) if (state.getValue(LINK[j])) result |= 1 << j;
        if (kind(state) == SPOUT) result |= (state.getValue(STAGE) % 4) << 5;
        return result;
    }

    static int kind(IBlockState s) {
        return s.getBlock() instanceof CastingBlock ? ((CastingBlock) s.getBlock()).part : BLOCKED;
    }

    private IBlockState link(IBlockState s, EnumFacing side, IBlockState other) {
        int next = kind(other);
        for (int j = 0; j < DIR.length; j++) if (DIR[j] == side) {
            boolean connected;
            if (part == SPOUT) {
                connected = j == s.getValue(STAGE) % 4 && (next == CHANNEL || next == MOLD);
            } else if (part == CRUCIBLE) {
                connected = j < 4 && next == SPOUT && other.getValue(STAGE) % 4 == j;
            } else if (part == MOLD || part == CHANNEL) {
                boolean inlet = next == SPOUT && j < 4 && other.getValue(STAGE) % 4 == (j + 2) % 4;
                connected = j < 4 ? inlet || next == CHANNEL || (part == CHANNEL && next == MOLD)
                        : j == 4 ? part == CHANNEL && (next == CHANNEL || next == MOLD)
                        : next == CHANNEL || next == SPOUT;
            } else return s;
            return s.withProperty(LINK[j], connected);
        }
        return s;
    }

    private static int facing(EnumFacing side) {
        for (int j = 0; j < 4; j++) if (side == DIR[j]) return j;
        return 0;
    }

    @Override protected BlockStateContainer createBlockState() {
        net.minecraft.block.properties.IProperty<?>[] props = new net.minecraft.block.properties.IProperty<?>[7];
        System.arraycopy(LINK, 0, props, 0, 6);
        props[6] = STAGE;
        return new BlockStateContainer(this, props);
    }
    @Override public int getMetaFromState(IBlockState state) { return state.getValue(STAGE); }
    @Override public IBlockState getStateFromMeta(int meta) { return getDefaultState().withProperty(STAGE, meta & 15); }
    @Override public boolean isOpaqueCube(IBlockState state) { return false; }
    @Override public boolean isFullCube(IBlockState state) { return false; }
    @Override public IBlockState getActualState(IBlockState state, IBlockAccess level, BlockPos pos) {
        for (EnumFacing side : DIR) state = link(state, side, level.getBlockState(pos.offset(side)));
        return state;
    }
    @Override public IBlockState getStateForPlacement(World level, BlockPos pos, EnumFacing side,
            float x, float y, float z, int meta, net.minecraft.entity.EntityLivingBase player, EnumHand hand) {
        return getStateFromMeta(part == SPOUT ? facing(side) : 0);
    }
    @Override public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess level, BlockPos pos) {
        return new AxisAlignedBB(0, 0, 0, 1, part == CRUCIBLE ? .875 : part == SPOUT ? .75 : .375, 1);
    }
    @Override public boolean removedByPlayer(IBlockState state, World level, BlockPos pos,
            EntityPlayer player, boolean harvest) {
        return harvest || super.removedByPlayer(state, level, pos, player, false);
    }

    @Override public void harvestBlock(World level, EntityPlayer player, BlockPos pos, IBlockState state,
            net.minecraft.tileentity.TileEntity entity, ItemStack tool) {
        super.harvestBlock(level, player, pos, state, entity, tool);
        level.setBlockToAir(pos);
    }

    @Override public void getDrops(net.minecraft.util.NonNullList<ItemStack> drops, IBlockAccess level,
            BlockPos pos, IBlockState state, int fortune) {
        ItemStack stack = new ItemStack(this);
        Object entity = level.getTileEntity(pos);
        if (entity instanceof CastingEntity) pack(stack, state.getValue(STAGE), (CastingEntity) entity);
        drops.add(stack);
    }

    @Override public void updateTick(World level, BlockPos pos, IBlockState state, java.util.Random random) {
        new Access(level).tick(pos);
    }
    @Override public boolean onBlockActivated(World level, BlockPos pos, IBlockState state, EntityPlayer player,
            EnumHand hand, EnumFacing face, float x, float y, float z) {
        if (part == CHANNEL || placing(player.getHeldItem(hand))) return false;
        if (!level.isRemote) work(level, pos, state, player, hand);
        return true;
    }


    private void pack(ItemStack stack, int stage, CastingEntity entity) {
        if (part > MOLD || stage == 0) return;
        net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
        tag.setString("Foundry", entity.contents.save());
        tag.setInteger("Charge", stage);
        stack.setTagCompound(tag);
    }

    @Override public void onBlockPlacedBy(World level, BlockPos pos, IBlockState state,
            net.minecraft.entity.EntityLivingBase placer, ItemStack stack) {
        if (part > MOLD || level.isRemote) return;
        net.minecraft.nbt.NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) return;
        int stage = tag.getInteger("Charge");
        if (stage < 1 || stage > 15) return;
        Object entity = level.getTileEntity(pos);
        if (!(entity instanceof CastingEntity)) return;
        Tank contents = Tank.read(tag.getString("Foundry"));
        if (contents.item.isEmpty() && contents.amount == 0) return;
        ((CastingEntity) entity).contents = contents;
        Access access = new Access(level);
        access.replace(pos, stage);
        access.sync(pos);
        access.schedule(pos, 20);
    }

    private static final class Access extends Foundry.World<BlockPos> {
        final net.minecraft.world.World level;
        Access(net.minecraft.world.World level) { this.level = level; }
        @Override BlockPos step(BlockPos pos, int i) { return pos.offset(DIR[i]); }
        @Override int part(BlockPos pos) {
            return level.isBlockLoaded(pos) ? kind(level.getBlockState(pos)) : BLOCKED;
        }
        @Override int value(BlockPos pos) {
            IBlockState state = level.getBlockState(pos);
            return kind(state) < 0 ? 0 : state.getValue(STAGE);
        }
        @Override Tank tank(BlockPos pos) {
            Object entity = level.getTileEntity(pos);
            return entity instanceof CastingEntity ? ((CastingEntity) entity).contents : null;
        }
        @Override void sync(BlockPos pos) {
            Object entity = level.getTileEntity(pos);
            if (entity instanceof CastingEntity) ((CastingEntity) entity).sync();
        }
        @Override boolean valid(String id, String result) {
            return validFluid(id) && !item(result).isEmpty();
        }
        @Override double temperature(BlockPos pos) {
            Object base = level.getTileEntity(pos.down());
            if (!(base instanceof HeatStationEntity)
                    || HeatStation.kind(level.getBlockState(pos.down())) != HeatInventory.Station.CRUCIBLE_FURNACE) return 20;
            return ((HeatStationEntity) base).slots.temperature;
        }
        @Override boolean powered(BlockPos pos) { return level.isBlockPowered(pos); }
        @Override boolean replace(BlockPos pos, int value) {
            IBlockState state = level.getBlockState(pos);
            return kind(state) >= 0 && level.setBlockState(pos, state.withProperty(STAGE, value), 2);
        }
        @Override void schedule(BlockPos pos, int delay) {
            level.scheduleUpdate(pos, level.getBlockState(pos).getBlock(), delay);
        }
        @Override void sound(BlockPos pos, boolean pour) {
            level.playSound(null, pos, pour ? SoundBank.CAST : SoundBank.FINISH, SoundCategory.BLOCKS, .6F, 1F);
        }
    }

    public static boolean validFluid(String id) {
        return !id.isEmpty() && BarrelFluids.resolve(id) != null;
    }

    static ItemStack item(String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        if (id.equals("minecraft:copper_ingot")) id = HeatData.INGOT;
        return WorkshopItems.INSTANCE.create(id);
    }

    // A solid charge stores only an item ID. Never strip user data or repair a tool on withdrawal.
    private static boolean plainCharge(ItemStack input, String id) {
        ItemStack a = input.copy();
        ItemStack b = item(id);
        if (HotItems.hasHeat(a)) HotItems.clear(a);
        return ItemStack.areItemsEqual(a, b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    private static Object fluidLabel(String id) {
        if (!validFluid(id)) return id;
        return new net.minecraftforge.fluids.FluidStack(BarrelFluids.resolve(id), 1000).getLocalizedName();
    }

    private static String bucketFluid(ItemStack held) {
        if (held.isEmpty()) return "";
        String id = WorkshopItems.INSTANCE.id(held);
        if (id.endsWith("_bucket") && Foundry.metal(id.substring(0, id.length() - 7)))
            return id.substring(0, id.length() - 7);
        if (!(held.getItem() instanceof net.minecraft.item.ItemBucket) || held.getItem() == net.minecraft.init.Items.BUCKET) return "";
        net.minecraftforge.fluids.FluidStack stack = net.minecraftforge.fluids.FluidUtil.getFluidContained(held);
        return stack != null && stack.amount == 1000 && stack.tag == null ? BarrelFluids.id(stack.getFluid()) : "";
    }

    private static void take(Access access, BlockPos pos, Tank tank, int state) {
        int next = Foundry.afterTaking(tank.item, state);
        if (next == 0) tank.item = "";
        access.replace(pos, next);
        access.sync(pos);
    }

    public static void hint(EntityPlayer player, String key, Object... args) {
        HeatStationEntity.feedback(player, new net.minecraft.util.text.TextComponentTranslation("hint.firstworks.foundry." + key, args));
    }

    private void work(World level, BlockPos pos, IBlockState state, EntityPlayer player, EnumHand hand) {
        if (player.isSpectator()) return;
        Access access = new Access(level);
        int n = state.getValue(STAGE);
        if (part == SPOUT) {
            access.replace(pos, n ^ 4);
            hint(player, (n & 4) == 0 || access.powered(pos) ? "open" : "closed");
            level.playSound(null, pos, (n & 4) == 0 ? SoundBank.OPEN : SoundBank.CLOSE, SoundCategory.BLOCKS, .6F, 1F);
            return;
        }
        Tank tank = access.tank(pos);
        if (tank == null) return;
        if (part == MOLD) {
            if (n != READY) { hint(player, n > 0 ? "cooling" : "mold"); return; }
            ItemStack ingot = item(tank.item);
            if (ingot.isEmpty() || !access.replace(pos, 0)) return;
            tank.item = "";
            if (tank.amount > 0) tank.drain(tank.amount);
            access.sync(pos);
            give(player, ingot);
            level.playSound(null, pos, SoundBank.COLLECT, SoundCategory.BLOCKS, .6F, 1F);
            return;
        }
        // The crucible consumes main-hand use before vanilla can try loaded offhand tongs.
        if (hand == EnumHand.MAIN_HAND && player.getHeldItem(hand).isEmpty()
                && !HotItems.payload(player.getHeldItem(EnumHand.OFF_HAND)).isEmpty()) {
            hand = EnumHand.OFF_HAND;
        }
        ItemStack held = player.getHeldItem(hand);
        if (held.getItem() == Firstworks.CLAY_BUCKET && tank.amount > 0 && !tank.frozen && Foundry.hotFluid(tank.fluid)) {
            if (!player.isCreative()) held.shrink(1);
            level.playSound(null, pos, SoundBank.SHATTER, SoundCategory.BLOCKS, .85F, 1F);
            hint(player, "shattered");
            return;
        }
        String bucketId = bucketFluid(held);
        if (!bucketId.isEmpty()) {
            if ((n == 0 || n >= LIQUID) && tank.accept(bucketId, 1000) == 1000) {
                tank.fill(bucketId, 1000);
                access.replace(pos, tank.level());
                access.schedule(pos, 20);
                access.sync(pos);
                if (!player.isCreative()) {
                    held.shrink(1);
                    give(player, new ItemStack(net.minecraft.init.Items.BUCKET));
                }
                hint(player, "fluid", tank.amount, fluidLabel(tank.fluid));
            } else if (bucketId.equals(tank.fluid)) {
                hint(player, "capacity", CAPACITY - tank.amount);
            } else {
                hint(player, "occupied");
            }
            return;
        }
        if (held.getItem() == net.minecraft.init.Items.BUCKET && tank.amount >= 1000 && !tank.frozen && validFluid(tank.fluid)) {
            ItemStack filled = Foundry.metal(tank.fluid) ? item(tank.fluid + "_bucket") : net.minecraftforge.fluids.FluidUtil.getFilledBucket(new net.minecraftforge.fluids.FluidStack(BarrelFluids.resolve(tank.fluid), 1000));
            if (!filled.isEmpty() && bucketFluid(filled).equals(tank.fluid)) {
                tank.drain(1000);
                access.replace(pos, tank.level());
                access.sync(pos);
                if (!player.isCreative()) held.shrink(1);
                give(player, filled);
            }
            return;
        }
        boolean tong = HotItems.tongs(held);
        ItemStack input = tong ? HotItems.payload(held) : held;
        String id = input.isEmpty() ? "" : WorkshopItems.INSTANCE.id(input);
        boolean singleOre = !Foundry.oreBillet(id).isEmpty();
        boolean raw = singleOre || id.equals(HeatData.RAW) || id.equals("minecraft:copper_ore")
                || id.equals("minecraft:deepslate_copper_ore") || id.equals("firstworks:copper_ore");
        double degrees = access.temperature(pos);
        Recipe melt = Foundry.melting(id);
        if (raw || melt != null) {
            if (Treatments.keepForMerge(input, true)) {
                hint(player, "treatment");
                return;
            }
            if (!plainCharge(input, id)) {
                hint(player, "modified");
                return;
            }
            boolean remelt = n >= LIQUID && tank.canRemelt(melt, degrees);
            if (n != 0 && !remelt && !tank.item.equals(id)) { hint(player, "occupied"); return; }
            if (melt != null && (!access.valid(melt.fluid, melt.result)
                    || !remelt && (units(n) + 1) * melt.amount > CAPACITY)) {
                hint(player, "occupied");
                return;
            }
            int cost = Foundry.chargeSize(id);
            if (input.getCount() < cost) {
                hint(player, "batch", cost);
                return;
            }
            int next = singleOre && n == 0 ? 3 : Foundry.add(n, raw);
            if (remelt || next != n && access.replace(pos, next)) {
                if (remelt) {
                    tank.fill(melt.fluid, melt.amount);
                    next = tank.level();
                    access.replace(pos, next);
                } else tank.item = id;
                access.sync(pos);
                if (tong) {
                    input.shrink(cost);
                    HotItems.discharge(player, held, input);
                } else if (!player.isCreative()) held.shrink(cost);
                if (next >= 3) access.schedule(pos, next < SOLID ? 48 : 20);
                level.playSound(null, pos, SoundBank.STONE, SoundCategory.BLOCKS, .6F, .9F);
                n = next;
            }
        } else if (n > 0 && n < LIQUID && (input.isEmpty() || player.isSneaking())) {
            ItemStack result = item(tank.item);
            if (result.isEmpty()) return;
            if (n < SOLID) result.setCount(Foundry.chargeSize(tank.item));
            if (n >= SOLID) {
                HotItems.heat(result, Math.max(20, Math.min(Foundry.solidLimit(tank.item), degrees)), level.getTotalWorldTime(), 1100, 3600);
                if (!HotItems.equipped(player).isEmpty() && HotItems.hotForTongs(player, result)) {
                    if (HotItems.capture(player, result) == 1) take(access, pos, tank, n);
                    return;
                }
                if (HotItems.hazardous(player, result) && PortSettings.active.requireTongsForPickup
                        && !HotItems.protectedByEquipment(player)) { hint(player, "hot"); return; }
            }
            take(access, pos, tank, n);
            give(player, result);
            return;
        }
        if (n >= LIQUID) hint(player, tank.frozen ? "frozen" : "liquid", tank.amount, fluidLabel(tank.fluid), (int) degrees);
        else if (n >= SOLID) hint(player, "billet", units(n), (int) degrees);
        else if (!Foundry.oreBillet(tank.item).isEmpty()) hint(player, "ore", (int) degrees, Foundry.smeltTemperature(tank.item));
        else hint(player, "charge", units(n), (int) degrees);
    }

    private static void give(EntityPlayer player, ItemStack stack) {
        // Creative insertion discards overflow when no slots are free.
        if (!(player.isCreative() && player.inventory.getFirstEmptyStack() < 0)) player.inventory.addItemStackToInventory(stack);
        if (!stack.isEmpty()) player.dropItem(stack, false);
    }
}
