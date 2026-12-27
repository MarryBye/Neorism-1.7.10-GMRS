package com.marrybye.neorism.common.world.gen;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HunterCampsTest {

    /** Compared with every 12th chunk of the original. */
    @Test
    public void areHalfAsMany() {
        int now = count(ModWorldGen.CAMP_SPACING, ModWorldGen.CAMP_SEPARATION);
        double fewer = 1 - (double) now / count(12, 5);
        assertTrue("" + fewer, fewer >= 0.5 && fewer <= 0.6);
    }

    private static int count(int spacing, int separation) {
        int camps = 0;
        for (int x = -360; x < 360; x++) for (int z = -360; z < 360; z++)
            if (ModWorldGen.isStructureChunk(42L, x, z, spacing, separation, 1724616580, false)) camps++;
        return camps;
    }
}
