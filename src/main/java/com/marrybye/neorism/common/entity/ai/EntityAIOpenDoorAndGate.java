package com.marrybye.neorism.common.entity.ai;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

/**
 * Allows faction NPCs (vampires, hunters, mercenaries) to seamlessly open wooden doors
 * and fence gates in their path, and close them behind once the squad passes through.
 */
public class EntityAIOpenDoorAndGate extends EntityAIBase {

    private static final int CLOSE_DELAY_TICKS = 60;

    private final EntityLiving entity;
    private final List<OpenedEntry> opened = new LinkedList<OpenedEntry>();
    private int scanCooldown = 0;

    private static final class OpenedEntry {

        final int x;
        final int y;
        final int z;
        final boolean isGate;
        int ticksLeft;

        OpenedEntry(int x, int y, int z, boolean isGate) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.isGate = isGate;
            this.ticksLeft = CLOSE_DELAY_TICKS;
        }
    }

    public EntityAIOpenDoorAndGate(EntityLiving entity) {
        this.entity = entity;
        this.setMutexBits(0);
    }

    @Override
    public boolean shouldExecute() {
        return this.entity.isEntityAlive();
    }

    @Override
    public boolean continueExecuting() {
        return this.entity.isEntityAlive();
    }

    @Override
    public void updateTask() {
        World world = this.entity.worldObj;
        if (world == null || world.isRemote) return;

        // Tick down previously opened doors/gates and close them if no living entity is in them.
        if (!this.opened.isEmpty()) {
            Iterator<OpenedEntry> it = this.opened.iterator();
            while (it.hasNext()) {
                OpenedEntry e = it.next();
                if (--e.ticksLeft <= 0) {
                    it.remove();
                    tryClose(world, e);
                }
            }
        }

        if (++this.scanCooldown < 4) return;
        this.scanCooldown = 0;

        if (this.entity.getNavigator()
            .noPath() && this.entity.getAttackTarget() == null) {
            return;
        }

        int cx = MathHelper.floor_double(this.entity.posX);
        int cy = MathHelper.floor_double(this.entity.posY);
        int cz = MathHelper.floor_double(this.entity.posZ);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = 0; dy <= 1; dy++) {
                    int bx = cx + dx;
                    int by = cy + dy;
                    int bz = cz + dz;
                    if (!world.blockExists(bx, by, bz)) continue;
                    Block block = world.getBlock(bx, by, bz);
                    if (block instanceof BlockDoor && block.getMaterial() == Material.wood) {
                        BlockDoor door = (BlockDoor) block;
                        if (!door.func_150015_f(world, bx, by, bz)) {
                            door.func_150014_a(world, bx, by, bz, true);
                            trackOpened(bx, by, bz, false);
                        }
                    } else if (block instanceof BlockFenceGate) {
                        int meta = world.getBlockMetadata(bx, by, bz);
                        if (!BlockFenceGate.isFenceGateOpen(meta)) {
                            world.setBlockMetadataWithNotify(bx, by, bz, meta | 4, 2);
                            world.playAuxSFXAtEntity(null, 1003, bx, by, bz, 0);
                            trackOpened(bx, by, bz, true);
                        }
                    }
                }
            }
        }
    }

    private void trackOpened(int x, int y, int z, boolean isGate) {
        for (OpenedEntry e : this.opened) {
            if (e.x == x && e.y == y && e.z == z) {
                e.ticksLeft = CLOSE_DELAY_TICKS;
                return;
            }
        }
        this.opened.add(new OpenedEntry(x, y, z, isGate));
    }

    private void tryClose(World world, OpenedEntry e) {
        if (!world.blockExists(e.x, e.y, e.z)) return;
        Block block = world.getBlock(e.x, e.y, e.z);
        if (e.isGate && block instanceof BlockFenceGate) {
            int meta = world.getBlockMetadata(e.x, e.y, e.z);
            if (BlockFenceGate.isFenceGateOpen(meta)) {
                world.setBlockMetadataWithNotify(e.x, e.y, e.z, meta & -5, 2);
                world.playAuxSFXAtEntity(null, 1003, e.x, e.y, e.z, 0);
            }
        } else if (!e.isGate && block instanceof BlockDoor && block.getMaterial() == Material.wood) {
            BlockDoor door = (BlockDoor) block;
            if (door.func_150015_f(world, e.x, e.y, e.z)) {
                door.func_150014_a(world, e.x, e.y, e.z, false);
            }
        }
    }
}
