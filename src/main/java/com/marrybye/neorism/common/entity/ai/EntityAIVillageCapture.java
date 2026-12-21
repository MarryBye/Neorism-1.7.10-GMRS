package com.marrybye.neorism.common.entity.ai;

import java.util.List;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

import de.teamlapen.faction.api.factions.IPlayableFaction;
import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Target acquisition for village capture attackers and defenders.
 * Finds enemy combatants/players within aggro radius while EntityAIMoveToTotem keeps the NPC advancing
 * toward the totem; after the fight the NPC resumes marching toward the totem.
 */
public class EntityAIVillageCapture extends EntityAIBase {

    private static final double LEASH_DISTANCE_SQ = 6400.0D;

    private final EntityCreature creature;
    private final IVillageCaptureEntity captureEntity;
    private EntityLivingBase targetMob;
    private long nextSearchTick = 0L;
    private int retargetTick = 0;

    public EntityAIVillageCapture(EntityCreature creature) {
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

    @Override
    public boolean shouldExecute() {
        if (!isCaptureActive()) return false;
        if (this.creature.ticksExisted < this.nextSearchTick) return false;
        this.nextSearchTick = this.creature.ticksExisted + 10L;
        this.targetMob = findVillageRaidTarget(this.captureEntity.getCaptureInfo());
        return this.targetMob != null;
    }

    @Override
    public boolean continueExecuting() {
        if (!isCaptureActive()) return false;
        if (this.targetMob == null || !this.targetMob.isEntityAlive()) return false;
        if (UnreachableTargetTracker.isIgnored(this.creature, this.targetMob)) return false;
        return this.creature.getDistanceSqToEntity(this.targetMob) <= LEASH_DISTANCE_SQ;
    }

    @Override
    public void startExecuting() {
        this.retargetTick = 0;
        this.creature.setAttackTarget(this.targetMob);
    }

    @Override
    public void updateTask() {
        if (++this.retargetTick % 15 == 0) {
            EntityLivingBase nearest = findVillageRaidTarget(this.captureEntity.getCaptureInfo());
            if (nearest != null && nearest != this.targetMob) {
                double curDist = this.targetMob != null ? this.creature.getDistanceSqToEntity(this.targetMob)
                    : Double.MAX_VALUE;
                double newDist = this.creature.getDistanceSqToEntity(nearest);
                // Switch immediately if a much closer enemy is nearby so mobs never run past nearby attackers.
                if (newDist < curDist * 0.6D || (newDist < 36.0D && curDist > 49.0D)) {
                    this.targetMob = nearest;
                    this.creature.setAttackTarget(nearest);
                }
            }
        }
    }

    @Override
    public void resetTask() {
        if (this.targetMob != null && this.creature.getAttackTarget() == this.targetMob) {
            this.creature.setAttackTarget(null);
        }
        this.targetMob = null;
    }

    @SuppressWarnings("unchecked")
    private EntityLivingBase findVillageRaidTarget(ICaptureAttributes info) {
        if (info == null) return null;

        // Scan the entire village raid area so combatants always hunt down remaining enemies instead of idling.
        AxisAlignedBB search = info.getVillageArea()
            .expand(32.0D, 24.0D, 32.0D);
        List<EntityLivingBase> list = this.creature.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search);
        EntityLivingBase closest = null;
        double closestDist = Double.MAX_VALUE;

        for (EntityLivingBase candidate : list) {
            if (candidate == this.creature || !candidate.isEntityAlive()) continue;
            if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) continue;
            if (UnreachableTargetTracker.isIgnored(this.creature, candidate)) continue;

            if (isValidRaidTarget(candidate, info)) {
                double d = this.creature.getDistanceSqToEntity(candidate);
                if (d < closestDist) {
                    closestDist = d;
                    closest = candidate;
                }
            }
        }
        return closest;
    }

    private boolean isValidRaidTarget(EntityLivingBase candidate, ICaptureAttributes info) {
        boolean attacking = this.captureEntity.isAttackingVillage();
        IPlayableFaction myFaction = attacking ? info.getAttackingFaction() : info.getDefendingFaction();

        if (candidate instanceof EntityVillager) {
            return false;
        }

        if (info instanceof TileEntityTotem) {
            TileEntityTotem totem = (TileEntityTotem) info;
            int side = totem.getRaidSide(candidate);
            boolean enemySide = attacking ? side < 0 : side > 0;
            if (enemySide) {
                if (candidate instanceof EntityPlayer) {
                    EntityPlayer player = (EntityPlayer) candidate;
                    if (myFaction == ModFactions.HUNTER && !Helper.appearsAsVampire(player, this.creature)) {
                        return false;
                    }
                    if (myFaction == ModFactions.VAMPIRE && Helper.isHunter(player) && isDisguisedAsHunter(player)) {
                        return false;
                    }
                }
                return true;
            }
            return false;
        }

        // Fallback for non-totem ICaptureAttributes implementations.
        if (myFaction == null) return false;
        if (myFaction == ModFactions.VAMPIRE) {
            if (candidate instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) candidate;
                if (Helper.isHunter(player)) return !isDisguisedAsHunter(player);
            }
            if (candidate instanceof IHunterEntity || Helper.isHunter(candidate)) {
                return true;
            }
            if (candidate instanceof EntityPlayer && Helper.isVampire(candidate)) {
                return false;
            }
            if (candidate instanceof EntityIronGolem && info.getDefendingFaction() != ModFactions.VAMPIRE) {
                return true;
            }
        } else if (myFaction == ModFactions.HUNTER) {
            if (candidate instanceof EntityPlayer) {
                return Helper.appearsAsVampire(candidate, this.creature);
            }
            if (candidate instanceof IVampireEntity) {
                return true;
            }
        }
        return false;
    }

    private boolean isDisguisedAsHunter(EntityPlayer player) {
        com.marrybye.neorism.common.faction.FactionPlayerHandler fph = com.marrybye.neorism.common.faction.FactionPlayerHandler
            .get(player);
        return fph != null && fph.isDisguised();
    }
}
