package com.marrybye.neorism.common.util;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidHandler;

import com.marrybye.neorism.common.core.ModFluids;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.items.ItemBloodBottle;
import com.marrybye.neorism.common.items.ItemBloodFlask;

/** Buckets, bottles and flasks in the hand of a player who clicks on a block with blood in it. */
public final class BloodTransfer {

    /** Fluid in one unit of the blood bar. */
    public static final int UNIT = 100;

    private BloodTransfer() {}

    /** @return whether blood went from the held item into the tank or back */
    public static boolean useHeldItem(World world, int x, int y, int z, EntityPlayer player, IFluidHandler tank) {
        ItemStack held = player.getHeldItem();
        if (held == null) return false;
        boolean poured;
        if (isBloodBucket(held)) {
            if (fill(tank, FluidContainerRegistry.BUCKET_VOLUME, false) < FluidContainerRegistry.BUCKET_VOLUME)
                return false;
            fill(tank, FluidContainerRegistry.BUCKET_VOLUME, true);
            replaceOne(player, held, new ItemStack(Items.bucket));
            poured = true;
        } else if (held.getItem() == Items.bucket) {
            if (getAmount(tank) < FluidContainerRegistry.BUCKET_VOLUME) return false;
            tank.drain(ForgeDirection.UNKNOWN, FluidContainerRegistry.BUCKET_VOLUME, true);
            replaceOne(player, held, new ItemStack(ModFluids.bloodBucket));
            poured = false;
        } else {
            int capacity = getCapacity(held);
            if (capacity == 0) return false;
            int inside = held.getItem() instanceof ItemBloodFlask ? ItemBloodFlask.getBlood(held)
                : ItemBloodBottle.getBlood(held);
            int moved = -pour(tank, inside);
            poured = moved != 0;
            if (!poured) moved = take(tank, capacity - inside);
            if (moved == 0) return false;
            ItemStack changed = held.getItem() == Items.glass_bottle ? new ItemStack(ModItems.bloodBottle)
                : held.copy();
            changed.stackSize = 1;
            if (changed.getItem() instanceof ItemBloodFlask) ItemBloodFlask.setBlood(changed, inside + moved);
            else ItemBloodBottle.setBlood(changed, inside + moved);
            replaceOne(player, held, changed);
        }
        world.playSoundEffect(
            x + 0.5D,
            y + 0.5D,
            z + 0.5D,
            poured ? "liquid.water" : "game.potion.smash",
            0.8F,
            poured ? 1.0F : 1.2F);
        return true;
    }

    /** @return the units that went into the tank, only whole ones */
    private static int pour(IFluidHandler tank, int units) {
        int accepted = fill(tank, units * UNIT, false) / UNIT;
        return accepted > 0 ? fill(tank, accepted * UNIT, true) / UNIT : 0;
    }

    private static int take(IFluidHandler tank, int units) {
        int available = Math.min(units, getAmount(tank) / UNIT);
        if (available <= 0) return 0;
        FluidStack drained = tank.drain(ForgeDirection.UNKNOWN, available * UNIT, true);
        return drained == null ? 0 : drained.amount / UNIT;
    }

    private static int fill(IFluidHandler tank, int amount, boolean really) {
        return amount <= 0 ? 0
            : tank.fill(ForgeDirection.UNKNOWN, new FluidStack(ModFluids.fluidBlood, amount), really);
    }

    private static int getAmount(IFluidHandler tank) {
        FluidTankInfo info = tank.getTankInfo(ForgeDirection.UNKNOWN)[0];
        return info.fluid == null ? 0 : info.fluid.amount;
    }

    private static int getCapacity(ItemStack stack) {
        if (stack.getItem() == Items.glass_bottle || stack.getItem() instanceof ItemBloodBottle)
            return ItemBloodBottle.MAX_BLOOD;
        return stack.getItem() instanceof ItemBloodFlask ? ItemBloodFlask.CAPACITY : 0;
    }

    /** Also the bucket of another mod, if the fluid is theirs in this world. */
    private static boolean isBloodBucket(ItemStack stack) {
        if (stack.getItem() == ModFluids.bloodBucket) return true;
        if (!FluidContainerRegistry.isBucket(stack)) return false;
        FluidStack fluid = FluidContainerRegistry.getFluidForFilledItem(stack);
        return fluid != null && ModFluids.isBlood(fluid.getFluid());
    }

    private static void replaceOne(EntityPlayer player, ItemStack held, ItemStack changed) {
        if (player.capabilities.isCreativeMode) return;
        if (held.stackSize <= 1) {
            player.inventory.setInventorySlotContents(player.inventory.currentItem, changed);
        } else {
            held.stackSize--;
            if (!player.inventory.addItemStackToInventory(changed))
                player.dropPlayerItemWithRandomChoice(changed, false);
        }
        player.inventoryContainer.detectAndSendChanges();
    }
}
