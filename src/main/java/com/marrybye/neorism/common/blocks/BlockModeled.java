package com.marrybye.neorism.common.blocks;

import net.minecraft.block.material.Material;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Base class for blocks that render using Neorism JSON models.
 */
public class BlockModeled extends BlockNeorism {

    public BlockModeled(String name, Material material) {
        super(name, material);
    }

    public BlockModeled(String name, String textureName, Material material) {
        super(name, textureName, material);
    }

    public BlockModeled(String name, String textureName, Material material,
        net.minecraft.creativetab.CreativeTabs tab) {
        super(name, textureName, material, tab);
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public int getRenderType() {
        return com.marrybye.neorism.client.render.JsonBlockModelRenderer.RENDER_ID;
    }
}
