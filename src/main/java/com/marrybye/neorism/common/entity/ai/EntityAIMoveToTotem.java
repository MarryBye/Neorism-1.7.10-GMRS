package com.marrybye.neorism.common.entity.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.MathHelper;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Moves village capture attackers/defenders toward the faction totem when no enemy is in aggro range.
 * Combat AI keeps priority while a live attack target exists; once the target dies this goal resumes
 * marching toward the totem.
 */
public class EntityAIMoveToTotem extends EntityAIBase {

    private static final double STOP_DISTANCE_SQ = 9.0D;

    private final EntityCreature creature;
    private final IVillageCaptureEntity captureEntity;
    private int pathTick = 0;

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
        return target != null && target.isEntityAlive();
    }

    private double distanceSqToTotem() {
        ICaptureAttributes info = this.captureEntity.getCaptureInfo();
        if (info == null) return 0.0D;
        double dx = info.getX() + 0.5D - this.creature.posX;
        double dz = info.getZ() + 0.5D - this.creature.posZ;
        return dx * dx + dz * dz;
    }

    @Override
    public boolean shouldExecute() {
        if (!isCaptureActive() || hasLiveTarget()) return false;
        return distanceSqToTotem() > STOP_DISTANCE_SQ;
    }

    @Override
    public boolean continueExecuting() {
        if (!isCaptureActive() || hasLiveTarget()) return false;
        return distanceSqToTotem() > STOP_DISTANCE_SQ;
    }

    @Override
    public void startExecuting() {
        this.pathTick = 0;
        moveTowardTotem();
    }

    @Override
    public void updateTask() {
        if (++this.pathTick % 20 == 0 || this.creature.getNavigator()
            .noPath()) {
            moveTowardTotem();
        }
    }

    private void moveTowardTotem() {
        ICaptureAttributes info = this.captureEntity.getCaptureInfo();
        if (info == null) return;
        double centerX = info.getX() + 0.5D;
        double centerZ = info.getZ() + 0.5D;
        double dx = this.creature.posX - centerX;
        double dz = this.creature.posZ - centerZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        double targetX = centerX;
        double targetZ = centerZ;
        double targetY = info.getY() - 1;
        if (length > 20.0D) {
            // Step toward the totem in chunks smaller than followRange (30) so 1.7.10 PathNavigate never fails.
            double step = 20.0D;
            targetX = this.creature.posX - (dx / length) * step;
            targetZ = this.creature.posZ - (dz / length) * step;
            targetY = this.creature.worldObj
                .getTopSolidOrLiquidBlock(MathHelper.floor_double(targetX), MathHelper.floor_double(targetZ));
        } else if (length > 0.01D) {
            // Aim for the walkable ring around the totem base instead of the solid totem block itself.
            targetX = centerX + (dx / length) * 1.5D;
            targetZ = centerZ + (dz / length) * 1.5D;
        }
        this.creature.getNavigator()
            .tryMoveToXYZ(targetX, targetY, targetZ, 1.0D);
    }
}
