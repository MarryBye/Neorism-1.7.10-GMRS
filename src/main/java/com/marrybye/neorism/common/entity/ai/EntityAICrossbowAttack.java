package com.marrybye.neorism.common.entity.ai;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.projectile.EntityQuarrel;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * AI task for hunter marksmen using crossbows to maintain tactical distance and shoot quarrels.
 */
public class EntityAICrossbowAttack extends EntityAIBase {

    private static final int REPATH_INTERVAL_TICKS = 8;

    private final EntityCreature hunter;
    private final double moveSpeedAmp;
    private int attackCooldown;
    private final float maxAttackDistance;
    private int seeTime;
    private int repathTick;

    public EntityAICrossbowAttack(EntityCreature hunter, double speed, float maxDistance) {
        this.hunter = hunter;
        this.moveSpeedAmp = speed;
        this.maxAttackDistance = maxDistance;
        this.attackCooldown = 30;
        this.setMutexBits(3);
    }

    @Override
    public boolean shouldExecute() {
        EntityLivingBase target = hunter.getAttackTarget();
        if (target == null || !target.isEntityAlive()) {
            return false;
        }
        if (UnreachableTargetTracker.isIgnored(hunter, target)) {
            return false;
        }
        // Let the melee goal take over when an enemy gets into point-blank range.
        if (hunter.getDistanceSqToEntity(target) < 9.0D) {
            return false;
        }
        ItemStack held = hunter.getHeldItem();
        return held != null && held.getItem() instanceof com.marrybye.neorism.common.items.ItemCrossbow;
    }

    @Override
    public boolean continueExecuting() {
        return shouldExecute();
    }

    @Override
    public void startExecuting() {
        this.repathTick = 0;
    }

    @Override
    public void resetTask() {
        this.seeTime = 0;
        this.attackCooldown = 30;
        this.repathTick = 0;
    }

    @Override
    public void updateTask() {
        EntityLivingBase target = hunter.getAttackTarget();
        if (target == null) return;

        double distSq = hunter.getDistanceSq(target.posX, target.boundingBox.minY, target.posZ);
        boolean canSee = hunter.getEntitySenses()
            .canSee(target);

        if (canSee) {
            this.seeTime++;
        } else {
            this.seeTime = 0;
        }

        // Tactical positioning: shoot when in range with clear sight, otherwise advance toward the
        // enemy through stepped navigation instead of standing still outside follow range.
        if (distSq <= (double) (this.maxAttackDistance * this.maxAttackDistance) && this.seeTime >= 10) {
            hunter.getNavigator()
                .clearPathEntity();
            this.repathTick = 0;
        } else {
            if (--this.repathTick <= 0) {
                this.repathTick = REPATH_INTERVAL_TICKS;
                boolean moved = NpcNavigationHelper.tryMoveToTargetStepped(hunter, target, this.moveSpeedAmp);
                if (!moved) {
                    hunter.getMoveHelper()
                        .setMoveTo(target.posX, target.boundingBox.minY, target.posZ, this.moveSpeedAmp);
                }
            }
        }

        hunter.getLookHelper()
            .setLookPositionWithEntity(target, 30.0F, 30.0F);

        if (--this.attackCooldown <= 0) {
            if (canSee) {
                // Shoot crossbow quarrel
                shootQuarrel(target);
                this.attackCooldown = NpcBalance.getShotPause(
                    32 + hunter.getRNG()
                        .nextInt(10));
            }
        }
    }

    private void shootQuarrel(EntityLivingBase target) {
        EntityQuarrel quarrel = new EntityQuarrel(hunter.worldObj, hunter, target, 1.8F, 3.0F);
        // Scale quarrel damage by the hunter's attackDamage attribute (including village/raid scaling).
        net.minecraft.entity.ai.attributes.IAttributeInstance atk = hunter
            .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.attackDamage);
        if (atk != null) {
            quarrel.setDamage(Math.max(2.0D, atk.getAttributeValue() * 0.72D) * NpcBalance.getDamageFactor(hunter));
        }
        hunter.worldObj.playSoundAtEntity(
            hunter,
            "random.bow",
            1.0F,
            1.0F / (hunter.getRNG()
                .nextFloat() * 0.4F + 0.8F));
        hunter.worldObj.spawnEntityInWorld(quarrel);
        hunter.swingItem();
        if (hunter.worldObj != null) {
            hunter.getEntityData()
                .setLong("NeorismNpcLastAttackTick", hunter.worldObj.getTotalWorldTime());
        }

        ModLogger.ai(
            "Hunter marksman %s fired quarrel at %s (distance=%.1f)",
            hunter.getCommandSenderName(),
            target.getCommandSenderName(),
            Math.sqrt(hunter.getDistanceSqToEntity(target)));
    }
}
