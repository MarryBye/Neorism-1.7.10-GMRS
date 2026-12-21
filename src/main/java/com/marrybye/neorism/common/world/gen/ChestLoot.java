package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;

/** Small helper for the code-driven Neorism chest tables. */
public final class ChestLoot {

    private ChestLoot() {}

    public static void clear(TileEntityChest chest) {
        for (int slot = 0; slot < chest.getSizeInventory(); slot++) chest.setInventorySlotContents(slot, null);
    }

    public static void put(TileEntityChest chest, Random random, ItemStack stack) {
        if (chest == null || stack == null) return;
        for (int attempt = 0; attempt < 64; attempt++) {
            int slot = random.nextInt(chest.getSizeInventory());
            if (chest.getStackInSlot(slot) == null) {
                chest.setInventorySlotContents(slot, stack);
                return;
            }
        }
        // Fallback: merge into an existing compatible stack so loot is never silently lost.
        for (int slot = 0; slot < chest.getSizeInventory(); slot++) {
            ItemStack existing = chest.getStackInSlot(slot);
            if (existing != null && existing.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(existing, stack)) {
                int limit = Math.min(chest.getInventoryStackLimit(), existing.getMaxStackSize());
                if (existing.stackSize < limit) {
                    existing.stackSize = Math.min(limit, existing.stackSize + stack.stackSize);
                    chest.setInventorySlotContents(slot, existing);
                    return;
                }
            }
        }
    }
}
