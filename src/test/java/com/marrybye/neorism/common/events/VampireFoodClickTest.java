package com.marrybye.neorism.common.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent.Action;

import org.junit.Test;

import cpw.mods.fml.common.eventhandler.Event.Result;

public class VampireFoodClickTest {

    /** Forge reads the annotation that allows cancelling only in the running game. */
    private static PlayerInteractEvent click(Action action) {
        return new PlayerInteractEvent(null, action, 0, 64, 0, 1, null) {

            @Override
            public boolean isCancelable() {
                return true;
            }
        };
    }

    @Test
    public void blocksStillOpen() {
        PlayerInteractEvent event = click(Action.RIGHT_CLICK_BLOCK);
        PlayerCapabilityEventHandler.forbidItem(event);
        assertFalse(event.isCanceled());
        assertNotEquals(Result.DENY, event.useBlock);
        assertEquals(Result.DENY, event.useItem);
    }

    @Test
    public void foodCannotBeEaten() {
        PlayerInteractEvent event = click(Action.RIGHT_CLICK_AIR);
        PlayerCapabilityEventHandler.forbidItem(event);
        assertTrue(event.isCanceled());
    }
}
