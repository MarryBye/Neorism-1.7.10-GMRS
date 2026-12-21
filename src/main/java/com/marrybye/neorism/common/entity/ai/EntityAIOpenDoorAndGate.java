package com.marrybye.neorism.common.entity.ai;

import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Allows faction NPCs (vampires, hunters, mercenaries) to seamlessly open wooden doors,
 * fence gates and wooden trapdoors in their path, and close them behind once the passage
 * is clear of living entities.
 */
public class EntityAIOpenDoorAndGate extends EntityAIBase {

    private static final int CLOSE_DELAY_TICKS = 60;
    private static final int TYPE_DOOR = 0;
    private static final int TYPE_GATE = 1;
    private static final int TYPE_TRAPDOOR = 2;

    private final EntityLiving entity;
    private final List<OpenedEntry> opened = new LinkedList<OpenedEntry>();
    private int scanCooldown = 0;

    private static final class OpenedEntry {

        final int x;
        final int y;
        final int z;
        final int type;
        int ticksLeft;
        int deferCount;

        OpenedEntry(int x, int y, int z, int type) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.type = type;
            this.ticksLeft = CLOSE_DELAY_TICKS;
            this.deferCount = 0;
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

        // Tick down previously opened doors/gates/trapdoors and close them if the doorway is clear.
        if (!this.opened.isEmpty()) {
            Iterator<OpenedEntry> it = this.opened.iterator();
            while (it.hasNext()) {
                OpenedEntry e = it.next();
                if (--e.ticksLeft <= 0) {
                    if (isDoorwayOccupied(world, e) && e.deferCount < 3) {
                        e.deferCount++;
                        e.ticksLeft = 25;
                        continue;
                    }
                    it.remove();
                    closeEntry(world, e);
                }
            }
        }

        if (++this.scanCooldown < 4) return;
        this.scanCooldown = 0;

        boolean hasPath = !this.entity.getNavigator()
            .noPath();
        EntityLivingBase target = this.entity.getAttackTarget();
        double motionSq = this.entity.motionX * this.entity.motionX + this.entity.motionZ * this.entity.motionZ;
        boolean moving = motionSq > 0.0005D;
        boolean raiding = isRaiding();
        // Scan whenever the NPC is moving, has a target/path or participates in a raid. No early
        // bail-out on noPath so closed fence gates (invisible to 1.7.10 pathfinding) still open.
        if (!moving && target == null && !hasPath && !raiding) {
            return;
        }

        double goalY = resolveGoalY(target);
        int cx = MathHelper.floor_double(this.entity.posX);
        int cy = MathHelper.floor_double(this.entity.boundingBox.minY);
        int cz = MathHelper.floor_double(this.entity.posZ);

        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                for (int dy = -1; dy <= 2; dy++) {
                    int bx = cx + dx;
                    int by = cy + dy;
                    int bz = cz + dz;
                    if (!world.blockExists(bx, by, bz)) continue;
                    Block block = world.getBlock(bx, by, bz);
                    if (block instanceof BlockDoor && block.getMaterial() == Material.wood) {
                        int meta = world.getBlockMetadata(bx, by, bz);
                        if ((meta & 8) != 0) {
                            by--;
                            if (!world.blockExists(bx, by, bz)) continue;
                            block = world.getBlock(bx, by, bz);
                            if (!(block instanceof BlockDoor) || block.getMaterial() != Material.wood) continue;
                        }
                        BlockDoor door = (BlockDoor) block;
                        if (!door.func_150015_f(world, bx, by, bz)) {
                            door.func_150014_a(world, bx, by, bz, true);
                            trackOpened(bx, by, bz, TYPE_DOOR);
                        }
                    } else if (block instanceof BlockFenceGate) {
                        int meta = world.getBlockMetadata(bx, by, bz);
                        if (!BlockFenceGate.isFenceGateOpen(meta)) {
                            world.setBlockMetadataWithNotify(bx, by, bz, meta | 4, 2);
                            world.playAuxSFXAtEntity(null, 1003, bx, by, bz, 0);
                            trackOpened(bx, by, bz, TYPE_GATE);
                        }
                    } else if (block instanceof BlockTrapDoor && block.getMaterial() == Material.wood) {
                        int meta = world.getBlockMetadata(bx, by, bz);
                        if (BlockTrapDoor.func_150118_d(meta)) continue;
                        boolean shouldOpen;
                        if (dy <= 0) {
                            shouldOpen = dy == 0 ? (moving || hasPath || raiding || target != null)
                                : (goalY < this.entity.posY - 1.5D && isSafeBelowTrapdoor(world, bx, by, bz));
                        } else if (dy == 1) {
                            shouldOpen = this.entity.isOnLadder() || goalY > this.entity.posY + 1.0D || moving;
                        } else {
                            shouldOpen = this.entity.isOnLadder() || goalY > this.entity.posY + 2.0D;
                        }
                        if (shouldOpen) {
                            world.setBlockMetadataWithNotify(bx, by, bz, meta ^ 4, 2);
                            world.playAuxSFXAtEntity(null, 1003, bx, by, bz, 0);
                            trackOpened(bx, by, bz, TYPE_TRAPDOOR);
                        }
                    }
                }
            }
        }
    }

    private boolean isRaiding() {
        if (!(this.entity instanceof IVillageCaptureEntity)) return false;
        IVillageCaptureEntity capture = (IVillageCaptureEntity) this.entity;
        return capture.isAttackingVillage() || capture.isDefendingVillage();
    }

    private double resolveGoalY(EntityLivingBase target) {
        if (target != null) return target.posY;
        if (this.entity instanceof IVillageCaptureEntity) {
            ICaptureAttributes info = ((IVillageCaptureEntity) this.entity).getCaptureInfo();
            if (info != null) return info.getY();
        }
        return this.entity.posY;
    }

    private boolean isSafeBelowTrapdoor(World world, int x, int y, int z) {
        for (int d = 1; d <= 6; d++) {
            int yy = y - d;
            if (yy <= 0) return false;
            if (!world.blockExists(x, yy, z)) return false;
            Block block = world.getBlock(x, yy, z);
            if (block == null) return false;
            Material material = block.getMaterial();
            if (material == Material.lava || block == Blocks.lava || block == Blocks.flowing_lava) {
                return false;
            }
            if (material.blocksMovement() || material.isSolid()) {
                return true;
            }
        }
        return false;
    }

    private void trackOpened(int x, int y, int z, int type) {
        for (OpenedEntry e : this.opened) {
            if (e.x == x && e.y == y && e.z == z) {
                e.ticksLeft = CLOSE_DELAY_TICKS;
                return;
            }
        }
        this.opened.add(new OpenedEntry(x, y, z, type));
    }

    private boolean isDoorwayOccupied(World world, OpenedEntry e) {
        AxisAlignedBB box = AxisAlignedBB
            .getBoundingBox(e.x - 0.6D, e.y - 0.5D, e.z - 0.6D, e.x + 1.6D, e.y + 2.0D, e.z + 1.6D);
        List<EntityLivingBase> entities = world.getEntitiesWithinAABB(EntityLivingBase.class, box);
        for (EntityLivingBase living : entities) {
            if (living != null && living.isEntityAlive()) {
                return true;
            }
        }
        return false;
    }

    private void closeEntry(World world, OpenedEntry e) {
        if (!world.blockExists(e.x, e.y, e.z)) return;
        Block block = world.getBlock(e.x, e.y, e.z);
        if (e.type == TYPE_GATE) {
            if (block instanceof BlockFenceGate) {
                int meta = world.getBlockMetadata(e.x, e.y, e.z);
                if (BlockFenceGate.isFenceGateOpen(meta)) {
                    world.setBlockMetadataWithNotify(e.x, e.y, e.z, meta & ~4, 2);
                    world.playAuxSFXAtEntity(null, 1003, e.x, e.y, e.z, 0);
                }
            }
        } else if (e.type == TYPE_DOOR) {
            if (block instanceof BlockDoor && block.getMaterial() == Material.wood) {
                BlockDoor door = (BlockDoor) block;
                if (door.func_150015_f(world, e.x, e.y, e.z)) {
                    door.func_150014_a(world, e.x, e.y, e.z, false);
                }
            }
        } else if (e.type == TYPE_TRAPDOOR) {
            if (block instanceof BlockTrapDoor && block.getMaterial() == Material.wood) {
                int meta = world.getBlockMetadata(e.x, e.y, e.z);
                if (BlockTrapDoor.func_150118_d(meta)) {
                    world.setBlockMetadataWithNotify(e.x, e.y, e.z, meta & ~4, 2);
                    world.playAuxSFXAtEntity(null, 1003, e.x, e.y, e.z, 0);
                }
            }
        }
    }
}
