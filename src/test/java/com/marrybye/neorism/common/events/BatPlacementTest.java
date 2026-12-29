package com.marrybye.neorism.common.events;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemDoor;
import net.minecraft.item.ItemRedstone;
import net.minecraft.item.ItemReed;
import net.minecraft.item.ItemSign;

import org.junit.Test;

public class BatPlacementTest {

    @Test
    public void blocksCanBePlaced() {
        assertTrue(PlayerCapabilityEventHandler.placesBlock(new ItemDoor(Material.wood)));
        assertTrue(PlayerCapabilityEventHandler.placesBlock(new ItemReed(null)));
        assertTrue(PlayerCapabilityEventHandler.placesBlock(new ItemRedstone()));
        assertTrue(PlayerCapabilityEventHandler.placesBlock(new ItemSign()));
    }

    @Test
    public void otherItemsStayUnusable() {
        assertFalse(PlayerCapabilityEventHandler.placesBlock(new Item()));
        assertFalse(PlayerCapabilityEventHandler.placesBlock(new ItemBow()));
    }
}
