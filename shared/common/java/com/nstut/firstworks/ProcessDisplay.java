package com.nstut.firstworks;

/** Convert the active processing recipe to one browser entry per matching item. */
final class ProcessDisplay {
    static final String[] STATIONS = {"barrel", "loom", "hand_spindle", "brick_mold", "mortar_and_pestle",
            "quern", "pottery_wheel", "stone_anvil", "crucible_furnace"};
    final String station, input, output, extra, detail, instruction;
    final int count, yieldCount, extraCount;
    final boolean reusable;
    final CoolingRule cooling;
    final ManualRecipe manual;
    final StackPatch components;
    final BarrelRule barrel;
    private final boolean plainBarrel;

    boolean washingFleece() {
        return plainBarrel && !fluidOnly() && WorkshopCraft.RAW.equals(input) && WorkshopCraft.CLEAN.equals(output);
    }

    interface Variant<T> {
        T create(String id, String appearance, int size, StackPatch patch);
    }

    /** Keep both washing slots in the same dye order. Never replace constrained datapack samples. */
    <T> java.util.List<T> choices(boolean result, T original, Variant<T> variant) {
        if (!washingFleece() && (result || !plainBarrel || !"firstworks:tree_bark".equals(input)))
            return java.util.Collections.singletonList(original);
        String id = result ? output : input;
        java.util.List<T> choices = new java.util.ArrayList<>();
        CreativeEntries.appearances(id, value -> choices.add(variant.create(id, value,
                result ? yieldCount : count, result ? components : null)));
        return choices;
    }


    boolean fluidOnly() { return barrel != null && !barrel.hasItem; }

    <F> java.util.List<F> fluids(Iterable<F> registry, java.util.function.Function<F, String> id) {
        java.util.List<F> matches = new java.util.ArrayList<>();
        for (F fluid : registry) {
            String name = id.apply(fluid);
            if (name != null && !name.equals("minecraft:empty") && barrel.accepts(name)) matches.add(fluid);
        }
        return matches;
    }

    static final String COOLING = "cooling_treatment";

    static final String KILN = "kiln_heating";
    static final String NOT_CONSUMED = "jei.firstworks.workshop.not_consumed";

    static String icon(String category) {
        return COOLING.equals(category) ? "primitive_tongs" : KILN.equals(category) ? "kiln" : category;
    }

    interface Info {
        void page(String id, String translationKey, Object... args);
    }

    static void pages(PortSettings settings, Info info) {
        info.page("firstworks:primitive_tongs", "jei.firstworks.primitive_tongs.use");
        info.page("firstworks:copper_tongs", "jei.firstworks.primitive_tongs.use");
        for (ToolTypes.Tool tool : ToolTypes.all()) if (tool.kind.equals("tongs"))
            info.page("firstworks:" + tool.id, "jei.firstworks.primitive_tongs.use");
        info.page("firstworks:raw_ochre", "jei.firstworks.raw_ochre.obtain");
        info.page("firstworks:tree_bark", "jei.firstworks.tree_bark.obtain");
        info.page("firstworks:plant_fibre", "jei.firstworks.plant_fibre.obtain");
        info.page("firstworks:raw_fleece", "jei.firstworks.raw_fleece.use");
        for (String part : new String[]{"crucible_furnace", "crucible", "cast_copper_billet", "bellows",
                "tuyere", "casting_mold", "casting_channel", "pouring_spout"})
            info.page("firstworks:" + part, "jei.firstworks.foundry.info." + part);
        info.page("firstworks:kiln", "jei.firstworks.kiln.description");
        int seconds = settings.charcoalCarbonizeDuration / 20;
        String duration = seconds < 60 ? seconds + " seconds" : seconds % 60 == 0
                ? seconds / 60 + " minutes" : seconds / 60 + "m " + seconds % 60 + "s";
        Object[] args = {settings.charcoalMinLogs, settings.charcoalMaxLogs, settings.charcoalSealWindow / 20,
                duration, (int) Math.round(settings.charcoalNormalYield * 100),
                (int) Math.round(settings.charcoalBreachedYield * 100)};
        info.page("minecraft:charcoal", "jei.firstworks.charcoal_mound.info", args);
        info.page("firstworks:charcoal_pile", "jei.firstworks.charcoal_mound.info", args);
    }

    enum Requirement {
        FUEL(35), BELLOWS(75), IGNITER(135), HAMMER(35);
        final int x;
        Requirement(int x) { this.x = x; }
        int y() { return this == HAMMER ? 67 : 57; }
        String nameKey() { return name().toLowerCase(java.util.Locale.ROOT); }
        String tooltip() { return this == HAMMER ? NOT_CONSUMED : "jei.firstworks.workshop." + nameKey(); }
    }

    /** Evaluated once per recipe registration using each port's actual ignition, hammer and fuel rules. */
    static final class Tools<T> {
        final java.util.Map<Requirement, java.util.List<T>> choices = new java.util.EnumMap<>(Requirement.class);
        Tools(T bellows, Iterable<T> stacks, java.util.function.Predicate<T> fuel,
              java.util.function.Predicate<T> igniter, java.util.function.Predicate<T> hammer) {
            for (Requirement role : Requirement.values()) choices.put(role, new java.util.ArrayList<>());
            choices.get(Requirement.BELLOWS).add(bellows);
            for (T stack : stacks) {
                if (fuel.test(stack)) choices.get(Requirement.FUEL).add(stack);
                if (igniter.test(stack)) choices.get(Requirement.IGNITER).add(stack);
                if (hammer.test(stack)) choices.get(Requirement.HAMMER).add(stack);
            }
        }
    }

    static Requirement[] requirements(String station) {
        switch (station) {
            case KILN: return new Requirement[]{Requirement.FUEL, Requirement.IGNITER};
            case "crucible_furnace": return new Requirement[]{Requirement.FUEL, Requirement.BELLOWS, Requirement.IGNITER};
            case "stone_anvil": return new Requirement[]{Requirement.HAMMER};
            default: return new Requirement[0];
        }
    }

    static int height(String station) {
        if ("pottery_wheel".equals(station)) return 44;
        if (COOLING.equals(station)) return 66;
        if ("mortar_and_pestle".equals(station)) return 52;
        if ("stone_anvil".equals(station)) return 108;
        return requirements(station).length == 0 ? 56 : 90;
    }

    boolean itemOutput() {
        return output != null && !fluidOnly() && (cooling == null || cooling.result != null);
    }

    static String title(String station) {
        switch (station) {
            case "barrel": return "jei.firstworks.barrel_processing";
            case "loom": return "jei.firstworks.loom_weaving";
            case "quern": return "jei.firstworks.quern_grinding";
            case "brick_mold": return "jei.firstworks.brick_molding";
            case "hand_spindle": return "jei.firstworks.spindle_spinning";
            case "mortar_and_pestle": return "jei.firstworks.mortar_grinding";
            case COOLING: return "jei.firstworks.cooling";
            default: return null;
        }
    }

    static String threshold(double celsius, HeatReadout.Unit unit) {
        // Entry and completion can be less than one tenth of a degree apart.
        java.math.BigDecimal value = java.math.BigDecimal.valueOf(celsius);
        if (unit == HeatReadout.Unit.FAHRENHEIT)
            value = value.multiply(java.math.BigDecimal.valueOf(1.8)).add(java.math.BigDecimal.valueOf(32));
        if (unit == HeatReadout.Unit.KELVIN) value = value.add(java.math.BigDecimal.valueOf(273.15));
        return value.stripTrailingZeros().toPlainString()
                + (unit == HeatReadout.Unit.KELVIN ? "K" : unit == HeatReadout.Unit.FAHRENHEIT ? "\u00b0F" : "\u00b0C");
    }

    java.util.List<String> effects(Text text) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (cooling == null) return lines;
        if (cooling.locked) lines.add("\u00a74" + text.translate("jei.firstworks.cooling.lock"));
        if (cooling.result == null) lines.add(text.translate("jei.firstworks.cooling.keep"));
        if (cooling.marker != null) lines.add(text.translate("jei.firstworks.cooling.marker", cooling.marker));
        if (cooling.excluded != null) lines.add(text.translate("jei.firstworks.cooling.exclude", cooling.excluded));
        lines.add(text.translate(cooling.result == null || cooling.preserve
                ? "jei.firstworks.cooling.preserve" : "jei.firstworks.cooling.unworked"));
        return lines;
    }

    java.util.List<String> stages(Text text) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (manual.actions != null) {
            for (int i = 0; i < manual.actions.length; i += 4) {
                java.util.StringJoiner line = new java.util.StringJoiner(" > ");
                for (int j = i; j < Math.min(i + 4, manual.actions.length); j++)
                    line.add((j + 1) + ". " + text.translate("action.firstworks." + manual.actions[j]));
                lines.add(line.toString());
            }
        } else if ("mortar_and_pestle".equals(station)) {
            for (int stage : manual.mortarStages == null ? new int[]{-manual.work} : manual.mortarStages)
                lines.add(stage > 0 ? text.translate("hint.firstworks.mortar.recipe_crush", stage)
                        : text.translate("hint.firstworks.mortar.recipe_grind", seconds(-stage)));
        }
        return lines;
    }

    java.util.List<String> hover(Text text, double x, double y) {
        if (cooling != null && x >= 30 && x < 128 && y >= 5 && y < 19)
            return java.util.Collections.singletonList(cooling.medium);
        if ("pottery_wheel".equals(station) && count <= 3 && y >= 28)
            return java.util.Collections.singletonList(text.translate("jade.firstworks.workshop.batch"));
        if (cooling != null && y >= 25) return effects(text);
        if ("mortar_and_pestle".equals(station) && (x >= 76 && x < 98 && y >= 4 && y < 22
                || manual.mortarStages != null && manual.mortarStages.length > 4 && x >= 82 && y >= 39)) {
            java.util.List<String> lines = new java.util.ArrayList<>();
            lines.add(text.translate("jei.firstworks.mortar.hands"));
            lines.add(text.translate("jei.firstworks.mortar.use"));
            lines.addAll(stages(text));
            return lines;
        }
        if (manual != null && y >= 28 && manual.actions != null) return stages(text);
        return java.util.Collections.emptyList();
    }

    interface Draw { void line(String value, int x, int y); }

    private static String fit(String value, int width, java.util.function.ToIntFunction<String> measure) {
        if (measure.applyAsInt(value) <= width) return value;
        int end = Math.min(value.length(), width);
        while (end > 0 && measure.applyAsInt(value.substring(0, end) + "...") > width) end--;
        return value.substring(0, end) + "...";
    }

    private static void wrap(String value, int y, int lines, java.util.function.ToIntFunction<String> measure, Draw draw) {
        for (int i = 0; i < lines && !value.isEmpty(); i++, y += 10) {
            if (i + 1 == lines || measure.applyAsInt(value) <= 158) {
                draw.line(fit(value, 158, measure), 3, y);
                break;
            }
            int end = value.length();
            while (end > 1 && measure.applyAsInt(value.substring(0, end)) > 158) end--;
            int space = value.lastIndexOf(' ', end);
            if (space > 0) end = space;
            draw.line(value.substring(0, end), 3, y);
            value = value.substring(end).trim();
        }
    }

    void draw(Text text, java.util.function.ToIntFunction<String> measure, Draw draw, RecipeSymbol.Fill fill) {
        HeatReadout.Unit unit = PortSettings.active.heatTemperatureUnit;
        if (cooling != null) {
            String key = "jei.firstworks.cooling.medium." + cooling.medium.replace(':', '.');
            String medium = text.translate(key);
            if (medium.equals(key)) medium = cooling.medium.substring(cooling.medium.indexOf(':') + 1)
                    .replace('_', ' ').replace('/', ' ');
            RecipeSymbol symbol = RecipeSymbol.medium(cooling.medium);
            int offset = symbol == null ? 0 : 13;
            if (symbol != null) symbol.draw(fill, 30, 8);
            draw.line(fit(medium, 98 - offset, measure), 30 + offset, 8);
            RecipeSymbol.HEAT.draw(fill, 3, 27);
            RecipeSymbol.COOL.draw(fill, 3, 39);
            draw.line(fit(text.translate("jei.firstworks.cooling.entry", threshold(cooling.minimum, unit)), 145, measure), 16, 27);
            draw.line(fit(text.translate("jei.firstworks.cooling.finish", threshold(cooling.completion, unit)), 145, measure), 16, 39);
            (cooling.locked ? RecipeSymbol.LOCKED : RecipeSymbol.HAMMER).draw(fill, 3, 51);
            String status = cooling.locked ? "lock" : cooling.result == null || cooling.preserve ? "preserve" : "unworked";
            draw.line(fit(text.translate("jei.firstworks.cooling." + status), 145, measure), 16, 51);
            return;
        }
        if (barrel != null && barrel.byproduct != null) {
            draw.line("->", 64, 8);
            String chance = barrel.chanceLabel();
            draw.line(chance, (barrel.produced > 0 ? 89 : 112) - measure.applyAsInt(chance) / 2, 30);
        } else if (!KILN.equals(station)) draw.line("->", 80, 8);
        if (reusable) draw.line("NC", 42, 20);
        for (Requirement role : requirements(station)) {
            if (role == Requirement.HAMMER) continue;
            String label = text.translate("jei.firstworks.workshop.label." + role.nameKey());
            draw.line(label, role.x + 8 - measure.applyAsInt(label) / 2, 77);
        }
        String first = detail, second = instruction;
        RecipeSymbol primary = RecipeSymbol.TURN;
        RecipeSymbol secondary = null;
        switch (station) {
            case "barrel":
                primary = RecipeSymbol.TIME;
                secondary = barrel.sealed ? RecipeSymbol.SEALED : RecipeSymbol.OPEN;
                first = text.translate("jei.firstworks.duration", seconds(barrel.ticks));
                second = text.translate(barrel.sealed ? "jei.firstworks.barrel.sealed" : "jei.firstworks.barrel.open");
                break;
            case "hand_spindle":
                primary = RecipeSymbol.WOOD_SPINDLE;
                secondary = RecipeSymbol.COPPER_SPINDLE;
                first = text.translate("jei.firstworks.spinning_time", seconds(manual.work));
                second = text.translate("jei.firstworks.spinning_copper_time", seconds(Math.max(1, Math.round(manual.work * 0.75F))));
                break;
            case "quern": first = text.translate("jei.firstworks.quern.work", manual.work); break;
            case "brick_mold": primary = RecipeSymbol.PRESS; first = text.translate("jei.firstworks.brick_molding.presses", manual.work); break;
            case "loom": primary = RecipeSymbol.PASS; first = text.translate("jei.firstworks.loom.crossings", manual.work); break;
            case "pottery_wheel":
                first = text.translate("jei.firstworks.workshop.manual_actions", manual.work);
                second = "";
                break;
            case "crucible_furnace":
                primary = RecipeSymbol.TIME;
                secondary = RecipeSymbol.HEAT;
                first = text.translate("jei.firstworks.duration", seconds(manual.work));
                second = text.translate("jei.firstworks.workshop.temperature", unit.format(manual.minimum));
                break;
            case "stone_anvil":
                if (manual.actions == null) break;
                java.util.StringJoiner sequence = new java.util.StringJoiner(" > ");
                for (String action : manual.actions) sequence.add(text.translate("action.firstworks." + action));
                wrap(text.translate("hint.firstworks.anvil.sequence", sequence.toString()), 31, 3, measure, draw);
                if (manual.heatTicks > 0) {
                    RecipeSymbol.HEAT.draw(fill, 3, 92);
                    draw.line(fit(text.translate("jei.firstworks.workshop.temperature", unit.format(manual.minimum)), 145, measure), 16, 92);
                }
                return;
            case "mortar_and_pestle":
                java.util.List<String> steps = stages(text);
                int shown = steps.size() > 4 ? 3 : steps.size();
                for (int i = 0; i < shown; i++) {
                    boolean crush = manual.mortarStages != null && manual.mortarStages[i] > 0;
                    int x = 3 + i % 2 * 82;
                    int y = 28 + i / 2 * 12;
                    (crush ? RecipeSymbol.PRESS : RecipeSymbol.TURN).draw(fill, x, y);
                    draw.line(fit(steps.get(i), 65, measure), x + 13, y);
                }
                if (steps.size() > 4)
                    draw.line(fit(text.translate("jei.firstworks.mortar.more", steps.size() - shown), 76, measure), 86, 40);
                return;
            case KILN:
                primary = RecipeSymbol.HEAT;
                secondary = RecipeSymbol.TIME;
                break;
            default: break;
        }
        primary.draw(fill, 3, 30);
        draw.line(fit(first, barrel != null && barrel.byproduct != null ? 60 : 145, measure), 16, 30);
        if (!second.isEmpty()) {
            if (secondary != null) secondary.draw(fill, 3, 42);
            int left = secondary == null ? 3 : 16;
            draw.line(fit(second, 161 - left, measure), left, 42);
        }
    }

    private static String seconds(int ticks) {
        return ticks % 20 == 0 ? Integer.toString(ticks / 20)
                : String.format(java.util.Locale.ROOT, "%.2f", ticks / 20.0);
    }

    interface Text {
        String translate(String key, Object... args);
    }

    /** Kilns heat the workpiece in place. There is no crafting output to index. */
    ProcessDisplay(String item, PortSettings settings, Text text) {
        station = KILN;
        input = item;
        count = 1;
        output = extra = null;
        yieldCount = extraCount = 0;
        barrel = null;
        plainBarrel = false;
        components = null;
        reusable = false;
        cooling = null;
        manual = null;
        HeatReadout.Unit unit = settings.heatTemperatureUnit;
        detail = text.translate("jei.firstworks.kiln.maximum", unit.format(settings.maximum(item)));
        instruction = text.translate("jei.firstworks.kiln.heat_time", unit.format(20), seconds(settings.kilnHeatingTicks));
    }

    static String[] categories() {
        String[] result = java.util.Arrays.copyOf(STATIONS, STATIONS.length + 2);
        result[STATIONS.length] = COOLING;
        result[STATIONS.length + 1] = KILN;
        return result;
    }

    static <B> java.util.Set<String> registeredCatalysts(String station, Iterable<B> registry,
            Class<?> barrels, Class<?> looms, java.util.function.Function<B, String> key) {
        java.util.Set<String> result = new java.util.LinkedHashSet<>();
        for (String path : catalysts(station)) result.add("firstworks:" + path);
        Class<?> type = "barrel".equals(station) ? barrels : "loom".equals(station) ? looms : null;
        if (type != null) {
            for (B block : registry) if (type.isInstance(block)) result.add(key.apply(block));
        }
        return result;
    }

    static String[] catalysts(String station) {
        if (station.equals(COOLING) || station.equals(KILN)) return new String[]{icon(station)};
        if (station.equals("hand_spindle")) {
            java.util.List<String> ids = ToolTypes.animated();
            ids.remove("mortar_and_pestle");
            return ids.toArray(new String[0]);
        }
        if (station.equals("barrel")) return BarrelData.BLOCKS;
        if (station.equals("loom")) return LoomData.BLOCKS;
        return new String[]{station};
    }

    ProcessDisplay(ProcessSpec spec, String item) {
        this(spec, item, spec.manual == null ? null : spec.manual.catalyst);
    }

    ProcessDisplay(ProcessSpec spec, String item, String catalystItem) {
        reusable = catalystItem != null && spec.manual != null && !spec.manual.consumeCatalyst;
        barrel = spec.barrel;
        plainBarrel = barrel != null && !spec.input.checksStackData();
        components = spec.manual != null ? spec.manual.components : spec.barrel != null ? spec.barrel.components
                : spec.cooling == null ? null : spec.cooling.nativePatch;
        input = item;
        extraCount = spec.manual == null ? 1 : spec.manual.catalystCount;
        manual = spec.manual;
        cooling = spec.cooling;
        if (cooling != null) {
            station = COOLING;
            count = cooling.count;
            output = cooling.result == null ? input : cooling.result;
            yieldCount = cooling.amount;
            extra = null;
            HeatReadout.Unit unit = PortSettings.active.heatTemperatureUnit;
            detail = ">= " + unit.format(cooling.minimum) + " -> " + unit.format(cooling.completion);
            instruction = cooling.medium + (cooling.locked ? " (locked)" : "");
            return;
        }
        if (barrel != null) {
            station = "barrel";
            count = barrel.count;
            extra = null;
            output = barrel.hasItem ? barrel.result : barrel.outputFluid;
            yieldCount = barrel.hasItem ? barrel.yield : 1;
            detail = barrel.fluidCost + " mB " + barrel.fluid + " / " + barrel.ticks + " ticks";
            instruction = (barrel.sealed ? "Seal the barrel" : "Leave open")
                    + (barrel.produced == 0 ? "" : " / " + barrel.produced + " mB " + barrel.outputFluid);
            return;
        }
        ManualRecipe recipe = spec.manual;
        station = recipe.station;
        count = recipe.required;
        output = recipe.result;
        yieldCount = recipe.yieldCount;
        extra = catalystItem;
        if (recipe.actions != null) {
            detail = recipe.heatTicks == 0 ? "Cold forging" : recipe.minimum + " \u00b0C minimum";
            instruction = String.join(" > ", recipe.actions);
        } else if (station.equals("hand_spindle")) {
            detail = "Hand: " + recipe.work + " ticks";
            instruction = "Copper: " + Math.max(1, Math.round(recipe.work * 0.75F)) + " ticks";
        } else if (station.equals("mortar_and_pestle")) {
            detail = "Crush x" + recipe.crushes;
            instruction = "Grind x" + recipe.work;
        } else {
            detail = recipe.work + (station.equals("crucible_furnace")
                    ? " ticks" : station.equals("loom") ? " strokes" : " work");
            instruction = recipe.minimum > 0 ? recipe.minimum + " \u00b0C minimum" : "";
        }
    }
}
