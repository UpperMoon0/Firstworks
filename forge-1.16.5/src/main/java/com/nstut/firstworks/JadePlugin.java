package com.nstut.firstworks;

import net.minecraft.util.text.TextFormatting;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.item.ItemStack;

import mcp.mobius.waila.api.*;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.world.World;

@WailaPlugin("firstworks")
public final class JadePlugin implements IWailaPlugin, IComponentProvider, IServerDataProvider<TileEntity> {
    private static final java.util.EnumMap<JadeSection, net.minecraft.util.ResourceLocation> OPTIONS =
            new java.util.EnumMap<>(JadeSection.class);

    private static final net.minecraft.util.ResourceLocation RESIN =
            new net.minecraft.util.ResourceLocation("firstworks", "resin");

    @Override public void register(IRegistrar registration) {
        registration.addConfig(RESIN, true);
        for (JadeSection section : JadeSection.values()) {
            net.minecraft.util.ResourceLocation key = new net.minecraft.util.ResourceLocation("firstworks", section.path);
            OPTIONS.put(section, key);
            registration.addConfig(key, true);
        }
        registration.registerBlockDataProvider(this, WorkshopBarrelEntity.class);
        registration.registerBlockDataProvider(this, ManualStationEntity.class);
        registration.registerBlockDataProvider(this, WeavingLoomEntity.class);
        registration.registerBlockDataProvider(this, AirPipeEntity.class);
        registration.registerBlockDataProvider(this, HeatStationEntity.class);
        registration.registerComponentProvider(this, TooltipPosition.BODY, net.minecraft.block.Block.class);
    }

    @Override public void appendServerData(CompoundNBT tag, ServerPlayerEntity player, World level, TileEntity entity) {
        collect(tag, entity, player);
    }

    @Override public void appendBody(java.util.List<ITextComponent> tooltip, IDataAccessor accessor, IPluginConfig config) {
        if (config.get(RESIN, true) && (accessor.getBlock() instanceof ResinTap || accessor.getBlock() instanceof ResinScar)) {
            boolean cup = accessor.getBlock() instanceof ResinTap;
            int n = accessor.getBlockState().getValue(cup ? ResinTap.FILL : ResinScar.AGE);
            if (n == ResinCycle.DRY) tooltip.add(new TranslationTextComponent("hint.firstworks.resin.refresh"));
            else {
                tooltip.add(new StringTextComponent(cup ? n + " / " + ResinCycle.CAPACITY : n * 100 / 3 + "%").withStyle(TextFormatting.GOLD));
                if (cup ? n > 0 : n == 3) tooltip.add(new TranslationTextComponent("hint.firstworks.resin.collect"));
            }
            if (!cup) tooltip.add(new TranslationTextComponent("hint.firstworks.resin.mount"));
            else if (accessor.getPlayer().isShiftKeyDown()) tooltip.add(new TranslationTextComponent("hint.firstworks.resin.remove"));
            return;
        }
        StationReadout mound = config.get(OPTIONS.get(JadeSection.CHARCOAL_MOUND), true)
                ? MoundInfo.current(accessor.getWorld(), accessor.getPosition()) : null;
        if (mound != null) {
            for (String[] fields : mound.lines) {
                addRow(tooltip, fields);
            }
        }
        JadeSection section;
        if (accessor.getBlock() instanceof ManualStation)
            section = JadeSection.manual(((ManualStation) accessor.getBlock()).name());
        else if (accessor.getBlock() instanceof HeatStation)
            section = JadeSection.heat(HeatStation.kind(accessor.getBlockState()));
        else if (accessor.getBlock() instanceof TuyereBlock) section = JadeSection.BELLOWS_AIR;
        else if (accessor.getBlock() instanceof WorkshopBarrel) section = JadeSection.BARREL_PROGRESS;
        else if (accessor.getBlock() instanceof WeavingLoom) section = JadeSection.LOOM_PROGRESS;
        else if (accessor.getBlock() instanceof CharcoalPile) section = JadeSection.CHARCOAL_PILE;
        else return;
        if (!config.get(OPTIONS.get(section), true)) return;
        if (accessor.getBlock() instanceof HeatStation
                && HeatStation.kind(accessor.getBlockState()) == HeatInventory.Station.STONE_ANVIL) {
            net.minecraft.util.math.BlockPos pos = accessor.getPosition();
            net.minecraft.util.math.vector.Vector3d hit = accessor.getHitResult().getLocation();
            String action = accessor.getSide() == net.minecraft.util.Direction.UP
                    ? HeatInventory.action(accessor.getBlockState().getValue(HeatStation.FACING).toString(),
                            hit.x - pos.getX(), hit.y - pos.getY(), hit.z - pos.getZ()) : "none";
            iconRow(tooltip, "firstworks:stone_hammer", new TranslationTextComponent("jade.firstworks.anvil.target",
                    new TranslationTextComponent("action.firstworks." + action)).withStyle(TextFormatting.YELLOW));
        }
        if (accessor.getBlock() instanceof CharcoalPile) {
            addRow(tooltip, new String[]{"jade.firstworks.charcoal_pile.stored",
                    String.valueOf(accessor.getBlockState().getValue(CharcoalPile.AMOUNT))});
            return;
        }
        CompoundNBT tag = accessor.getServerData();
        for (int i = 0; i < 32; i++) {
            String row = tag.getString("firstworksLine" + i);
            if (row.isEmpty()) break;
            String[] fields = row.split("\\|", -1);
            if (!fields[0].startsWith("jade.firstworks.") && !fields[0].startsWith("hint.firstworks.")
                    && !fields[0].equals("heat.firstworks.locked")) continue;
            addRow(tooltip, fields);
        }
    }

    private static void addRow(java.util.List<ITextComponent> tooltip, String[] fields) {
        ITextComponent label = translate(fields);
        float progress = StationReadout.progress(fields);
        if (progress < 0) {
            iconRow(tooltip, StationReadout.icon(fields), label);
            return;
        }
        int filled = Math.round(progress * 10);
        ITextComponent bar = new StringTextComponent("||||||||||".substring(0, filled)).withStyle(
                fields[0].endsWith(".temperature") ? TextFormatting.GOLD : TextFormatting.AQUA)
                .append(new StringTextComponent("||||||||||".substring(filled)).withStyle(TextFormatting.DARK_GRAY));
        tooltip.add(new StringTextComponent("").append(bar).append(" ").append(label));
    }

    private static void iconRow(java.util.List<ITextComponent> tooltip, String id, ITextComponent label) {
        net.minecraft.item.ItemStack icon = id.isEmpty() ? net.minecraft.item.ItemStack.EMPTY : WorkshopItems.INSTANCE.create(id);
        if (icon.isEmpty()) tooltip.add(label);
        else tooltip.add(snownee.jade.Renderables.of(snownee.jade.Renderables.item(icon, 0.65f, 0),
                snownee.jade.Renderables.spacer(3, 0), label));
    }

    static ITextComponent translate(String[] fields) {
        if ("jade.firstworks.anvil.sequence".equals(fields[0])) {
            net.minecraft.util.text.IFormattableTextComponent row = new StringTextComponent("");
            for (int i = 1; i < fields.length; i++) {
                if (fields[i].isEmpty()) continue;
                if (i > 1) row.append(new StringTextComponent(" > ").withStyle(TextFormatting.DARK_GRAY));
                net.minecraft.util.text.IFormattableTextComponent name = new TranslationTextComponent("action.firstworks." + fields[i].substring(1));
                char status = fields[i].charAt(0);
                if (status == '=') row.append(new StringTextComponent("[").append(name).append("]")
                        .withStyle(TextFormatting.GOLD, TextFormatting.BOLD));
                else row.append(name.withStyle(status == '+' ? TextFormatting.GREEN : TextFormatting.GRAY));
            }
            return row;
        }
        Object[] args = StationReadout.arguments(fields, id -> {
            net.minecraft.item.ItemStack stack = WorkshopItems.INSTANCE.create(id);
            return stack.isEmpty() ? null : stack.getHoverName();
        }, id -> {
            net.minecraft.fluid.Fluid fluid = BarrelFluids.resolve(id);
            return fluid == null ? null : new net.minecraftforge.fluids.FluidStack(fluid, 1000).getDisplayName();
        });
        for (int i = 0; i < args.length; i++) {
            String value = fields[i + 1];
            if (value.startsWith("action.firstworks.") || value.startsWith("heat.firstworks.status.")
                    || value.equals("jade.firstworks.barrel.empty"))
                args[i] = new TranslationTextComponent(value);
        }
        return new TranslationTextComponent(fields[0], args);
    }

    static void collect(CompoundNBT tag, TileEntity entity) {
        collect(tag, entity, null);
    }

    private static void collect(CompoundNBT tag, TileEntity entity, ServerPlayerEntity player) {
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
                boolean protectedPlayer = player != null && (player.isCreative() || HotItems.protectedByEquipment(player));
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
                boolean protectedPlayer = player != null && (player.isCreative() || HotItems.protectedByEquipment(player));
                int choices = kind == HeatInventory.Station.STONE_ANVIL
                        ? ProcessRecipe.anvilChoices(entity.getLevel(), slots) : 0;
                view.heat(slots, kind, entity.getLevel().getGameTime(), protectedPlayer,
                        Treatments.locked(visible), HotItems.hasHeat(visible), choices);
            } else {
                net.minecraft.util.math.BlockPos target = entity.getBlockPos().relative(entity.getBlockState().getValue(HeatStation.FACING));
                view.network(TuyereBlock.network(entity.getLevel(), target), ((HeatStationEntity) entity).slots.air,
                        AirPort.external(entity.getLevel(), target, entity.getBlockState().getValue(HeatStation.FACING).getOpposite()));
            }
        }
        int index = 0;
        for (String[] fields : view.lines) tag.putString("firstworksLine" + index++, String.join("|", fields));
    }
}
