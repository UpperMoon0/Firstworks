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

    private final Item fibre = new Item();
    private final Item twine = new Item();
    private final HandSpindle spindle = new HandSpindle(() -> fibre, () -> twine);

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
    public void finalUseDropsTwineBeforeVanillaReplacesMainHand() {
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

        ItemStack returned = spindle.onItemUseFinish(tool, world, player);
        player.inventory.mainInventory.set(0, returned);
        assertTrue(input.isEmpty());
        assertTrue(returned.isEmpty());
        ArgumentCaptor<ItemStack> dropped = ArgumentCaptor.forClass(ItemStack.class);
        verify(player).dropItem(dropped.capture(), eq(false));
        assertSame(twine, dropped.getValue().getItem());
        assertEquals(2, dropped.getValue().getCount());
    }
}
