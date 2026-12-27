package com.marrybye.neorism.common.entity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Who has how much blood, and what a bite takes. */
public class BloodValuesTest {

    @Test
    public void peopleGiveMoreThanAnyAnimal() {
        int human = BloodValues.getBite(BloodValues.HUMAN);
        assertEquals(4, human);
        // The horse has the most blood of the vanilla animals.
        for (int blood : new int[] { 2, 4, 5, 10, 13 }) assertTrue(human >= 2 * BloodValues.getBite(blood));
    }

    @Test
    public void mobsOfRetroMCHaveBlood() {
        for (String name : new String[] { "rabbit", "camel", "armadillo", "frog", "piglin", "hoglin",
            "wandering_trader" }) assertTrue(name, BloodValues.get("retromcrenewed." + name) > 0);
        for (String name : new String[] { "pillager", "plains_vindicator", "evoker" })
            assertEquals(BloodValues.HUMAN, (int) BloodValues.get("retromcrenewed." + name));
    }

    @Test
    public void otherMobsAreDecidedByTheirClass() {
        assertNull(BloodValues.get(null));
        assertNull(BloodValues.get("Zombie"));
        assertNull(BloodValues.get("retromcrenewed.drowned"));
        assertEquals(0, (int) BloodValues.get("retromcrenewed.armor_stand"));
    }

    @Test
    public void savedMobsKeepTheirPart() {
        assertEquals("new", 24, ExtendedCreature.rescale(-1, -1, 24));
        assertEquals("a rabbit had none", 2, ExtendedCreature.rescale(0, 0, 2));
        assertEquals(16, ExtendedCreature.rescale(10, 15, 24));
        assertEquals("bitten empty", 0, ExtendedCreature.rescale(0, 15, 24));
        assertEquals(1, ExtendedCreature.rescale(1, 15, 2));
        assertEquals(7, ExtendedCreature.rescale(7, 10, 10));
    }
}
