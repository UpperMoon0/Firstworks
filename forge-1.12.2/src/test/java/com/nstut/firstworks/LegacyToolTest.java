package com.nstut.firstworks;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.junit.BeforeClass;
import org.junit.Test;
import static org.junit.Assert.*;

public class LegacyToolTest {
    @BeforeClass public static void bootstrap() { Bootstrap.register(); }

    @Test public void boneAndFlintHaveExactUsesAndRepairItems() {
        verify("bone", PrimitiveTools.BONE, Items.BONE, 250);
        verify("flint", PrimitiveTools.FLINT, Items.FLINT, 150);
    }

    private void verify(String name, Item.ToolMaterial tier, Item repair, int uses) {
        Map<String, Item> items = new HashMap<>();
        PrimitiveTools.register(items::put, name, tier);
        items.put(name + "_knife", PrimitiveTools.knife(tier, -2));
        assertEquals(6, items.size());
        for (Map.Entry<String, Item> entry : items.entrySet()) {
            ItemStack stack = new ItemStack(entry.getValue());
            assertTrue(entry.getKey(), entry.getValue().getIsRepairable(stack, new ItemStack(repair)));
            assertFalse(entry.getKey(), entry.getValue().getIsRepairable(stack, new ItemStack(Items.STICK)));
            Random random = new Random(1);
            assertFalse(entry.getKey(), stack.attemptDamageItem(uses - 1, random, null));
            assertTrue(entry.getKey(), stack.attemptDamageItem(1, random, null));
        }
    }
}
