package com.nstut.firstworks.compat.jade;

import com.nstut.firstworks.Firstworks;
import com.nstut.firstworks.content.workshop.WorkshopBlockEntity;
import com.nstut.firstworks.content.workshop.WorkshopRecipe;
import com.nstut.firstworks.content.workshop.ItemHeat;
import com.nstut.firstworks.content.workshop.HeatTooltip;
import com.nstut.firstworks.content.workshop.HeatProtection;
import net.minecraft.world.InteractionHand;
import com.nstut.firstworks.content.workshop.CoolingTreatmentState;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec2;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;
import snownee.jade.api.ui.IElementHelper;

public enum WorkshopProgressProvider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
    INSTANCE;

    private static final ResourceLocation UID = Firstworks.id("workshop_progress");
    private static final String ACTIONS = "FirstworksForgeActions";
    private static final String STATION = "FirstworksWorkshopStation";
    private static final String INPUT = "FirstworksWorkshopInput";
    private static final String INPUT_COUNT = "FirstworksWorkshopInputCount";
    private static final String CATALYST = "FirstworksWorkshopCatalyst";
    private static final String CATALYST_COUNT = "FirstworksWorkshopCatalystCount";
    private static final String OUTPUT = "FirstworksWorkshopOutput";
    private static final String OUTPUT_COUNT = "FirstworksWorkshopOutputCount";
    private static final String RESULT = "FirstworksWorkshopResult";
    private static final String PROGRESS = "FirstworksWorkshopProgress";
    private static final String WORK = "FirstworksWorkshopWork";
    private static final String STOKE = "FirstworksWorkshopStoke";
    private static final String RUNNING = "FirstworksWorkshopRunning";

    @Override
    public void appendServerData(CompoundTag data, BlockAccessor accessor) {
        if (!(accessor.getBlockEntity() instanceof WorkshopBlockEntity workshop)) {
            return;
        }
        JadeVisual.put(data, "In", workshop.getInput());
        JadeVisual.put(data, "Out", workshop.getOutput());

        data.putString(STATION, workshop.station());
        var visible = workshop.getOutput().isEmpty() ? workshop.getInput() : workshop.getOutput();
        boolean locked = CoolingTreatmentState.blocksReheating(visible);
        boolean hasCapacity = ItemHeat.capacity(visible, workshop.getLevel()) > 0;
        data.putBoolean("ReheatingBlocked", locked);
        // A treatment result can retain residual heat even when the kiln cannot heat it.
        data.putBoolean("KilnCannotHeat", WorkshopRecipe.KILN.equals(workshop.station())
                && !visible.isEmpty() && (locked || !hasCapacity));
        data.putFloat("Heat", ItemHeat.fraction(visible, workshop.getLevel()));
        data.putBoolean("Heatable", hasCapacity
                || visible.has(com.nstut.firstworks.registry.ModDataComponents.HEAT.get()));
        var active = workshop.activeRecipe();
        double itemTemperature = ItemHeat.celsius(visible, workshop.getLevel());
        boolean anvilInput = WorkshopRecipe.STONE_ANVIL.equals(workshop.station()) && workshop.getOutput().isEmpty();
        data.putString("HeatState", anvilInput && active.isPresent()
                ? ItemHeat.state(visible, itemTemperature, active.get().value().forge())
                : ItemHeat.state(visible, workshop.getLevel()));
        // The workpiece drives forging hints, but a catalyst may be collected first.
        var collection = workshop.nextCollectionStack();
        JadeVisual.put(data, "Catalyst", workshop.getCatalyst());
        data.remove("FWCountFuel");
        data.remove("FWIconFuel");
        JadeVisual.put(data, "Fuel", workshop.getFuel());
        JadeVisual.put(data, "Collection", collection);
        double collectionTemperature = collection == visible ? itemTemperature
                : ItemHeat.celsius(collection, workshop.getLevel());
        boolean hazardous = !collection.isEmpty() && HeatProtection.hazardous(collectionTemperature);
        if (collection != visible && !collection.isEmpty() && (hazardous || data.getBoolean("Heatable"))) {
            data.putString("CollectionItem", collection.getDescriptionId());
            data.putDouble("CollectionTemperature", collectionTemperature);
        } else {
            data.remove("CollectionItem");
            data.remove("CollectionTemperature");
        }
        var player = accessor.getPlayer();
        boolean protectedPlayer = hazardous && (player.hasInfiniteMaterials()
                || HeatProtection.protectedByEquipment(player, InteractionHand.MAIN_HAND));
        data.putBoolean("NeedsProtection", hazardous && !protectedPlayer);
        data.putBoolean("Protected", protectedPlayer);
        data.putDouble("ItemTemperature",itemTemperature);
        data.putInt("BurnTicks", workshop.getBurnTicks());
        data.putDouble("Temperature", workshop.getTemperature());
        data.putDouble("MaxTemperature", workshop.getMaxTemperature());
        data.putBoolean("NeedsIgnition", workshop.needsIgnition());
        putStack(data, INPUT, INPUT_COUNT, workshop.getInput());
        putStack(data, CATALYST, CATALYST_COUNT, workshop.getCatalyst());
        var fuel = workshop.getFuel();
        long queued = (long) fuel.getCount() * Math.max(0, fuel.getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING));
        data.putLong("FuelSeconds", (queued + workshop.getBurnTicks() + 19) / 20);
        data.putBoolean("FuelRemainder", !fuel.isEmpty() && queued == 0);
        putStack(data, OUTPUT, OUTPUT_COUNT, workshop.getOutput());
        data.putInt(PROGRESS, workshop.getProgress());
        if (WorkshopRecipe.CRUCIBLE_FURNACE.equals(workshop.station())) {
            data.putInt(STOKE, workshop.getAirAmount());
            data.putInt("AirCapacity", com.nstut.firstworks.FirstworksConfig.SMELTER_AIR_CAPACITY.get());
            if (workshop.isHot()) {
                data.putInt("AirRate", workshop.air.canSupply(workshop.airDemand()) ? workshop.airDemand() : 0);
                data.putInt("RiseSeconds", com.nstut.firstworks.Airflow.seconds(workshop.getTemperature(),
                        workshop.getMaxTemperature(), com.nstut.firstworks.FirstworksConfig.CRUCIBLE_HEATING_RATE.get()));
            }
        }
        data.putBoolean(RUNNING, workshop.isRunning());
        if (WorkshopRecipe.STONE_ANVIL.equals(workshop.station())) {
            int choices = workshop.getMatchingRecipeCount();
            data.putInt("RecipeChoices", choices);
            if (choices > 1 && workshop.getProgress() == 0) {
                ListTag openings = new ListTag();
                for (String action : java.util.List.of("flatten", "draw", "bend")) {
                    workshop.anvilRecipe(action).map(h -> h.value())
                            .filter(r -> r.forge().filter(f -> f.actions().getFirst().equals(action)).isPresent())
                            .ifPresent(r -> {
                                CompoundTag option = new CompoundTag();
                                option.putString("Action", action);
                                option.putString(RESULT, r.result().getDescriptionId());
                                JadeVisual.put(option, "Result", r.result());
                                openings.add(option);
                            });
                }
                if (openings.size() > 1) data.put("Openings", openings);
            }
        }
        active.ifPresent(holder -> {
            JadeVisual.put(data, "Result", holder.value().result());
            data.putInt("FWCountIn", holder.value().inputCount());
            data.putString(RESULT, holder.value().result().getDescriptionId());
            data.putInt("RequiredTemperature", holder.value().requiredTemperature());
            data.putInt(WORK, holder.value().requiredWork());
            holder.value().forge().ifPresent(forge -> {
                ListTag actions = new ListTag();
                forge.actions().forEach(action -> actions.add(StringTag.valueOf(action)));
                data.put(ACTIONS, actions);
            });
        });
    }

    @Override
    public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
        CompoundTag data = accessor.getServerData();
        String station = data.getString(STATION);
        if (WorkshopRecipe.STONE_ANVIL.equals(station)) {
            String action = com.nstut.firstworks.content.workshop.StoneAnvilBlock.actionAt(
                    accessor.getBlockState(), accessor.getPosition(), accessor.getHitResult());
            JadeVisual.row(tooltip, "firstworks:stone_hammer", Component.translatable("jade.firstworks.anvil.target",
                    Component.translatable("action.firstworks." + action)).withStyle(ChatFormatting.YELLOW));
        }
        var unit = com.nstut.firstworks.FirstworksClientConfig.HEAT_UNIT.get();
        boolean kilnMeter = WorkshopRecipe.KILN.equals(station) && !data.getBoolean("KilnCannotHeat")
                && (data.contains(INPUT) || data.contains(OUTPUT));
        if (kilnMeter || WorkshopRecipe.CRUCIBLE_FURNACE.equals(station))
            JadeVisual.meter(tooltip, data.getDouble("Temperature"), data.getDouble("MaxTemperature"), JadeVisual.HEAT,
                    Component.translatable(WorkshopRecipe.KILN.equals(station)
                            ? "jade.firstworks.kiln.temperature" : "jade.firstworks.workshop.temperature",
                    unit.format(data.getDouble("Temperature")), unit.format(data.getDouble("MaxTemperature"))));
        if (data.contains(STOKE)) {
            JadeVisual.meter(tooltip, data.getInt(STOKE), data.getInt("AirCapacity"), JadeVisual.FLUID,
                    Component.translatable("jade.firstworks.bellows.air_reserve", data.getInt(STOKE), data.getInt("AirCapacity")));
            if (data.getInt("AirRate") > 0) JadeVisual.row(tooltip, "firstworks:tuyere",
                    Component.translatable("jade.firstworks.air.use", data.getInt("AirRate")));
            if (data.getInt("RiseSeconds") > 0) JadeVisual.row(tooltip, "minecraft:clock",
                    Component.translatable("jade.firstworks.air.heating", data.getInt("RiseSeconds")));
        }
        boolean kiln = WorkshopRecipe.KILN.equals(station);
        if (kiln || WorkshopRecipe.CRUCIBLE_FURNACE.equals(station)) {
            long seconds = data.getLong("FuelSeconds");
            if (seconds > 0) JadeVisual.fire(tooltip, Component.translatable(
                    "jade.firstworks.workshop.fuel_reserve", seconds).withStyle(ChatFormatting.GOLD));
            if (data.getBoolean("FuelRemainder")) {
                JadeVisual.row(tooltip, data.getString("FWIconFuel"), Component.translatable("jade.firstworks.workshop.remainder"));
            } else if (!(kiln && (data.getBoolean("KilnCannotHeat") || data.getBoolean("ReheatingBlocked")))) {
                if (seconds == 0) JadeVisual.fire(tooltip, Component.translatable("jade.firstworks.workshop.needs_fuel"));
                else if (data.getBoolean("NeedsIgnition")) tooltip.add(Component.translatable("hint.firstworks.workshop.ignite")
                        .withStyle(ChatFormatting.YELLOW));
            }
        }
        boolean locked = data.getBoolean("ReheatingBlocked");
        if (data.getBoolean("Heatable")) {
            float heat = data.getFloat("Heat");
            String item = data.getString(data.contains(OUTPUT) ? OUTPUT : INPUT);
            String status = data.getString("HeatState");
            String label = "heat.firstworks.status." + status;
            var name = Component.translatable(item);
            if (data.contains(OUTPUT) && data.getInt("FWCountOut") > 1)
                name = Component.literal(data.getInt("FWCountOut") + "× ").append(name);
            var state = Component.translatable(label);
            var line = kilnMeter ? Component.translatable("jade.firstworks.kiln.item", name, state)
                    : Component.translatable("jade.firstworks.workshop.item_temperature", name,
                            unit.format(data.getDouble("ItemTemperature")), state);
            JadeVisual.row(tooltip, data.getString(data.contains(OUTPUT) ? "FWIconOut" : "FWIconIn"),
                    line.withStyle("workable".equals(status) ? ChatFormatting.GOLD : heat > 0 ? ChatFormatting.RED : ChatFormatting.GRAY));
        }
        if (locked) tooltip.add(HeatTooltip.reheatingBlocked());
        if (data.contains("CollectionItem")) {
            JadeVisual.row(tooltip, data.getString("FWIconCollection"), Component.translatable("jade.firstworks.workshop.collect_next",
                    Component.translatable(data.getString("CollectionItem")),
                    unit.format(data.getDouble("CollectionTemperature"))));
        }
        if (data.getBoolean("NeedsProtection")) JadeVisual.row(tooltip, "firstworks:primitive_tongs", Component.translatable("jade.firstworks.heat_protection").withStyle(ChatFormatting.YELLOW));
        else if (data.getBoolean("Protected")) {
            tooltip.add(Component.translatable(data.contains(OUTPUT) ? "jade.firstworks.workshop.protected_collect" : "jade.firstworks.workshop.protected").withStyle(ChatFormatting.GREEN));
        } else if (data.getBoolean("Heatable") && (data.contains(OUTPUT) || WorkshopRecipe.KILN.equals(station)
                || WorkshopRecipe.STONE_ANVIL.equals(station))) {
            tooltip.add(Component.translatable(data.contains(OUTPUT) ? "hint.firstworks.collect" : "jade.firstworks.workshop.safe").withStyle(ChatFormatting.GREEN));
        }
        if (data.contains(OUTPUT)) {
            if (!data.getBoolean("Heatable")) JadeVisual.ready(tooltip, data);
            return;
        }

        if (!data.contains(INPUT)) {
            if (data.contains(CATALYST) && !data.contains("CollectionItem")) {
                JadeVisual.row(tooltip, data.getString("FWIconCatalyst"), Component.translatable("jade.firstworks.workshop.catalyst",
                        data.getInt(CATALYST_COUNT), Component.translatable(data.getString(CATALYST))));
            }
            if (WorkshopRecipe.CRUCIBLE_FURNACE.equals(station)) return;
            tooltip.add(Component.translatable(WorkshopRecipe.POTTERY_WHEEL.equals(station)
                    ? "jade.firstworks.workshop.batch" : "jade.firstworks.workshop.empty"));
            return;
        }

        if (WorkshopRecipe.KILN.equals(station)) {
            if (data.getBoolean("KilnCannotHeat") || locked) {
                tooltip.add(Component.translatable("jade.firstworks.kiln.retrieve").withStyle(ChatFormatting.YELLOW));
                return;
            }
            if (data.getInt("BurnTicks") > 0) tooltip.add(Component.translatable("jade.firstworks.kiln.heating")
                    .withStyle(ChatFormatting.GRAY));
            return;
        }

        if (!data.contains(RESULT)) {
            tooltip.add(Component.translatable("jade.firstworks.workshop.incomplete")
                    .withStyle(ChatFormatting.YELLOW));
            return;
        }

        if (WorkshopRecipe.STONE_ANVIL.equals(station)) {
            if (data.contains("Openings")) {
                var openings = data.getList("Openings", Tag.TAG_COMPOUND);
                for (int i = 0; i < openings.size(); i++) {
                    var option = openings.getCompound(i);
                    JadeVisual.row(tooltip, option.getString("FWIconResult"),
                            Component.translatable("jade.firstworks.anvil.opening",
                                    Component.translatable("action.firstworks." + option.getString("Action")),
                                    Component.translatable(option.getString(RESULT))));
                }
                return;
            }
            var result = Component.translatable(data.getString(RESULT)).withStyle(ChatFormatting.GOLD);
            JadeVisual.row(tooltip, data.getString("FWIconResult"), data.getInt("RecipeChoices") > 1
                    ? Component.translatable("jade.firstworks.anvil.auto_selected", result, data.getInt("RecipeChoices"))
                    : Component.translatable("jade.firstworks.anvil.recipe", result));
        } else JadeVisual.recipe(tooltip, data);
        int progress = data.getInt(PROGRESS);
        if (WorkshopRecipe.STONE_ANVIL.equals(station) && data.contains(ACTIONS)) {
            ListTag actions = data.getList(ACTIONS, Tag.TAG_STRING);
            for (int start = 0; start < actions.size(); start += 4) {
                var sequence = Component.empty();
                for (int i = start; i < Math.min(start + 4, actions.size()); i++) {
                    if (i > start) sequence.append(Component.literal(" > ").withStyle(ChatFormatting.DARK_GRAY));
                    var action = Component.translatable("action.firstworks." + actions.getString(i));
                    if (i < progress) {
                        sequence.append(action.withStyle(ChatFormatting.GREEN));
                    } else if (i == progress) {
                        sequence.append(Component.literal("[").append(action).append("]")
                                .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
                    } else {
                        sequence.append(action.withStyle(ChatFormatting.GRAY));
                    }
                }
                tooltip.add(sequence);
            }
            return;
        }
        int work = Math.max(1, data.getInt(WORK));
        tooltip.add(IElementHelper.get().progress(
                Mth.clamp((float) progress / work, 0.0F, 1.0F),
                Component.translatable("jade.firstworks.workshop.progress", progress, work)
                        .withStyle(ChatFormatting.WHITE),
                IElementHelper.get().progressStyle().color(JadeVisual.WORK).textColor(0xFFFFFFFF),
                BoxStyle.getTransparent(), false).size(new Vec2(140, 12)));

        if (WorkshopRecipe.CRUCIBLE_FURNACE.equals(station)) {
            if (data.getDouble("Temperature") < data.getInt("RequiredTemperature"))
                tooltip.add(Component.translatable("jade.firstworks.workshop.required_temperature",
                        unit.format(data.getInt("RequiredTemperature"))).withStyle(ChatFormatting.YELLOW));
        } else if (WorkshopRecipe.POTTERY_WHEEL.equals(station)) {
            tooltip.add(Component.translatable("jade.firstworks.workshop.pottery_action")
                    .withStyle(ChatFormatting.GRAY));
        }
    }

    private static void putStack(CompoundTag data, String itemKey, String countKey, ItemStack stack) {
        if (stack.isEmpty()) {
            data.remove(itemKey);
            data.remove(countKey);
            return;
        }
        data.putString(itemKey, stack.getDescriptionId());
        data.putInt(countKey, stack.getCount());
    }

    @Override
    public ResourceLocation getUid() {
        return UID;
    }
}
