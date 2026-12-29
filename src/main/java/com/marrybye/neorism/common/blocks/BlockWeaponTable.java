package com.marrybye.neorism.common.blocks;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.network.ModGuiHandler;

/** Hunter Weapon Table. The recipes of the original are ordinary ones here, so it is a crafting table. */
public class BlockWeaponTable extends BlockModeled {

    public BlockWeaponTable() {
        super("weapon_table", "weapon_table_hammer", Material.iron, ModCreativeTabs.tabHunter);
        setHardness(3.0F);
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (!world.isRemote) player.openGui(Neorism.instance, ModGuiHandler.GUI_WEAPON_TABLE, world, x, y, z);
        return true;
    }
}
