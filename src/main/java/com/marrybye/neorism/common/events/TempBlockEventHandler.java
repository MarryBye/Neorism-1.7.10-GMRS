package com.marrybye.neorism.common.events;

import net.minecraftforge.event.entity.living.LivingDeathEvent;

import com.marrybye.neorism.common.world.TempBlockManager;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Ticks persistent temporary-block cleanup for every server world and releases a dead NPC's
 * temporary ladders/planks immediately.
 */
public class TempBlockEventHandler {

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.entityLiving == null || event.entityLiving.worldObj == null || event.entityLiving.worldObj.isRemote)
            return;
        TempBlockManager.expireOwner(event.entityLiving.worldObj, event.entityLiving.getEntityId());
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.world != null && !event.world.isRemote) {
            TempBlockManager.tick(event.world);
        }
    }
}
