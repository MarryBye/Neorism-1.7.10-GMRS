package com.marrybye.neorism.common.blocks;

import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.core.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class BlockDarkSpruceLog extends BlockRotatedPillar {

    @SideOnly(Side.CLIENT)
    private IIcon sideIcon;
    @SideOnly(Side.CLIENT)
    private IIcon topIcon;

    public BlockDarkSpruceLog() {
        super(Material.wood);
        setBlockName("neorism.dark_spruce_log");
        setHardness(2.0F);
        setStepSound(soundTypeWood);
        setCreativeTab(ModCreativeTabs.tabMain);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        sideIcon = register.registerIcon(Neorism.MODID + ":dark_spruce_log");
        topIcon = register.registerIcon(Neorism.MODID + ":dark_spruce_log_top");
        blockIcon = sideIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        int axis = meta & 12;
        if (axis == 0 && (side == 0 || side == 1)) return topIcon;
        if (axis == 4 && (side == 4 || side == 5)) return topIcon;
        if (axis == 8 && (side == 2 || side == 3)) return topIcon;
        return sideIcon;
    }

    @Override
    public boolean canSustainLeaves(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return true;
    }

    @Override
    public boolean isWood(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return true;
    }

    @Override
    public void breakBlock(net.minecraft.world.World world, int x, int y, int z, net.minecraft.block.Block block,
        int meta) {
        byte radius = 4;
        int check = radius + 1;
        if (world.checkChunksExist(x - check, y - check, z - check, x + check, y + check, z + check)) {
            for (int dx = -radius; dx <= radius; ++dx) {
                for (int dy = -radius; dy <= radius; ++dy) {
                    for (int dz = -radius; dz <= radius; ++dz) {
                        net.minecraft.block.Block b = world.getBlock(x + dx, y + dy, z + dz);
                        if (b.isLeaves(world, x + dx, y + dy, z + dz)) {
                            b.beginLeavesDecay(world, x + dx, y + dy, z + dz);
                        }
                    }
                }
            }
        }
        super.breakBlock(world, x, y, z, block, meta);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected IIcon getSideIcon(int side) {
        return sideIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected IIcon getTopIcon(int side) {
        return topIcon;
    }
}
