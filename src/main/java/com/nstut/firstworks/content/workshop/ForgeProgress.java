package com.nstut.firstworks.content.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** Progress applies to one complete recipe batch and its exact action sequence. */
public record ForgeProgress(String recipe, String sequence, int completed, int batchSize) {
    public boolean matches(RecipeHolder<?> holder, ItemStack stack) {
        return holder.id().toString().equals(recipe)
                && holder.value() instanceof WorkshopRecipe work
                && WorkshopRecipe.STONE_ANVIL.equals(work.station())
                && stack.getCount() == batchSize && work.inputCount() == batchSize
                && work.ingredient().test(stack) && completed > 0 && completed < work.requiredWork()
                && work.forge().filter(f -> sequence.equals(String.join(",", f.actions()))).isPresent();
    }

    public static final Codec<ForgeProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("recipe").forGetter(ForgeProgress::recipe),
            Codec.STRING.fieldOf("sequence").forGetter(ForgeProgress::sequence),
            Codec.intRange(0, 64).fieldOf("completed").forGetter(ForgeProgress::completed),
            Codec.intRange(1, 64).fieldOf("batch_size").forGetter(ForgeProgress::batchSize)
    ).apply(i, ForgeProgress::new));
}
