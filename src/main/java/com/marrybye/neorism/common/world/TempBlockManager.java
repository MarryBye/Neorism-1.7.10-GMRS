package com.marrybye.neorism.common.world;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;

/**
 * Persistent registry of temporary blocks placed by faction NPCs to climb obstacles.
 * Entries survive chunk unloads and server restarts; expired blocks are removed as soon as their
 * chunk is loaded again so no ladder or plank is left behind in the world.
 */
public class TempBlockManager extends WorldSavedData {

    public static final String DATA_NAME = "Neorism_TempBlocks";

    private static final class TempBlockEntry {

        final int x;
        final int y;
        final int z;
        final int blockId;
        long expireTick;
        int ownerEntityId;

        TempBlockEntry(int x, int y, int z, int blockId, long expireTick, int ownerEntityId) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.blockId = blockId;
            this.expireTick = expireTick;
            this.ownerEntityId = ownerEntityId;
        }
    }

    private final List<TempBlockEntry> entries = new ArrayList<TempBlockEntry>();

    public TempBlockManager() {
        super(DATA_NAME);
    }

    public TempBlockManager(String name) {
        super(name);
    }

    public static TempBlockManager get(World world) {
        if (world == null || world.isRemote || world.mapStorage == null) return null;
        TempBlockManager data = (TempBlockManager) world.mapStorage.loadData(TempBlockManager.class, DATA_NAME);
        if (data == null) {
            data = new TempBlockManager(DATA_NAME);
            world.mapStorage.setData(DATA_NAME, data);
        }
        return data;
    }

    public static void add(World world, int x, int y, int z, Block block, int lifetimeTicks, int ownerEntityId) {
        TempBlockManager data = get(world);
        if (data == null || block == null) return;
        int blockId = Block.getIdFromBlock(block);
        if (blockId <= 0) return;
        long expireTick = world.getTotalWorldTime() + Math.max(1, lifetimeTicks);
        for (Iterator<TempBlockEntry> it = data.entries.iterator(); it.hasNext();) {
            TempBlockEntry existing = it.next();
            if (existing.x == x && existing.y == y && existing.z == z) {
                it.remove();
            }
        }
        data.entries.add(new TempBlockEntry(x, y, z, blockId, expireTick, ownerEntityId));
        data.markDirty();
    }

    /**
     * Removes or expires temporary blocks owned by a dying entity immediately when possible.
     */
    public static void expireOwner(World world, int ownerEntityId) {
        TempBlockManager data = get(world);
        if (data == null || data.entries.isEmpty()) return;
        boolean changed = false;
        for (Iterator<TempBlockEntry> it = data.entries.iterator(); it.hasNext();) {
            TempBlockEntry entry = it.next();
            if (entry.ownerEntityId != ownerEntityId) continue;
            entry.ownerEntityId = 0;
            entry.expireTick = 0L;
            changed = true;
            if (tryRemove(world, entry)) {
                it.remove();
            }
        }
        if (changed) data.markDirty();
    }

    public static void tick(World world) {
        if (world == null || world.isRemote) return;
        TempBlockManager data = get(world);
        if (data == null || data.entries.isEmpty()) return;
        long now = world.getTotalWorldTime();
        boolean changed = false;
        for (Iterator<TempBlockEntry> it = data.entries.iterator(); it.hasNext();) {
            TempBlockEntry entry = it.next();
            if (entry.expireTick > now) continue;
            changed = true;
            if (tryRemove(world, entry)) {
                it.remove();
            }
        }
        if (changed) data.markDirty();
    }

    /**
     * Attempts to remove an entry's block. Returns true when the entry can be discarded, or false
     * when its chunk is not loaded so the entry must be kept for a later attempt.
     */
    private static boolean tryRemove(World world, TempBlockEntry entry) {
        if (!world.blockExists(entry.x, entry.y, entry.z)) return false;
        Block expected = Block.getBlockById(entry.blockId);
        Block current = world.getBlock(entry.x, entry.y, entry.z);
        if (expected != null && current == expected) {
            world.setBlockToAir(entry.x, entry.y, entry.z);
        }
        return true;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        entries.clear();
        NBTTagList list = nbt.getTagList("Blocks", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            entries.add(
                new TempBlockEntry(
                    tag.getInteger("X"),
                    tag.getInteger("Y"),
                    tag.getInteger("Z"),
                    tag.getInteger("Block"),
                    tag.getLong("Expire"),
                    tag.getInteger("Owner")));
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (TempBlockEntry entry : entries) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("X", entry.x);
            tag.setInteger("Y", entry.y);
            tag.setInteger("Z", entry.z);
            tag.setInteger("Block", entry.blockId);
            tag.setLong("Expire", entry.expireTick);
            tag.setInteger("Owner", entry.ownerEntityId);
            list.appendTag(tag);
        }
        nbt.setTag("Blocks", list);
    }
}
