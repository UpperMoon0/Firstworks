package com.nstut.firstworks;

import net.minecraft.ChatFormatting;
import net.minecraft.world.item.ItemStack;

import snownee.jade.api.*;
import snownee.jade.api.config.IPluginConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

@WailaPlugin
public final class JadePlugin implements IWailaPlugin {
    @Override public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(new MoundProvider(), net.minecraft.world.level.block.Block.class);
        ServerData provider = new ServerData();
        registration.registerBlockDataProvider(provider, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(provider, ManualStationEntity.class);
        registration.registerBlockDataProvider(provider, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(provider, AirPipeEntity.class);
        registration.registerBlockDataProvider(provider, HeatStationEntity.class);
    }

    private static final Identifier STORAGE = Identifier.parse("firstworks:storage_meter");

    @Override public void registerClient(IWailaClientRegistration registration) {
        // Only replace Jade's generic tank if our own reserve meter was actually rendered.
        registration.addTooltipCollectedCallback((box, accessor) -> {
            var tooltip = box.getTooltip();
            var meters = tooltip.get(STORAGE);
            if (meters != null && !meters.isEmpty())
                tooltip.remove(snownee.jade.api.JadeIds.UNIVERSAL_FLUID_STORAGE);
        });
        ResinTooltip resin = new ResinTooltip();
        registration.registerBlockComponent(resin, ResinScar.class);
        registration.registerBlockComponent(resin, ResinTap.class);
        registration.registerBlockComponent(new MoundTooltip(), net.minecraft.world.level.block.Block.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.BARREL_PROGRESS), WorkshopBarrel.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.LOOM_PROGRESS), WeavingLoom.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.CHARCOAL_PILE), CharcoalPile.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.BRICK_MOLD_PROGRESS), ManualStation.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.MORTAR_PROGRESS), ManualStation.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.QUERN_PROGRESS), ManualStation.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.BELLOWS_AIR), TuyereBlock.class);
        registration.registerBlockComponent(new SectionTooltip(JadeSection.BELLOWS_AIR), HeatStation.class);
        SectionTooltip workshop = new SectionTooltip(JadeSection.WORKSHOP_PROGRESS);
        registration.registerBlockComponent(workshop, ManualStation.class);
        registration.registerBlockComponent(workshop, HeatStation.class);
    }

    private static final class ResinTooltip implements IBlockComponentProvider {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:resin"); }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            var state = accessor.getBlockState();
            boolean cup = state.getBlock() instanceof ResinTap;
            int amount = cup ? state.getValue(ResinTap.FILL) : state.getValue(ResinScar.AGE);
            int max = cup ? ResinCycle.CAPACITY : 3;
            if (amount == ResinCycle.DRY) {
                iconRow(tooltip, "firstworks:flint_knife", Component.translatable("hint.firstworks.resin.refresh"));
            } else {
                iconRow(tooltip, "firstworks:resin", Component.literal(cup ? amount + " / " + max : (amount * 100 / max) + "%"));
                if (amount == max || cup && amount > 0) tooltip.append(Component.literal("  ").append(Component.translatable("hint.firstworks.resin.collect")).copy().withStyle(net.minecraft.ChatFormatting.GREEN));
            }
            if (!cup) iconRow(tooltip, "firstworks:resin_tap", Component.translatable("hint.firstworks.resin.mount"));
            else if (accessor.getPlayer().isShiftKeyDown()) tooltip.add(Component.translatable("hint.firstworks.resin.remove"));
        }
    }

    private static final class SectionTooltip implements IBlockComponentProvider {
        private final JadeSection section;
        private final Identifier uid;

        SectionTooltip(JadeSection section) {
            this.section = section;
            this.uid = Identifier.parse("firstworks:" + section.path);
        }

        @Override public Identifier getUid() { return uid; }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            if (accessor.getBlock() instanceof ManualStation manual && section != JadeSection.manual(manual.name())) return;
            if (accessor.getBlock() instanceof HeatStation && section != JadeSection.heat(HeatStation.kind(accessor.getBlockState()))) return;
            appendStation(tooltip, accessor);
        }
    }

    private static final class MoundProvider implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:" + JadeSection.CHARCOAL_MOUND.path); }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            if (!(accessor.getLevel() instanceof net.minecraft.server.level.ServerLevel level)) return;
            CharcoalMounds.Status status = MoundData.get(level).status(accessor.getPosition(), level.getGameTime());
            if (status == null) return;
            StationReadout view = new StationReadout();
            view.mound(status);
            int index = 0;
            for (String[] fields : view.lines) tag.putString("firstworksMound" + index++, String.join("|", fields));
        }
    }

    private static final class MoundTooltip implements IBlockComponentProvider {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:" + JadeSection.CHARCOAL_MOUND.path); }

        @Override public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            appendRows(tooltip, accessor.getServerData(), "firstworksMound");
        }
    }

    private static final class ServerData implements IServerDataProvider<BlockAccessor> {
        @Override public Identifier getUid() { return Identifier.parse("firstworks:station_data"); }

        @Override public void appendServerData(CompoundTag tag, BlockAccessor accessor) {
            collect(tag, accessor.getBlockEntity(), accessor.getPlayer());
        }
    }

    private static void appendStation(ITooltip tooltip, BlockAccessor accessor) {
        if (accessor.getBlock() instanceof HeatStation
                && HeatStation.kind(accessor.getBlockState()) == HeatInventory.Station.STONE_ANVIL) {
            net.minecraft.core.BlockPos pos = accessor.getPosition();
            net.minecraft.world.phys.Vec3 hit = accessor.getHitResult().getLocation();
            String action = accessor.getHitResult().getDirection() == net.minecraft.core.Direction.UP
                    ? HeatInventory.action(accessor.getBlockState().getValue(HeatStation.FACING).toString(),
                            hit.x - pos.getX(), hit.y - pos.getY(), hit.z - pos.getZ()) : "none";
            iconRow(tooltip, "firstworks:stone_hammer", Component.translatable("jade.firstworks.anvil.target",
                    Component.translatable("action.firstworks." + action)).withStyle(ChatFormatting.YELLOW));
        }
        if (accessor.getBlock() instanceof CharcoalPile) {
            addRow(tooltip, new String[]{"jade.firstworks.charcoal_pile.stored",
                    String.valueOf(accessor.getBlockState().getValue(CharcoalPile.AMOUNT))});
            return;
        }
        appendRows(tooltip, accessor.getServerData(), "firstworksLine");
    }

    private static void appendRows(ITooltip tooltip, CompoundTag tag, String prefix) {
        for (int i = 0; i < 32; i++) {
            String row = tag.getStringOr(prefix + i, "");
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.") && !fields[0].startsWith("hint.firstworks.")
                    && !fields[0].equals("heat.firstworks.locked")) continue;
            addRow(tooltip, fields);
        }
    }

    private static void addRow(ITooltip tooltip, String[] fields) {
        Component label = translate(fields);
        float progress = StationReadout.progress(fields);
        if (progress < 0) {
            iconRow(tooltip, StationReadout.icon(fields), label);
            return;
        }
        var bar = new snownee.jade.api.view.ProgressView(snownee.jade.api.view.ProgressView.Part.of(progress),
                label, snownee.jade.api.ui.JadeUI.progressStyle(), snownee.jade.api.ui.BoxStyle.transparent());
        var meter = snownee.jade.api.ui.JadeUI.progress(bar);
        if (StationReadout.storageMeter(fields[0])) meter.tag(STORAGE);
        tooltip.add(meter);
    }

    private static void iconRow(ITooltip tooltip, String id, Component label) {
        var icon = id.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : WorkshopItems.INSTANCE.create(id);
        if (icon.isEmpty()) {
            tooltip.add(label);
            return;
        }
        tooltip.add(snownee.jade.api.ui.JadeUI.smallItem(icon));
        tooltip.append(snownee.jade.api.ui.JadeUI.spacer(3, 0));
        tooltip.append(label);
    }

    static Component translate(String[] fields) {
        if ("jade.firstworks.anvil.sequence".equals(fields[0])) {
            net.minecraft.network.chat.MutableComponent row = Component.literal("");
            for (int i = 1; i < fields.length; i++) {
                if (fields[i].isEmpty()) continue;
                if (i > 1) row.append(Component.literal(" > ").withStyle(ChatFormatting.DARK_GRAY));
                net.minecraft.network.chat.MutableComponent name = Component.translatable("action.firstworks." + fields[i].substring(1));
                char status = fields[i].charAt(0);
                if (status == '=') row.append(Component.literal("[").append(name).append("]")
                        .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                else row.append(name.withStyle(status == '+' ? ChatFormatting.GREEN : ChatFormatting.GRAY));
            }
            return row;
        }
        Object[] args = StationReadout.arguments(fields, id -> {
            net.minecraft.world.item.ItemStack stack = WorkshopItems.INSTANCE.create(id);
            return stack.isEmpty() ? null : stack.getHoverName();
        }, id -> {
            net.minecraft.world.level.material.Fluid fluid = BarrelFluids.resolve(id);
            return fluid == null ? null : new net.neoforged.neoforge.fluids.FluidStack(fluid, 1000).getHoverName();
        });
        for (int i = 0; i < args.length; i++) {
            String value = fields[i + 1];
            if (value.startsWith("action.firstworks.") || value.startsWith("heat.firstworks.status.")
                    || value.equals("jade.firstworks.barrel.empty"))
                args[i] = Component.translatable(value);
        }
        return Component.translatable(fields[0], args);
    }

    static void collect(CompoundTag tag, BlockEntity entity) {
        collect(tag, entity, null);
    }

    private static void collect(CompoundTag tag, BlockEntity entity, net.minecraft.world.entity.player.Player player) {
        if (entity == null || entity.getLevel() == null) return;
        StationReadout view = new StationReadout();
        if (entity instanceof WorkshopBarrelEntity && entity.getBlockState().getBlock() instanceof WorkshopBarrel)
            view.barrel(((WorkshopBarrelEntity) entity).slots, entity.getBlockState().getValue(WorkshopBarrel.SEALED));
        else if (entity instanceof WeavingLoomEntity)
            view.loom(((WeavingLoomEntity) entity).slots);
        else if (entity instanceof ManualStationEntity && entity.getBlockState().getBlock() instanceof ManualStation) {
            ManualInventory<ItemStack> slots = ((ManualStationEntity) entity).slots;
            String name = ((ManualStation) entity.getBlockState().getBlock()).name();
            long now = entity.getLevel().getGameTime();
            if ("pottery_wheel".equals(name)) {
                ItemStack visible = slots.output.isEmpty() ? slots.input : slots.output;
                boolean protectedPlayer = player != null && (player.hasInfiniteMaterials() || HotItems.protectedByEquipment(player));
                view.pottery(slots, protectedPlayer, Treatments.locked(visible),
                        HotItems.hasHeat(visible) || ProcessRecipe.capacity(entity.getLevel(), visible) > 0,
                        ProcessRecipe.previewForge(entity.getLevel(), visible), stack -> HotItems.heat(stack, now));
            }
            view.manual(slots, name, now);
        }
        else if (entity instanceof AirPipeEntity)
            view.network(TuyereBlock.network(entity.getLevel(), entity.getBlockPos()), null, false);
        else if (entity instanceof HeatStationEntity && entity.getBlockState().getBlock() instanceof HeatStation) {
            HeatInventory.Station kind = HeatStation.kind(entity.getBlockState());
            if (kind != null) {
                HeatInventory<ItemStack> slots = ((HeatStationEntity) entity).slots;
                ItemStack visible = slots.output.isEmpty() ? slots.input : slots.output;
                boolean protectedPlayer = player != null && (player.hasInfiniteMaterials() || HotItems.protectedByEquipment(player));
                int choices = kind == HeatInventory.Station.STONE_ANVIL
                        ? ProcessRecipe.anvilChoices(entity.getLevel(), slots) : 0;
                view.heat(slots, kind, entity.getLevel().getGameTime(), protectedPlayer,
                        Treatments.locked(visible), HotItems.hasHeat(visible), choices);
            } else {
                net.minecraft.core.BlockPos target = entity.getBlockPos().relative(entity.getBlockState().getValue(HeatStation.FACING));
                view.network(TuyereBlock.network(entity.getLevel(), target), ((HeatStationEntity) entity).slots.air,
                        AirPort.external(entity.getLevel(), target, entity.getBlockState().getValue(HeatStation.FACING).getOpposite()));
            }
        }
        int index = 0;
        for (String[] fields : view.lines) tag.putString("firstworksLine" + index++, String.join("|", fields));
    }
}
