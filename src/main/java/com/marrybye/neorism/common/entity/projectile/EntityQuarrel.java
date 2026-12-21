package com.marrybye.neorism.common.entity.projectile;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModItems;

/**
 * Quarrel bolt fired from Hunter Crossbows.
 * Features higher velocity, flatter trajectory, selectable quarrel type, and bonus damage against vampires.
 */
public class EntityQuarrel extends EntityArrow {

    private static final int DW_QUARREL_TYPE = 17;
    private boolean heavy = false;
    private int quarrelType = 0;
    private int stuckTicks = 0;

    public EntityQuarrel(World world) {
        super(world);
    }

    public EntityQuarrel(World world, double x, double y, double z) {
        super(world, x, y, z);
    }

    public EntityQuarrel(World world, EntityLivingBase shooter, float velocity, boolean heavy) {
        this(world, shooter, velocity, heavy ? 1 : 0);
    }

    public EntityQuarrel(World world, EntityLivingBase shooter, float velocity, int quarrelType) {
        super(world, shooter, velocity);
        this.canBePickedUp = (shooter instanceof EntityPlayer && ((EntityPlayer) shooter).capabilities.isCreativeMode)
            ? 2
            : 1;
        setQuarrelType(quarrelType);
        if (this.quarrelType == 1) {
            this.setDamage(this.getDamage() * 1.5D);
        }
    }

    public EntityQuarrel(World world, EntityLivingBase shooter, EntityLivingBase target, float velocity,
        float inaccuracy) {
        super(world, shooter, target, velocity, inaccuracy);
        this.canBePickedUp = (shooter instanceof EntityPlayer && ((EntityPlayer) shooter).capabilities.isCreativeMode)
            ? 2
            : 1;
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(DW_QUARREL_TYPE, Byte.valueOf((byte) 93));
    }

    public int getQuarrelType() {
        if (this.worldObj != null && this.worldObj.isRemote) {
            int value = this.dataWatcher.getWatchableObjectByte(DW_QUARREL_TYPE);
            if (value == 93) return this.quarrelType;
            return value;
        }
        return this.quarrelType;
    }

    public void setQuarrelType(int type) {
        this.quarrelType = Math.max(0, Math.min(6, type));
        this.heavy = this.quarrelType == 1;
        if (this.dataWatcher != null) {
            this.dataWatcher.updateObject(DW_QUARREL_TYPE, Byte.valueOf((byte) this.quarrelType));
        }
    }

    public boolean isHeavy() {
        return getQuarrelType() == 1;
    }

    public void setHeavy(boolean heavy) {
        setQuarrelType(heavy ? 1 : 0);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setInteger("quarrelType", getQuarrelType());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        setQuarrelType(tag.hasKey("quarrelType") ? tag.getInteger("quarrelType") : (tag.getBoolean("heavy") ? 1 : 0));
    }

    @Override
    public void onCollideWithPlayer(EntityPlayer player) {
        if (this.worldObj.isRemote) return;
        if (this.arrowShake > 0) return;
        boolean stopped = this.onGround || this.stuckTicks > 0
            || (this.motionX * this.motionX + this.motionY * this.motionY + this.motionZ * this.motionZ < 0.001D
                && this.ticksExisted > 3);
        if (!stopped) return;
        if (this.canBePickedUp != 1 && !(this.canBePickedUp == 2 && player.capabilities.isCreativeMode)) return;
        ItemStack stack = new ItemStack(ModItems.quarrel, 1, getQuarrelType());
        if (!player.inventory.addItemStackToInventory(stack)) return;
        this.worldObj.playSoundAtEntity(
            player,
            "random.pop",
            0.2F,
            ((this.rand.nextFloat() - this.rand.nextFloat()) * 0.7F + 1.0F) * 2.0F);
        player.onItemPickup(this, 1);
        this.setDead();
    }

    @Override
    public void onUpdate() {
        double prevX = this.posX;
        double prevY = this.posY;
        double prevZ = this.posZ;
        super.onUpdate();
        if (this.worldObj != null && !this.worldObj.isRemote && this.ticksExisted > 2) {
            if (this.posX == prevX && this.posY == prevY && this.posZ == prevZ) {
                this.stuckTicks++;
            } else {
                this.stuckTicks = 0;
            }
        }
        if (this.worldObj != null && this.worldObj.isRemote && !this.onGround && this.stuckTicks == 0) {
            this.worldObj.spawnParticle("crit", this.posX, this.posY, this.posZ, 0.0D, 0.0D, 0.0D);
        }
    }
}
