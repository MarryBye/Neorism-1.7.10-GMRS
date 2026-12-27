package com.marrybye.neorism.common.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.items.ItemBloodBottle;
import com.marrybye.neorism.common.items.ItemBloodFlask;
import com.marrybye.retromcrenewed.common.entity.Offhand;
import com.marrybye.retromcrenewed.common.slots.IItemWithSlots;

/**
 * Puts blood that a vampire could not drink into the bottles they carry: in the hands, the inventory, and the bags in
 * it or worn. Bottles that already have some blood are filled up before an empty one is used.
 */
public final class BloodFiller {

    private static final String WORN = "retromcrenewed.accessories";

    private BloodFiller() {}

    /**
     * @param units blood in units of the blood bar
     * @return what found no place
     */
    public static int fillInventory(EntityPlayer player, int units) {
        if (units <= 0 || player.worldObj.isRemote) return units;
        List<Place> places = new ArrayList<Place>();
        places.add(new Pockets(player));
        addBags(places, player.inventory);
        Object worn = player.getExtendedProperties(WORN);
        if (worn instanceof IInventory) addBags(places, (IInventory) worn);

        List<ItemStack> homeless = new ArrayList<ItemStack>();
        int left = units;
        for (boolean started : new boolean[] { true, false })
            for (Place place : places) if (left > 0) left = place.fill(left, started, homeless);
        for (ItemStack stack : homeless) {
            if (!player.inventory.addItemStackToInventory(stack)) player.dropPlayerItemWithRandomChoice(stack, false);
        }
        if (left < units) {
            player.inventory.markDirty();
            player.inventoryContainer.detectAndSendChanges();
            if (player.openContainer != null) player.openContainer.detectAndSendChanges();
        }
        return left;
    }

    private static void addBags(List<Place> places, IInventory inventory) {
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack != null && stack.stackSize == 1 && stack.getItem() instanceof IItemWithSlots)
                places.add(new Bag(stack));
        }
    }

    /**
     * Fills bottles in a list of slots.
     *
     * @param started  whether to fill up bottles with some blood in them, or empty ones
     * @param homeless gets the filled bottles that came from a stack
     * @return the units that are left
     */
    public static int fill(List<ItemStack> slots, int units, boolean started, List<ItemStack> homeless) {
        for (int slot = 0; slot < slots.size() && units > 0; slot++) {
            ItemStack stack = slots.get(slot);
            while (units > 0 && stack != null && stack.stackSize > 0) {
                int inside = getBlood(stack);
                int capacity = getCapacity(stack);
                if (inside >= capacity || inside > 0 != started) break;
                int added = Math.min(units, capacity - inside);
                units -= added;
                ItemStack filled = withBlood(stack, inside + added);
                if (stack.stackSize == 1) {
                    slots.set(slot, filled);
                    break;
                }
                stack.stackSize--;
                homeless.add(filled);
            }
        }
        return units;
    }

    /** @return 0 for things that take no blood */
    private static int getCapacity(ItemStack stack) {
        if (stack.getItem() == Items.glass_bottle || stack.getItem() instanceof ItemBloodBottle)
            return ItemBloodBottle.MAX_BLOOD;
        return stack.getItem() instanceof ItemBloodFlask ? ItemBloodFlask.CAPACITY : 0;
    }

    private static int getBlood(ItemStack stack) {
        return stack.getItem() instanceof ItemBloodFlask ? ItemBloodFlask.getBlood(stack)
            : ItemBloodBottle.getBlood(stack);
    }

    /** One of the stack with so much blood in it. */
    private static ItemStack withBlood(ItemStack stack, int blood) {
        if (stack.getItem() == Items.glass_bottle) return new ItemStack(ModItems.bloodBottle, 1, blood);
        ItemStack filled = stack.copy();
        filled.stackSize = 1;
        if (filled.getItem() instanceof ItemBloodFlask) ItemBloodFlask.setBlood(filled, blood);
        else ItemBloodBottle.setBlood(filled, blood);
        return filled;
    }

    private interface Place {

        int fill(int units, boolean started, List<ItemStack> homeless);
    }

    /** The hands first, then the rest of the inventory. */
    private static final class Pockets implements Place {

        private final EntityPlayer player;

        private Pockets(EntityPlayer player) {
            this.player = player;
        }

        @Override
        public int fill(int units, boolean started, List<ItemStack> homeless) {
            InventoryPlayer inventory = player.inventory;
            int left = fillSlot(inventory.currentItem, units, started, homeless);
            // Its slot is not counted in the size of the inventory.
            ItemStack second = Offhand.getItem(player);
            if (left > 0 && second != null) {
                List<ItemStack> one = new ArrayList<ItemStack>(Collections.singletonList(second));
                int rest = BloodFiller.fill(one, left, started, homeless);
                if (rest != left) Offhand.setItem(player, one.get(0));
                left = rest;
            }
            for (int slot = 0; slot < inventory.mainInventory.length && left > 0; slot++)
                left = fillSlot(slot, left, started, homeless);
            return left;
        }

        private int fillSlot(int slot, int units, boolean started, List<ItemStack> homeless) {
            if (units <= 0) return units;
            ItemStack stack = player.inventory.getStackInSlot(slot);
            if (stack == null) return units;
            List<ItemStack> one = new ArrayList<ItemStack>(Collections.singletonList(stack));
            int left = BloodFiller.fill(one, units, started, homeless);
            if (left != units) player.inventory.setInventorySlotContents(slot, one.get(0));
            return left;
        }
    }

    private static final class Bag implements Place {

        private final ItemStack holder;

        private Bag(ItemStack holder) {
            this.holder = holder;
        }

        @Override
        public int fill(int units, boolean started, List<ItemStack> homeless) {
            IItemWithSlots bag = (IItemWithSlots) holder.getItem();
            List<ItemStack> contents = new ArrayList<ItemStack>(bag.getContents(holder));
            List<ItemStack> filled = new ArrayList<ItemStack>();
            int left = BloodFiller.fill(contents, units, started, filled);
            if (left == units) return units;
            for (ItemStack stack : filled) if (!putInto(contents, bag, stack)) homeless.add(stack);
            // A bundle takes no half filled bottles, because they do not stack.
            for (int slot = 0; slot < contents.size(); slot++) {
                ItemStack stack = contents.get(slot);
                if (stack == null || bag.accepts(stack)) continue;
                homeless.add(stack);
                contents.set(slot, null);
            }
            bag.setContents(holder, contents);
            return left;
        }
    }

    private static boolean putInto(List<ItemStack> contents, IItemWithSlots bag, ItemStack stack) {
        if (!bag.accepts(stack)) return false;
        int free = -1;
        for (int slot = 0; slot < contents.size(); slot++) {
            ItemStack inside = contents.get(slot);
            if (inside == null) {
                if (free < 0) free = slot;
            } else if (inside.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(inside, stack)
                && inside.stackSize < inside.getMaxStackSize()) {
                    inside.stackSize++;
                    return true;
                }
        }
        if (free < 0) return false;
        contents.set(free, stack);
        return true;
    }
}
