package com.marrybye.neorism.common.blocks;

import net.minecraft.block.ITileEntityProvider;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.marrybye.neorism.common.tileentity.TileEntityAuraBeacon;

/**
 * Functional aura beacon used for Sunscreen Beacon and Vampire Beacon.
 */
public class BlockAuraBeacon extends BlockNeorismDecor implements ITileEntityProvider {

    public final boolean vampireAura;

    public BlockAuraBeacon(String name, String texture, Material material, CreativeTabs tab, boolean vampireAura) {
        super(name, texture, material, tab);
        this.vampireAura = vampireAura;
        setHardness(2.5F);
        setResistance(10.0F);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int metadata) {
        return new TileEntityAuraBeacon(vampireAura);
    }
}
