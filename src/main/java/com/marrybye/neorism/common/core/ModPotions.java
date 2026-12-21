package com.marrybye.neorism.common.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

import net.minecraft.potion.Potion;

import com.marrybye.neorism.common.potion.PotionBleeding;
import com.marrybye.neorism.common.potion.PotionFreeze;
import com.marrybye.neorism.common.potion.PotionGarlic;
import com.marrybye.neorism.common.potion.PotionLordAttackSpeed;
import com.marrybye.neorism.common.potion.PotionLordSpeed;
import com.marrybye.neorism.common.potion.PotionNoBlood;
import com.marrybye.neorism.common.potion.PotionSanguinare;
import com.marrybye.neorism.common.potion.PotionSunscreen;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Registry and management of custom Potion effects in Neorism.
 * Uses the free vanilla tail slots (24-31) deterministically; only expands the shared potion array
 * through Unsafe if those slots are occupied by another mod.
 */
public class ModPotions {

    public static Potion sanguinare;
    public static Potion sunscreen;
    public static Potion garlic;
    public static Potion noBlood;
    public static Potion freeze;
    public static Potion bleeding;
    public static Potion lordSpeed;
    public static Potion lordAttackSpeed;

    public static void init() {
        sanguinare = new PotionSanguinare(getNextFreePotionId());
        sunscreen = new PotionSunscreen(getNextFreePotionId());
        garlic = new PotionGarlic(getNextFreePotionId());
        noBlood = new PotionNoBlood(getNextFreePotionId());
        freeze = new PotionFreeze(getNextFreePotionId());
        bleeding = new PotionBleeding(getNextFreePotionId());
        lordSpeed = new PotionLordSpeed(getNextFreePotionId());
        lordAttackSpeed = new PotionLordAttackSpeed(getNextFreePotionId());

        ModLogger.debug(
            "Registered Neorism potion effects: Sanguinare(id=%d), Sunscreen(id=%d), Garlic(id=%d), NoBlood(id=%d), Freeze(id=%d), Bleeding(id=%d)",
            sanguinare.id,
            sunscreen.id,
            garlic.id,
            noBlood.id,
            freeze.id,
            bleeding.id);
    }

    private static int getNextFreePotionId() {
        int id = findFreePotionId();
        if (id < 0) {
            expandPotionArray(Math.max(64, Potion.potionTypes.length * 2));
            id = findFreePotionId();
        }
        if (id < 0) {
            throw new IllegalStateException("No free potion IDs available in Potion.potionTypes array!");
        }
        return id;
    }

    private static int findFreePotionId() {
        // Vanilla 1.7.10 leaves IDs 24-31 unused in the default 32-slot potion array.
        int start = Math.min(24, Potion.potionTypes.length);
        for (int i = start; i < Potion.potionTypes.length; i++) {
            if (Potion.potionTypes[i] == null) {
                return i;
            }
        }
        return -1;
    }

    private static void expandPotionArray(int targetSize) {
        if (Potion.potionTypes.length >= targetSize) return;
        try {
            Field potionTypesField = null;
            for (Field field : Potion.class.getDeclaredFields()) {
                if (field.getType()
                    .isArray()
                    && field.getType()
                        .getComponentType()
                        .equals(Potion.class)) {
                    potionTypesField = field;
                    break;
                }
            }
            if (potionTypesField == null) {
                ModLogger.error("Failed to locate Potion.potionTypes field for expansion");
                return;
            }
            potionTypesField.setAccessible(true);

            Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
            Field theUnsafeField = unsafeClass.getDeclaredField("theUnsafe");
            theUnsafeField.setAccessible(true);
            Object unsafe = theUnsafeField.get(null);
            Method staticFieldBase = unsafeClass.getMethod("staticFieldBase", Field.class);
            Method staticFieldOffset = unsafeClass.getMethod("staticFieldOffset", Field.class);
            Method putObject = unsafeClass.getMethod("putObject", Object.class, long.class, Object.class);

            Object base = staticFieldBase.invoke(unsafe, potionTypesField);
            long offset = ((Long) staticFieldOffset.invoke(unsafe, potionTypesField)).longValue();
            Potion[] newPotionTypes = new Potion[targetSize];
            System.arraycopy(Potion.potionTypes, 0, newPotionTypes, 0, Potion.potionTypes.length);
            putObject.invoke(unsafe, base, Long.valueOf(offset), newPotionTypes);
            ModLogger.debug("Expanded Potion.potionTypes array to %d", targetSize);
        } catch (Throwable t) {
            ModLogger.error("Failed to expand Potion.potionTypes array: %s", t.toString());
        }
    }
}
