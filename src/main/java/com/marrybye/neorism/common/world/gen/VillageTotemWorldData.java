package com.marrybye.neorism.common.world.gen;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Villages whose layout had no totem plaza and that were already given one, so a totem is never added twice.
 */
public class VillageTotemWorldData extends WorldSavedData {

    public static final String DATA_NAME = "Neorism_VillageTotems";

    private final Set<String> villages = new HashSet<String>();

    public VillageTotemWorldData(String name) {
        super(name);
    }

    public static VillageTotemWorldData get(World world) {
        VillageTotemWorldData data = (VillageTotemWorldData) world.perWorldStorage
            .loadData(VillageTotemWorldData.class, DATA_NAME);
        if (data == null) {
            data = new VillageTotemWorldData(DATA_NAME);
            world.perWorldStorage.setData(DATA_NAME, data);
        }
        return data;
    }

    public boolean contains(String village) {
        return villages.contains(village);
    }

    public void add(String village) {
        if (villages.add(village)) markDirty();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        villages.clear();
        NBTTagList list = nbt.getTagList("Villages", 8);
        for (int i = 0; i < list.tagCount(); i++) {
            villages.add(list.getStringTagAt(i));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (String village : villages) {
            list.appendTag(new NBTTagString(village));
        }
        nbt.setTag("Villages", list);
    }
}
