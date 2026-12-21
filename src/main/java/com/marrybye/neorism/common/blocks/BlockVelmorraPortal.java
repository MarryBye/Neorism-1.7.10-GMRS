package com.marrybye.neorism.common.blocks;

import java.util.Random;

import net.minecraft.block.BlockBreakable;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.tileentity.TileEntityVelmorraPortal;
import com.marrybye.neorism.common.world.dimensions.velmorra.TeleporterVelmorra;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Gothic Gateway to Velmorra, Dracula's realm.
 * Emits ominous purple/red particles and transitions players across dimensions.
 * Rendered by {@link com.marrybye.neorism.client.render.tileentity.TileEntityVelmorraPortalRenderer}.
 */
public class BlockVelmorraPortal extends BlockBreakable implements ITileEntityProvider {

    public BlockVelmorraPortal() {
        super("neorism:velmorra_portal", Material.portal, false);
        setTickRandomly(true);
        setHardness(-1.0F);
        setStepSound(soundTypeGlass);
        setLightLevel(0.75F);
        setBlockName("velmorra_portal");
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() {
        return 1;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderType() {
        return -1;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityVelmorraPortal();
    }

    @Override
    public void setBlockBoundsBasedOnState(IBlockAccess world, int x, int y, int z) {
        int meta = world.getBlockMetadata(x, y, z);
        // Matches Vampirism VelmorraPortalBlock thin slab (0.4375..0.5625 = 7/16..9/16).
        if (meta == 1) {
            this.setBlockBounds(7.0F / 16.0F, 0.0F, 0.0F, 9.0F / 16.0F, 1.0F, 1.0F);
        } else {
            this.setBlockBounds(0.0F, 0.0F, 7.0F / 16.0F, 1.0F, 1.0F, 9.0F / 16.0F);
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(net.minecraft.client.renderer.texture.IIconRegister register) {
        this.blockIcon = register.registerIcon("neorism:velmorra_portal");
    }

    @Override
    public void onEntityCollidedWithBlock(World world, int x, int y, int z, Entity entity) {
        if (!world.isRemote && entity instanceof EntityPlayerMP
            && entity.ridingEntity == null
            && entity.riddenByEntity == null) {
            EntityPlayerMP player = (EntityPlayerMP) entity;

            if (player.timeUntilPortal > 0) {
                player.timeUntilPortal = 100;
                return;
            }

            player.timeUntilPortal = 100;
            MinecraftServer server = MinecraftServer.getServer();
            if (server == null) return;

            int currentDim = player.dimension;
            boolean leavingVelmorra = currentDim == Config.dimensionVelmorraId;
            int targetDim;
            if (leavingVelmorra) {
                targetDim = player.getEntityData()
                    .hasKey("VelmorraReturnDim")
                        ? player.getEntityData()
                            .getInteger("VelmorraReturnDim")
                        : 0;
            } else {
                targetDim = Config.dimensionVelmorraId;
            }

            WorldServer targetWorld = server.worldServerForDimension(targetDim);
            if (targetWorld == null) return;

            if (!leavingVelmorra) {
                // Save a safe point next to the entry portal and the origin dimension so the player returns nearby.
                int[] safe = com.marrybye.neorism.common.util.Helper.findSafeSpotNear(world, x, y, z, 4, 4);
                if (safe == null) {
                    safe = new int[] { x, y, z };
                }
                player.getEntityData()
                    .setInteger("VelmorraReturnDim", currentDim);
                player.getEntityData()
                    .setInteger("VelmorraReturnX", safe[0]);
                player.getEntityData()
                    .setInteger("VelmorraReturnY", safe[1]);
                player.getEntityData()
                    .setInteger("VelmorraReturnZ", safe[2]);

                server.getConfigurationManager()
                    .transferPlayerToDimension(
                        player,
                        targetDim,
                        new TeleporterVelmorra(targetWorld, 0.5D, 65.0D, -34.0D));
                targetWorld.playSoundAtEntity(player, "portal.travel", 0.7F, 1.0F);
            } else {
                // Return to the safe point next to the origin portal when possible, otherwise fall back to the
                // bed or world spawn in the origin dimension.
                double tx = 0.0D, ty = 0.0D, tz = 0.0D;
                boolean found = false;
                if (player.getEntityData()
                    .hasKey("VelmorraReturnX")) {
                    int rx = player.getEntityData()
                        .getInteger("VelmorraReturnX");
                    int ry = player.getEntityData()
                        .getInteger("VelmorraReturnY");
                    int rz = player.getEntityData()
                        .getInteger("VelmorraReturnZ");
                    int[] safe = com.marrybye.neorism.common.util.Helper
                        .findSafeSpotNear(targetWorld, rx, ry, rz, 4, 4);
                    if (safe != null) {
                        tx = safe[0] + 0.5D;
                        ty = safe[1];
                        tz = safe[2] + 0.5D;
                        found = true;
                    }
                }
                if (!found) {
                    net.minecraft.util.ChunkCoordinates bed = player.getBedLocation(targetDim);
                    net.minecraft.util.ChunkCoordinates coords = bed != null
                        ? net.minecraft.entity.player.EntityPlayer
                            .verifyRespawnCoordinates(targetWorld, bed, player.isSpawnForced(targetDim))
                        : null;
                    if (coords != null) {
                        int[] safe = com.marrybye.neorism.common.util.Helper
                            .findSafeSpotNear(targetWorld, coords.posX, coords.posY, coords.posZ, 2, 2);
                        if (safe != null) {
                            tx = safe[0] + 0.5D;
                            ty = safe[1];
                            tz = safe[2] + 0.5D;
                            found = true;
                        }
                    }
                }
                if (!found) {
                    int sx = targetWorld.getSpawnPoint().posX;
                    int sz = targetWorld.getSpawnPoint().posZ;
                    int sy = targetWorld.getTopSolidOrLiquidBlock(sx, sz);
                    tx = sx + 0.5D;
                    ty = sy;
                    tz = sz + 0.5D;
                }
                server.getConfigurationManager()
                    .transferPlayerToDimension(player, targetDim, new TeleporterVelmorra(targetWorld, tx, ty, tz));
                targetWorld.playSoundAtEntity(player, "portal.travel", 0.7F, 1.0F);
            }
            player.timeUntilPortal = 100;
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void randomDisplayTick(World world, int x, int y, int z, Random rand) {
        if (rand.nextInt(100) == 0) {
            world.playSound(x + 0.5D, y + 0.5D, z + 0.5D, "portal.portal", 0.5F, rand.nextFloat() * 0.4F + 0.8F, false);
        }
        for (int i = 0; i < 4; ++i) {
            double px = x + rand.nextFloat();
            double py = y + rand.nextFloat();
            double pz = z + rand.nextFloat();
            double vx = (rand.nextFloat() - 0.5D) * 0.5D;
            double vy = (rand.nextFloat() - 0.5D) * 0.5D;
            double vz = (rand.nextFloat() - 0.5D) * 0.5D;
            world.spawnParticle("portal", px, py, pz, vx, vy, vz);
            world.spawnParticle("reddust", px, py, pz, 0.4D, 0.0D, 0.0D);
        }
    }
}
