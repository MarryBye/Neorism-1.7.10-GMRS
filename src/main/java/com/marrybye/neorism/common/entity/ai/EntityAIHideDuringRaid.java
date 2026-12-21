package com.marrybye.neorism.common.entity.ai;

import java.util.List;

import net.minecraft.block.BlockDoor;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.MathHelper;
import net.minecraft.village.Village;
import net.minecraft.village.VillageDoorInfo;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

/**
 * Sends villagers into the nearest registered house interior while their village is under an active raid.
 * The goal keeps the villager inside until the raid ends, preventing normal wander/trade tasks from
 * pulling them back into the fighting.
 */
public class EntityAIHideDuringRaid extends EntityAIBase {

    private final EntityVillager villager;
    private VillageDoorInfo doorInfo;
    private TileEntityTotem raidTotem;
    private int searchCooldown = 0;
    private int repathCooldown = 0;

    public EntityAIHideDuringRaid(EntityVillager villager) {
        this.villager = villager;
        this.setMutexBits(1);
    }

    public static void ensureGoal(EntityVillager villager) {
        if (villager == null) return;
        for (EntityAITasks.EntityAITaskEntry entry : villager.tasks.taskEntries) {
            if (entry.action instanceof EntityAIHideDuringRaid) return;
        }
        villager.tasks.addTask(0, new EntityAIHideDuringRaid(villager));
    }

    @Override
    public boolean shouldExecute() {
        if (this.villager.worldObj == null || this.villager.worldObj.isRemote) return false;
        if (this.searchCooldown > 0) {
            this.searchCooldown--;
        } else {
            this.searchCooldown = 10;
            this.raidTotem = TileEntityTotem.getRaidTotemNear(
                this.villager.worldObj,
                this.villager.posX,
                this.villager.posY,
                this.villager.posZ,
                24.0D);
            if (this.raidTotem == null || !this.raidTotem.isRaidActive()) {
                this.doorInfo = null;
            } else if (this.doorInfo == null || !isDoorValid(this.doorInfo)) {
                this.doorInfo = findNearestDoor();
            }
        }
        return this.raidTotem != null && this.raidTotem.isRaidActive() && this.doorInfo != null;
    }

    @Override
    public boolean continueExecuting() {
        if (this.raidTotem == null || this.raidTotem.isInvalid() || !this.raidTotem.isRaidActive()) {
            return false;
        }
        return this.doorInfo != null;
    }

    @Override
    public void startExecuting() {
        this.repathCooldown = 0;
        moveToInside();
    }

    @Override
    public void updateTask() {
        if (this.doorInfo == null) return;
        double dx = this.villager.posX - (this.doorInfo.getInsidePosX() + 0.5D);
        double dz = this.villager.posZ - (this.doorInfo.getInsidePosZ() + 0.5D);
        double distSq = dx * dx + dz * dz;
        if (distSq > 4.0D && (this.villager.getNavigator()
            .noPath() || ++this.repathCooldown >= 40)) {
            this.repathCooldown = 0;
            moveToInside();
        }
    }

    @Override
    public void resetTask() {
        this.doorInfo = null;
        this.raidTotem = null;
        this.searchCooldown = 10;
    }

    private void moveToInside() {
        if (this.doorInfo == null) return;
        this.villager.getNavigator()
            .tryMoveToXYZ(
                this.doorInfo.getInsidePosX() + 0.5D,
                this.doorInfo.getInsidePosY(),
                this.doorInfo.getInsidePosZ() + 0.5D,
                1.1D);
    }

    private boolean isDoorValid(VillageDoorInfo info) {
        return info != null && this.villager.worldObj.getBlock(info.posX, info.posY, info.posZ) instanceof BlockDoor;
    }

    private VillageDoorInfo findNearestDoor() {
        int x = MathHelper.floor_double(this.villager.posX);
        int y = MathHelper.floor_double(this.villager.posY);
        int z = MathHelper.floor_double(this.villager.posZ);
        if (this.villager.worldObj.villageCollectionObj == null) return null;
        Village village = this.villager.worldObj.villageCollectionObj.findNearestVillage(x, y, z, 64);
        if (village == null) return null;
        @SuppressWarnings("unchecked")
        List<VillageDoorInfo> doors = village.getVillageDoorInfoList();
        VillageDoorInfo nearest = null;
        double bestDistSq = Double.MAX_VALUE;
        for (VillageDoorInfo info : doors) {
            if (!isDoorValid(info)) continue;
            double dx = info.getInsidePosX() + 0.5D - this.villager.posX;
            double dy = info.getInsidePosY() - this.villager.posY;
            double dz = info.getInsidePosZ() + 0.5D - this.villager.posZ;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                nearest = info;
            }
        }
        return nearest;
    }
}
