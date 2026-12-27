package com.marrybye.neorism.common.entity;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class NpcBalanceTest {

    @Test
    public void shotsAreRarer() {
        int before = 0;
        int after = 0;
        for (int pause = 32; pause < 42; pause++) {
            before += pause;
            after += NpcBalance.getShotPause(pause);
        }
        double fewer = 1 - (double) before / after;
        assertTrue("" + fewer, fewer >= 0.25 && fewer <= 0.30);
    }

    @Test
    public void villageTroopsAreWeaker() {
        double weaker = 1 - NpcBalance.VILLAGE_DAMAGE;
        assertTrue(weaker >= 0.20 && weaker <= 0.25);
    }
}
