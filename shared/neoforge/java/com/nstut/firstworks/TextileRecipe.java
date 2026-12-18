package com.nstut.firstworks;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

final class TextileRecipe extends CustomRecipe {
    private static final EnumMap<TextileCraft, Supplier<RecipeSerializer<TextileRecipe>>> TYPES =
            new EnumMap<>(TextileCraft.class);

    static void register(IEventBus bus) {
        DeferredRegister<RecipeSerializer<?>> serializers =
                DeferredRegister.create(Registries.RECIPE_SERIALIZER, "firstworks");
        for (TextileCraft kind : TextileCraft.values()) {
            TYPES.put(kind, serializers.register(kind.id, () -> new RecipeSerializer<>(
                    MapCodec.unit(() -> new TextileRecipe(kind)), StreamCodec.unit(new TextileRecipe(kind)))));
        }
        serializers.register(bus);
    }

    private TextileRecipe(TextileCraft kind) { this.kind = kind; }

    @Override public RecipeSerializer<TextileRecipe> getSerializer() { return TYPES.get(kind).get(); }

    private final TextileCraft kind;

    @Override public boolean matches(CraftingInput input, Level level) { return !result(input).isEmpty(); }

    @Override public ItemStack assemble(CraftingInput input) {
        return result(input);
    }

    private ItemStack result(CraftingInput input) {
        return kind.craft(input.width(), input.height(), input::getItem, TextileItems.INSTANCE, ItemStack.EMPTY);
    }
}
