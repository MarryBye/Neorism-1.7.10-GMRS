package com.marrybye.neorism.common.entity.ai;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockWall;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.vampire.EntityDracula;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;
import com.marrybye.neorism.common.entity.vampire.EntityVampireMother;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.world.TempBlockManager;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Enables faction NPCs to actively overcome obstacles without griefing:
 * - Vampires transform into a flying bat leap to soar over walls, fences, moats and elevation.
 * - Hunters and Neutral Mercenaries place temporary ladders, step blocks and bridges strictly
 * in empty air/water through TempBlockManager; blocks vanish after 25 seconds and on death.
 * Also tracks real progress toward the current target and blacklists unreachable enemies for
 * exactly 15 seconds (300 ticks), regardless of line of sight.
 */
public class EntityAIOvercomeObstacle extends EntityAIBase {

    private static final int TEMP_BLOCK_LIFETIME_TICKS = 500;
    private static final int BAT_LEAP_MAX_TICKS = 70;
    private static final int BAT_LEAP_COOLDOWN = 70;
    private static final int PLACE_COOLDOWN = 28;
    private static final int NO_PROGRESS_LIMIT = 80;
    private static final int NO_PROGRESS_LIMIT_AFTER_ATTEMPTS = 50;
    private static final int MAX_OBSTACLE_ATTEMPTS = 2;

    private final EntityCreature creature;
    private final boolean isVampire;
    private final boolean enabled;

    private int stuckTicks = 0;
    private int actionCooldown = 0;
    private int batLeapTicks = 0;
    private double lastCheckX;
    private double lastCheckZ;
    private boolean lastCheckInitialized = false;
    private int moveCheckTimer = 0;
    private boolean madeProgress = true;

    private int lastTargetId = -1;
    private double bestDistance = Double.MAX_VALUE;
    private int noProgressTicks = 0;
    private int obstacleAttempts = 0;
    private double attemptDistance = Double.MAX_VALUE;

    public EntityAIOvercomeObstacle(EntityCreature creature) {
        this.creature = creature;
        this.enabled = !(creature instanceof EntityDracula) && !(creature instanceof EntityVampireMother);
        this.isVampire = creature instanceof EntityVampireBase && !(creature instanceof EntityDracula)
            && !(creature instanceof EntityVampireMother);
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        return this.enabled && this.creature.isEntityAlive();
    }

    @Override
    public boolean continueExecuting() {
        return this.enabled && this.creature.isEntityAlive();
    }

    @Override
    public void resetTask() {
        endBatLeap();
        cleanupAllTempBlocks();
    }

    @Override
    public void updateTask() {
        World world = this.creature.worldObj;
        if (world == null || world.isRemote) return;

        if (this.actionCooldown > 0) {
            this.actionCooldown--;
        }

        // Movement sample every 8 ticks (used for stuck detection and progress tracking).
        if (++this.moveCheckTimer >= 8) {
            this.moveCheckTimer = 0;
            if (!this.lastCheckInitialized) {
                this.lastCheckInitialized = true;
                this.lastCheckX = this.creature.posX;
                this.lastCheckZ = this.creature.posZ;
                this.madeProgress = true;
            } else {
                double movedX = this.creature.posX - this.lastCheckX;
                double movedZ = this.creature.posZ - this.lastCheckZ;
                this.madeProgress = movedX * movedX + movedZ * movedZ > 0.16D;
                this.lastCheckX = this.creature.posX;
                this.lastCheckZ = this.creature.posZ;
            }
        }

        EntityLivingBase currentTarget = this.creature.getAttackTarget();
        if (currentTarget != null && currentTarget.isEntityAlive()) {
            updateTargetProgress(currentTarget, world);
            if (!this.creature.isEntityAlive()) return;
            // Target may have been dropped by the unreachable timeout.
            if (this.creature.getAttackTarget() != currentTarget) {
                currentTarget = null;
            }
        } else {
            resetTargetTracking();
        }

        double[] goal = resolveGoalPosition();
        if (goal == null) {
            this.stuckTicks = 0;
            endBatLeap();
            return;
        }

        double gx = goal[0];
        double gy = goal[1];
        double gz = goal[2];
        double dx = gx - this.creature.posX;
        double dz = gz - this.creature.posZ;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        // 1. Active bat-leap flight for vampires
        if (this.batLeapTicks > 0) {
            this.creature.getNavigator()
                .clearPathEntity();
            tickBatLeap(world, gx, gy, gz, dx, dz, horizDist);
            return;
        }

        // 2. Active ladder climbing
        if (this.creature.isOnLadder()) {
            if (gy >= this.creature.posY - 0.5D || this.creature.isCollidedHorizontally) {
                this.creature.motionY = Math.max(this.creature.motionY, 0.24D);
                if (horizDist > 0.2D) {
                    this.creature.motionX += (dx / horizDist) * 0.06D;
                    this.creature.motionZ += (dz / horizDist) * 0.06D;
                }
            }
            this.stuckTicks = 0;
            return;
        }

        // 3. Already at the goal
        if (horizDist < 2.0D && Math.abs(gy - this.creature.posY) < 1.8D) {
            this.stuckTicks = 0;
            return;
        }

        if (this.creature.isCollidedHorizontally || !this.madeProgress
            || (this.creature.getNavigator()
                .noPath() && (horizDist > 3.0D || gy - this.creature.posY > 1.8D))) {
            this.stuckTicks++;
        } else {
            this.stuckTicks = Math.max(0, this.stuckTicks - 2);
        }

        if (this.stuckTicks < 18 || this.actionCooldown > 0 || this.obstacleAttempts >= MAX_OBSTACLE_ATTEMPTS) {
            return;
        }

        int dirX = 0;
        int dirZ = 0;
        if (Math.abs(dx) >= Math.abs(dz)) {
            if (Math.abs(dx) > 0.01D) dirX = dx >= 0 ? 1 : -1;
        } else {
            dirZ = dz >= 0 ? 1 : -1;
        }
        if (dirX == 0 && dirZ == 0) return;

        int sx = MathHelper.floor_double(this.creature.posX);
        int sy = MathHelper.floor_double(this.creature.boundingBox.minY);
        int sz = MathHelper.floor_double(this.creature.posZ);
        int wx = sx + dirX;
        int wz = sz + dirZ;

        boolean wallAhead = isBlockingWall(world, wx, sy, wz);
        boolean needVerticalClimb = gy - this.creature.posY >= 1.8D;
        boolean gapAhead = isGapAhead(world, wx, sy, wz, gy);
        if (!wallAhead && !needVerticalClimb && !gapAhead) {
            return;
        }

        double currentDist = currentTarget != null ? Math.sqrt(this.creature.getDistanceSqToEntity(currentTarget))
            : Double.MAX_VALUE;
        boolean acted;
        if (this.isVampire) {
            startBatLeap(world);
            acted = true;
        } else {
            acted = tryBuilderObstacle(
                world,
                sx,
                sy,
                sz,
                wx,
                wz,
                dirX,
                dirZ,
                wallAhead,
                needVerticalClimb,
                gapAhead,
                dx,
                dz,
                horizDist);
            if (!acted) {
                this.actionCooldown = 20;
            }
        }
        if (acted) {
            this.obstacleAttempts++;
            this.attemptDistance = currentDist;
            this.stuckTicks = 0;
            if (!this.isVampire) {
                this.actionCooldown = Math.max(this.actionCooldown, PLACE_COOLDOWN);
            }
        }
    }

    private void updateTargetProgress(EntityLivingBase target, World world) {
        double distSq = this.creature.getDistanceSqToEntity(target);
        double dist = Math.sqrt(distSq);
        boolean canSee = this.creature.canEntityBeSeen(target);
        double verticalGap = Math.abs(target.posY - this.creature.posY);

        if (target.getEntityId() != this.lastTargetId) {
            this.lastTargetId = target.getEntityId();
            this.bestDistance = dist;
            this.noProgressTicks = 0;
            this.obstacleAttempts = 0;
            this.attemptDistance = dist;
        }

        long now = world.getTotalWorldTime();
        long lastAttackTick = this.creature.getEntityData()
            .getLong("NeorismNpcLastAttackTick");
        boolean recentlyAttacked = lastAttackTick > 0L && now - lastAttackTick <= 30L;
        boolean improved = dist < this.bestDistance - 0.75D;
        if (improved) {
            this.bestDistance = dist;
            this.noProgressTicks = 0;
            if (this.obstacleAttempts > 0 && dist < this.attemptDistance - 2.0D) {
                this.obstacleAttempts = 0;
            }
            return;
        }
        if (recentlyAttacked) {
            // Actual attack attempts (melee swings or crossbow shots) prove the target is engaged.
            this.bestDistance = Math.min(this.bestDistance, dist);
            this.noProgressTicks = 0;
            return;
        }
        if (distSq <= 16.0D && canSee) {
            this.bestDistance = Math.min(this.bestDistance, dist);
        }
        // Do not decay progress just because the target is visible: if the NPC cannot close in or
        // land an attack (walled in, on a roof, across an unbridgeable gap) it must still time out.
        boolean stalled = this.stuckTicks >= 12 || this.creature.getNavigator()
            .noPath() || verticalGap > 4.5D || !this.madeProgress || (distSq <= 16.0D && canSee);
        if (stalled) {
            this.noProgressTicks += (verticalGap > 8.0D && !canSee) ? 2 : 1;
        } else {
            this.noProgressTicks = Math.max(0, this.noProgressTicks - 1);
        }

        int limit = this.obstacleAttempts >= MAX_OBSTACLE_ATTEMPTS ? NO_PROGRESS_LIMIT_AFTER_ATTEMPTS
            : NO_PROGRESS_LIMIT;
        if (this.noProgressTicks >= limit) {
            UnreachableTargetTracker
                .ignoreAndClearTarget(this.creature, target, UnreachableTargetTracker.DEFAULT_IGNORE_TICKS);
            resetTargetTracking();
            this.stuckTicks = 0;
            endBatLeap();
        }
    }

    private void resetTargetTracking() {
        this.lastTargetId = -1;
        this.bestDistance = Double.MAX_VALUE;
        this.noProgressTicks = 0;
        this.obstacleAttempts = 0;
        this.attemptDistance = Double.MAX_VALUE;
    }

    private double[] resolveGoalPosition() {
        EntityLivingBase target = this.creature.getAttackTarget();
        if (target != null && target.isEntityAlive()) {
            return new double[] { target.posX, target.posY, target.posZ };
        }
        if (this.creature instanceof IVillageCaptureEntity) {
            IVillageCaptureEntity cap = (IVillageCaptureEntity) this.creature;
            if (cap.isAttackingVillage() || cap.isDefendingVillage()) {
                ICaptureAttributes info = cap.getCaptureInfo();
                if (info != null) {
                    if (this.creature.worldObj != null) {
                        net.minecraft.nbt.NBTTagCompound data = this.creature.getEntityData();
                        long moveTick = data.getLong("NeorismRaidMoveTick");
                        if (moveTick > 0L && this.creature.worldObj.getTotalWorldTime() - moveTick <= 20L) {
                            return new double[] { data.getDouble("NeorismRaidMoveX"),
                                data.getDouble("NeorismRaidMoveY"), data.getDouble("NeorismRaidMoveZ") };
                        }
                    }
                    return new double[] { info.getX() + 0.5D, info.getY(), info.getZ() + 0.5D };
                }
            }
        }
        return null;
    }

    private boolean isBlockingWall(World world, int wx, int sy, int wz) {
        if (!world.blockExists(wx, sy, wz)) return false;
        Block b0 = world.getBlock(wx, sy, wz);
        if (b0 instanceof BlockFence || b0 instanceof BlockWall) {
            return true;
        }
        Block b1 = world.blockExists(wx, sy + 1, wz) ? world.getBlock(wx, sy + 1, wz) : Blocks.air;
        boolean solid0 = b0 != null && b0.getMaterial()
            .blocksMovement();
        boolean solid1 = b1 != null && b1.getMaterial()
            .blocksMovement();
        return solid0 && solid1;
    }

    private boolean isOpaqueColumn(World world, int wx, int sy, int wz) {
        if (!world.blockExists(wx, sy, wz) || !world.blockExists(wx, sy + 1, wz)) return false;
        Block b0 = world.getBlock(wx, sy, wz);
        Block b1 = world.getBlock(wx, sy + 1, wz);
        return b0 != null && b1 != null && b0.isOpaqueCube() && b1.isOpaqueCube();
    }

    private boolean isGapAhead(World world, int wx, int sy, int wz, double goalY) {
        if (!world.blockExists(wx, sy, wz) || !world.blockExists(wx, sy - 1, wz)) return false;
        if (goalY < sy - 2.0D) return false;
        if (!NpcNavigationHelper.isPassable(world, wx, sy, wz)
            || !NpcNavigationHelper.isPassable(world, wx, sy + 1, wz)) {
            return false;
        }
        Block below = world.getBlock(wx, sy - 1, wz);
        return below == Blocks.air || below.getMaterial() == Material.water
            || below == Blocks.water
            || below == Blocks.flowing_water;
    }

    private void startBatLeap(World world) {
        this.batLeapTicks = BAT_LEAP_MAX_TICKS;
        this.actionCooldown = BAT_LEAP_COOLDOWN;
        this.stuckTicks = 0;
        this.creature.getNavigator()
            .clearPathEntity();
        if (this.creature instanceof EntityVampireBase) {
            ((EntityVampireBase) this.creature).setBatLeaping(true);
        }
        ModSounds.playAtEntity(this.creature, ModSounds.BAT_SWARM, 0.7F, 1.25F);
        Helper.spawnParticles(
            world,
            "largesmoke",
            this.creature.posX,
            this.creature.posY + 1.0D,
            this.creature.posZ,
            8,
            0.3D,
            0.4D,
            0.3D,
            0.02D);
    }

    private void tickBatLeap(World world, double gx, double gy, double gz, double dx, double dz, double horizDist) {
        this.batLeapTicks--;
        this.creature.fallDistance = 0.0F;
        this.creature.getNavigator()
            .clearPathEntity();

        int sx = MathHelper.floor_double(this.creature.posX);
        int sy = MathHelper.floor_double(this.creature.boundingBox.minY);
        int sz = MathHelper.floor_double(this.creature.posZ);
        int dirX = 0;
        int dirZ = 0;
        if (Math.abs(dx) >= Math.abs(dz)) {
            if (Math.abs(dx) > 0.01D) dirX = dx >= 0 ? 1 : -1;
        } else if (Math.abs(dz) > 0.01D) {
            dirZ = dz >= 0 ? 1 : -1;
        }

        int ceilingY = MathHelper.floor_double(this.creature.boundingBox.maxY) + 1;
        boolean canRise = NpcNavigationHelper.isPassable(world, sx, ceilingY, sz)
            && NpcNavigationHelper.isPassable(world, sx, ceilingY + 1, sz);
        boolean boxedIn = isColumnSolid(world, sx + 1, sy, sz) && isColumnSolid(world, sx - 1, sy, sz)
            && isColumnSolid(world, sx, sy, sz + 1)
            && isColumnSolid(world, sx, sy, sz - 1);
        if (boxedIn && !canRise) {
            endBatLeap();
            return;
        }

        boolean launchOverGap = this.batLeapTicks >= BAT_LEAP_MAX_TICKS - 2
            && isGapAhead(world, sx + dirX, sy, sz + dirZ, gy);
        boolean obstacleStillAhead = launchOverGap || isBlockingWall(world, sx + dirX, sy, sz + dirZ)
            || (gy > this.creature.posY + 1.2D);

        if (obstacleStillAhead && canRise && this.batLeapTicks > 12) {
            // Rise swiftly above the wall/fence/ridge.
            this.creature.motionY = 0.34D;
            if (horizDist > 0.2D) {
                this.creature.motionX = (dx / horizDist) * 0.22D;
                this.creature.motionZ = (dz / horizDist) * 0.22D;
            }
        } else if (obstacleStillAhead) {
            // Ceiling above: glide horizontally toward the target/opening instead of ramming upward.
            this.creature.motionY = Math.min(this.creature.motionY, 0.02D);
            applyHorizontalFlight(dx, dz, horizDist, 0.30D);
        } else {
            // Swoop toward the target.
            this.creature.motionY = Math.max(this.creature.motionY, 0.04D);
            applyHorizontalFlight(dx, dz, horizDist, 0.36D);
        }

        if (this.batLeapTicks % 4 == 0) {
            Helper.spawnParticles(
                world,
                "smoke",
                this.creature.posX,
                this.creature.posY + 0.5D,
                this.creature.posZ,
                3,
                0.2D,
                0.2D,
                0.2D,
                0.01D);
        }

        if (this.batLeapTicks <= 0 || (!obstacleStillAhead && this.creature.onGround)) {
            endBatLeap();
        }
    }

    private void applyHorizontalFlight(double dx, double dz, double horizDist, double speed) {
        if (horizDist <= 0.2D) return;
        double mx = (dx / horizDist) * speed;
        double mz = (dz / horizDist) * speed;
        // Slide along the free axis if the primary flight direction is blocked by a wall.
        int sx = MathHelper.floor_double(this.creature.posX + mx * 2.0D);
        int sy = MathHelper.floor_double(this.creature.boundingBox.minY);
        int sz = MathHelper.floor_double(this.creature.posZ + mz * 2.0D);
        if (!NpcNavigationHelper.isPassable(this.creature.worldObj, sx, sy, sz)
            || !NpcNavigationHelper.isPassable(this.creature.worldObj, sx, sy + 1, sz)) {
            if (Math.abs(dx) >= Math.abs(dz)) {
                mx = 0.0D;
            } else {
                mz = 0.0D;
            }
        }
        this.creature.motionX = mx;
        this.creature.motionZ = mz;
    }

    private boolean isColumnSolid(World world, int x, int sy, int z) {
        return !NpcNavigationHelper.isPassable(world, x, sy, z) || !NpcNavigationHelper.isPassable(world, x, sy + 1, z);
    }

    private void endBatLeap() {
        this.batLeapTicks = 0;
        if (this.creature instanceof EntityVampireBase && ((EntityVampireBase) this.creature).isBatLeaping()) {
            ((EntityVampireBase) this.creature).setBatLeaping(false);
        }
    }

    private boolean tryBuilderObstacle(World world, int sx, int sy, int sz, int wx, int wz, int dirX, int dirZ,
        boolean wallAhead, boolean needVerticalClimb, boolean gapAhead, double dx, double dz, double horizDist) {
        boolean wallOpaque = wallAhead && isOpaqueColumn(world, wx, sy, wz);

        if (wallAhead) {
            int ladderMeta = 2;
            if (dirZ < 0) ladderMeta = 3;
            else if (dirZ > 0) ladderMeta = 2;
            else if (dirX < 0) ladderMeta = 5;
            else if (dirX > 0) ladderMeta = 4;

            int placed = 0;
            for (int dy = 0; dy <= 6; dy++) {
                int ly = sy + dy;
                if (ly <= 1 || ly >= 254 || !world.blockExists(sx, ly, sz) || !world.blockExists(wx, ly, wz)) break;
                Block wall = world.getBlock(wx, ly, wz);
                if (wall == null || !wall.getMaterial()
                    .blocksMovement()) {
                    break;
                }
                // Strictly non-griefing: ONLY place into empty air blocks.
                if (world.isAirBlock(sx, ly, sz) && wall.isOpaqueCube()) {
                    world.setBlock(sx, ly, sz, Blocks.ladder, ladderMeta, 3);
                    TempBlockManager
                        .add(world, sx, ly, sz, Blocks.ladder, TEMP_BLOCK_LIFETIME_TICKS, this.creature.getEntityId());
                    placed++;
                } else if (world.getBlock(sx, ly, sz) == Blocks.ladder) {
                    placed++;
                }
            }
            if (placed > 0) {
                this.creature.getNavigator()
                    .clearPathEntity();
                this.creature.motionY = 0.25D;
                this.creature.motionX += dirX * 0.08D;
                this.creature.motionZ += dirZ * 0.08D;
                world.playSoundAtEntity(this.creature, "step.ladder", 0.9F, 1.0F);
                return true;
            }
        }

        // Temporary bridge across a pit, trench or water channel at the same elevation.
        if (gapAhead) {
            int bridgeY = sy - 1;
            if (bridgeY > 1 && world.blockExists(wx, bridgeY, wz)) {
                Block below = world.getBlock(wx, bridgeY, wz);
                boolean replaceable = below == Blocks.air || below.getMaterial() == Material.water
                    || below == Blocks.water
                    || below == Blocks.flowing_water;
                if (replaceable) {
                    world.setBlock(wx, bridgeY, wz, Blocks.planks, 0, 3);
                    TempBlockManager.add(
                        world,
                        wx,
                        bridgeY,
                        wz,
                        Blocks.planks,
                        TEMP_BLOCK_LIFETIME_TICKS,
                        this.creature.getEntityId());
                    this.creature.getNavigator()
                        .clearPathEntity();
                    if (horizDist > 0.2D) {
                        this.creature.motionX += (dx / horizDist) * 0.16D;
                        this.creature.motionZ += (dz / horizDist) * 0.16D;
                    }
                    world.playSoundAtEntity(this.creature, "dig.wood", 0.9F, 1.1F);
                    return true;
                }
            }
        }

        // Step/pillaring block for fences, walls and elevation without an opaque wall.
        if (!wallOpaque && (wallAhead || needVerticalClimb)) {
            if (sy > 1 && sy + 3 < 256
                && world.blockExists(sx, sy, sz)
                && world.blockExists(sx, sy + 1, sz)
                && world.blockExists(sx, sy + 2, sz)
                && world.isAirBlock(sx, sy, sz)
                && NpcNavigationHelper.isPassable(world, sx, sy + 1, sz)
                && NpcNavigationHelper.isPassable(world, sx, sy + 2, sz)) {
                world.setBlock(sx, sy, sz, Blocks.planks, 0, 3);
                TempBlockManager
                    .add(world, sx, sy, sz, Blocks.planks, TEMP_BLOCK_LIFETIME_TICKS, this.creature.getEntityId());
                this.creature.getNavigator()
                    .clearPathEntity();
                this.creature.setPosition(sx + 0.5D, sy + 1.05D, sz + 0.5D);
                this.creature.motionY = 0.25D;
                this.creature.motionX += dirX * 0.10D;
                this.creature.motionZ += dirZ * 0.10D;
                world.playSoundAtEntity(this.creature, "step.wood", 0.9F, 1.0F);
                return true;
            }
        }
        return false;
    }

    private void cleanupAllTempBlocks() {
        World world = this.creature.worldObj;
        if (world == null || world.isRemote) return;
        TempBlockManager.expireOwner(world, this.creature.getEntityId());
    }
}
