package com.marrybye.neorism.common.events;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.entity.monster.EntityZombie;

import org.junit.Test;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.entity.hunter.EntityHunter;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;

public class SpawnDimensionsTest {

    @Test
    public void onlyOverworldAndVelmorra() {
        assertTrue(VillageFactionHandler.isHome(0));
        assertTrue(VillageFactionHandler.isHome(Config.dimensionVelmorraId));
        assertFalse("Nether", VillageFactionHandler.isHome(-1));
        assertFalse("End", VillageFactionHandler.isHome(1));
    }

    @Test
    public void otherMobsStay() {
        assertTrue(VillageFactionHandler.isFromNeorism(EntityVampire.class));
        assertTrue(VillageFactionHandler.isFromNeorism(EntityHunter.class));
        assertFalse(VillageFactionHandler.isFromNeorism(EntityZombie.class));
    }
}
