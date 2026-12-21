package com.marrybye.neorism.common.tileentity;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.world.World;

/**
 * TileEntity for Fog Diffusers generating dark artificial mist that protects vampires from sun damage.
 */
public class TileEntityFogDiffuser extends TileEntityNeorism {

    private static final Map<World, Set<TileEntityFogDiffuser>> ACTIVE_BY_WORLD = Collections
        .synchronizedMap(new WeakHashMap<World, Set<TileEntityFogDiffuser>>());
    public static final double RADIUS = 16.0D;

    @Override
    public void validate() {
        super.validate();
        addActive();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        removeActive();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        removeActive();
    }

    private void addActive() {
        if (worldObj == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityFogDiffuser> set = ACTIVE_BY_WORLD.get(worldObj);
            if (set == null) {
                set = Collections.newSetFromMap(new ConcurrentHashMap<TileEntityFogDiffuser, Boolean>());
                ACTIVE_BY_WORLD.put(worldObj, set);
            }
            set.add(this);
        }
    }

    private void removeActive() {
        if (worldObj == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityFogDiffuser> set = ACTIVE_BY_WORLD.get(worldObj);
            if (set != null) {
                set.remove(this);
                if (set.isEmpty()) {
                    ACTIVE_BY_WORLD.remove(worldObj);
                }
            }
        }
    }

    public static Set<TileEntityFogDiffuser> getActiveDiffusers(World world) {
        if (world == null) return Collections.emptySet();
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityFogDiffuser> set = ACTIVE_BY_WORLD.get(world);
            if (set == null) return Collections.emptySet();
            return Collections.unmodifiableSet(set);
        }
    }

    public static void clearWorld(World world) {
        if (world == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            ACTIVE_BY_WORLD.remove(world);
        }
    }

    @Override
    public void updateEntity() {
        super.updateEntity();
        if (worldObj.isRemote && worldObj.rand.nextInt(3) == 0) {
            double rx = (worldObj.rand.nextDouble() - 0.5D) * RADIUS * 1.5D;
            double rz = (worldObj.rand.nextDouble() - 0.5D) * RADIUS * 1.5D;
            worldObj.spawnParticle(
                "smoke",
                xCoord + 0.5D + rx,
                yCoord + 0.5D + worldObj.rand.nextDouble() * 2.0D,
                zCoord + 0.5D + rz,
                0,
                0.02D,
                0);
        }
    }

    public static boolean isEntityProtected(Entity entity) {
        if (entity == null || entity.worldObj == null) return false;
        for (TileEntityFogDiffuser diffuser : getActiveDiffusers(entity.worldObj)) {
            if (diffuser != null && diffuser.worldObj == entity.worldObj && !diffuser.isInvalid()) {
                double distSq = entity
                    .getDistanceSq(diffuser.xCoord + 0.5D, diffuser.yCoord + 0.5D, diffuser.zCoord + 0.5D);
                if (distSq <= RADIUS * RADIUS) {
                    return true;
                }
            }
        }
        return false;
    }
}
