package com.nstut.firstworks;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class Ochre extends LootModifier {
    private static final TagKey<Block> SOURCES = TagKey.create(Registries.BLOCK, new ResourceLocation("firstworks", "ochre_sources"));
    private static final Codec<Ochre> CODEC = RecordCodecBuilder.create(builder -> codecStart(builder).apply(builder, Ochre::new));

    private Ochre(LootItemCondition[] conditions) { super(conditions); }

    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }

    static void register(IEventBus bus) {
        DeferredRegister<Codec<? extends IGlobalLootModifier>> modifiers =
                DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "firstworks");
        modifiers.register("ochre", () -> CODEC);
        modifiers.register(bus);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.HarvestCheck event) -> {
            Player player = event.getEntity();
            if (matches(player, event.getTargetBlock(), player.getMainHandItem())) event.setCanHarvest(true);
        });
    }

    private static boolean matches(Player player, BlockState state, ItemStack tool) {
        return state != null && tool != null && !player.isCreative() && state.is(SOURCES)
                && WorkshopItems.INSTANCE.knife(tool)
                && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0;
    }

    @Override protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        if (!(context.getParamOrNull(LootContextParams.THIS_ENTITY) instanceof Player)) return loot;
        Player player = (Player) context.getParamOrNull(LootContextParams.THIS_ENTITY);
        ItemStack tool = context.getParamOrNull(LootContextParams.TOOL);
        if (!matches(player, context.getParamOrNull(LootContextParams.BLOCK_STATE), tool)
                || player.getMainHandItem().getItem() != tool.getItem()) return loot;
        loot.clear();
        loot.add(WorkshopItems.INSTANCE.create("firstworks:raw_ochre"));
        player.getMainHandItem().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        return loot;
    }
}
