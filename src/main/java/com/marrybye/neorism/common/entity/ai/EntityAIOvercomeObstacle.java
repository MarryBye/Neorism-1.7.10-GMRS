package com.marrybye.neorism.common.entity.ai;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockWall;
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

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Enables faction NPCs to actively climb ladders and overcome 2+ block walls/barriers without griefing:
 * - Vampires briefly transform into a flying bat leap to soar over walls and swoop onto targets.
 * - Hunters and Neutral Mercenaries place temporary ladders (or a temporary step block in air only)
 * that automatically vanish after 25 seconds with zero block destruction and zero item drops.
 */
public class EntityAIOvercomeObstacle extends EntityAIBase {

    private static final int TEMP_BLOCK_LIFETIME_TICKS = 500;
    private static final int BAT_LEAP_MAX_TICKS = 45;
    private static final int BAT_LEAP_COOLDOWN = 70;
    private static final int PLACE_COOLDOWN = 35;

    private final EntityCreature creature;
    private final boolean isVampire;
    private final List<TempBlock> placedBlocks = new LinkedList<TempBlock>();

    private int stuckTicks = 0;
    private int unreachableTicks = 0;
    private int actionCooldown = 0;
    private int batLeapTicks = 0;
    private double lastCheckX;
    private double lastCheckZ;
    private int moveCheckTimer = 0;

    private static final class TempBlock {

        final int x;
        final int y;
        final int z;
        final Block block;
        int ticksLeft;

        TempBlock(int x, int y, int z, Block block) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.block = block;
            this.ticksLeft = TEMP_BLOCK_LIFETIME_TICKS;
        }
    }

    public EntityAIOvercomeObstacle(EntityCreature creature) {
        this.creature = creature;
        this.isVampire = creature instanceof EntityVampireBase && !(creature instanceof EntityDracula)
            && !(creature instanceof EntityVampireMother);
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        return this.creature.isEntityAlive();
    }

    @Override
    public boolean continueExecuting() {
        return this.creature.isEntityAlive();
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

        tickTempBlocks(world);

        if (this.actionCooldown > 0) {
            this.actionCooldown--;
        }

        double[] goal = resolveGoalPosition();
        if (goal == null) {
            this.stuckTicks = 0;
            this.unreachableTicks = 0;
            endBatLeap();
            return;
        }

        // Detect unreachable targets (e.g. enemies stuck underground in a cave) and drop aggro to pick another foe.
        EntityLivingBase currentTarget = this.creature.getAttackTarget();
        if (currentTarget != null && currentTarget.isEntityAlive()) {
            boolean canSee = this.creature.canEntityBeSeen(currentTarget);
            double verticalGap = Math.abs(currentTarget.posY - this.creature.posY);
            if (!canSee && (this.creature.getNavigator()
                .noPath() || verticalGap > 5.0D || this.stuckTicks >= 15)) {
                this.unreachableTicks += verticalGap > 8.0D ? 2 : 1;
                if (this.unreachableTicks >= 70) {
                    // Only blacklist the target here; targetTasks (EntityAIVillageCapture / EntityAIAttackFaction)
                    // will safely drop attackTarget before EntityAIAttackOnCollide runs on the next tick.
                    UnreachableTargetTracker.ignore(this.creature, currentTarget, 300);
                    this.unreachableTicks = 0;
                    this.stuckTicks = 0;
                    endBatLeap();
                    return;
                }
            } else if (canSee) {
                this.unreachableTicks = Math.max(0, this.unreachableTicks - 2);
            }
        } else {
            this.unreachableTicks = 0;
        }

        double gx = goal[0];
        double gy = goal[1];
        double gz = goal[2];
        double dx = gx - this.creature.posX;
        double dz = gz - this.creature.posZ;
        double horizDist = Math.sqrt(dx * dx + dz * dz);

        // 1. Active bat-leap flight for vampires
        if (this.batLeapTicks > 0) {
            tickBatLeap(world, gx, gy, gz, dx, dz, horizDist);
            return;
        }

        // 2. Active ladder climbing for all faction NPCs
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

        // 3. Detect getting blocked by a 2+ block wall or elevation difference
        if (horizDist < 2.0D && Math.abs(gy - this.creature.posY) < 1.8D) {
            this.stuckTicks = 0;
            return;
        }

        boolean madeProgress = true;
        if (++this.moveCheckTimer >= 8) {
            this.moveCheckTimer = 0;
            double movedSq = (this.creature.posX - this.lastCheckX) * (this.creature.posX - this.lastCheckX)
                + (this.creature.posZ - this.lastCheckZ) * (this.creature.posZ - this.lastCheckZ);
            this.lastCheckX = this.creature.posX;
            this.lastCheckZ = this.creature.posZ;
            madeProgress = movedSq > 0.16D;
        }

        if (this.creature.isCollidedHorizontally || !madeProgress
            || (this.creature.getNavigator()
                .noPath() && (horizDist > 3.0D || gy - this.creature.posY > 1.8D))) {
            this.stuckTicks++;
        } else {
            this.stuckTicks = Math.max(0, this.stuckTicks - 2);
        }

        if (this.stuckTicks < 18 || this.actionCooldown > 0) {
            return;
        }

        // Inspect block column ahead in the direction of the goal
        int dirX = 0;
        int dirZ = 0;
        if (Math.abs(dx) >= Math.abs(dz)) {
            dirX = dx >= 0 ? 1 : -1;
        } else {
            dirZ = dz >= 0 ? 1 : -1;
        }

        int sx = MathHelper.floor_double(this.creature.posX);
        int sy = MathHelper.floor_double(this.creature.boundingBox.minY);
        int sz = MathHelper.floor_double(this.creature.posZ);
        int wx = sx + dirX;
        int wz = sz + dirZ;

        boolean wallAhead = isBlockingWall(world, wx, sy, wz);
        boolean needVerticalClimb = gy - this.creature.posY >= 1.8D;
        if (!wallAhead && !needVerticalClimb) {
            return;
        }

        if (this.isVampire) {
            startBatLeap(world);
        } else {
            tryPlaceLaddersOrStep(world, sx, sy, sz, wx, wz, dirX, dirZ);
        }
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
                    return new double[] { info.getX() + 0.5D, info.getY(), info.getZ() + 0.5D };
                }
            }
        }
        return null;
    }

    private boolean isBlockingWall(World world, int wx, int sy, int wz) {
        if (!world.blockExists(wx, sy, wz)) return false;
        Block b0 = world.getBlock(wx, sy, wz);
        // Fences and stone walls are 1 block high in world coordinates but 1.5 blocks tall in collision.
        if (b0 instanceof BlockFence || b0 instanceof BlockWall) {
            return true;
        }
        Block b1 = world.getBlock(wx, sy + 1, wz);
        boolean solid0 = b0 != null && b0.getMaterial()
            .blocksMovement();
        boolean solid1 = b1 != null && b1.getMaterial()
            .blocksMovement();
        return solid0 && solid1;
    }

    private void startBatLeap(World world) {
        this.batLeapTicks = BAT_LEAP_MAX_TICKS;
        this.actionCooldown = BAT_LEAP_COOLDOWN;
        this.stuckTicks = 0;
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

        int sx = MathHelper.floor_double(this.creature.posX);
        int sy = MathHelper.floor_double(this.creature.boundingBox.minY);
        int sz = MathHelper.floor_double(this.creature.posZ);
        int dirX = Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? 1 : -1) : 0;
        int dirZ = Math.abs(dx) < Math.abs(dz) ? (dz >= 0 ? 1 : -1) : 0;

        boolean obstacleStillAhead = isBlockingWall(world, sx + dirX, sy, sz + dirZ)
            || (gy > this.creature.posY + 1.2D);

        if (obstacleStillAhead && this.batLeapTicks > 12) {
            // Rise swiftly above the wall
            this.creature.motionY = 0.34D;
            if (horizDist > 0.2D) {
                this.creature.motionX = (dx / horizDist) * 0.22D;
                this.creature.motionZ = (dz / horizDist) * 0.22D;
            }
        } else {
            // Swoop horizontally over the wall toward the target
            this.creature.motionY = Math.max(this.creature.motionY, 0.04D);
            if (horizDist > 0.2D) {
                this.creature.motionX = (dx / horizDist) * 0.36D;
                this.creature.motionZ = (dz / horizDist) * 0.36D;
            }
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

        if (this.batLeapTicks <= 0 || (!obstacleStillAhead && this.creature.onGround && this.batLeapTicks < 30)) {
            endBatLeap();
        }
    }

    private void endBatLeap() {
        this.batLeapTicks = 0;
        if (this.creature instanceof EntityVampireBase && ((EntityVampireBase) this.creature).isBatLeaping()) {
            ((EntityVampireBase) this.creature).setBatLeaping(false);
        }
    }

    private void tryPlaceLaddersOrStep(World world, int sx, int sy, int sz, int wx, int wz, int dirX, int dirZ) {
        // Compute ladder metadata attached to wall face (wx, wz) facing back toward (sx, sz):
        // 2 = North (-Z), 3 = South (+Z), 4 = West (-X), 5 = East (+X)
        int ladderMeta = 2;
        if (dirZ < 0) ladderMeta = 3; // wall is North (-Z), ladder faces South (+Z)
        else if (dirZ > 0) ladderMeta = 2; // wall is South (+Z), ladder faces North (-Z)
        else if (dirX < 0) ladderMeta = 5; // wall is West (-X), ladder faces East (+X)
        else if (dirX > 0) ladderMeta = 4; // wall is East (+X), ladder faces West (-X)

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
                this.placedBlocks.add(new TempBlock(sx, ly, sz, Blocks.ladder));
                placed++;
            } else if (world.getBlock(sx, ly, sz) == Blocks.ladder) {
                placed++;
            }
        }

        if (placed > 0) {
            this.creature.motionY = 0.25D;
            this.actionCooldown = PLACE_COOLDOWN;
            this.stuckTicks = 0;
            world.playSoundAtEntity(this.creature, "step.ladder", 0.9F, 1.0F);
            return;
        }

        // Fallback for non-opaque 2-block walls (fences, cobblestone walls): place 1 temporary wooden plank step in air
        if (world.isAirBlock(sx, sy, sz) && world.isAirBlock(sx, sy + 1, sz)) {
            world.setBlock(sx, sy, sz, Blocks.planks, 0, 3);
            this.placedBlocks.add(new TempBlock(sx, sy, sz, Blocks.planks));
            this.creature.setPosition(sx + 0.5D, sy + 1.05D, sz + 0.5D);
            this.creature.motionY = 0.25D;
            this.actionCooldown = PLACE_COOLDOWN;
            this.stuckTicks = 0;
            world.playSoundAtEntity(this.creature, "step.wood", 0.9F, 1.0F);
        }
    }

    private void tickTempBlocks(World world) {
        if (this.placedBlocks.isEmpty()) return;
        Iterator<TempBlock> it = this.placedBlocks.iterator();
        while (it.hasNext()) {
            TempBlock tb = it.next();
            if (--tb.ticksLeft <= 0) {
                it.remove();
                removeTempBlock(world, tb);
            }
        }
    }

    private void cleanupAllTempBlocks() {
        World world = this.creature.worldObj;
        if (world == null || world.isRemote || this.placedBlocks.isEmpty()) return;
        for (TempBlock tb : this.placedBlocks) {
            removeTempBlock(world, tb);
        }
        this.placedBlocks.clear();
    }

    private static void removeTempBlock(World world, TempBlock tb) {
        if (world.blockExists(tb.x, tb.y, tb.z) && world.getBlock(tb.x, tb.y, tb.z) == tb.block) {
            // Silently restore air with 0 drops so it never griefs or litters.
            world.setBlockToAir(tb.x, tb.y, tb.z);
        }
    }
}
