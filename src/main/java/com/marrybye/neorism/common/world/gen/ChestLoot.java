package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

/** Small helper for the code-driven Neorism chest tables. */
final class ChestLoot {

    private ChestLoot() {}

    static void clear(TileEntityChest chest) {
        for (int slot = 0; slot < chest.getSizeInventory(); slot++) chest.setInventorySlotContents(slot, null);
    }

    static void put(TileEntityChest chest, Random random, ItemStack stack) {
        if (stack == null) return;
        for (int attempt = 0; attempt < 32; attempt++) {
            int slot = random.nextInt(chest.getSizeInventory());
            if (chest.getStackInSlot(slot) == null) {
                chest.setInventorySlotContents(slot, stack);
                return;
            }
        }
    }
}
