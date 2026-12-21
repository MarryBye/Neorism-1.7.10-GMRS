package com.marrybye.neorism.common.events;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.event.entity.player.FillBucketEvent;

import com.marrybye.neorism.common.core.ModFluids;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Allows picking up source blood fluid with a vanilla bucket and placing the filled blood bucket.
 */
public class BloodBucketHandler {

    @SubscribeEvent
    public void onFillBucket(FillBucketEvent event) {
        if (event.entityPlayer == null || event.world == null || event.target == null) return;
        if (event.current == null || event.current.getItem() != Items.bucket) return;
        MovingObjectPosition target = event.target;
        if (target.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
        int x = target.blockX;
        int y = target.blockY;
        int z = target.blockZ;
        if (event.world.getBlock(x, y, z) == ModFluids.blockBlood && event.world.getBlockMetadata(x, y, z) == 0) {
            event.world.setBlockToAir(x, y, z);
            event.result = new ItemStack(ModFluids.bloodBucket);
            event.setCanceled(true);
        }
    }
}
