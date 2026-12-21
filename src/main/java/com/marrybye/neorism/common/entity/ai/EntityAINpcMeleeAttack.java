package com.marrybye.neorism.common.entity.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.MathHelper;

import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Reliable melee attack goal for faction NPCs.
 * Unlike vanilla EntityAIAttackOnCollide it does not drop the target when the 1.7.10 path
 * navigator returns null (long distance or blocked path), uses NpcNavigationHelper to keep
 * advancing toward the target and lets obstacle abilities (doors, ladders, bridges, bat flight)
 * engage at the barrier. It also respects UnreachableTargetTracker.
 */
public class EntityAINpcMeleeAttack extends EntityAIBase {

    private static final int ATTACK_COOLDOWN_TICKS = 20;
    private static final int REPATH_INTERVAL_TICKS = 8;
    private static final double LEASH_WITHOUT_RAID_SQ = 64.0D * 64.0D;

    private final EntityCreature attacker;
    private final double speedTowardsTarget;
    private int attackTick;
    private int repathTick;

    public EntityAINpcMeleeAttack(EntityCreature attacker, double speedTowardsTarget) {
        this.attacker = attacker;
        this.speedTowardsTarget = speedTowardsTarget;
        this.setMutexBits(3);
    }

    private boolean isCaptureActive() {
        if (!(this.attacker instanceof IVillageCaptureEntity)) return false;
        IVillageCaptureEntity capture = (IVillageCaptureEntity) this.attacker;
        if (!capture.isAttackingVillage() && !capture.isDefendingVillage()) return false;
        ICaptureAttributes info = capture.getCaptureInfo();
        if (info instanceof TileEntityTotem) {
            return ((TileEntityTotem) info).isRaidActive();
        }
        return true;
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase target = this.attacker.getAttackTarget();
        if (target == null || !target.isEntityAlive()) return false;
        if (!this.attacker.canAttackClass(target.getClass())) return false;
        return !UnreachableTargetTracker.isIgnored(this.attacker, target);
    }

    @Override
    public boolean continueExecuting() {
        EntityLivingBase target = this.attacker.getAttackTarget();
        if (target == null || !target.isEntityAlive()) return false;
        if (!this.attacker.canAttackClass(target.getClass())) return false;
        if (UnreachableTargetTracker.isIgnored(this.attacker, target)) return false;
        if (!isCaptureActive() && this.attacker.hasHome()
            && this.attacker.getDistanceSqToEntity(target) > LEASH_WITHOUT_RAID_SQ) {
            return this.attacker.isWithinHomeDistance(
                MathHelper.floor_double(target.posX),
                MathHelper.floor_double(target.posY),
                MathHelper.floor_double(target.posZ));
        }
        return true;
    }

    @Override
    public void startExecuting() {
        this.repathTick = 0;
        this.attackTick = 0;
    }

    @Override
    public void resetTask() {
        this.attacker.getNavigator()
            .clearPathEntity();
        this.repathTick = 0;
    }

    @Override
    public void updateTask() {
        EntityLivingBase target = this.attacker.getAttackTarget();
        if (target == null) return;

        this.attacker.getLookHelper()
            .setLookPositionWithEntity(target, 30.0F, 30.0F);
        double distSq = this.attacker.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        double attackRangeSq = (double) (this.attacker.width * 2.0F * this.attacker.width * 2.0F + target.width);

        boolean flyingBat = this.attacker instanceof EntityVampireBase
            && ((EntityVampireBase) this.attacker).isBatLeaping();
        if (!flyingBat && --this.repathTick <= 0) {
            this.repathTick = REPATH_INTERVAL_TICKS + this.attacker.getRNG()
                .nextInt(4);
            boolean moved = NpcNavigationHelper.tryMoveToTargetStepped(this.attacker, target, this.speedTowardsTarget);
            if (distSq > attackRangeSq && !this.attacker.isOnLadder()
                && this.attacker.getNavigator()
                    .noPath()) {
                // Even without a path, press toward the barrier so doors/gates/ladders/bridges/leap trigger.
                if (!moved) {
                    this.attacker.getMoveHelper()
                        .setMoveTo(target.posX, target.boundingBox.minY, target.posZ, this.speedTowardsTarget);
                }
            }
        }

        this.attackTick = Math.max(this.attackTick - 1, 0);
        if (distSq <= attackRangeSq && this.attackTick <= 0) {
            this.attackTick = ATTACK_COOLDOWN_TICKS;
            this.attacker.attackEntityAsMob(target);
            if (this.attacker.worldObj != null) {
                this.attacker.getEntityData()
                    .setLong("NeorismNpcLastAttackTick", this.attacker.worldObj.getTotalWorldTime());
            }
        }
    }
}
