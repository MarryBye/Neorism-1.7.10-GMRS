package com.marrybye.neorism.common.blocks;

import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.marrybye.neorism.common.tileentity.TileEntityAltarInspiration;
import com.marrybye.neorism.common.util.BloodTransfer;

public class BlockAltarInspiration extends BlockModeled implements ITileEntityProvider {

    public BlockAltarInspiration() {
        super("altar_inspiration", "cursed_spruce_log", Material.rock);
        setHardness(3.0F);
        setStepSound(soundTypeStone);
        setBlockBounds(0.0625F, 0.0F, 0.0625F, 0.9375F, 0.875F, 0.9375F);
    }

    @Override
    public boolean hasTileEntity(int metadata) {
        return true;
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityAltarInspiration();
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) return true;

        TileEntity te = world.getTileEntity(x, y, z);
        if (!(te instanceof TileEntityAltarInspiration)) return false;

        TileEntityAltarInspiration altar = (TileEntityAltarInspiration) te;
        if (BloodTransfer.useHeldItem(world, x, y, z, player, altar)) {
            altar.sendBloodStatus(player);
            return true;
        }

        if (player.isSneaking()) {
            altar.sendBloodStatus(player);
            return true;
        }

        // Level-up interaction
        return altar.tryLevelUp(player);
    }
}
