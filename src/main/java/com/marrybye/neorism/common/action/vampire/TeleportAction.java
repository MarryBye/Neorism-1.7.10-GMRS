package com.marrybye.neorism.common.action.vampire;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.core.ModSounds;

/**
 * Vampire Teleport ability (blinks forward up to 16 blocks).
 */
public class TeleportAction extends ActionBase {

    public TeleportAction() {
        super("teleport", 200, 0, false, 5);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        Vec3 start = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 look = player.getLookVec();
        double dist = 14.0D;
        Vec3 end = Vec3.createVectorHelper(
            start.xCoord + look.xCoord * dist,
            start.yCoord + look.yCoord * dist,
            start.zCoord + look.zCoord * dist);

        MovingObjectPosition mop = player.worldObj.rayTraceBlocks(start, end);
        double targetX = end.xCoord;
        double targetY = end.yCoord;
        double targetZ = end.zCoord;

        if (mop != null && mop.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) {
            int nx = mop.blockX;
            int ny = mop.blockY;
            int nz = mop.blockZ;
            if (mop.sideHit == 0) ny -= 2;
            else if (mop.sideHit == 1) ny += 1;
            else if (mop.sideHit == 2) nz -= 1;
            else if (mop.sideHit == 3) nz += 1;
            else if (mop.sideHit == 4) nx -= 1;
            else if (mop.sideHit == 5) nx += 1;
            targetX = nx + 0.5D;
            targetZ = nz + 0.5D;
            targetY = ny;
        }

        int bx = MathHelper.floor_double(targetX);
        int by = MathHelper.floor_double(targetY);
        int bz = MathHelper.floor_double(targetZ);
        if (!isSafeDestination(player, bx, by, bz)) {
            // Try scanning a small vertical range around the destination for a safe pair of blocks.
            boolean found = false;
            for (int dy = 0; dy >= -3 && !found; dy--) {
                int candidateY = by + dy;
                if (isSafeDestination(player, bx, candidateY, bz)) {
                    by = candidateY;
                    found = true;
                }
            }
            if (!found) {
                return false;
            }
        }
        if (by < 1) return false;
        targetX = bx + 0.5D;
        targetY = by;
        targetZ = bz + 0.5D;

        ModSounds.playAt(player.worldObj, player.posX, player.posY, player.posZ, ModSounds.TELEPORT_AWAY, 1.0F, 1.0F);

        player.setPositionAndUpdate(targetX, targetY, targetZ);
        player.fallDistance = 0.0F;

        ModSounds.playAt(player.worldObj, targetX, targetY, targetZ, ModSounds.TELEPORT_HERE, 1.0F, 1.0F);
        if (player.worldObj instanceof WorldServer) {
            ((WorldServer) player.worldObj)
                .func_147487_a("portal", targetX, targetY + 0.5D, targetZ, 32, 0.5D, 0.5D, 0.5D, 0.1D);
        }
        return true;
    }

    private static boolean isSafeDestination(EntityPlayer player, int x, int y, int z) {
        if (y < 1) return false;
        if (player.worldObj.getBlock(x, y, z)
            .getMaterial()
            .isSolid()) return false;
        if (player.worldObj.getBlock(x, y + 1, z)
            .getMaterial()
            .isSolid()) return false;
        if (player.worldObj.getBlock(x, y, z)
            .getMaterial()
            .isLiquid()) return false;
        if (player.worldObj.getBlock(x, y + 1, z)
            .getMaterial()
            .isLiquid()) return false;
        Block below = player.worldObj.getBlock(x, y - 1, z);
        return below != null && below.getMaterial()
            .isSolid();
    }
}
