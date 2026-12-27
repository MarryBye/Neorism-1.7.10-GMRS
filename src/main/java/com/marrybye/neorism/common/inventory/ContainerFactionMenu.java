package com.marrybye.neorism.common.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.items.ItemRefinement;
import com.marrybye.neorism.common.items.RefinementRegistry;
import com.marrybye.neorism.common.util.Helper;

/** The faction menu: three accessories of a vampire and the inventory. */
public class ContainerFactionMenu extends Container {

    public static final int REFINEMENTS = 3;
    public static final int REFINEMENT_X = 58;
    public static final int REFINEMENT_Y = 8;
    private static final int INVENTORY_X = 37;
    private static final int INVENTORY_Y = 124;
    private static final int HOTBAR_Y = 182;
    private static final int HOTBAR_START = REFINEMENTS + 27;

    public ContainerFactionMenu(EntityPlayer player) {
        InventoryPlayer inventory = player.inventory;
        IInventory worn = new Refinements(player);
        for (int slot = 0; slot < REFINEMENTS; slot++)
            addSlotToContainer(new RefinementSlot(worn, player, slot, REFINEMENT_X, REFINEMENT_Y + slot * 18));
        for (int slot = 0; slot < 27; slot++)
            addSlotToContainer(new Slot(inventory, slot + 9, INVENTORY_X + slot % 9 * 18, INVENTORY_Y + slot / 9 * 18));
        for (int slot = 0; slot < 9; slot++)
            addSlotToContainer(new Slot(inventory, slot, INVENTORY_X + slot * 18, HOTBAR_Y));
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return player.isEntityAlive();
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = (Slot) this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return null;
        ItemStack stack = slot.getStack();
        ItemStack before = stack.copy();
        int end = this.inventorySlots.size();
        boolean moved;
        if (index < REFINEMENTS) {
            moved = mergeItemStack(stack, REFINEMENTS, end, false);
        } else {
            moved = wear(stack);
            if (!moved) moved = index < HOTBAR_START ? mergeItemStack(stack, HOTBAR_START, end, false)
                : mergeItemStack(stack, REFINEMENTS, HOTBAR_START, false);
        }
        if (!moved) return null;
        if (stack.stackSize <= 0) slot.putStack(null);
        else slot.onSlotChanged();
        return before;
    }

    /** {@code mergeItemStack} does not ask the slots what they take. */
    private boolean wear(ItemStack stack) {
        for (int index = 0; index < REFINEMENTS; index++) {
            Slot slot = (Slot) this.inventorySlots.get(index);
            if (slot.getHasStack() || !slot.isItemValid(stack)) continue;
            slot.putStack(stack.splitStack(1));
            return true;
        }
        return false;
    }

    private static final class RefinementSlot extends Slot {

        private final EntityPlayer player;

        private RefinementSlot(IInventory inventory, EntityPlayer player, int index, int x, int y) {
            super(inventory, index, x, y);
            this.player = player;
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return Helper.isVampire(this.player) && fits(getSlotIndex(), stack);
        }

        @Override
        public int getSlotStackLimit() {
            return 1;
        }
    }

    /** The slots are in the order of the types: amulet, ring, belt. */
    public static boolean fits(int slot, ItemStack stack) {
        return stack != null && stack.getItem() instanceof ItemRefinement
            && ((ItemRefinement) stack.getItem()).getAccessoryType()
                .ordinal() == slot;
    }

    /** What the player wears; the data of the faction keeps it. */
    private static final class Refinements implements IInventory {

        private final EntityPlayer player;
        private final FactionPlayerHandler worn;

        private Refinements(EntityPlayer player) {
            this.player = player;
            this.worn = FactionPlayerHandler.get(player);
        }

        @Override
        public int getSizeInventory() {
            return REFINEMENTS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return this.worn == null ? null : this.worn.getRefinement(slot);
        }

        @Override
        public ItemStack decrStackSize(int slot, int count) {
            ItemStack stack = getStackInSlot(slot);
            if (stack != null && count > 0) setInventorySlotContents(slot, null);
            return stack;
        }

        @Override
        public ItemStack getStackInSlotOnClosing(int slot) {
            return null;
        }

        @Override
        public void setInventorySlotContents(int slot, ItemStack stack) {
            if (this.worn == null) return;
            RefinementRegistry.ensureRefinement(stack);
            this.worn.setRefinement(slot, stack);
            this.worn.onRefinementsChanged();
        }

        @Override
        public String getInventoryName() {
            return "container.neorism.faction_menu";
        }

        @Override
        public boolean hasCustomInventoryName() {
            return false;
        }

        @Override
        public int getInventoryStackLimit() {
            return 1;
        }

        @Override
        public void markDirty() {}

        @Override
        public boolean isUseableByPlayer(EntityPlayer user) {
            return user == this.player;
        }

        @Override
        public void openInventory() {}

        @Override
        public void closeInventory() {}

        @Override
        public boolean isItemValidForSlot(int slot, ItemStack stack) {
            return fits(slot, stack);
        }
    }
}
