package com.marrybye.neorism.common.world.dimensions.velmorra;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.MathHelper;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.util.Helper;

/**
 * Moves players between Velmorra and the dimension they came from. The return point survives the player's death.
 */
public final class VelmorraTravel {

    private static final String TAG_RETURN = "NeorismVelmorraReturn";
    private static final int PORTAL_COOLDOWN = 100;

    private VelmorraTravel() {}

    /**
     * Sends the player to the entry point of Velmorra and remembers a safe point next to them.
     *
     * @return false while the realm is being recreated
     */
    public static boolean enter(EntityPlayerMP player) {
        MinecraftServer server = MinecraftServer.getServer();
        VelmorraRealm realm = VelmorraRealm.get();
        if (server == null || realm == null || realm.isResetPending()) return false;
        WorldServer velmorra = server.worldServerForDimension(Config.dimensionVelmorraId);
        if (velmorra == null || velmorra.provider.dimensionId != Config.dimensionVelmorraId) return false;

        int x = MathHelper.floor_double(player.posX);
        int y = MathHelper.floor_double(player.posY);
        int z = MathHelper.floor_double(player.posZ);
        int[] safe = Helper.findSafeSpotNear(player.worldObj, x, y, z, 4, 4);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("Dim", player.dimension);
        tag.setInteger("X", safe != null ? safe[0] : x);
        tag.setInteger("Y", safe != null ? safe[1] : y);
        tag.setInteger("Z", safe != null ? safe[2] : z);
        tag.setInteger("Realm", realm.getGeneration());
        getPersistentTag(player).setTag(TAG_RETURN, tag);

        transfer(server, player, velmorra, 0.5D, 65.0D, -34.0D);
        return true;
    }

    /**
     * Returns the player next to the portal they entered through, or to their bed or the world spawn.
     */
    public static void leave(EntityPlayerMP player) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        NBTTagCompound tag = getPersistentTag(player).getCompoundTag(TAG_RETURN);
        int dim = tag.hasKey("Dim") ? tag.getInteger("Dim") : 0;
        WorldServer target = dim == Config.dimensionVelmorraId ? null : server.worldServerForDimension(dim);
        if (target == null || target.provider.dimensionId != dim) {
            dim = 0;
            target = server.worldServerForDimension(0);
            tag = new NBTTagCompound();
        }

        int[] spot = null;
        if (tag.hasKey("X")) {
            spot = Helper.findSafeSpotNear(target, tag.getInteger("X"), tag.getInteger("Y"), tag.getInteger("Z"), 4, 4);
        }
        if (spot == null) {
            ChunkCoordinates bed = player.getBedLocation(dim);
            if (bed != null) bed = EntityPlayer.verifyRespawnCoordinates(target, bed, player.isSpawnForced(dim));
            if (bed != null) spot = Helper.findSafeSpotNear(target, bed.posX, bed.posY, bed.posZ, 2, 2);
        }
        if (spot == null) {
            int x = target.getSpawnPoint().posX;
            int z = target.getSpawnPoint().posZ;
            spot = new int[] { x, target.getTopSolidOrLiquidBlock(x, z), z };
        }
        transfer(server, player, target, spot[0] + 0.5D, spot[1], spot[2] + 0.5D);
    }

    /**
     * True when the player stands in a realm that has been destroyed since they entered, e.g. they were offline.
     */
    static boolean isFromOlderRealm(EntityPlayerMP player, int generation) {
        NBTTagCompound tag = getPersistentTag(player).getCompoundTag(TAG_RETURN);
        return (tag.hasKey("Realm") ? tag.getInteger("Realm") : 0) != generation;
    }

    /** Remembers which realm the player has arrived in, however they got there. */
    public static void markRealm(EntityPlayer player) {
        VelmorraRealm realm = VelmorraRealm.get();
        if (realm == null || player.dimension != Config.dimensionVelmorraId) return;
        NBTTagCompound persistent = getPersistentTag(player);
        NBTTagCompound tag = persistent.getCompoundTag(TAG_RETURN);
        tag.setInteger("Realm", realm.getGeneration());
        persistent.setTag(TAG_RETURN, tag);
    }

    private static void transfer(MinecraftServer server, EntityPlayerMP player, WorldServer target, double x, double y,
        double z) {
        if (player.isRiding()) player.mountEntity(null);
        player.timeUntilPortal = PORTAL_COOLDOWN;
        server.getConfigurationManager()
            .transferPlayerToDimension(player, target.provider.dimensionId, new TeleporterVelmorra(target, x, y, z));
        player.timeUntilPortal = PORTAL_COOLDOWN;
        player.fallDistance = 0.0F;
        target.playSoundAtEntity(player, "portal.travel", 0.7F, 1.0F);
    }

    private static NBTTagCompound getPersistentTag(EntityPlayer player) {
        NBTTagCompound data = player.getEntityData();
        if (!data.hasKey(EntityPlayer.PERSISTED_NBT_TAG)) {
            data.setTag(EntityPlayer.PERSISTED_NBT_TAG, new NBTTagCompound());
        }
        return data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
    }
}
