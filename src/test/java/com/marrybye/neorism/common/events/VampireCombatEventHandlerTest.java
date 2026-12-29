package com.marrybye.neorism.common.events;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import net.minecraft.entity.player.EntityPlayer;

import org.junit.Test;

import com.marrybye.neorism.common.entity.hunter.EntityHunter;
import com.marrybye.neorism.common.entity.vampire.EntityAdvancedVampire;
import com.marrybye.neorism.common.entity.vampire.EntityBloodBat;
import com.marrybye.neorism.common.entity.vampire.EntityDracula;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaroness;
import com.marrybye.neorism.common.entity.vampire.EntityVampireMother;

public class VampireCombatEventHandlerTest {

    @Test
    public void baronsAndBossesInfect() {
        assertTrue(VampireCombatEventHandler.isInfectious(EntityVampireBaron.class));
        assertTrue(VampireCombatEventHandler.isInfectious(EntityVampireBaroness.class));
        assertTrue(VampireCombatEventHandler.isInfectious(EntityDracula.class));
        assertTrue(VampireCombatEventHandler.isInfectious(EntityVampireMother.class));
    }

    @Test
    public void othersDoNotInfect() {
        assertFalse(VampireCombatEventHandler.isInfectious(EntityVampire.class));
        assertFalse(VampireCombatEventHandler.isInfectious(EntityAdvancedVampire.class));
        assertFalse(VampireCombatEventHandler.isInfectious(EntityBloodBat.class));
        assertFalse(VampireCombatEventHandler.isInfectious(EntityHunter.class));
        assertFalse(VampireCombatEventHandler.isInfectious(EntityPlayer.class));
    }
}
