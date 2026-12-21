package com.marrybye.neorism.common.world.gen;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Persistent list of generated Velmorra portal ruins per world.
 */
public class VelmorraPortalWorldData extends WorldSavedData {

    public static final String DATA_NAME = "Neorism_VelmorraPortals";

    private final List<ChunkCoordinates> portals = new ArrayList<ChunkCoordinates>();

    public VelmorraPortalWorldData() {
        super(DATA_NAME);
    }

    public VelmorraPortalWorldData(String name) {
        super(name);
    }

    public static VelmorraPortalWorldData get(World world) {
        if (world == null || world.isRemote || world.mapStorage == null) return null;
        VelmorraPortalWorldData data = (VelmorraPortalWorldData) world.mapStorage
            .loadData(VelmorraPortalWorldData.class, DATA_NAME);
        if (data == null) {
            data = new VelmorraPortalWorldData(DATA_NAME);
            world.mapStorage.setData(DATA_NAME, data);
        }
        return data;
    }

    public void addPortal(int x, int y, int z) {
        ChunkCoordinates pos = new ChunkCoordinates(x, y, z);
        if (!portals.contains(pos)) {
            portals.add(pos);
            markDirty();
        }
    }

    public List<ChunkCoordinates> getPortals() {
        return portals;
    }

    public ChunkCoordinates getNearest(int px, int pz) {
        ChunkCoordinates nearest = null;
        double minDistSq = Double.MAX_VALUE;
        for (ChunkCoordinates pos : portals) {
            double dx = pos.posX - px;
            double dz = pos.posZ - pz;
            double distSq = dx * dx + dz * dz;
            if (distSq < minDistSq) {
                minDistSq = distSq;
                nearest = pos;
            }
        }
        return nearest;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        portals.clear();
        NBTTagList list = nbt.getTagList("Portals", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            portals.add(new ChunkCoordinates(tag.getInteger("X"), tag.getInteger("Y"), tag.getInteger("Z")));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (ChunkCoordinates pos : portals) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("X", pos.posX);
            tag.setInteger("Y", pos.posY);
            tag.setInteger("Z", pos.posZ);
            list.appendTag(tag);
        }
        nbt.setTag("Portals", list);
    }
}
