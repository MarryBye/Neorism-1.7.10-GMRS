package com.marrybye.neorism.common.entity.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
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
import com.marrybye.neorism.common.entity.hunter.EntityHunterTrainer;
import com.marrybye.neorism.common.entity.hunter.EntityTaskmaster;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityVampireTaskmaster;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

import de.teamlapen.faction.api.factions.IPlayableFaction;
import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Raid target acquisition for village capture attackers and defenders.
 * Scans a strict 32-block radius around the NPC: priority 1 is the nearest enemy with direct
 * access (path or clear line of sight), priority 2 the nearest remaining enemy even behind
 * obstacles. Enemies further than 36 blocks are never assigned as combat targets; long-range
 * interception and marching toward the totem are delegated to EntityAIMoveToTotem.
 */
public class EntityAIVillageCapture extends EntityAIBase {

    public static final double SCAN_RADIUS = 32.0D;
    private static final double SCAN_RADIUS_SQ = SCAN_RADIUS * SCAN_RADIUS;
    private static final double LEASH_DISTANCE_SQ = 44.0D * 44.0D;

    private final EntityCreature creature;
    private final IVillageCaptureEntity captureEntity;
    private EntityLivingBase targetMob;
    private long nextSearchTick = 0L;
    private int retargetTick = 0;
    private boolean targetDirect = true;

    private static final class TargetChoice {

        final EntityLivingBase target;
        final boolean direct;

        TargetChoice(EntityLivingBase target, boolean direct) {
            this.target = target;
            this.direct = direct;
        }
    }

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
        this.nextSearchTick = this.creature.ticksExisted + 8L;
        TargetChoice choice = findBestTarget(this.captureEntity.getCaptureInfo());
        if (choice == null) {
            this.targetMob = null;
            return false;
        }
        this.targetMob = choice.target;
        this.targetDirect = choice.direct;
        return true;
    }

    @Override
    public boolean continueExecuting() {
        if (!isCaptureActive()) return false;
        if (this.targetMob == null || !this.targetMob.isEntityAlive()) return false;
        if (this.targetMob instanceof EntityPlayer && ((EntityPlayer) this.targetMob).capabilities.isCreativeMode) {
            return false;
        }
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
        if (++this.retargetTick % 12 == 0) {
            TargetChoice choice = findBestTarget(this.captureEntity.getCaptureInfo());
            if (choice == null) return;
            EntityLivingBase candidate = choice.target;
            if (candidate == this.targetMob) {
                this.targetDirect = choice.direct;
                return;
            }
            double curDist = this.targetMob != null && this.targetMob.isEntityAlive()
                ? this.creature.getDistanceSqToEntity(this.targetMob)
                : Double.MAX_VALUE;
            double newDist = this.creature.getDistanceSqToEntity(candidate);
            boolean currentInvalid = this.targetMob == null || !this.targetMob.isEntityAlive();
            // Prioritize switching to a directly reachable enemy while stuck with a hard-to-reach one.
            boolean easierTarget = choice.direct && !this.targetDirect;
            boolean muchCloser = newDist < curDist * 0.6D;
            boolean closeThreat = newDist < 81.0D && curDist > 625.0D;
            if (currentInvalid || easierTarget || muchCloser || closeThreat) {
                this.targetMob = candidate;
                this.targetDirect = choice.direct;
                this.creature.setAttackTarget(candidate);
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
    private TargetChoice findBestTarget(ICaptureAttributes info) {
        if (info == null) return null;

        AxisAlignedBB search = this.creature.boundingBox.expand(SCAN_RADIUS, 16.0D, SCAN_RADIUS);
        List<EntityLivingBase> list = this.creature.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search);
        List<EntityLivingBase> candidates = new ArrayList<EntityLivingBase>();

        for (EntityLivingBase candidate : list) {
            if (candidate == this.creature || !candidate.isEntityAlive()) continue;
            if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) continue;
            if (UnreachableTargetTracker.isIgnored(this.creature, candidate)) continue;
            double distSq = this.creature.getDistanceSqToEntity(candidate);
            if (distSq > SCAN_RADIUS_SQ) continue;
            if (isValidRaidTarget(this.creature, this.captureEntity, info, candidate)) {
                candidates.add(candidate);
            }
        }

        if (!candidates.isEmpty()) {
            Collections.sort(candidates, new Comparator<EntityLivingBase>() {

                @Override
                public int compare(EntityLivingBase a, EntityLivingBase b) {
                    return Double.compare(
                        EntityAIVillageCapture.this.creature.getDistanceSqToEntity(a),
                        EntityAIVillageCapture.this.creature.getDistanceSqToEntity(b));
                }
            });

            // Priority 1: nearest enemy with direct access (sight within vertical reach or a real path).
            for (EntityLivingBase candidate : candidates) {
                double distSq = this.creature.getDistanceSqToEntity(candidate);
                boolean sightDirect = this.creature.canEntityBeSeen(candidate)
                    && Math.abs(candidate.posY - this.creature.posY) <= 3.0D;
                if (sightDirect || NpcNavigationHelper.hasDirectPath(this.creature, candidate)) {
                    return new TargetChoice(candidate, true);
                }
                if (distSq > SCAN_RADIUS_SQ) break;
            }
            // Priority 2: nearest enemy in 32 blocks even in a hard-to-reach spot.
            return new TargetChoice(candidates.get(0), false);
        }

        // No raid participant nearby: fall back to retaliating against whoever attacked us.
        EntityLivingBase attacker = this.creature.getAITarget();
        if (attacker != null && attacker != this.creature
            && attacker.isEntityAlive()
            && this.creature.getDistanceSqToEntity(attacker) <= 36.0D * 36.0D
            && !UnreachableTargetTracker.isIgnored(this.creature, attacker)
            && isValidSelfDefenseTarget(attacker)) {
            return new TargetChoice(attacker, false);
        }
        return null;
    }

    private boolean isValidSelfDefenseTarget(EntityLivingBase candidate) {
        if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) return false;
        if (candidate instanceof EntityVillager) return false;
        if (candidate instanceof EntityTaskmaster || candidate instanceof EntityHunterTrainer
            || candidate instanceof EntityVampireTaskmaster) {
            return false;
        }
        boolean selfVampire = this.creature instanceof IVampireEntity || Helper.isVampire(this.creature);
        if (selfVampire && (candidate instanceof IVampireEntity || Helper.isVampire(candidate))) {
            return false;
        }
        boolean selfHunter = this.creature instanceof IHunterEntity || Helper.isHunter(this.creature);
        if (selfHunter && (candidate instanceof IHunterEntity || Helper.isHunter(candidate))) {
            return false;
        }
        if (this.creature instanceof EntityNeutralMercenary) {
            if (candidate instanceof EntityNeutralMercenary) return false;
            if (candidate instanceof IHunterEntity || Helper.isHunter(candidate)) return false;
            if (candidate instanceof EntityIronGolem
                && EntityAIGolemDefense.getGolemFaction((EntityIronGolem) candidate)
                    != TileEntityTotem.FACTION_VAMPIRE) {
                return false;
            }
        }
        return true;
    }

    public static boolean isValidRaidTarget(EntityCreature creature, IVillageCaptureEntity captureEntity,
        ICaptureAttributes info, EntityLivingBase candidate) {
        if (candidate == null || !candidate.isEntityAlive()) return false;
        boolean attacking = captureEntity.isAttackingVillage();
        IPlayableFaction myFaction = attacking ? info.getAttackingFaction() : info.getDefendingFaction();

        if (candidate instanceof EntityVillager) {
            return false;
        }
        if (candidate instanceof EntityTaskmaster || candidate instanceof EntityHunterTrainer
            || candidate instanceof EntityVampireTaskmaster) {
            return false;
        }

        if (info instanceof TileEntityTotem) {
            TileEntityTotem totem = (TileEntityTotem) info;
            int side = totem.getRaidSide(candidate);
            boolean enemySide = attacking ? side < 0 : side > 0;
            if (enemySide) {
                if (candidate instanceof EntityPlayer) {
                    EntityPlayer player = (EntityPlayer) candidate;
                    if (myFaction == ModFactions.HUNTER && !Helper.appearsAsVampire(player, creature)) {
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
                return Helper.appearsAsVampire(candidate, creature);
            }
            if (candidate instanceof IVampireEntity) {
                return true;
            }
        }
        return false;
    }

    private static boolean isDisguisedAsHunter(EntityPlayer player) {
        com.marrybye.neorism.common.faction.FactionPlayerHandler fph = com.marrybye.neorism.common.faction.FactionPlayerHandler
            .get(player);
        return fph != null && fph.isDisguised();
    }
}
