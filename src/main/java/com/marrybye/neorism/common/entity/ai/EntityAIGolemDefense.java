package com.marrybye.neorism.common.entity.ai;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAIDefendVillage;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.events.VillageFactionHandler;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

/**
 * Smart village-defense AI for Iron Golems (without wall-climbing, block placement, flight or
 * opening doors/trapdoors/gates). Preserves vanilla hostility toward hostile mobs while adding:
 * - Faction-specific stats and hostility matrix based on the nearest village totem (80 blocks).
 * - 360-degree detection, priority for enemies threatening faction allies and raid attackers.
 * - 32-block raid combat targeting with unreachable-target recovery after 60 ticks.
 * - Stepped path navigation and totem ring patrol / long-range interception during raids.
 */
public final class EntityAIGolemDefense {

    private static final String LEGACY_AI_INJECTED_TAG = "NeorismSmartGolemAI";
    private static final UUID HUNTER_GOLEM_HEALTH_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410301");
    private static final UUID HUNTER_GOLEM_SPEED_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410302");
    private static final UUID VAMPIRE_GOLEM_HEALTH_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410303");
    private static final UUID VAMPIRE_GOLEM_SPEED_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410304");
    private static final UUID GOLEM_FOLLOW_RANGE_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a5410305");
    private static final UUID[] ALL_GOLEM_PROFILE_UUIDS = { HUNTER_GOLEM_HEALTH_UUID, HUNTER_GOLEM_SPEED_UUID,
        VAMPIRE_GOLEM_HEALTH_UUID, VAMPIRE_GOLEM_SPEED_UUID };

    private EntityAIGolemDefense() {}

    /**
     * Safely attaches smart combat/raid AI goals to an Iron Golem. Vanilla conflicting target
     * goals and door-opening goals are removed; golems never open doors, trapdoors or gates.
     */
    public static void ensureSmartAI(EntityIronGolem golem) {
        if (golem == null || golem.worldObj == null || golem.worldObj.isRemote) return;
        golem.getEntityData()
            .removeTag(LEGACY_AI_INJECTED_TAG);
        golem.getNavigator()
            .setEnterDoors(false);
        golem.getNavigator()
            .setBreakDoors(false);

        boolean hasTotemGoal = false;
        boolean hasGolemAttack = false;
        List<EntityAIBase> toRemoveFromTasks = new ArrayList<EntityAIBase>();
        for (Object entry : golem.tasks.taskEntries) {
            Object action = ((net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry) entry).action;
            if (action instanceof EntityAIOpenDoorAndGate) {
                toRemoveFromTasks.add((EntityAIBase) action);
            } else if (action instanceof MoveToTotemGoal) {
                hasTotemGoal = true;
            } else if (action instanceof EntityAIGolemAttackOnCollide) {
                hasGolemAttack = true;
            } else if (action instanceof EntityAIAttackOnCollide) {
                toRemoveFromTasks.add((EntityAIBase) action);
            }
        }
        for (EntityAIBase legacy : toRemoveFromTasks) {
            golem.tasks.removeTask(legacy);
        }

        boolean hasSmartTarget = false;
        List<EntityAIBase> toRemoveFromTargets = new ArrayList<EntityAIBase>();
        for (Object entry : golem.targetTasks.taskEntries) {
            Object action = ((net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry) entry).action;
            if (action instanceof SmartTargetGoal) {
                hasSmartTarget = true;
            } else if (action instanceof EntityAINearestAttackableTarget || action instanceof EntityAIDefendVillage
                || action instanceof EntityAIHurtByTarget) {
                    toRemoveFromTargets.add((EntityAIBase) action);
                }
        }
        for (EntityAIBase legacy : toRemoveFromTargets) {
            golem.targetTasks.removeTask(legacy);
        }

        if (!hasGolemAttack) {
            golem.tasks.addTask(1, new EntityAIGolemAttackOnCollide(golem, 1.0D));
        }
        if (!hasTotemGoal) golem.tasks.addTask(2, new MoveToTotemGoal(golem));
        if (!hasSmartTarget) golem.targetTasks.addTask(1, new SmartTargetGoal(golem));

        ensureFollowRange(golem);
        applyFactionProfile(golem, getGolemFaction(golem));
    }

    private static void ensureFollowRange(EntityIronGolem golem) {
        IAttributeInstance follow = golem.getEntityAttribute(SharedMonsterAttributes.followRange);
        if (follow == null) return;
        if (follow.getModifier(GOLEM_FOLLOW_RANGE_UUID) == null) {
            double bonus = 36.0D - follow.getBaseValue();
            if (bonus > 0.0D) {
                follow.applyModifier(
                    new AttributeModifier(GOLEM_FOLLOW_RANGE_UUID, "Neorism Golem Follow Range", bonus, 0));
            }
        }
    }

    /**
     * Returns the controlling faction of the nearest village totem, or Neutral when the golem is
     * not assigned to a village.
     */
    public static int getGolemFaction(EntityIronGolem golem) {
        if (golem == null || golem.worldObj == null) return TileEntityTotem.FACTION_NEUTRAL;
        TileEntityTotem totem = VillageFactionHandler
            .getNearbyTotem(golem.worldObj, golem.posX, golem.posY, golem.posZ, 80.0D);
        return totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
    }

    /**
     * Applies faction-specific golem stats: Hunter-commanded golems are sturdier and faster to keep
     * pace with hunter squads; Vampire-controlled golems are faster and slightly tougher; Neutral
     * golems keep their default vanilla stats.
     */
    public static void applyFactionProfile(EntityIronGolem golem, int factionId) {
        if (golem == null || golem.worldObj == null || golem.worldObj.isRemote) return;
        ensureFollowRange(golem);
        IAttributeInstance health = golem.getEntityAttribute(SharedMonsterAttributes.maxHealth);
        IAttributeInstance speed = golem.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        removeModifier(health, ALL_GOLEM_PROFILE_UUIDS);
        removeModifier(speed, ALL_GOLEM_PROFILE_UUIDS);

        if (factionId == TileEntityTotem.FACTION_HUNTER) {
            applyModifier(health, new AttributeModifier(HUNTER_GOLEM_HEALTH_UUID, "Hunter Golem Health", 0.20D, 1));
            applyModifier(speed, new AttributeModifier(HUNTER_GOLEM_SPEED_UUID, "Hunter Golem Speed", 0.10D, 1));
        } else if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            applyModifier(health, new AttributeModifier(VAMPIRE_GOLEM_HEALTH_UUID, "Vampire Golem Health", 0.10D, 1));
            applyModifier(speed, new AttributeModifier(VAMPIRE_GOLEM_SPEED_UUID, "Vampire Golem Speed", 0.20D, 1));
        }
        if (golem.getHealth() > golem.getMaxHealth()) {
            golem.setHealth(golem.getMaxHealth());
        }
    }

    private static void removeModifier(IAttributeInstance instance, UUID[] uuids) {
        if (instance == null) return;
        for (UUID uuid : uuids) {
            AttributeModifier existing = instance.getModifier(uuid);
            if (existing != null) {
                instance.removeModifier(existing);
            }
        }
    }

    private static void applyModifier(IAttributeInstance instance, AttributeModifier modifier) {
        if (instance != null) {
            instance.applyModifier(modifier);
        }
    }

    /** Sets the golem's attack target from smart AI, bypassing the legacy collision guard. */
    public static void setGolemTarget(EntityIronGolem golem, EntityLivingBase target) {
        if (golem == null) return;
        net.minecraft.nbt.NBTTagCompound data = golem.getEntityData();
        data.setBoolean("NeorismGolemSmartTargetSet", true);
        try {
            golem.setAttackTarget(target);
        } finally {
            data.setBoolean("NeorismGolemSmartTargetSet", false);
        }
    }

    private static TileEntityTotem getTotem(EntityIronGolem golem) {
        if (golem == null || golem.worldObj == null) return null;
        return VillageFactionHandler.getNearbyTotem(golem.worldObj, golem.posX, golem.posY, golem.posZ, 80.0D);
    }

    private static boolean isHostileToGolem(EntityIronGolem golem, EntityLivingBase candidate, TileEntityTotem totem,
        boolean raidActive, int controlling) {
        if (candidate == null || !candidate.isEntityAlive()) return false;
        if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) {
            return false;
        }
        // Player-built golems refuse to attack players, so they must not lock onto them either.
        if (!golem.canAttackClass(candidate.getClass())) return false;
        if (controlling == TileEntityTotem.FACTION_HUNTER
            && (Helper.isHunter(candidate) || candidate instanceof IHunterEntity)) {
            return false;
        }
        if (controlling == TileEntityTotem.FACTION_VAMPIRE) {
            if (candidate instanceof EntityPlayer) {
                if (Helper.appearsAsVampire((EntityPlayer) candidate, golem)) return false;
            } else if (candidate instanceof IVampireEntity || Helper.isVampire(candidate)) {
                return false;
            }
        }
        if (candidate == golem.getAITarget()) {
            return true;
        }
        if (raidActive && totem != null && totem.getRaidSide(candidate) > 0) {
            return true;
        }

        if (controlling == TileEntityTotem.FACTION_VAMPIRE) {
            if (candidate instanceof IHunterEntity || Helper.isHunter(candidate)) return true;
            if (candidate instanceof EntityNeutralMercenary) return true;
            if (candidate instanceof EntityPlayer) {
                // Vampire players are filtered out above; all other (non-vampire) players are enemies.
                return true;
            }
            return candidate instanceof IMob && !(candidate instanceof EntityCreeper);
        } else if (controlling == TileEntityTotem.FACTION_HUNTER) {
            if (candidate instanceof IVampireEntity && !(candidate instanceof EntityConvertedVillager)) {
                return true;
            }
            if (candidate instanceof EntityPlayer && Helper.appearsAsVampire((EntityPlayer) candidate, golem)) {
                return true;
            }
        } else {
            if (candidate instanceof IVampireEntity && !(candidate instanceof EntityConvertedVillager)) {
                return true;
            }
            if (candidate instanceof EntityPlayer && Helper.appearsAsVampire((EntityPlayer) candidate, golem)) {
                return true;
            }
        }
        return candidate instanceof IMob && !(candidate instanceof EntityCreeper);
    }

    private static int getTargetPriority(EntityIronGolem golem, EntityLivingBase candidate, TileEntityTotem totem,
        boolean raidActive, int controlling) {
        if (raidActive && totem != null && totem.getRaidSide(candidate) > 0) {
            boolean direct = (golem.canEntityBeSeen(candidate) && Math.abs(candidate.posY - golem.posY) <= 3.0D)
                || NpcNavigationHelper.hasDirectPath(golem, candidate);
            return direct ? 100 : 95;
        }
        if (candidate == golem.getAITarget()) {
            return 90;
        }
        if (isThreateningFactionAlly(candidate, controlling)) {
            return 80;
        }
        return 10;
    }

    private static boolean isFactionAlly(EntityLivingBase entity, int controlling) {
        if (entity == null) return false;
        if (controlling == TileEntityTotem.FACTION_HUNTER) {
            return Helper.isHunter(entity) || entity instanceof IHunterEntity;
        }
        if (controlling == TileEntityTotem.FACTION_VAMPIRE) {
            return Helper.isVampire(entity) || entity instanceof IVampireEntity;
        }
        return false;
    }

    private static boolean isThreateningFactionAlly(EntityLivingBase candidate, int controlling) {
        if (controlling != TileEntityTotem.FACTION_HUNTER && controlling != TileEntityTotem.FACTION_VAMPIRE) {
            return false;
        }
        EntityLivingBase target = candidate instanceof EntityLiving ? ((EntityLiving) candidate).getAttackTarget()
            : null;
        if (target == null) target = candidate.getAITarget();
        return target != null && isFactionAlly(target, controlling);
    }

    /**
     * 360-degree enemy target acquisition & unreachable-target recovery for village Iron Golems.
     */
    public static class SmartTargetGoal extends EntityAIBase {

        private static final double PEACETIME_SCAN_RADIUS = 28.0D;
        private static final double RAID_SCAN_RADIUS_SQ = 32.0D * 32.0D;
        private static final double LEASH_DISTANCE_SQ = 70.0D * 70.0D;
        private static final double RAID_LEASH_DISTANCE_SQ = 44.0D * 44.0D;
        private static final int NO_PROGRESS_LIMIT = 60;

        private final EntityIronGolem golem;
        private EntityLivingBase targetMob;
        private int searchCooldown = 0;
        private int retargetTick = 0;
        private int lastTargetId = -1;
        private double bestDistance = Double.MAX_VALUE;
        private int noProgressTicks = 0;
        private int lastControlling = Integer.MIN_VALUE;

        public SmartTargetGoal(EntityIronGolem golem) {
            this.golem = golem;
            this.setMutexBits(1);
        }

        @Override
        public boolean shouldExecute() {
            if (!this.golem.isEntityAlive()) return false;
            if (--this.searchCooldown > 0) return false;
            this.searchCooldown = 10;
            TileEntityTotem totem = getTotem(this.golem);
            int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
            this.lastControlling = controlling;
            applyFactionProfile(this.golem, controlling);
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
            TileEntityTotem totem = getTotem(this.golem);
            boolean raidActive = totem != null && totem.isRaidActive();
            int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
            if (controlling != this.lastControlling) {
                this.lastControlling = controlling;
                applyFactionProfile(this.golem, controlling);
                if (!isHostileToGolem(this.golem, this.targetMob, totem, raidActive, controlling)) {
                    return false;
                }
            }
            double distSq = this.golem.getDistanceSqToEntity(this.targetMob);
            double leashSq = raidActive ? RAID_LEASH_DISTANCE_SQ : LEASH_DISTANCE_SQ;
            return distSq <= leashSq;
        }

        @Override
        public void startExecuting() {
            this.retargetTick = 0;
            this.lastTargetId = -1;
            this.bestDistance = Double.MAX_VALUE;
            this.noProgressTicks = 0;
            this.lastControlling = getGolemFaction(this.golem);
            setGolemTarget(this.golem, this.targetMob);
        }

        @Override
        public void resetTask() {
            if (this.targetMob != null && this.golem.getAttackTarget() == this.targetMob) {
                setGolemTarget(this.golem, null);
            }
            this.targetMob = null;
            this.noProgressTicks = 0;
            this.lastTargetId = -1;
            this.bestDistance = Double.MAX_VALUE;
        }

        @Override
        public void updateTask() {
            if (this.targetMob == null) return;
            if (this.golem.getAttackTarget() != this.targetMob) {
                setGolemTarget(this.golem, this.targetMob);
            }

            TileEntityTotem totem = getTotem(this.golem);
            boolean raidActive = totem != null && totem.isRaidActive();
            int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
            if (controlling != this.lastControlling) {
                this.lastControlling = controlling;
                applyFactionProfile(this.golem, controlling);
                if (!isHostileToGolem(this.golem, this.targetMob, totem, raidActive, controlling)) {
                    if (this.golem.getAttackTarget() == this.targetMob) {
                        setGolemTarget(this.golem, null);
                    }
                    this.targetMob = null;
                    return;
                }
            }

            // Honest no-progress tracking independent of line of sight: after 60 stalled ticks
            // (or 3 seconds without closing distance) blacklist for 15 seconds and drop the target.
            double distSq = this.golem.getDistanceSqToEntity(this.targetMob);
            double dist = Math.sqrt(distSq);
            if (this.targetMob.getEntityId() != this.lastTargetId) {
                this.lastTargetId = this.targetMob.getEntityId();
                this.bestDistance = dist;
                this.noProgressTicks = 0;
            }
            long now = this.golem.worldObj.getTotalWorldTime();
            long lastAttackTick = this.golem.getEntityData()
                .getLong("NeorismGolemLastAttackTick");
            boolean recentlyAttacked = lastAttackTick > 0L && now - lastAttackTick <= 30L;
            if (recentlyAttacked) {
                this.bestDistance = Math.min(this.bestDistance, dist);
                this.noProgressTicks = 0;
            } else if (dist < this.bestDistance - 0.75D) {
                this.bestDistance = dist;
                this.noProgressTicks = 0;
            } else {
                this.noProgressTicks++;
                if (this.noProgressTicks >= NO_PROGRESS_LIMIT) {
                    UnreachableTargetTracker.ignoreAndClearTarget(
                        this.golem,
                        this.targetMob,
                        UnreachableTargetTracker.DEFAULT_IGNORE_TICKS);
                    this.targetMob = null;
                    this.noProgressTicks = 0;
                    this.lastTargetId = -1;
                    this.bestDistance = Double.MAX_VALUE;
                    return;
                }
            }

            // Periodically switch to a higher-priority or much closer enemy (e.g. flanker hitting from behind).
            if (++this.retargetTick % 15 == 0) {
                EntityLivingBase nearest = findBestTarget();
                if (nearest != null && nearest != this.targetMob) {
                    int curPriority = getTargetPriority(this.golem, this.targetMob, totem, raidActive, controlling);
                    int newPriority = getTargetPriority(this.golem, nearest, totem, raidActive, controlling);
                    double curDist = this.golem.getDistanceSqToEntity(this.targetMob);
                    double newDist = this.golem.getDistanceSqToEntity(nearest);
                    if (newPriority > curPriority || newDist < curDist * 0.55D
                        || (newDist < 25.0D && curDist > 36.0D)) {
                        this.targetMob = nearest;
                        this.lastTargetId = -1;
                        this.bestDistance = Double.MAX_VALUE;
                        this.noProgressTicks = 0;
                        setGolemTarget(this.golem, nearest);
                    }
                }
            }
        }

        @SuppressWarnings("unchecked")
        private EntityLivingBase findBestTarget() {
            if (this.golem.worldObj == null) return null;

            TileEntityTotem totem = getTotem(this.golem);
            boolean raidActive = totem != null && totem.isRaidActive();
            int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
            applyFactionProfile(this.golem, controlling);

            AxisAlignedBB search;
            if (raidActive) {
                // During raids the golem only picks combat targets within 32 blocks of itself;
                // MoveToTotemGoal handles marching and long-range interception.
                search = this.golem.boundingBox.expand(32.0D, 16.0D, 32.0D);
            } else {
                double scanRadius = getScanRadius(controlling);
                search = this.golem.boundingBox.expand(scanRadius, 12.0D, scanRadius);
            }

            List<EntityLivingBase> list = this.golem.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, search);
            EntityLivingBase best = null;
            int bestPriority = Integer.MIN_VALUE;
            double bestDistSq = Double.MAX_VALUE;

            for (EntityLivingBase candidate : list) {
                if (candidate == this.golem || !candidate.isEntityAlive()) continue;
                if (candidate instanceof EntityVillager || candidate instanceof EntityIronGolem) continue;
                if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode) {
                    continue;
                }
                if (UnreachableTargetTracker.isIgnored(this.golem, candidate)) continue;

                double distSq = this.golem.getDistanceSqToEntity(candidate);
                if (raidActive && distSq > RAID_SCAN_RADIUS_SQ) continue;
                if (isHostileToGolem(this.golem, candidate, totem, raidActive, controlling)) {
                    int priority = getTargetPriority(this.golem, candidate, totem, raidActive, controlling);
                    if (priority > bestPriority || (priority == bestPriority && distSq < bestDistSq)) {
                        bestPriority = priority;
                        bestDistSq = distSq;
                        best = candidate;
                    }
                }
            }
            return best;
        }

        private double getScanRadius(int controlling) {
            if (controlling == TileEntityTotem.FACTION_HUNTER) return PEACETIME_SCAN_RADIUS + 8.0D;
            if (controlling == TileEntityTotem.FACTION_VAMPIRE) return PEACETIME_SCAN_RADIUS + 4.0D;
            return PEACETIME_SCAN_RADIUS;
        }
    }

    /**
     * Moves the golem toward the village totem during an active raid when no enemy is engaged,
     * patrols the totem ring and intercepts distant raid attackers by stepped waypoints.
     */
    public static class MoveToTotemGoal extends EntityAIBase {

        private static final int PATH_INTERVAL_TICKS = 20;
        private static final int INTERCEPT_SCAN_INTERVAL = 40;
        private static final int PATROL_INTERVAL_TICKS = 35;
        private static final int INTERCEPT_TIMEOUT_TICKS = 100;
        private static final double NEAR_TOTEM_SCAN_SQ = 100.0D;
        private static final double PATROL_OUTER_SQ = 64.0D;

        private final EntityIronGolem golem;
        private TileEntityTotem activeTotem;
        private int pathTick = 0;
        private int scanTick = 0;
        private int patrolTick = 0;
        private boolean patrolSelected = false;
        private double patrolX;
        private double patrolY;
        private double patrolZ;
        private EntityLivingBase interceptTarget;
        private int interceptTicks = 0;

        public MoveToTotemGoal(EntityIronGolem golem) {
            this.golem = golem;
            this.setMutexBits(1);
        }

        private boolean hasLiveTarget() {
            EntityLivingBase target = this.golem.getAttackTarget();
            if (target == null) return false;
            if (!target.isEntityAlive() || UnreachableTargetTracker.isIgnored(this.golem, target)) {
                if (this.golem.getAttackTarget() == target) {
                    setGolemTarget(this.golem, null);
                }
                return false;
            }
            return true;
        }

        @Override
        public boolean shouldExecute() {
            if (hasLiveTarget() || this.golem.worldObj == null) return false;
            TileEntityTotem totem = TileEntityTotem
                .getRaidTotemNear(this.golem.worldObj, this.golem.posX, this.golem.posY, this.golem.posZ, 64.0D);
            if (totem == null || !totem.isRaidActive()) return false;
            this.activeTotem = totem;
            return true;
        }

        @Override
        public boolean continueExecuting() {
            return !hasLiveTarget() && this.activeTotem != null
                && !this.activeTotem.isInvalid()
                && this.activeTotem.isRaidActive();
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
        }

        @Override
        public void updateTask() {
            if (this.activeTotem == null) return;
            if (handleIntercept()) return;

            double dx = this.activeTotem.xCoord + 0.5D - this.golem.posX;
            double dz = this.activeTotem.zCoord + 0.5D - this.golem.posZ;
            double distSqTotem = dx * dx + dz * dz;

            if (++this.scanTick >= INTERCEPT_SCAN_INTERVAL) {
                this.scanTick = 0;
                if (distSqTotem <= NEAR_TOTEM_SCAN_SQ) {
                    EntityLivingBase enemy = findDistantRaidEnemy();
                    if (enemy != null) {
                        if (this.golem.getDistanceSqToEntity(enemy) <= 32.0D * 32.0D) {
                            if (!UnreachableTargetTracker.isIgnored(this.golem, enemy) && isHostileToGolem(
                                this.golem,
                                enemy,
                                this.activeTotem,
                                true,
                                this.activeTotem.getControllingFactionId())) {
                                setGolemTarget(this.golem, enemy);
                            }
                            return;
                        }
                        this.interceptTarget = enemy;
                        this.interceptTicks = 0;
                        this.pathTick = 0;
                        handleIntercept();
                        return;
                    }
                }
            }

            if (distSqTotem > 36.0D) {
                this.patrolSelected = false;
                if (--this.pathTick <= 0 || (this.golem.getNavigator()
                    .noPath() && this.pathTick <= 15)) {
                    this.pathTick = PATH_INTERVAL_TICKS;
                    moveToTotemRing(3.0D);
                }
                return;
            }

            if (distSqTotem <= PATROL_OUTER_SQ) {
                if (++this.patrolTick >= PATROL_INTERVAL_TICKS) {
                    this.patrolTick = 0;
                    this.patrolSelected = false;
                }
                if (!this.patrolSelected) {
                    selectPatrolPoint();
                    this.patrolSelected = true;
                    this.pathTick = PATH_INTERVAL_TICKS;
                    moveStepped(this.patrolX, this.patrolY, this.patrolZ, 0.95D);
                } else {
                    double patrolDx = this.patrolX - this.golem.posX;
                    double patrolDz = this.patrolZ - this.golem.posZ;
                    if (patrolDx * patrolDx + patrolDz * patrolDz <= 4.0D) {
                        selectPatrolPoint();
                        this.patrolTick = 0;
                        this.pathTick = PATH_INTERVAL_TICKS;
                        moveStepped(this.patrolX, this.patrolY, this.patrolZ, 0.95D);
                    } else if (--this.pathTick <= 0 || (this.golem.getNavigator()
                        .noPath() && this.pathTick <= 15)) {
                            this.pathTick = PATH_INTERVAL_TICKS;
                            moveStepped(this.patrolX, this.patrolY, this.patrolZ, 0.95D);
                        }
                }
            }
        }

        private boolean handleIntercept() {
            if (this.interceptTarget == null) return false;
            EntityLivingBase enemy = this.interceptTarget;
            if (!enemy.isEntityAlive() || UnreachableTargetTracker.isIgnored(this.golem, enemy)
                || this.activeTotem == null
                || this.activeTotem.getRaidSide(enemy) <= 0) {
                clearIntercept();
                return false;
            }
            double distSq = this.golem.getDistanceSqToEntity(enemy);
            if (distSq <= 32.0D * 32.0D) {
                clearIntercept();
                if (!UnreachableTargetTracker.isIgnored(this.golem, enemy)) {
                    setGolemTarget(this.golem, enemy);
                }
                return true;
            }
            this.interceptTicks++;
            if (this.interceptTicks > INTERCEPT_TIMEOUT_TICKS) {
                clearIntercept();
                this.pathTick = 0;
                return false;
            }
            if (--this.pathTick <= 0) {
                this.pathTick = 15;
                moveStepped(enemy.posX, enemy.boundingBox.minY, enemy.posZ, 0.95D);
            }
            return true;
        }

        private void clearIntercept() {
            this.interceptTarget = null;
            this.interceptTicks = 0;
        }

        @SuppressWarnings("unchecked")
        private EntityLivingBase findDistantRaidEnemy() {
            if (this.activeTotem == null) return null;
            AxisAlignedBB area = this.activeTotem.getVillageArea()
                .expand(32.0D, 24.0D, 32.0D);
            List<EntityLivingBase> list = this.golem.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area);
            EntityLivingBase best = null;
            double bestDistSq = Double.MAX_VALUE;
            for (EntityLivingBase candidate : list) {
                if (candidate == this.golem || !candidate.isEntityAlive()) continue;
                if (candidate instanceof EntityPlayer && ((EntityPlayer) candidate).capabilities.isCreativeMode)
                    continue;
                if (UnreachableTargetTracker.isIgnored(this.golem, candidate)) continue;
                if (Math.abs(candidate.posY - this.activeTotem.yCoord) > 16.0D) continue;
                if (this.activeTotem.getRaidSide(candidate) <= 0) continue;
                double d = this.golem.getDistanceSqToEntity(candidate);
                if (d < bestDistSq) {
                    bestDistSq = d;
                    best = candidate;
                }
            }
            return best;
        }

        private void moveToTotemRing(double ringRadius) {
            if (this.activeTotem == null) return;
            double centerX = this.activeTotem.xCoord + 0.5D;
            double centerZ = this.activeTotem.zCoord + 0.5D;
            double dx = this.golem.posX - centerX;
            double dz = this.golem.posZ - centerZ;
            double len = Math.sqrt(dx * dx + dz * dz);
            double tx;
            double tz;
            if (len < 0.1D) {
                double angle = this.golem.getRNG()
                    .nextDouble() * Math.PI * 2.0D;
                tx = centerX + Math.cos(angle) * ringRadius;
                tz = centerZ + Math.sin(angle) * ringRadius;
            } else {
                tx = centerX + (dx / len) * ringRadius;
                tz = centerZ + (dz / len) * ringRadius;
            }
            moveStepped(tx, this.activeTotem.yCoord, tz, 0.95D);
        }

        private void moveStepped(double x, double y, double z, double speed) {
            if (!NpcNavigationHelper.tryMoveToPositionStepped(this.golem, x, y, z, speed)) {
                this.golem.getMoveHelper()
                    .setMoveTo(x, y, z, speed);
            }
        }

        private void selectPatrolPoint() {
            if (this.activeTotem == null) return;
            double centerX = this.activeTotem.xCoord + 0.5D;
            double centerZ = this.activeTotem.zCoord + 0.5D;
            double curAngle = Math.atan2(this.golem.posZ - centerZ, this.golem.posX - centerX);
            double delta = Math.toRadians(
                55.0D + this.golem.getRNG()
                    .nextInt(90));
            if (this.golem.getRNG()
                .nextBoolean()) {
                delta = -delta;
            }
            double angle = curAngle + delta;
            double radius = 3.0D + this.golem.getRNG()
                .nextDouble() * 5.0D;
            this.patrolX = centerX + Math.cos(angle) * radius;
            this.patrolY = this.activeTotem.yCoord;
            this.patrolZ = centerZ + Math.sin(angle) * radius;
        }
    }
}
