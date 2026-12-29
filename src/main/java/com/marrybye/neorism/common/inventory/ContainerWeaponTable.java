package com.marrybye.neorism.common.inventory;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.ContainerWorkbench;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModBlocks;

/** The crafting grid of a Hunter Weapon Table. */
public class ContainerWeaponTable extends ContainerWorkbench {

    private final World world;
    private final int x;
    private final int y;
    private final int z;

    public ContainerWeaponTable(InventoryPlayer inventory, World world, int x, int y, int z) {
        super(inventory, world, x, y, z);
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        return world.getBlock(x, y, z) == ModBlocks.hunterWeaponTable
            && player.getDistanceSq(x + 0.5D, y + 0.5D, z + 0.5D) <= 64.0D;
    }
}
