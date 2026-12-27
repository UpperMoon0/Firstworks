package com.nstut.firstworks;

import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.LevelAccessor;
import com.mojang.serialization.MapCodec;
import com.nstut.firstworks.content.BellowsBlock;
import com.nstut.firstworks.content.workshop.WorkshopBlock;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ItemInteractionResult;
import com.nstut.firstworks.content.workshop.HeatProtection;
import com.nstut.firstworks.content.workshop.ItemHeat;
import com.nstut.firstworks.content.workshop.TongsItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import static com.nstut.firstworks.Foundry.*;

public final class CastingBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    @Override public CastingEntity newBlockEntity(BlockPos pos, BlockState state) { return new CastingEntity(pos, state); }
    static final String[] PARTS = {"crucible", "casting_mold", "casting_channel", "pouring_spout"};
    static boolean isPart(String id) { return java.util.Arrays.asList(PARTS).contains(id); }
    static boolean placing(ItemStack stack) {
        return !stack.isEmpty() && Block.byItem(stack.getItem()) instanceof CastingBlock;
    }

    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 15);
    private static final Direction[] DIR = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.DOWN, Direction.UP};
    private static final BooleanProperty[] LINK = new BooleanProperty[6];
    static {
        for (int j = 0; j < 6; j++) LINK[j] = BooleanProperty.create(DIR[j].getSerializedName());
    }
    final int part;

    public CastingBlock(String id, Properties props) {
        super(props.strength(1).sound(SoundBank.MASONRY).noOcclusion());
        BlockState state = stateDefinition.any();
        part = java.util.Arrays.asList(PARTS).indexOf(id);
        for (BooleanProperty link : LINK) state = state.setValue(link, false);
        registerDefaultState(state.setValue(STAGE, 0));
    }

    private static final MapCodec<CastingBlock> TYPE = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(
            b -> b.group(com.mojang.serialization.Codec.STRING.fieldOf("part")
                    .forGetter((CastingBlock block) -> PARTS[block.part]), propertiesCodec()).apply(b, CastingBlock::new));
    @Override public MapCodec<? extends CastingBlock> codec() { return TYPE; }

    static int links(BlockState state) {
        int result = 0;
        for (int j = 0; j < 5; j++) if (state.getValue(LINK[j])) result |= 1 << j;
        if (kind(state) == SPOUT) result |= (state.getValue(STAGE) % 4) << 5;
        return result;
    }

    static int kind(BlockState s) {
        return s.getBlock() instanceof CastingBlock ? ((CastingBlock) s.getBlock()).part : BLOCKED;
    }

    private BlockState link(BlockState s, Direction side, BlockState other) {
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
            return s.setValue(LINK[j], connected);
        }
        return s;
    }

    // Saved states from before the socket was added have no horizontal crucible links.
    // Check both load orders at chunk edges without loading the neighboring chunk.
    static void refreshSockets(Level level, BlockPos pos, BlockState state) {
        int part = kind(state);
        if (part == SPOUT) {
            pos = pos.relative(DIR[(state.getValue(STAGE) + 2) % 4]);
            if (!level.hasChunkAt(pos)) return;
            state = level.getBlockState(pos);
        }
        if (kind(state) != CRUCIBLE) return;
        CastingBlock block = (CastingBlock) state.getBlock();
        BlockState updated = state;
        for (int j = 0; j < 4; j++) {
            BlockPos neighbor = pos.relative(DIR[j]);
            if (level.hasChunkAt(neighbor)) updated = block.link(updated, DIR[j], level.getBlockState(neighbor));
        }
        if (updated != state) level.setBlock(pos, updated, 2);
    }

    private static int facing(Direction side) {
        for (int j = 0; j < 4; j++) if (side == DIR[j]) return j;
        return 0;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
        builder.add(LINK);
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState();
        if (part == SPOUT) state = state.setValue(STAGE, facing(context.getClickedFace()));
        for (Direction side : DIR)
            state = link(state, side, context.getLevel().getBlockState(context.getClickedPos().relative(side)));
        return state;
    }

    @Override public BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
            LevelAccessor level, BlockPos pos, BlockPos other) {
        return link(state, side, neighbor);
    }

    @Override public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (part == CRUCIBLE) {
            VoxelShape shape = box(1, 0, 1, 15, 14, 15);
            if (state.getValue(LINK[0])) shape = Shapes.or(shape, box(5, 5, 0, 11, 10, 1));
            if (state.getValue(LINK[1])) shape = Shapes.or(shape, box(15, 5, 5, 16, 10, 11));
            if (state.getValue(LINK[2])) shape = Shapes.or(shape, box(5, 5, 15, 11, 10, 16));
            if (state.getValue(LINK[3])) shape = Shapes.or(shape, box(0, 5, 5, 1, 10, 11));
            return shape;
        }
        if (part == MOLD) return box(state.getValue(LINK[3]) ? 0 : 1, 0, state.getValue(LINK[0]) ? 0 : 2,
                state.getValue(LINK[1]) ? 16 : 15, 5, state.getValue(LINK[2]) ? 16 : 14);
        if (part == SPOUT) {
            int facing = state.getValue(STAGE) % 4;
            boolean extended = state.getValue(LINK[facing]);
            int lip = extended ? 0 : 8, floor = extended ? 0 : 5;
            switch (facing) {
                case 0: return box(5, floor, lip, 11, 12, 16);
                case 1: return box(0, floor, 5, 16 - lip, 12, 11);
                case 2: return box(5, floor, 0, 11, 12, 16 - lip);
                default: return box(lip, floor, 5, 16, 12, 11);
            }
        }
        return box(state.getValue(LINK[3]) ? 0 : 4, 0, state.getValue(LINK[0]) ? 0 : 4,
                state.getValue(LINK[1]) ? 16 : 12, 6, state.getValue(LINK[2]) ? 16 : 12);
    }

    @Override public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        new Access(level).tick(pos);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (part == CHANNEL) return InteractionResult.PASS;
        if (!level.isClientSide()) work(level, pos, state, player, InteractionHand.MAIN_HAND);
        return InteractionResult.SUCCESS;
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (part == CHANNEL || placing(stack)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) work(level, pos, state, player, hand);
        return ItemInteractionResult.SUCCESS;
    }

    @Override public List<ItemStack> getDrops(BlockState state, net.minecraft.world.level.storage.loot.LootParams.Builder builder) {
        List<ItemStack> drops = super.getDrops(state, builder);
        Object entity = builder.getOptionalParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY);
        if (entity instanceof CastingEntity) for (ItemStack drop : drops) {
            if (drop.getItem() == asItem()) {
                pack(drop, state.getValue(STAGE), (CastingEntity) entity);
                break;
            }
        }
        return drops;
    }

    private void pack(ItemStack stack, int stage, CastingEntity entity) {
        if (part > MOLD || stage == 0) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putString("Foundry", entity.contents.save());
            tag.putInt("Charge", stage);
        });
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state,
            net.minecraft.world.entity.LivingEntity placer, ItemStack stack) {
        if (part > MOLD || level.isClientSide()) return;
        var tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (tag == null) return;
        int stage = tag.getInt("Charge");
        if (stage < 1 || stage > 15) return;
        Object entity = level.getBlockEntity(pos);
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
        final Level level;
        Access(Level level) { this.level = level; }
        @Override BlockPos step(BlockPos pos, int i) { return pos.relative(DIR[i]); }
        @Override int part(BlockPos pos) {
            return level.hasChunkAt(pos) ? kind(level.getBlockState(pos)) : BLOCKED;
        }
        @Override int value(BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            return kind(state) < 0 ? 0 : state.getValue(STAGE);
        }
        @Override Tank tank(BlockPos pos) {
            Object entity = level.getBlockEntity(pos);
            return entity instanceof CastingEntity ? ((CastingEntity) entity).contents : null;
        }
        @Override void sync(BlockPos pos) {
            Object entity = level.getBlockEntity(pos);
            if (entity instanceof CastingEntity) ((CastingEntity) entity).sync();
        }
        @Override boolean valid(String id, String result) {
            return validFluid(id) && !item(result).isEmpty();
        }
        @Override double temperature(BlockPos pos) {
            Object base = level.getBlockEntity(pos.below());
            if (!(base instanceof WorkshopBlockEntity)) return 20;
            WorkshopBlockEntity station = (WorkshopBlockEntity) base;
            return WorkshopRecipe.CRUCIBLE_FURNACE.equals(station.station()) ? station.getTemperature() : 20;
        }
        @Override boolean powered(BlockPos pos) { return level.hasNeighborSignal(pos); }
        @Override boolean replace(BlockPos pos, int value) {
            BlockState state = level.getBlockState(pos);
            return kind(state) >= 0 && level.setBlock(pos, state.setValue(STAGE, value), 2);
        }
        @Override void schedule(BlockPos pos, int delay) {
            level.scheduleTick(pos, level.getBlockState(pos).getBlock(), delay);
        }
        @Override void sound(BlockPos pos, boolean pour) {
            level.playSound(null, pos, pour ? SoundBank.CAST : SoundBank.FINISH, SoundSource.BLOCKS, .6F, 1F);
        }
    }

    public static boolean validFluid(String id) {
        return !id.isEmpty() && BuiltInRegistries.FLUID.get(ResourceLocation.parse(id)) != net.minecraft.world.level.material.Fluids.EMPTY;
    }

    static ItemStack item(String id) {
        if (id.isEmpty()) return ItemStack.EMPTY;
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
    }

    // A solid charge stores only an item ID. Never strip user data or repair a tool on withdrawal.
    private static boolean plainCharge(ItemStack input, String id) {
        ItemStack a = input.copy();
        ItemStack b = item(id);
        a.remove(com.nstut.firstworks.registry.ModDataComponents.HEAT.get());
        a.remove(com.nstut.firstworks.registry.ModDataComponents.COOLING_TREATMENT.get());
        return ItemStack.isSameItemSameComponents(a, b);
    }

    private static Object fluidLabel(String id) {
        if (!validFluid(id)) return id;
        return new net.neoforged.neoforge.fluids.FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(id)), 1000).getHoverName();
    }

    private static String bucketFluid(ItemStack held) {
        if (held.isEmpty()) return "";
        String id = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
        if (id.endsWith("_bucket") && Foundry.metal(id.substring(0, id.length() - 7)))
            return id.substring(0, id.length() - 7);
        if (!(held.getItem() instanceof net.minecraft.world.item.BucketItem) || held.getItem() == net.minecraft.world.item.Items.BUCKET) return "";
        var stack = net.neoforged.neoforge.fluids.FluidUtil.getFluidContained(held).orElse(null);
        return stack != null && stack.getAmount() == 1000 && stack.getComponentsPatch().isEmpty()
                && stack.getFluid().getBucket() == held.getItem() ? BuiltInRegistries.FLUID.getKey(stack.getFluid()).toString() : "";
    }

    private static void take(Access access, BlockPos pos, Tank tank, int state) {
        int next = Foundry.afterTaking(tank.item, state);
        if (next == 0) tank.item = "";
        access.replace(pos, next);
        access.sync(pos);
    }

    public static void hint(Player player, String key, Object... args) {
        player.displayClientMessage(net.minecraft.network.chat.Component.translatable("hint.firstworks.foundry." + key, args), true);
    }

    private void work(Level level, BlockPos pos, BlockState state, Player player, InteractionHand hand) {
        if (player.isSpectator()) return;
        Access access = new Access(level);
        int n = state.getValue(STAGE);
        if (part == SPOUT) {
            access.replace(pos, n ^ 4);
            hint(player, (n & 4) == 0 || access.powered(pos) ? "open" : "closed");
            level.playSound(null, pos, (n & 4) == 0 ? SoundBank.OPEN : SoundBank.CLOSE, SoundSource.BLOCKS, .6F, 1F);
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
            level.playSound(null, pos, SoundBank.COLLECT, SoundSource.BLOCKS, .6F, 1F);
            return;
        }
        // The crucible consumes main-hand use before vanilla can try loaded offhand tongs.
        if (hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).isEmpty()
                && !TongsItem.held(player.getItemInHand(InteractionHand.OFF_HAND)).isEmpty()) {
            hand = InteractionHand.OFF_HAND;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() == com.nstut.firstworks.registry.ModItems.CLAY_BUCKET.get() && tank.amount > 0 && !tank.frozen && Foundry.hotFluid(tank.fluid)) {
            if (!player.hasInfiniteMaterials()) held.shrink(1);
            level.playSound(null, pos, SoundBank.SHATTER, SoundSource.BLOCKS, .85F, 1F);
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
                if (!player.hasInfiniteMaterials()) {
                    held.shrink(1);
                    give(player, new ItemStack(net.minecraft.world.item.Items.BUCKET));
                }
                hint(player, "fluid", tank.amount, fluidLabel(tank.fluid));
            } else if (bucketId.equals(tank.fluid)) {
                hint(player, "capacity", CAPACITY - tank.amount);
            } else {
                hint(player, "occupied");
            }
            return;
        }
        if (held.getItem() == net.minecraft.world.item.Items.BUCKET && tank.amount >= 1000 && !tank.frozen && validFluid(tank.fluid)) {
            ItemStack filled = Foundry.metal(tank.fluid) ? item(tank.fluid + "_bucket") : new ItemStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(tank.fluid)).getBucket());
            if (!filled.isEmpty() && bucketFluid(filled).equals(tank.fluid)) {
                tank.drain(1000);
                access.replace(pos, tank.level());
                access.sync(pos);
                if (!player.hasInfiniteMaterials()) held.shrink(1);
                give(player, filled);
            }
            return;
        }
        boolean tong = TongsItem.isTongs(held);
        ItemStack input = tong ? TongsItem.held(held) : held;
        String id = input.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(input.getItem()).toString();
        boolean singleOre = !Foundry.oreBillet(id).isEmpty();
        boolean raw = singleOre || id.equals("minecraft:raw_copper") || id.equals("minecraft:copper_ore")
                || id.equals("minecraft:deepslate_copper_ore") || id.equals("firstworks:copper_ore");
        double degrees = access.temperature(pos);
        Recipe melt = Foundry.melting(id);
        if (raw || melt != null) {
            var treatment = input.get(com.nstut.firstworks.registry.ModDataComponents.COOLING_TREATMENT.get());
            if (treatment != null && !treatment.recipe().isEmpty() && !treatment.finished()) {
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
                    TongsItem.release(player, hand, input);
                } else if (!player.hasInfiniteMaterials()) held.shrink(cost);
                if (next >= 3) access.schedule(pos, next < SOLID ? 48 : 20);
                level.playSound(null, pos, SoundBank.STONE, SoundSource.BLOCKS, .6F, .9F);
                n = next;
            }
        } else if (n > 0 && n < LIQUID && (input.isEmpty() || player.isShiftKeyDown())) {
            ItemStack result = item(tank.item);
            if (result.isEmpty()) return;
            if (n < SOLID) result.setCount(Foundry.chargeSize(tank.item));
            if (n >= SOLID) {
                ItemHeat.setTemperature(result, level, Math.max(20, Math.min(Foundry.solidLimit(tank.item), degrees)), 3600);
                var equipped = TongsItem.equipped(player);
                if (equipped != null && HeatProtection.hot(degrees)) {
                    if (TongsItem.capture(player, equipped, result)) take(access, pos, tank, n);
                    return;
                }
                if (!HeatProtection.allow(player, result, hand)) return;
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

    private static void give(Player player, ItemStack stack) {
        // Creative insertion discards overflow when no slots are free.
        if (!(player.hasInfiniteMaterials() && player.getInventory().getFreeSlot() < 0)) player.getInventory().add(stack);
        if (!stack.isEmpty()) player.drop(stack, false);
    }
}
