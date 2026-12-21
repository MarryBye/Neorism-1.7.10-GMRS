package com.marrybye.neorism.common.entity.ai;

import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Priority 4 movement for village capture attackers/defenders, plus long-range raid interception.
 * When no live target is in combat range the NPC marches toward the totem ring through stepped
 * waypoints, patrols the ring instead of clumping up, and periodically scans the whole raid area
 * for distant enemies so it advances toward fights happening 50-60 blocks away.
 */
public class EntityAIMoveToTotem extends EntityAIBase {

    private static final int PATH_INTERVAL_TICKS = 20;
    private static final int INTERCEPT_SCAN_INTERVAL = 40;
    private static final int PATROL_INTERVAL_TICKS = 35;
    private static final int INTERCEPT_TIMEOUT_TICKS = 100;
    private static final double NEAR_TOTEM_SCAN_SQ = 100.0D; // 10 blocks
    private static final double PATROL_OUTER_SQ = 64.0D; // 8 blocks

    private final EntityCreature creature;
    private final IVillageCaptureEntity captureEntity;
    private int pathTick = 0;
    private int scanTick = 0;
    private int patrolTick = 0;
    private boolean patrolSelected = false;
    private double patrolX;
    private double patrolY;
    private double patrolZ;
    private EntityLivingBase interceptTarget;
    private int interceptTicks = 0;

    public EntityAIMoveToTotem(EntityCreature creature) {
        this.creature = creature;
        this.captureEntity = (IVillageCaptureEntity) creature;
        this.setMutexBits(1);
    }

    private boolean isCaptureActive() {
        if (!this.captureEntity.isAttackingVillage() && !this.captureEntity.isDefendingVillage()) {
            return false;
        }
        ICaptureAttributes info = this.captureEntity.getCaptureInfo();
        if (info == null) return false;
        if (info instanceof TileEntityTotem && !((TileEntityTotem) info).isRaidActive()) {
            this.captureEntity.stopVillageAttackDefense();
            return false;
        }
        return true;
    }

    private boolean hasLiveTarget() {
        EntityLivingBase target = this.creature.getAttackTarget();
        if (target == null) return false;
        if (!target.isEntityAlive() || UnreachableTargetTracker.isIgnored(this.creature, target)) {
            if (this.creature.getAttackTarget() == target) {
                this.creature.setAttackTarget(null);
            }
            return false;
        }
        return true;
    }

    private double distanceSqToTotem(ICaptureAttributes info) {
        double dx = info.getX() + 0.5D - this.creature.posX;
        double dz = info.getZ() + 0.5D - this.creature.posZ;
        return dx * dx + dz * dz;
    }

    @Override
    public boolean shouldExecute() {
        return isCaptureActive() && !hasLiveTarget();
    }

    @Override
    public boolean continueExecuting() {
        return isCaptureActive() && !hasLiveTarget();
    }

    @Override
    public void startExecuting() {
        this.pathTick = 0;
        this.scanTick = 0;
        this.patrolTick = 0;
        this.patrolSelected = false;
        clearIntercept();
    }

    @Override
    public void resetTask() {
        clearIntercept();
        if (this.creature != null) {
            this.creature.getEntityData()
                .setLong("NeorismRaidMoveTick", 0L);
        }
    }

    @Override
    public void updateTask() {
        ICaptureAttributes info = this.captureEntity.getCaptureInfo();
        if (info == null) return;

        if (handleIntercept(info)) return;

        double distSqTotem = distanceSqToTotem(info);
        if (++this.scanTick >= INTERCEPT_SCAN_INTERVAL) {
            this.scanTick = 0;
            if (distSqTotem <= NEAR_TOTEM_SCAN_SQ) {
                EntityLivingBase enemy = findDistantRaidEnemy(info);
                if (enemy != null) {
                    if (this.creature.getDistanceSqToEntity(enemy)
                        <= EntityAIVillageCapture.SCAN_RADIUS * EntityAIVillageCapture.SCAN_RADIUS) {
                        // Capture task will lock onto it; set directly for immediate reaction.
                        if (!UnreachableTargetTracker.isIgnored(this.creature, enemy)) {
                            this.creature.setAttackTarget(enemy);
                        }
                        return;
                    }
                    this.interceptTarget = enemy;
                    this.interceptTicks = 0;
                    this.pathTick = 0;
                    handleIntercept(info);
                    return;
                }
            }
        }

        if (distSqTotem > 36.0D) {
            // Priority 4: march toward the totem ring (radius ~3) instead of the solid totem block.
            this.patrolSelected = false;
            if (--this.pathTick <= 0 || (this.creature.getNavigator()
                .noPath() && this.pathTick <= 15)) {
                this.pathTick = PATH_INTERVAL_TICKS;
                moveToTotemRing(info, 3.0D);
            }
            return;
        }

        // Near the totem: patrol the 3..8 block ring and keep scanning for enemies.
        if (distSqTotem <= PATROL_OUTER_SQ) {
            if (++this.patrolTick >= PATROL_INTERVAL_TICKS) {
                this.patrolTick = 0;
                this.patrolSelected = false;
            }
            if (!this.patrolSelected) {
                selectPatrolPoint(info);
                this.patrolSelected = true;
                this.pathTick = PATH_INTERVAL_TICKS;
                moveStepped(this.patrolX, this.patrolY, this.patrolZ, 1.0D);
            } else {
                double patrolDx = this.patrolX - this.creature.posX;
                double patrolDz = this.patrolZ - this.creature.posZ;
                if (patrolDx * patrolDx + patrolDz * patrolDz <= 4.0D) {
                    selectPatrolPoint(info);
                    this.patrolTick = 0;
                    this.pathTick = PATH_INTERVAL_TICKS;
                    moveStepped(this.patrolX, this.patrolY, this.patrolZ, 1.0D);
                } else if (--this.pathTick <= 0 || (this.creature.getNavigator()
                    .noPath() && this.pathTick <= 15)) {
                        this.pathTick = PATH_INTERVAL_TICKS;
                        moveStepped(this.patrolX, this.patrolY, this.patrolZ, 1.0D);
                    }
            }
        }
    }

    private boolean handleIntercept(ICaptureAttributes info) {
        if (this.interceptTarget == null) return false;
        EntityLivingBase enemy = this.interceptTarget;
        if (!enemy.isEntityAlive() || UnreachableTargetTracker.isIgnored(this.creature, enemy)
            || !EntityAIVillageCapture.isValidRaidTarget(this.creature, this.captureEntity, info, enemy)) {
            clearIntercept();
            return false;
        }
        double distSq = this.creature.getDistanceSqToEntity(enemy);
        if (distSq <= EntityAIVillageCapture.SCAN_RADIUS * EntityAIVillageCapture.SCAN_RADIUS) {
            clearIntercept();
            if (!UnreachableTargetTracker.isIgnored(this.creature, enemy)) {
                this.creature.setAttackTarget(enemy);
            }
            return true;
        }
        this.interceptTicks++;
        if (this.interceptTicks > INTERCEPT_TIMEOUT_TICKS) {
            // Intercept did not help within 5 seconds: drop it and return to the totem.
            clearIntercept();
            this.pathTick = 0;
            return false;
        }
        if (--this.pathTick <= 0) {
            this.pathTick = 15;
            moveStepped(enemy.posX, enemy.boundingBox.minY, enemy.posZ, 1.05D);
        }
        return true;
    }

    private void clearIntercept() {
        this.interceptTarget = null;
        this.interceptTicks = 0;
    }

    @SuppressWarnings("unchecked")
    private EntityLivingBase findDistantRaidEnemy(ICaptureAttributes info) {
        AxisAlignedBB area = info.getVillageArea()
            .expand(32.0D, 24.0D, 32.0D);
        List<EntityLivingBase> list = this.creature.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area);
        EntityLivingBase best = null;
        double bestDistSq = Double.MAX_VALUE;
        for (EntityLivingBase candidate : list) {
            if (candidate == this.creature || !candidate.isEntityAlive()) continue;
            if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) continue;
            if (UnreachableTargetTracker.isIgnored(this.creature, candidate)) continue;
            if (Math.abs(candidate.posY - info.getY()) > 16.0D) continue;
            if (!EntityAIVillageCapture.isValidRaidTarget(this.creature, this.captureEntity, info, candidate)) {
                continue;
            }
            double d = this.creature.getDistanceSqToEntity(candidate);
            if (d < bestDistSq) {
                bestDistSq = d;
                best = candidate;
            }
        }
        return best;
    }

    private void moveToTotemRing(ICaptureAttributes info, double ringRadius) {
        double centerX = info.getX() + 0.5D;
        double centerZ = info.getZ() + 0.5D;
        double dx = this.creature.posX - centerX;
        double dz = this.creature.posZ - centerZ;
        double len = Math.sqrt(dx * dx + dz * dz);
        double targetX;
        double targetZ;
        if (len < 0.1D) {
            double angle = this.creature.getRNG()
                .nextDouble() * Math.PI * 2.0D;
            targetX = centerX + Math.cos(angle) * ringRadius;
            targetZ = centerZ + Math.sin(angle) * ringRadius;
        } else {
            targetX = centerX + (dx / len) * ringRadius;
            targetZ = centerZ + (dz / len) * ringRadius;
        }
        moveStepped(targetX, info.getY(), targetZ, 1.05D);
    }

    private void moveStepped(double x, double y, double z, double speed) {
        net.minecraft.nbt.NBTTagCompound data = this.creature.getEntityData();
        data.setDouble("NeorismRaidMoveX", x);
        data.setDouble("NeorismRaidMoveY", y);
        data.setDouble("NeorismRaidMoveZ", z);
        if (this.creature.worldObj != null) {
            data.setLong("NeorismRaidMoveTick", this.creature.worldObj.getTotalWorldTime());
        }
        if (!NpcNavigationHelper.tryMoveToPositionStepped(this.creature, x, y, z, speed)) {
            this.creature.getMoveHelper()
                .setMoveTo(x, y, z, speed);
        }
    }

    private void selectPatrolPoint(ICaptureAttributes info) {
        double centerX = info.getX() + 0.5D;
        double centerZ = info.getZ() + 0.5D;
        double curAngle = Math.atan2(this.creature.posZ - centerZ, this.creature.posX - centerX);
        double delta = Math.toRadians(
            55.0D + this.creature.getRNG()
                .nextInt(90));
        if (this.creature.getRNG()
            .nextBoolean()) {
            delta = -delta;
        }
        double angle = curAngle + delta;
        double radius = 3.0D + this.creature.getRNG()
            .nextDouble() * 5.0D;
        this.patrolX = centerX + Math.cos(angle) * radius;
        this.patrolY = info.getY();
        this.patrolZ = centerZ + Math.sin(angle) * radius;
    }
}
