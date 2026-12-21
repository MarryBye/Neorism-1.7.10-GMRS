package com.marrybye.neorism.common.blocks;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.tileentity.TileEntityCoffin;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Vampire Coffin block (2-block multiblock: Foot & Head).
 * Allows nocturnal vampires to sleep safely through daytime and sets spawn chunk.
 */
public class BlockCoffin extends BlockModeled implements ITileEntityProvider {

    public final String color;

    public BlockCoffin() {
        this("red");
    }

    public BlockCoffin(String color) {
        super("coffin_" + color, "coffin_base", Material.wood);
        this.color = color;
        setHardness(2.0F);
        setStepSound(soundTypeWood);
        setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 0.5625F, 1.0F);
        setCreativeTab(ModCreativeTabs.tabVampire);
        this.useNeighborBrightness = true;
    }

    @Override
    public void setBlockBoundsBasedOnState(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 0.5625F, 1.0F);
    }

    @Override
    public void setBlockBoundsForItemRender() {
        setBlockBounds(0.0F, 0.0F, 0.0F, 1.0F, 0.5625F, 1.0F);
    }

    @Override
    public net.minecraft.util.AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return net.minecraft.util.AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 0.5625D, z + 1.0D);
    }

    @Override
    public net.minecraft.util.AxisAlignedBB getSelectedBoundingBoxFromPool(World world, int x, int y, int z) {
        return net.minecraft.util.AxisAlignedBB.getBoundingBox(x, y, z, x + 1.0D, y + 0.5625D, z + 1.0D);
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return (metadata & 8) == 0;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return (metadata & 8) == 0 ? new TileEntityCoffin() : null;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase entity, ItemStack stack) {
        int dir = MathHelper.floor_double((double) (entity.rotationYaw * 4.0F / 360.0F) + 0.5D) & 3;
        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1; // South
        else if (dir == 1) dx = -1; // West
        else if (dir == 2) dz = -1; // North
        else if (dir == 3) dx = 1; // East

        if (world.isAirBlock(x + dx, y, z + dz) || world.getBlock(x + dx, y, z + dz)
            .isReplaceable(world, x + dx, y, z + dz)) {
            world.setBlockMetadataWithNotify(x, y, z, dir, 3);
            world.setBlock(x + dx, y, z + dz, this, dir | 8, 3);
        } else {
            world.setBlockToAir(x, y, z);
            if (entity instanceof EntityPlayer && !((EntityPlayer) entity).capabilities.isCreativeMode) {
                dropBlockAsItem(world, x, y, z, new ItemStack(this, 1));
            }
        }
    }

    @Override
    public boolean isBed(net.minecraft.world.IBlockAccess world, int x, int y, int z,
        net.minecraft.entity.EntityLivingBase player) {
        return true;
    }

    @Override
    public net.minecraft.util.ChunkCoordinates getBedSpawnPosition(net.minecraft.world.IBlockAccess world, int x, int y,
        int z, EntityPlayer player) {
        int meta = world.getBlockMetadata(x, y, z);
        int dir = meta & 3;
        boolean isHead = (meta & 8) != 0;
        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1;
        else if (dir == 1) dx = -1;
        else if (dir == 2) dz = -1;
        else if (dir == 3) dx = 1;
        int footX = isHead ? x - dx : x;
        int footZ = isHead ? z - dz : z;
        return new net.minecraft.util.ChunkCoordinates(footX, y, footZ);
    }

    @Override
    public void setBedOccupied(net.minecraft.world.IBlockAccess world, int x, int y, int z, EntityPlayer player,
        boolean occupied) {
        int meta = world.getBlockMetadata(x, y, z);
        int dir = meta & 3;
        boolean isHead = (meta & 8) != 0;
        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1;
        else if (dir == 1) dx = -1;
        else if (dir == 2) dz = -1;
        else if (dir == 3) dx = 1;
        int footX = isHead ? x - dx : x;
        int footZ = isHead ? z - dz : z;
        TileEntity te = world.getTileEntity(footX, y, footZ);
        if (te instanceof TileEntityCoffin) {
            ((TileEntityCoffin) te).setOccupied(occupied);
        }
    }

    @Override
    public boolean isBedFoot(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return (world.getBlockMetadata(x, y, z) & 8) == 0;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block neighbor) {
        int meta = world.getBlockMetadata(x, y, z);
        int dir = meta & 3;
        boolean isHead = (meta & 8) != 0;

        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1;
        else if (dir == 1) dx = -1;
        else if (dir == 2) dz = -1;
        else if (dir == 3) dx = 1;

        int otherX = isHead ? x - dx : x + dx;
        int otherZ = isHead ? z - dz : z + dz;

        if (world.getBlock(otherX, y, otherZ) != this) {
            world.setBlockToAir(x, y, z);
        }
    }

    @Override
    public Item getItemDropped(int meta, Random rand, int fortune) {
        return Item.getItemFromBlock(this);
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
        // Delay removal until harvestBlock so getDrops still sees the partner half.
        if (willHarvest && !world.isRemote) return true;
        return super.removedByPlayer(world, player, x, y, z, willHarvest);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int meta) {
        super.harvestBlock(world, player, x, y, z, meta);
        world.setBlockToAir(x, y, z);
    }

    @Override
    public java.util.ArrayList<net.minecraft.item.ItemStack> getDrops(World world, int x, int y, int z, int metadata,
        int fortune) {
        java.util.ArrayList<net.minecraft.item.ItemStack> drops = new java.util.ArrayList<net.minecraft.item.ItemStack>();
        int dir = metadata & 3;
        boolean isHead = (metadata & 8) != 0;
        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1;
        else if (dir == 1) dx = -1;
        else if (dir == 2) dz = -1;
        else if (dir == 3) dx = 1;
        int otherX = isHead ? x - dx : x + dx;
        int otherZ = isHead ? z - dz : z + dz;
        // Drop exactly once per foot+head pair while the partner block is still present.
        if (world.getBlock(otherX, y, otherZ) == this) {
            drops.add(new ItemStack(this, 1));
        }
        return drops;
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        int meta = world.getBlockMetadata(x, y, z);
        int dir = meta & 3;
        boolean isHead = (meta & 8) != 0;

        int footX = x;
        int footZ = z;
        if (isHead) {
            int dx = 0;
            int dz = 0;
            if (dir == 0) dz = 1;
            else if (dir == 1) dx = -1;
            else if (dir == 2) dz = -1;
            else if (dir == 3) dx = 1;
            footX = x - dx;
            footZ = z - dz;
        }

        TileEntity te = world.getTileEntity(footX, y, footZ);
        if (te instanceof TileEntityCoffin) {
            TileEntityCoffin coffin = (TileEntityCoffin) te;
            if (player.isSneaking()) {
                if (!world.isRemote) {
                    coffin.toggleClosed();
                    world.playSoundEffect(
                        footX + 0.5D,
                        y + 0.5D,
                        footZ + 0.5D,
                        com.marrybye.neorism.common.core.ModSounds.COFFIN_LID,
                        0.8F,
                        1.0F);
                }
                return true;
            }
            if (world.isRemote) return true;
            return coffin.trySleep(player);
        }
        return false;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getRenderType() {
        return -1;
    }
}
