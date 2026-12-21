package com.marrybye.neorism.common.entity.minion;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.util.Constants;

/**
 * WorldSavedData storage for all Lord minion controllers.
 */
public class MinionWorldData extends WorldSavedData {

    public static final String IDENTIFIER = "neorism_minions";
    private final Map<UUID, PlayerMinionController> controllers = new HashMap<UUID, PlayerMinionController>();

    public MinionWorldData() {
        super(IDENTIFIER);
    }

    public MinionWorldData(String id) {
        super(id);
    }

    public static MinionWorldData get(World world) {
        if (world == null) return null;
        World storageWorld = world;
        if (!world.isRemote) {
            net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
            if (server != null) {
                net.minecraft.world.WorldServer overworld = server.worldServerForDimension(0);
                if (overworld != null) {
                    storageWorld = overworld;
                }
            }
        }
        if (storageWorld.mapStorage == null) return null;
        MinionWorldData data = (MinionWorldData) storageWorld.mapStorage.loadData(MinionWorldData.class, IDENTIFIER);
        if (data == null) {
            data = new MinionWorldData();
            storageWorld.mapStorage.setData(IDENTIFIER, data);
        }
        return data;
    }

    private void bindController(PlayerMinionController controller) {
        if (controller == null) return;
        controller.setChangeCallback(new Runnable() {

            @Override
            public void run() {
                markDirty();
            }
        });
    }

    public PlayerMinionController getController(UUID lordUUID) {
        if (lordUUID == null) return null;
        PlayerMinionController c = controllers.get(lordUUID);
        if (c != null) bindController(c);
        return c;
    }

    public PlayerMinionController getOrCreateController(UUID lordUUID) {
        if (lordUUID == null) return null;
        PlayerMinionController c = controllers.get(lordUUID);
        if (c == null) {
            c = new PlayerMinionController(lordUUID);
            bindController(c);
            controllers.put(lordUUID, c);
            markDirty();
        } else {
            bindController(c);
        }
        return c;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        controllers.clear();
        NBTTagList list = tag.getTagList("Controllers", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound cTag = list.getCompoundTagAt(i);
            try {
                UUID uuid = UUID.fromString(cTag.getString("LordUUID"));
                PlayerMinionController c = new PlayerMinionController(uuid);
                bindController(c);
                c.readFromNBT(cTag);
                controllers.put(uuid, c);
            } catch (Exception ignored) {}
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<UUID, PlayerMinionController> entry : controllers.entrySet()) {
            NBTTagCompound cTag = new NBTTagCompound();
            entry.getValue()
                .writeToNBT(cTag);
            list.appendTag(cTag);
        }
        tag.setTag("Controllers", list);
    }
}
