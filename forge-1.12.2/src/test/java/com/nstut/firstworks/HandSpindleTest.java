package com.nstut.firstworks;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.init.Bootstrap;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.registry.ForgeRegistries;
import org.junit.BeforeClass;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

import java.util.Random;

import static org.junit.Assert.*;
import static org.mockito.Mockito.*;

public class HandSpindleTest {
    @BeforeClass
    public static void initializeGame() {
        Bootstrap.register();
    }

    @org.junit.Rule public org.junit.rules.TemporaryFolder config = new org.junit.rules.TemporaryFolder();
    private final Item fibre = net.minecraft.init.Items.FEATHER;
    private final Item twine = net.minecraft.init.Items.GOLD_NUGGET;
    private final HandSpindle spindle = new HandSpindle();

    @Test
    public void breaksOnUse128() {
        ItemStack stack = new ItemStack(spindle);
        Random random = new Random(0);
        for (int use = 1; use < 128; use++) {
            assertFalse(stack.attemptDamageItem(1, random, null));
        }
        assertTrue(stack.attemptDamageItem(1, random, null));
    }

    @Test
    public void finalUseDropsCustomOutputBeforeVanillaReplacesMainHand() throws Exception {
        World world = mock(World.class);
        EntityPlayerMP player = mock(EntityPlayerMP.class);
        player.connection = mock(NetHandlerPlayServer.class);
        ForgeRegistries.ITEMS.register(spindle.setRegistryName("firstworks", "hand_spindle"));
        player.capabilities = new PlayerCapabilities();
        player.inventory = new InventoryPlayer(player);
        ItemStack input = new ItemStack(fibre, 2);
        player.inventory.offHandInventory.set(0, input);
        when(player.getHeldItemOffhand()).thenReturn(input);
        ItemStack tool = new ItemStack(spindle, 1, spindle.getMaxDamage());
        player.inventory.mainInventory.set(0, tool);
        for (int i = 1; i < player.inventory.mainInventory.size(); i++) {
            player.inventory.mainInventory.set(i, new ItemStack(fibre, 64));
        }

        String recipe = "{\"type\":\"firstworks:spinning\",\"ingredient\":{\"item\":\"minecraft:feather\"},"
                + "\"input_count\":2,\"duration\":9,\"result\":{\"id\":\"minecraft:gold_nugget\",\"count\":2,\"components\":{\"minecraft:custom_name\":\"Spun\"}}}";
        java.nio.file.Files.write(config.newFile("spin_gold.json").toPath(),
                recipe.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        LegacyProcesses saved = LegacyProcesses.active;
        try {
            LegacyProcesses.active = new LegacyProcesses(config.getRoot());
            player.world = world;
            assertTrue(spindle.begin(world, player, input));
            for (int tick = 0; tick < 9; tick++) spindle.onUsingTick(tool, player, SpindleWork.USE_TICKS - tick);
            assertEquals(2, input.getCount());
            verify(player, never()).resetActiveHand();
            spindle.onUsingTick(tool, player, SpindleWork.USE_TICKS - 9);
            verify(player).resetActiveHand();
        } finally {
            LegacyProcesses.active = saved;
        }
        assertTrue(input.isEmpty());
        assertTrue(tool.isEmpty());
        ArgumentCaptor<ItemStack> dropped = ArgumentCaptor.forClass(ItemStack.class);
        verify(player).dropItem(dropped.capture(), eq(false));
        assertSame(twine, dropped.getValue().getItem());
        assertEquals("Spun", dropped.getValue().getDisplayName());
        assertEquals(2, dropped.getValue().getCount());
    }
}
