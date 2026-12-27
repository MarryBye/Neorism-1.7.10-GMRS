package com.marrybye.neorism.common.faction.village;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RaidWaveIntervalTest {

    private static final int RAID_TICKS = 300 * 20;
    private static final int KILLS_TO_FILL = 30;

    @Test
    public void wavesComeTwoToTwoAndAHalfTimesSlowerThanBefore() {
        for (int level = 1; level <= 8; level++) {
            float before = 180 - (level - 1) * 14;
            float factor = VillageUpgradeHelper.getWaveIntervalTicks(level) / before;
            assertTrue("level " + level + ": " + factor, factor >= 1.99F && factor <= 2.51F);
        }
        assertEquals(360, VillageUpgradeHelper.getWaveIntervalTicks(1));
        assertEquals(205, VillageUpgradeHelper.getWaveIntervalTicks(8));
    }

    @Test
    public void guardsWaitAfterALoss() {
        assertFalse(VillageUpgradeHelper.isGuardPauseOver(1000, 1000));
        assertFalse(VillageUpgradeHelper.isGuardPauseOver(1799, 1000));
        assertTrue(VillageUpgradeHelper.isGuardPauseOver(1800, 1000));
        assertTrue(VillageUpgradeHelper.isGuardPauseOver(0, -VillageUpgradeHelper.GUARD_PAUSE_TICKS));
        assertTrue("time was set back", VillageUpgradeHelper.isGuardPauseOver(10, 1000));
    }

    @Test
    public void villagesAndRaidsHaveFewerFighters() {
        for (int level = 1; level <= 8; level++) {
            assertReduced(4 + level / 2, VillageUpgradeHelper.getGarrisonSize(level));
            assertReduced(5 + level, VillageUpgradeHelper.getMaxAlive(level, 0));
            assertReduced(2 + (level - 1) / 2, VillageUpgradeHelper.getSquadSize(level));
        }
        assertEquals("the config still limits", 2, VillageUpgradeHelper.getMaxAlive(8, 2));
    }

    private static void assertReduced(int before, int now) {
        float factor = (float) before / now;
        assertTrue(before + " -> " + now, factor >= 1.5F && factor <= 2.0F);
    }

    @Test
    public void captureBarCanBeFilled() {
        for (int level = 1; level <= 8; level++) {
            int waves = 1 + RAID_TICKS / VillageUpgradeHelper.getWaveIntervalTicks(level);
            int defenders = VillageUpgradeHelper.getGarrisonSize(level)
                + waves * VillageUpgradeHelper.getSquadSize(level);
            int kills = VillageUpgradeHelper.getKillsToFill(level, KILLS_TO_FILL, RAID_TICKS);
            assertTrue("level " + level + ": " + kills + " of " + defenders, kills * 2 <= defenders && kills >= 5);
        }
        assertEquals(30, VillageUpgradeHelper.getKillsToFill(8, 30, RAID_TICKS));
        assertEquals(3, VillageUpgradeHelper.getKillsToFill(8, 3, RAID_TICKS));
        assertEquals(1, VillageUpgradeHelper.getKillsToFill(1, 30, 1));
    }
}
