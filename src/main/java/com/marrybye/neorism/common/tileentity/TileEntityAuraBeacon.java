package com.marrybye.neorism.common.tileentity;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.common.blocks.BlockAuraBeacon;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.util.Helper;

/**
 * Applies periodic area buffs for Sunscreen Beacon and Vampire Beacon.
 */
public class TileEntityAuraBeacon extends TileEntity {

    private boolean vampireAura;

    public TileEntityAuraBeacon() {
        this(false);
    }

    public TileEntityAuraBeacon(boolean vampireAura) {
        this.vampireAura = vampireAura;
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setBoolean("vampireAura", this.vampireAura);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        if (tag.hasKey("vampireAura")) {
            this.vampireAura = tag.getBoolean("vampireAura");
        }
    }

    @SuppressWarnings("unchecked")
    @Override
    public void updateEntity() {
        super.updateEntity();
        if (worldObj == null || worldObj.isRemote) return;
        if (worldObj.getBlock(xCoord, yCoord, zCoord) instanceof BlockAuraBeacon) {
            this.vampireAura = ((BlockAuraBeacon) worldObj.getBlock(xCoord, yCoord, zCoord)).vampireAura;
        }
        if (worldObj.getTotalWorldTime() % 20 != 0) return;
        double r = 8.0D;
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(
            xCoord + 0.5D - r,
            yCoord - 2.0D,
            zCoord + 0.5D - r,
            xCoord + 0.5D + r,
            yCoord + 4.0D,
            zCoord + 0.5D + r);
        List<EntityPlayer> players = worldObj.getEntitiesWithinAABB(EntityPlayer.class, area);
        for (EntityPlayer player : players) {
            if (vampireAura) {
                if (Helper.isVampire(player)) {
                    player.addPotionEffect(new PotionEffect(Potion.regeneration.id, 60, 0, true));
                }
            } else {
                player.addPotionEffect(new PotionEffect(ModPotions.sunscreen.id, 60, 0, true));
            }
        }
    }
}
