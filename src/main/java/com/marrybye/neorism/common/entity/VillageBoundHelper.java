package com.marrybye.neorism.common.entity;

import net.minecraft.entity.EntityCreature;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChunkCoordinates;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Shared bookkeeping for faction NPCs tied to a place: village garrisons, camps, huts, altars and crypts.
 * Minecraft 1.7.10 does not save the home area of a creature, so guards would forget their post (and start
 * despawning) after every chunk reload.
 */
public final class VillageBoundHelper {

    private static final int STALE_ROLE_CHECK_INTERVAL = 100;

    private VillageBoundHelper() {}

    public static void writeHome(EntityCreature entity, NBTTagCompound tag) {
        if (!entity.hasHome()) return;
        ChunkCoordinates home = entity.getHomePosition();
        tag.setInteger("NeorismHomeX", home.posX);
        tag.setInteger("NeorismHomeY", home.posY);
        tag.setInteger("NeorismHomeZ", home.posZ);
        tag.setInteger("NeorismHomeRadius", (int) entity.func_110174_bM());
    }

    public static void readHome(EntityCreature entity, NBTTagCompound tag) {
        if (!tag.hasKey("NeorismHomeRadius")) return;
        entity.setHomeArea(
            tag.getInteger("NeorismHomeX"),
            tag.getInteger("NeorismHomeY"),
            tag.getInteger("NeorismHomeZ"),
            tag.getInteger("NeorismHomeRadius"));
    }

    /**
     * Releases a raid role whose raid ended while the NPC was in an unloaded chunk.
     */
    public static void tickStaleRaidRole(EntityCreature entity) {
        if (entity.worldObj.isRemote || entity.ticksExisted % STALE_ROLE_CHECK_INTERVAL != 0) return;
        ICaptureAttributes info = ((IVillageCaptureEntity) entity).getCaptureInfo();
        if (info instanceof TileEntityTotem && !((TileEntityTotem) info).isRaidActive()) {
            ((TileEntityTotem) info).releaseRaidRole(entity);
        }
    }
}
