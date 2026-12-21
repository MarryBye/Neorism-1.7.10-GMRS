package com.marrybye.neorism.common.entity.ai;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.util.MathHelper;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

/**
 * Replacement for vanilla EntityAIAttackOnCollide on Iron Golems.
 * Vanilla 1.7.10 resets the golem attack animation every tick because its attack cooldown
 * check always succeeds, and its chase aborts at the home radius and only repaths while
 * the target is visible. This goal keeps a proper 24-tick cooldown so animation and damage
 * stay in sync, uses stepped navigation when the target is far or around a corner, and
 * respects UnreachableTargetTracker.
 */
public class EntityAIGolemAttackOnCollide extends EntityAIBase {

    private static final int ATTACK_COOLDOWN_TICKS = 24;
    private static final int REPATH_INTERVAL_TICKS = 7;
    private static final double PEACETIME_LEASH_SQ = 36.0D * 36.0D;

    private final EntityIronGolem golem;
    private final double speedTowardsTarget;
    private int attackTick;
    private int repathTick;

    public EntityAIGolemAttackOnCollide(EntityIronGolem golem, double speedTowardsTarget) {
        this.golem = golem;
        this.speedTowardsTarget = speedTowardsTarget;
        this.setMutexBits(3);
    }

    private boolean isRaidActiveNearby() {
        if (this.golem.worldObj == null) return false;
        TileEntityTotem totem = TileEntityTotem
            .getRaidTotemNear(this.golem.worldObj, this.golem.posX, this.golem.posY, this.golem.posZ, 64.0D);
        return totem != null && totem.isRaidActive();
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase target = this.golem.getAttackTarget();
        if (target == null || !target.isEntityAlive()) return false;
        if (!this.golem.canAttackClass(target.getClass())) return false;
        return !UnreachableTargetTracker.isIgnored(this.golem, target);
    }

    @Override
    public boolean continueExecuting() {
        EntityLivingBase target = this.golem.getAttackTarget();
        if (target == null || !target.isEntityAlive()) return false;
        if (!this.golem.canAttackClass(target.getClass())) return false;
        if (UnreachableTargetTracker.isIgnored(this.golem, target)) return false;
        if (isRaidActiveNearby()) return true;
        double distSq = this.golem.getDistanceSqToEntity(target);
        if (distSq <= PEACETIME_LEASH_SQ) return true;
        return this.golem.isWithinHomeDistance(
            MathHelper.floor_double(target.posX),
            MathHelper.floor_double(target.posY),
            MathHelper.floor_double(target.posZ));
    }

    @Override
    public void startExecuting() {
        this.repathTick = 0;
        this.attackTick = 0;
    }

    @Override
    public void resetTask() {
        this.golem.getNavigator()
            .clearPathEntity();
        this.repathTick = 0;
    }

    @Override
    public void updateTask() {
        EntityLivingBase target = this.golem.getAttackTarget();
        if (target == null) return;
        this.golem.getLookHelper()
            .setLookPositionWithEntity(target, 30.0F, 30.0F);
        double distSq = this.golem.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        double attackRangeSq = (double) (this.golem.width * 2.0F * this.golem.width * 2.0F + target.width);

        if (--this.repathTick <= 0) {
            this.repathTick = REPATH_INTERVAL_TICKS + this.golem.getRNG()
                .nextInt(4);
            boolean moved = NpcNavigationHelper.tryMoveToTargetStepped(this.golem, target, this.speedTowardsTarget);
            if (!moved && distSq > attackRangeSq) {
                this.golem.getMoveHelper()
                    .setMoveTo(target.posX, target.boundingBox.minY, target.posZ, this.speedTowardsTarget);
            }
        }

        this.attackTick = Math.max(this.attackTick - 1, 0);
        if (distSq <= attackRangeSq && this.attackTick <= 0) {
            this.attackTick = ATTACK_COOLDOWN_TICKS;
            this.golem.attackEntityAsMob(target);
            if (this.golem.worldObj != null) {
                this.golem.getEntityData()
                    .setLong("NeorismGolemLastAttackTick", this.golem.worldObj.getTotalWorldTime());
            }
        }
    }
}
