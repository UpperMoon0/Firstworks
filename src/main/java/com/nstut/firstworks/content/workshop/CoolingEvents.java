package com.nstut.firstworks.content.workshop;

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
        if (!(e.getEntity() instanceof ItemEntity item) || item.level().isClientSide || !item.getItem().has(ModDataComponents.HEAT.get())) return;
        var pos=item.blockPosition();
        var current = item.getItem();
        var updated = CoolingSystem.observe(current.copy(), item.level(), pos, droppedCoolant(item, item.level(), pos));
        // Compare raw components: normal stacking comparisons can erase expired heat
        // on the live stack before SynchedEntityData sees the change.
        if (updated.getItem() != current.getItem() || updated.getCount() != current.getCount()
                || !current.getComponents().equals(updated.getComponents())) {
            item.setItem(updated);
        }
    }
    @SubscribeEvent public static void playerTick(PlayerTickEvent.Post e) {
        var p=e.getEntity();
        if (!p.level().isClientSide && p.tickCount % 20 == 0) observeInventory(p);
    }

    @SubscribeEvent
    public static void arrived(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        // The player may store a workpiece before the next periodic inventory tick.
        Player player = event.getEntity();
        if (!player.level().isClientSide) observeInventory(player);
    }

    private static void observeInventory(Player p) {
        for(int i=0;i<p.getInventory().getContainerSize();i++) {
            var stack=p.getInventory().getItem(i);
            if (stack.has(ModDataComponents.HEAT.get())) p.getInventory().setItem(i,CoolingSystem.carried(stack, p.level(), p.blockPosition()));
        }
    }
    @SubscribeEvent public static void pickup(ItemEntityPickupEvent.Pre e) {
        if (e.getPlayer().level().isClientSide) return;
        if (!HeatProtection.allow(e.getPlayer(),e.getItemEntity().getItem(),InteractionHand.MAIN_HAND)) e.setCanPickup(TriState.FALSE);
    }
    @SubscribeEvent public static void afterPickup(ItemEntityPickupEvent.Post e) {
        var original = e.getOriginalStack();
        if (e.getCurrentStack().getCount() < original.getCount()) {
            var player = e.getPlayer();
            HeatProtection.wearTongs(player, original, InteractionHand.MAIN_HAND);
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
            for (int i=0;i<p.getInventory().getContainerSize();i++) ItemHeat.checkpoint(p.getInventory().getItem(i),level);
        } else if (e.getEntity() instanceof ItemEntity item) ItemHeat.checkpoint(item.getItem(),level);
    }
    private CoolingEvents() {}
}
