package com.nstut.firstworks.content.workshop;

import com.nstut.firstworks.FirstworksConfig;
import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid=Firstworks.MOD_ID)
public final class CoolingEvents {
    private static CoolingProfiles.Selected water() { return CoolingProfiles.select(Fluids.WATER.defaultFluidState()); }

    private static CoolingProfiles.Selected solidCoolant(BlockState state) {
        if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW)) return CoolingProfiles.snow();
        return state.is(BlockTags.ICE) ? CoolingProfiles.ice() : null;
    }

    private static CoolingProfiles.Selected cauldronCoolant(BlockState state) {
        if (state.is(Blocks.WATER_CAULDRON)) return water();
        return state.is(Blocks.POWDER_SNOW_CAULDRON) ? CoolingProfiles.snow() : null;
    }

    private static CoolingProfiles.Selected droppedCoolant(ItemEntity item, Level level, BlockPos pos) {
        var state = level.getBlockState(pos);
        var fluid = state.getFluidState();
        if (!fluid.isEmpty() && item.getY() < pos.getY() + fluid.getHeight(level, pos)) return CoolingProfiles.select(fluid);

        var cauldron = cauldronCoolant(state);
        if (cauldron != null) {
            int fill = state.getValue(LayeredCauldronBlock.LEVEL);
            double surface = pos.getY() + (6 + 3 * fill) / 16.0;
            if (item.getY() <= surface && item.getBoundingBox().maxY > pos.getY() + 0.25
                    && item.getX() > pos.getX() + 0.125 && item.getX() < pos.getX() + 0.875
                    && item.getZ() > pos.getZ() + 0.125 && item.getZ() < pos.getZ() + 0.875) return cauldron;
        }
        if (state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SNOW)
                && item.getY() <= pos.getY() + state.getShape(level, pos).max(Direction.Axis.Y)) return CoolingProfiles.snow();

        // Full-block surfaces lie on the boundary of the block containing the item's feet.
        var support = BlockPos.containing(item.getX(), item.getY() - 1.0E-4, item.getZ());
        var solid = !support.equals(pos) ? solidCoolant(level.getBlockState(support)) : null;
        return solid != null ? solid : CoolingProfiles.air();
    }

    @SubscribeEvent public static void itemTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof ItemEntity item) || item.level().isClientSide
                || (!item.getItem().has(ModDataComponents.HEAT.get()) && TongsItem.held(item.getItem()).isEmpty())) return;
        var pos=item.blockPosition();
        var current = item.getItem();
        var updated = TongsItem.isTongs(current) ? TongsItem.cool(current.copy(), item.level(), pos)
                : CoolingSystem.observe(current.copy(), item.level(), pos, droppedCoolant(item, item.level(), pos));
        // Compare raw components: normal stacking comparisons can erase expired heat
        // on the live stack before SynchedEntityData sees the change.
        if (updated.getItem() != current.getItem() || updated.getCount() != current.getCount()
                || !current.getComponents().equals(updated.getComponents())) {
            item.setItem(updated);
        }
    }
    @SubscribeEvent public static void playerTick(PlayerTickEvent.Post e) {
        var p=e.getEntity();
        if (p.level().isClientSide) return;
        com.nstut.firstworks.WorkDisplay.tick(p);
        boolean burn = p.tickCount % FirstworksConfig.BURN_INTERVAL_TICKS.get() == 0
                && FirstworksConfig.BURN_DAMAGE_MULTIPLIER.get() > 0;
        if (burn || p.tickCount % 20 == 0) observeInventory(p, burn);
    }

    @SubscribeEvent
    public static void arrived(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        // The player may store a workpiece before the next periodic inventory tick.
        Player player = event.getEntity();
        if (!player.level().isClientSide) observeInventory(player, false);
    }

    private static void observeInventory(Player p, boolean burn) {
        double hottest = 0;
        for(int i=0;i<p.getInventory().getContainerSize();i++) {
            var stack=p.getInventory().getItem(i);
            if (TongsItem.isTongs(stack)) {
                p.getInventory().setItem(i, TongsItem.cool(stack, p.level(), p.blockPosition()));
            } else if (stack.has(ModDataComponents.HEAT.get())) {
                stack = CoolingSystem.carried(stack, p.level(), p.blockPosition());
                p.getInventory().setItem(i,stack);
                hottest = Math.max(hottest, ItemHeat.celsius(stack, p.level()));
            }
        }
        if (burn && !p.hasInfiniteMaterials() && HeatProtection.hot(hottest)
                && !wornProtection(p)) {
            double threshold = com.nstut.firstworks.FirstworksConfig.HOT_HANDLING_THRESHOLD.get();
            p.hurt(p.damageSources().hotFloor(), (float)(FirstworksConfig.BURN_DAMAGE_MULTIPLIER.get() * Math.min(8, 1 + Math.max(0, hottest - threshold) / 150)));
        }
    }
    static boolean wornProtection(Player p) {
        for (var stack : p.getArmorSlots())
            if (!TongsItem.isTongs(stack) && stack.is(com.nstut.firstworks.registry.ModTags.HEAT_PROTECTION)) return true;
        return false;
    }
    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST) public static void pickup(ItemEntityPickupEvent.Pre e) {
        if (e.getPlayer().level().isClientSide || e.canPickup() == TriState.FALSE) return;
        var player = e.getPlayer();
        var entity = e.getItemEntity();
        var stack = entity.getItem();
        if (HeatProtection.hot(ItemHeat.celsius(stack, player.level()))) {
            var hand = TongsItem.equipped(player);
            if (hand != null) {
                e.setCanPickup(TriState.FALSE);
                if (entity.hasPickUpDelay() || entity.getTarget() != null && !entity.getTarget().equals(player.getUUID())) return;
                int count = TongsItem.workpieceCount(stack);
                if (count > stack.getCount()) return;
                var payload = CoolingSystem.carried(stack.copyWithCount(count), player.level(), player.blockPosition(), ignored -> count);
                if (TongsItem.capture(player, hand, payload)) {
                    var rest = stack.copy(); rest.shrink(count);
                    if (rest.isEmpty()) entity.discard(); else entity.setItem(rest);
                }
                return;
            }
        }
        if (!HeatProtection.allow(player,stack,InteractionHand.MAIN_HAND)) e.setCanPickup(TriState.FALSE);
    }
    @SubscribeEvent public static void afterPickup(ItemEntityPickupEvent.Post e) {
        var original = e.getOriginalStack();
        if (e.getCurrentStack().getCount() < original.getCount()) {
            var player = e.getPlayer();

            if (!original.has(ModDataComponents.HEAT.get())) return;
            // Post fires after vanilla splits/merges the stack. Only update inventory copies,
            // leaving any uncollected portion of the entity in its actual coolant.
            var inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                var stack = inventory.getItem(i);
                if (ItemStack.isSameItemSameComponents(stack, original)) {
                    inventory.setItem(i, CoolingSystem.carried(stack, player.level(), player.blockPosition()));
                }
            }
        }
    }
    @SubscribeEvent public static void departing(net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent e) {
        if (e.isCanceled() || e.getEntity().level().isClientSide) return;
        var level = e.getEntity().level();
        if (e.getEntity() instanceof Player p) {
            for (int i=0;i<p.getInventory().getContainerSize();i++) {
                var stack=p.getInventory().getItem(i);
                ItemHeat.checkpoint(stack,level);
                TongsItem.checkpoint(stack,level);
            }
        } else if (e.getEntity() instanceof ItemEntity item) {
            ItemHeat.checkpoint(item.getItem(),level);
            TongsItem.checkpoint(item.getItem(),level);
        }
    }
    private static boolean loadedPair(ItemStack a, ItemStack b) {
        return !a.isEmpty() && a.is(b.getItem())
                && (!TongsItem.held(a).isEmpty() || !TongsItem.held(b).isEmpty());
    }

    @SubscribeEvent public static void repair(net.neoforged.neoforge.event.AnvilUpdateEvent event) {
        if (loadedPair(event.getLeft(), event.getRight())) event.setCanceled(true);
    }

    @SubscribeEvent public static void grind(net.neoforged.neoforge.event.GrindstoneEvent.OnPlaceItem event) {
        if (loadedPair(event.getTopItem(), event.getBottomItem())) event.setCanceled(true);
    }

    private CoolingEvents() {}
}
