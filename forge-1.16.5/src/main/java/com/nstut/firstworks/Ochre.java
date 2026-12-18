package com.nstut.firstworks;

import com.google.gson.JsonObject;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.loot.LootContext;
import net.minecraft.loot.LootParameters;
import net.minecraft.loot.conditions.ILootCondition;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.loot.GlobalLootModifierSerializer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.loot.LootModifier;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

final class Ochre extends LootModifier {
    private static final net.minecraft.tags.ITag.INamedTag<net.minecraft.block.Block> SOURCES =
            BlockTags.createOptional(new ResourceLocation("firstworks", "ochre_sources"));

    private Ochre(ILootCondition[] conditions) { super(conditions); }

    static void register(IEventBus bus) {
        DeferredRegister<GlobalLootModifierSerializer<?>> modifiers =
                DeferredRegister.create(ForgeRegistries.LOOT_MODIFIER_SERIALIZERS, "firstworks");
        modifiers.register("ochre", () -> new GlobalLootModifierSerializer<Ochre>() {
            @Override public Ochre read(ResourceLocation id, JsonObject json, ILootCondition[] conditions) {
                return new Ochre(conditions);
            }
            @Override public JsonObject write(Ochre modifier) { return makeConditions(modifier.conditions); }
        });
        modifiers.register(bus);
        MinecraftForge.EVENT_BUS.addListener((PlayerEvent.HarvestCheck event) -> {
            PlayerEntity player = event.getPlayer();
            if (matches(player, event.getTargetBlock(), player.getMainHandItem())) event.setCanHarvest(true);
        });
    }

    private static boolean matches(PlayerEntity player, BlockState state, ItemStack tool) {
        return state != null && tool != null && !player.isCreative() && state.is(SOURCES)
                && WorkshopItems.INSTANCE.knife(tool)
                && EnchantmentHelper.getItemEnchantmentLevel(Enchantments.SILK_TOUCH, tool) == 0;
    }

    @Override protected List<ItemStack> doApply(List<ItemStack> loot, LootContext context) {
        if (!(context.getParamOrNull(LootParameters.THIS_ENTITY) instanceof PlayerEntity)) return loot;
        PlayerEntity player = (PlayerEntity) context.getParamOrNull(LootParameters.THIS_ENTITY);
        ItemStack tool = context.getParamOrNull(LootParameters.TOOL);
        if (!matches(player, context.getParamOrNull(LootParameters.BLOCK_STATE), tool)
                || player.getMainHandItem().getItem() != tool.getItem()) return loot;
        loot.clear();
        loot.add(WorkshopItems.INSTANCE.create("firstworks:raw_ochre"));
        player.getMainHandItem().hurtAndBreak(1, player, p -> p.broadcastBreakEvent(Hand.MAIN_HAND));
        return loot;
    }
}
