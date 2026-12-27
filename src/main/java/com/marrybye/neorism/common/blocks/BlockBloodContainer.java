package com.marrybye.neorism.common.blocks;

import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.marrybye.neorism.common.tileentity.TileEntityBloodContainer;
import com.marrybye.neorism.common.util.BloodTransfer;

/**
 * Blood Container multiblock storage block.
 * Supports full bidirectional interaction with buckets, blood bottles, and flasks.
 * Ported 1:1 from TeamLapen's BloodContainerBlock.java.
 */
public class BlockBloodContainer extends BlockModeled implements ITileEntityProvider {

    public BlockBloodContainer() {
        super("blood_container", "blood_container_side", Material.glass);
        setHardness(1.5F);
        setStepSound(soundTypeGlass);
        setBlockBounds(0.125F, 0.0F, 0.125F, 0.875F, 1.0F, 0.875F);
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return true;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityBloodContainer();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;

        TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileEntityBloodContainer)) return false;

        TileEntityBloodContainer container = (TileEntityBloodContainer) te;
        if (BloodTransfer.useHeldItem(world, x, y, z, player, container)) return true;

        // Status check
        player.addChatMessage(
            new ChatComponentTranslation(
                "chat.neorism.blood_container_status",
                container.getBloodAmount(),
                container.getCapacity()));
        return true;
    }

    @Override
    public boolean hasComparatorInputOverride() {
        return true;
    }

    @Override
    public int getComparatorInputOverride(World world, int x, int y, int z, int side) {
        TileEntity te = world.getTileEntity(x, y, z);
        if (te instanceof TileEntityBloodContainer) {
            TileEntityBloodContainer container = (TileEntityBloodContainer) te;
            if (container.getBloodAmount() == 0) return 0;
            return 1 + (int) ((float) container.getBloodAmount() / (float) container.getCapacity() * 14.0F);
        }
        return 0;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, net.minecraft.entity.EntityLivingBase placer,
        ItemStack stack) {
        super.onBlockPlacedBy(world, x, y, z, placer, stack);
        if (stack != null && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasKey("FluidAmount")) {
            TileEntity te = world.getTileEntity(x, y, z);
            if (te instanceof TileEntityBloodContainer) {
                ((TileEntityBloodContainer) te).addBlood(
                    stack.getTagCompound()
                        .getInteger("FluidAmount"));
            }
        }
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
        // Delay removal until harvestBlock so getDrops can still read the tile entity.
        if (willHarvest && !world.isRemote) return true;
        return super.removedByPlayer(world, player, x, y, z, willHarvest);
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int meta) {
        super.harvestBlock(world, player, x, y, z, meta);
        world.setBlockToAir(x, y, z);
    }

    @Override
    public java.util.ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int metadata, int fortune) {
        java.util.ArrayList<ItemStack> drops = new java.util.ArrayList<ItemStack>();
        ItemStack drop = new ItemStack(this, 1);
        TileEntity te = world.getTileEntity(x, y, z);
        if (te instanceof TileEntityBloodContainer) {
            int blood = ((TileEntityBloodContainer) te).getBloodAmount();
            if (blood > 0) {
                net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
                tag.setInteger("FluidAmount", blood);
                drop.setTagCompound(tag);
            }
        }
        drops.add(drop);
        return drops;
    }
}
