package com.marrybye.neorism.common.blocks;

import java.util.Random;

import net.minecraft.block.BlockBreakable;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.tileentity.TileEntityVelmorraPortal;
import com.marrybye.neorism.common.world.dimensions.velmorra.VelmorraRealm;
import com.marrybye.neorism.common.world.dimensions.velmorra.VelmorraTravel;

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
            if (player.dimension == Config.dimensionVelmorraId) {
                VelmorraTravel.leave(player);
            } else {
                VelmorraRealm realm = VelmorraRealm.get();
                if (realm != null && !realm.isResetPending()) {
                    // Portals lit before the realm data existed get registered by their first use
                    realm.registerPortal(world, x, y, z);
                    VelmorraTravel.enter(player);
                }
            }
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
