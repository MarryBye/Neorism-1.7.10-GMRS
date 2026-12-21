package com.marrybye.neorism.common.entity.ai;

import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
import com.marrybye.neorism.common.events.VillageFactionHandler;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

/**
 * Smart village-defense AI for Iron Golems (without wall-climbing or block placement).
 * Preserves vanilla hostility toward zombies/skeletons/IMob while adding:
 * - 360-degree enemy detection (including raiders behind the golem and Hunter raiders).
 * - Automatic retargeting to much closer attackers so the golem never stalls when flanked.
 * - Unreachable/underground target blacklisting via UnreachableTargetTracker.
 * - Advancing toward the village totem during an active raid when no enemy is engaged.
 */
public final class EntityAIGolemDefense {

    private static final String AI_INJECTED_TAG = "NeorismSmartGolemAI";

    private EntityAIGolemDefense() {}

    /**
     * Safely attaches smart combat/raid/gate AI goals to an Iron Golem once, keeping all vanilla
     * monster-defense AI goals intact.
     */
    public static void ensureSmartAI(EntityIronGolem golem) {
        if (golem == null || golem.worldObj == null || golem.worldObj.isRemote) return;
        if (golem.getEntityData()
            .getBoolean(AI_INJECTED_TAG)) {
            return;
        }
        golem.getEntityData()
            .setBoolean(AI_INJECTED_TAG, true);

        golem.getNavigator()
            .setEnterDoors(true);
        golem.tasks.addTask(1, new EntityAIOpenDoorAndGate(golem));
        golem.tasks.addTask(3, new MoveToTotemGoal(golem));
        golem.targetTasks.addTask(1, new SmartTargetGoal(golem));
    }

    /**
     * 360-degree nearest-enemy target acquisition & unreachable-target recovery for village Iron Golems.
     */
    public static class SmartTargetGoal extends EntityAIBase {

        private static final double PEACETIME_SCAN_RADIUS = 28.0D;
        private static final double LEASH_DISTANCE_SQ = 4900.0D;

        private final EntityIronGolem golem;
        private EntityLivingBase targetMob;
        private int searchCooldown = 0;
        private int retargetTick = 0;
        private int unreachableTicks = 0;

        public SmartTargetGoal(EntityIronGolem golem) {
            this.golem = golem;
            this.setMutexBits(1);
        }

        @Override
        public boolean shouldExecute() {
            if (!this.golem.isEntityAlive()) return false;
            if (--this.searchCooldown > 0) return false;
            this.searchCooldown = 10;
            this.targetMob = findBestTarget();
            return this.targetMob != null;
        }

        @Override
        public boolean continueExecuting() {
            if (!this.golem.isEntityAlive() || this.targetMob == null || !this.targetMob.isEntityAlive()) {
                return false;
            }
            if (this.targetMob instanceof EntityPlayer && ((EntityPlayer) this.targetMob).capabilities.isCreativeMode) {
                return false;
            }
            if (UnreachableTargetTracker.isIgnored(this.golem, this.targetMob)) {
                return false;
            }
            return this.golem.getDistanceSqToEntity(this.targetMob) <= LEASH_DISTANCE_SQ;
        }

        @Override
        public void startExecuting() {
            this.retargetTick = 0;
            this.unreachableTicks = 0;
            this.golem.setAttackTarget(this.targetMob);
        }

        @Override
        public void resetTask() {
            if (this.targetMob != null && this.golem.getAttackTarget() == this.targetMob) {
                this.golem.setAttackTarget(null);
            }
            this.targetMob = null;
            this.unreachableTicks = 0;
        }

        @Override
        public void updateTask() {
            if (this.targetMob == null) return;

            // Track unreachable underground/obstructed targets so the golem switches instead of stalling
            boolean canSee = this.golem.canEntityBeSeen(this.targetMob);
            double verticalGap = Math.abs(this.targetMob.posY - this.golem.posY);
            if (!canSee && (this.golem.getNavigator()
                .noPath() || verticalGap > 4.5D)) {
                this.unreachableTicks += verticalGap > 8.0D ? 2 : 1;
                if (this.unreachableTicks >= 70) {
                    UnreachableTargetTracker.ignore(this.golem, this.targetMob, 300);
                    this.unreachableTicks = 0;
                    return;
                }
            } else if (canSee) {
                this.unreachableTicks = Math.max(0, this.unreachableTicks - 2);
            }

            // Periodically switch to a much closer enemy (e.g. an attacker hitting from behind)
            if (++this.retargetTick % 15 == 0) {
                EntityLivingBase nearest = findBestTarget();
                if (nearest != null && nearest != this.targetMob) {
                    double curDist = this.golem.getDistanceSqToEntity(this.targetMob);
                    double newDist = this.golem.getDistanceSqToEntity(nearest);
                    if (newDist < curDist * 0.55D || (newDist < 25.0D && curDist > 36.0D)) {
                        this.targetMob = nearest;
                        this.unreachableTicks = 0;
                        this.golem.setAttackTarget(nearest);
                    }
                }
            }
        }

        @SuppressWarnings("unchecked")
        private EntityLivingBase findBestTarget() {
            if (this.golem.worldObj == null) return null;

            TileEntityTotem totem = VillageFactionHandler
                .getNearbyTotem(this.golem.worldObj, this.golem.posX, this.golem.posY, this.golem.posZ, 80.0D);
            boolean raidActive = totem != null && totem.isRaidActive();
            int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;

            AxisAlignedBB search = raidActive ? totem.getVillageArea()
                .expand(32.0D, 24.0D, 32.0D)
                : this.golem.boundingBox.expand(PEACETIME_SCAN_RADIUS, 12.0D, PEACETIME_SCAN_RADIUS);

            List<EntityLivingBase> list = this.golem.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search);
            EntityLivingBase best = null;
            double bestDistSq = Double.MAX_VALUE;

            for (EntityLivingBase candidate : list) {
                if (candidate == this.golem || !candidate.isEntityAlive()) continue;
                if (candidate instanceof EntityVillager || candidate instanceof EntityIronGolem) continue;
                if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) {
                    continue;
                }
                if (UnreachableTargetTracker.isIgnored(this.golem, candidate)) continue;

                if (isHostileToGolem(candidate, totem, raidActive, controlling)) {
                    double d = this.golem.getDistanceSqToEntity(candidate);
                    if (d < bestDistSq) {
                        bestDistSq = d;
                        best = candidate;
                    }
                }
            }
            return best;
        }

        private boolean isHostileToGolem(EntityLivingBase candidate, TileEntityTotem totem, boolean raidActive,
            int controlling) {
            if (raidActive && totem != null) {
                int side = totem.getRaidSide(candidate);
                // Defending village: engage all attacking faction combatants (vampires OR hunters, including players)
                if (controlling != TileEntityTotem.FACTION_VAMPIRE && side > 0) {
                    return true;
                }
                if (controlling == TileEntityTotem.FACTION_VAMPIRE && side > 0) {
                    return true;
                }
            }

            if (controlling == TileEntityTotem.FACTION_VAMPIRE) {
                // Vampire-controlled village: ignore vampires, fight hunters and vanilla hostile monsters
                if (candidate instanceof IVampireEntity || Helper.isVampire(candidate)) {
                    return false;
                }
                if (candidate instanceof IHunterEntity) {
                    return true;
                }
            } else {
                // Neutral or Hunter village: fight vampires (not converted villagers) and vanilla hostile monsters
                if (candidate instanceof IVampireEntity && !(candidate instanceof EntityConvertedVillager)) {
                    return true;
                }
                if (candidate instanceof EntityPlayer && Helper.appearsAsVampire(candidate, this.golem)) {
                    return true;
                }
            }

            // Preserve classic village defense against zombies, skeletons, spiders, etc.
            return candidate instanceof IMob && !(candidate instanceof net.minecraft.entity.monster.EntityCreeper);
        }
    }

    /**
     * Moves the golem toward the village totem during an active raid when no enemy is currently engaged.
     */
    public static class MoveToTotemGoal extends EntityAIBase {

        private static final double STOP_DISTANCE_SQ = 16.0D;

        private final EntityIronGolem golem;
        private TileEntityTotem activeTotem;
        private int pathTick = 0;

        public MoveToTotemGoal(EntityIronGolem golem) {
            this.golem = golem;
            this.setMutexBits(1);
        }

        private boolean hasLiveTarget() {
            EntityLivingBase target = this.golem.getAttackTarget();
            return target != null && target.isEntityAlive();
        }

        @Override
        public boolean shouldExecute() {
            if (hasLiveTarget() || this.golem.worldObj == null) return false;
            TileEntityTotem totem = TileEntityTotem
                .getRaidTotemNear(this.golem.worldObj, this.golem.posX, this.golem.posY, this.golem.posZ, 32.0D);
            if (totem == null || !totem.isRaidActive()) return false;
            double dx = totem.xCoord + 0.5D - this.golem.posX;
            double dz = totem.zCoord + 0.5D - this.golem.posZ;
            if (dx * dx + dz * dz <= STOP_DISTANCE_SQ) return false;
            this.activeTotem = totem;
            return true;
        }

        @Override
        public boolean continueExecuting() {
            if (hasLiveTarget() || this.activeTotem == null
                || this.activeTotem.isInvalid()
                || !this.activeTotem.isRaidActive()) {
                return false;
            }
            double dx = this.activeTotem.xCoord + 0.5D - this.golem.posX;
            double dz = this.activeTotem.zCoord + 0.5D - this.golem.posZ;
            return dx * dx + dz * dz > STOP_DISTANCE_SQ;
        }

        @Override
        public void startExecuting() {
            this.pathTick = 0;
            stepTowardTotem();
        }

        @Override
        public void updateTask() {
            if (++this.pathTick % 20 == 0 || this.golem.getNavigator()
                .noPath()) {
                stepTowardTotem();
            }
        }

        private void stepTowardTotem() {
            if (this.activeTotem == null) return;
            double cx = this.activeTotem.xCoord + 0.5D;
            double cz = this.activeTotem.zCoord + 0.5D;
            double dx = this.golem.posX - cx;
            double dz = this.golem.posZ - cz;
            double len = Math.sqrt(dx * dx + dz * dz);
            double tx = cx;
            double tz = cz;
            double ty = this.activeTotem.yCoord - 1;
            if (len > 18.0D) {
                tx = this.golem.posX - (dx / len) * 18.0D;
                tz = this.golem.posZ - (dz / len) * 18.0D;
                ty = this.golem.worldObj
                    .getTopSolidOrLiquidBlock(MathHelper.floor_double(tx), MathHelper.floor_double(tz));
            } else if (len > 0.01D) {
                tx = cx + (dx / len) * 2.0D;
                tz = cz + (dz / len) * 2.0D;
            }
            this.golem.getNavigator()
                .tryMoveToXYZ(tx, ty, tz, 0.95D);
        }
    }
}
