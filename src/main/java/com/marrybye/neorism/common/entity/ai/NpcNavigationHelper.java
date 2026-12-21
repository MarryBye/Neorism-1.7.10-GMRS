package com.marrybye.neorism.common.entity.ai;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.pathfinding.PathEntity;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * Step-by-step navigation helper for faction NPCs and golems.
 * Minecraft 1.7.10 PathNavigate refuses paths longer than the entity's follow range
 * (30-35 for NPCs and only 16 for vanilla golems), so long-distance chases fail to produce
 * any path and the mob silently stands still. This helper splits long moves into reachable
 * waypoints and rejects invalid destinations such as roofs, tree leaves and water.
 */
public final class NpcNavigationHelper {

    /** Allowed angular deviations around the direct line to the destination. */
    private static final double[] ANGLE_OFFSETS_DEGREES = { 0.0D, 25.0D, -25.0D, 50.0D, -50.0D, 75.0D, -75.0D };
    private static final double[] DIRECT_FALLBACK_FRACTIONS = { 0.75D, 0.5D, 0.3D, 0.15D };

    private NpcNavigationHelper() {}

    public static double getStepRange(EntityCreature mob) {
        double followRange = 32.0D;
        if (mob != null) {
            IAttributeInstance attribute = mob.getEntityAttribute(SharedMonsterAttributes.followRange);
            if (attribute != null) {
                followRange = attribute.getAttributeValue();
            }
        }
        return Math.max(12.0D, Math.min(24.0D, followRange - 4.0D));
    }

    public static int getRequiredHeight(EntityCreature mob) {
        return mob instanceof EntityIronGolem ? 3 : 2;
    }

    /**
     * Moves the mob toward (tx, ty, tz). Targets further than the navigator's effective range
     * are approached through reachable intermediate waypoints on walkable ground near the mob's
     * current elevation.
     */
    public static boolean tryMoveToPositionStepped(EntityCreature mob, double tx, double ty, double tz, double speed) {
        if (mob == null || mob.worldObj == null || mob.worldObj.isRemote) return false;
        World world = mob.worldObj;
        double dx = tx - mob.posX;
        double dz = tz - mob.posZ;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double stepRange = getStepRange(mob);
        int height = getRequiredHeight(mob);

        if (dist <= stepRange) {
            if (mob.getNavigator()
                .tryMoveToXYZ(tx, ty, tz, speed)) {
                return true;
            }
            // Target cell might be occupied or slightly offset; try nearby walkable spots.
            double step = 1.0D;
            int[][] offsets = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 }, { 1, 1 }, { 1, -1 }, { -1, 1 }, { -1, -1 },
                { 2, 0 }, { -2, 0 }, { 0, 2 }, { 0, -2 } };
            for (int[] offset : offsets) {
                int bx = MathHelper.floor_double(tx + offset[0] * step);
                int bz = MathHelper.floor_double(tz + offset[1] * step);
                int wy = findWalkableSurfaceNear(world, bx, bz, ty, height);
                if (wy == Integer.MIN_VALUE) continue;
                if (mob.getNavigator()
                    .tryMoveToXYZ(bx + 0.5D, wy, bz + 0.5D, speed)) {
                    return true;
                }
            }
            // Direct destination is blocked (wall, fence, ravine). Approach it through a closer
            // reachable waypoint so obstacle abilities can engage at the barrier.
            double baseAngle = Math.atan2(dz, dx);
            double maxLen = Math.max(2.0D, dist);
            for (double fraction : DIRECT_FALLBACK_FRACTIONS) {
                double len = Math.max(1.5D, maxLen * fraction);
                if (len >= dist) continue;
                if (tryWaypointAtAngles(mob, world, baseAngle, len, height, speed)) {
                    return true;
                }
            }
            return false;
        }

        double stepLen = Math.min(dist, 16.0D);
        if (stepLen > stepRange) stepLen = stepRange;
        double baseAngle = Math.atan2(dz, dx);
        if (tryWaypointAtAngles(mob, world, baseAngle, stepLen, height, speed)) {
            return true;
        }
        // Shorter fallback waypoints help when the long ray keeps landing inside cliffs/water.
        double shortLen = Math.max(4.0D, Math.min(stepLen * 0.55D, 10.0D));
        if (shortLen < stepLen && tryWaypointAtAngles(mob, world, baseAngle, shortLen, height, speed)) {
            return true;
        }
        return false;
    }

    private static boolean tryWaypointAtAngles(EntityCreature mob, World world, double baseAngle, double length,
        int height, double speed) {
        for (double offsetDegrees : ANGLE_OFFSETS_DEGREES) {
            double angle = baseAngle + Math.toRadians(offsetDegrees);
            double nx = mob.posX + Math.cos(angle) * length;
            double nz = mob.posZ + Math.sin(angle) * length;
            int bx = MathHelper.floor_double(nx);
            int bz = MathHelper.floor_double(nz);
            if (!world.blockExists(bx, MathHelper.floor_double(mob.posY), bz)) continue;
            int wy = findWalkableSurfaceNear(world, bx, bz, mob.boundingBox.minY, height);
            if (wy == Integer.MIN_VALUE) continue;
            if (mob.getNavigator()
                .tryMoveToXYZ(bx + 0.5D, wy, bz + 0.5D, speed)) {
                return true;
            }
        }
        return false;
    }

    public static boolean tryMoveToTargetStepped(EntityCreature mob, EntityLivingBase target, double speed) {
        if (mob == null || target == null || mob.worldObj == null || mob.worldObj.isRemote) return false;
        double dx = target.posX - mob.posX;
        double dz = target.posZ - mob.posZ;
        double dist = Math.sqrt(dx * dx + dz * dz);
        double stepRange = getStepRange(mob);
        if (dist <= stepRange) {
            if (mob.getNavigator()
                .tryMoveToEntityLiving(target, speed)) {
                return true;
            }
            // Fall through to a positioned move so the mob at least walks up to the barrier
            // and lets door/obstacle abilities act.
            return tryMoveToPositionStepped(mob, target.posX, target.boundingBox.minY, target.posZ, speed);
        }
        return tryMoveToPositionStepped(mob, target.posX, target.boundingBox.minY, target.posZ, speed);
    }

    /**
     * Returns true when a direct path to the target exists within a single navigator range and
     * the path endpoint is within 2.5 blocks of the target.
     */
    public static boolean hasDirectPath(EntityCreature mob, EntityLivingBase target) {
        if (mob == null || target == null || mob.worldObj == null || mob.worldObj.isRemote) return false;
        double distSq = mob.getDistanceSqToEntity(target);
        double stepRange = getStepRange(mob);
        if (distSq > stepRange * stepRange) return false;
        PathEntity path = mob.getNavigator()
            .getPathToEntityLiving(target);
        if (path == null) return false;
        PathPoint finalPoint = path.getFinalPathPoint();
        if (finalPoint == null) return false;
        return target.getDistanceSq(finalPoint.xCoord, finalPoint.yCoord, finalPoint.zCoord) <= 6.25D;
    }

    /**
     * Finds a walkable feet Y near refFeetY at the given column. Scans a limited vertical window
     * around the reference to avoid picking roofs, tree canopies or cave floors far below.
     */
    public static int findWalkableSurfaceNear(World world, int bx, int bz, double refFeetY, int height) {
        int ref = MathHelper.floor_double(refFeetY);
        int minY = Math.max(1, ref - 6);
        int maxY = Math.min(253, ref + 8);
        int bestY = Integer.MIN_VALUE;
        int bestDiff = Integer.MAX_VALUE;
        for (int y = maxY; y >= minY; y--) {
            if (!world.blockExists(bx, y, bz)) continue;
            if (!isSupport(world, bx, y - 1, bz)) continue;
            if (!isColumnClear(world, bx, y, bz, height)) continue;
            int diff = Math.abs(y - ref);
            if (diff < bestDiff) {
                bestDiff = diff;
                bestY = y;
            }
        }
        if (bestY != Integer.MIN_VALUE) return bestY;

        if (!world.blockExists(bx, ref, bz)) return Integer.MIN_VALUE;
        int top = world.getTopSolidOrLiquidBlock(bx, bz);
        if (top <= 1 || top >= 255) return Integer.MIN_VALUE;
        if (!isSupport(world, bx, top - 1, bz)) return Integer.MIN_VALUE;
        if (!isColumnClear(world, bx, top, bz, height)) return Integer.MIN_VALUE;
        return top;
    }

    public static boolean isPassable(World world, int x, int y, int z) {
        if (world == null || y < 0 || y >= 256 || !world.blockExists(x, y, z)) return false;
        Block block = world.getBlock(x, y, z);
        if (block == null) return false;
        Material material = block.getMaterial();
        if (material == Material.air) return true;
        if (material.isLiquid()) return false;
        return !material.blocksMovement();
    }

    public static boolean isColumnClear(World world, int x, int feetY, int z, int height) {
        for (int i = 0; i < height; i++) {
            if (!isPassable(world, x, feetY + i, z)) return false;
        }
        return true;
    }

    public static boolean isSupport(World world, int x, int y, int z) {
        if (world == null || y < 0 || y >= 256 || !world.blockExists(x, y, z)) return false;
        Block block = world.getBlock(x, y, z);
        if (block == null) return false;
        Material material = block.getMaterial();
        if (material == Material.air || material == Material.leaves
            || material == Material.water
            || material == Material.lava) {
            return false;
        }
        return material.isSolid() || material.blocksMovement();
    }
}
