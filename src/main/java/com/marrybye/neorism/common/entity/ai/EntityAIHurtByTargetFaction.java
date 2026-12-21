package com.marrybye.neorism.common.entity.ai;

import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAITarget;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.hunter.EntityHunterBase;
import com.marrybye.neorism.common.entity.hunter.EntityHunterTrainer;
import com.marrybye.neorism.common.entity.hunter.EntityTaskmaster;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;
import com.marrybye.neorism.common.entity.vampire.EntityVampireTaskmaster;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

/**
 * Canonical port of HunterHurtByTargetGoal and VampireHurtByTargetGoal, extended with Neutral
 * mercenary behaviour. Prevents friendly fire infighting between same-faction NPCs (e.g. Hunter
 * crossbow hits) and alerts nearby allies of the same faction when attacked by an enemy.
 */
public class EntityAIHurtByTargetFaction extends EntityAITarget {

    private final IFaction faction;
    private int revengeTimerOld;

    public EntityAIHurtByTargetFaction(EntityCreature creature, IFaction faction) {
        super(creature, false);
        this.faction = faction;
        this.setMutexBits(1);
    }

    public static boolean isSameFactionMob(EntityLivingBase self, EntityLivingBase other, IFaction faction) {
        if (self == null || other == null) return false;
        if (self == other) return true;

        // Active raid sides override normal peacetime faction relationships.
        if (self.worldObj != null && self.worldObj == other.worldObj) {
            TileEntityTotem raidTotem = TileEntityTotem
                .getRaidTotemNear(self.worldObj, self.posX, self.posY, self.posZ, 64.0D);
            if (raidTotem != null) {
                int selfSide = raidTotem.getRaidSide(self);
                if (selfSide != 0) {
                    int otherSide = raidTotem.getRaidSide(other);
                    if (otherSide == selfSide) return true;
                    if (otherSide != 0) return false;
                }
            }
        }

        if (other instanceof EntityPlayer) {
            return false;
        }
        if (faction == ModFactions.HUNTER) {
            return Helper.isHunter(other) || other instanceof IHunterEntity;
        }
        if (faction == ModFactions.VAMPIRE) {
            // Canonical VampireBaronEntity: Barons can duel other Barons, but normal vampires never fight vampires
            if (self instanceof EntityVampireBaron && other instanceof EntityVampireBaron) {
                return false;
            }
            return Helper.isVampire(other) || other instanceof IVampireEntity;
        }
        if (faction == ModFactions.NEUTRAL) {
            if (other instanceof EntityNeutralMercenary) return true;
            if (other instanceof IHunterEntity || Helper.isHunter(other)) return true;
            if (other instanceof EntityIronGolem) {
                return EntityAIGolemDefense.getGolemFaction((EntityIronGolem) other) != TileEntityTotem.FACTION_VAMPIRE;
            }
            return false;
        }
        return false;
    }

    @Override
    public boolean shouldExecute() {
        int timer = this.taskOwner.func_142015_aE();
        EntityLivingBase attacker = this.taskOwner.getAITarget();
        if (timer == this.revengeTimerOld || attacker == null || !attacker.isEntityAlive()) {
            return false;
        }
        // Ignore friendly fire from fellow faction NPCs
        if (isSameFactionMob(this.taskOwner, attacker, this.faction)) {
            this.taskOwner.setRevengeTarget(null);
            return false;
        }
        if (UnreachableTargetTracker.isIgnored(this.taskOwner, attacker)) {
            return false;
        }
        if (attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.isCreativeMode) {
            return false;
        }
        if (!this.taskOwner.canAttackClass(attacker.getClass())) return false;
        double range = this.getTargetDistance();
        if (this.taskOwner.getDistanceSqToEntity(attacker) > range * range) return false;
        EntityLivingBase current = this.taskOwner.getAttackTarget();
        if (current != null && current.isEntityAlive() && current != attacker) {
            // Only switch target if the attacker is closer than our current target.
            double curDist = this.taskOwner.getDistanceSqToEntity(current);
            double atkDist = this.taskOwner.getDistanceSqToEntity(attacker);
            if (atkDist > curDist * 0.85D && atkDist > 36.0D) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean continueExecuting() {
        EntityLivingBase target = this.taskOwner.getAttackTarget();
        if (target != null && UnreachableTargetTracker.isIgnored(this.taskOwner, target)) {
            return false;
        }
        return super.continueExecuting();
    }

    @Override
    @SuppressWarnings("unchecked")
    public void startExecuting() {
        EntityLivingBase attacker = this.taskOwner.getAITarget();
        this.revengeTimerOld = this.taskOwner.func_142015_aE();
        if (attacker == null || isSameFactionMob(this.taskOwner, attacker, this.faction)
            || UnreachableTargetTracker.isIgnored(this.taskOwner, attacker)) {
            return;
        }

        this.taskOwner.setAttackTarget(attacker);
        double dist = this.getTargetDistance();
        AxisAlignedBB alertBox = AxisAlignedBB.getBoundingBox(
            this.taskOwner.posX - dist,
            this.taskOwner.posY - 10.0D,
            this.taskOwner.posZ - dist,
            this.taskOwner.posX + dist,
            this.taskOwner.posY + 10.0D,
            this.taskOwner.posZ + dist);

        if (this.faction == ModFactions.HUNTER) {
            if (Helper.isHunter(attacker)) {
                super.startExecuting();
                return;
            }
            // Canonical HunterHurtByTargetGoal: alert Basic and Advanced Hunters (excluding utility NPCs)
            List<EntityHunterBase> allies = this.taskOwner.worldObj
                .getEntitiesWithinAABB(EntityHunterBase.class, alertBox);
            for (EntityHunterBase ally : allies) {
                if (ally != this.taskOwner && !(ally instanceof EntityHunterTrainer)
                    && !(ally instanceof EntityTaskmaster)
                    && ally.getAttackTarget() == null
                    && !isSameFactionMob(ally, attacker, this.faction)
                    && !UnreachableTargetTracker.isIgnored(ally, attacker)) {
                    ally.setAttackTarget(attacker);
                }
            }
        } else if (this.faction == ModFactions.VAMPIRE) {
            if (Helper.isVampire(attacker)) {
                super.startExecuting();
                return;
            }
            // Canonical VampireHurtByTargetGoal: alert Basic and Advanced Vampires (excluding Barons/utility)
            List<EntityVampireBase> allies = this.taskOwner.worldObj
                .getEntitiesWithinAABB(EntityVampireBase.class, alertBox);
            for (EntityVampireBase ally : allies) {
                if (ally != this.taskOwner && !(ally instanceof EntityVampireBaron)
                    && !(ally instanceof EntityVampireTaskmaster)
                    && ally.getAttackTarget() == null
                    && !isSameFactionMob(ally, attacker, this.faction)
                    && !UnreachableTargetTracker.isIgnored(ally, attacker)) {
                    ally.setAttackTarget(attacker);
                }
            }
        } else if (this.faction == ModFactions.NEUTRAL) {
            List<EntityNeutralMercenary> allies = this.taskOwner.worldObj
                .getEntitiesWithinAABB(EntityNeutralMercenary.class, alertBox);
            for (EntityNeutralMercenary ally : allies) {
                if (ally != this.taskOwner && ally.getAttackTarget() == null
                    && !isSameFactionMob(ally, attacker, this.faction)
                    && !UnreachableTargetTracker.isIgnored(ally, attacker)) {
                    ally.setAttackTarget(attacker);
                }
            }
        }

        super.startExecuting();
    }
}
