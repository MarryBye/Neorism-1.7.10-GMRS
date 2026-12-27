package com.marrybye.neorism.common.vampire;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import net.minecraft.nbt.NBTTagCompound;

import org.junit.Test;

public class BloodStatsTest {

    @Test
    public void tellsWhatDidNotFit() {
        BloodStats stats = new BloodStats(null);
        stats.setBloodLevel(17);
        assertEquals(1, stats.addBlood(4, 1.0F));
        assertEquals(20, stats.getBloodLevel());
        assertEquals("a full vampire leaves everything for bottles", 4, stats.addBlood(4, 1.0F));
    }

    @Test
    public void drinkingSaturates() {
        BloodStats stats = new BloodStats(null);
        stats.setBloodLevel(10);
        float before = stats.getBloodSaturation();
        stats.addBlood(2, 0.7F);
        assertEquals(before + 2.8F, stats.getBloodSaturation(), 0.001F);
        for (int i = 0; i < 10; i++) stats.addBlood(4, 1.0F);
        assertEquals("never above the blood", stats.getBloodLevel(), stats.getBloodSaturation(), 0.001F);
    }

    @Test
    public void saturationSinksWithTheBlood() {
        BloodStats stats = new BloodStats(null);
        stats.addBlood(4, 5.0F);
        assertTrue(stats.consumeBlood(15));
        assertEquals(5.0F, stats.getBloodSaturation(), 0.001F);
    }

    @Test
    public void isSaved() {
        BloodStats stats = new BloodStats(null);
        stats.setBloodLevel(12);
        stats.addBlood(1, 1.0F);
        NBTTagCompound tag = new NBTTagCompound();
        stats.writeToNBT(tag);
        BloodStats loaded = new BloodStats(null);
        loaded.readFromNBT(tag);
        assertEquals(13, loaded.getBloodLevel());
        assertEquals(stats.getBloodSaturation(), loaded.getBloodSaturation(), 0.001F);
    }

    @Test
    public void waterWeakensOldVampiresMore() {
        assertEquals(0, VampirePlayer.getWaterWeakness(1));
        assertEquals(1, VampirePlayer.getWaterWeakness(5));
        assertEquals(3, VampirePlayer.getWaterWeakness(VampireLeveling.MAX_LEVEL));
    }
}
