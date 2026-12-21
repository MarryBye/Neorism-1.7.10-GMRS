package com.marrybye.neorism.common.integration;

import java.util.Random;

import com.marrybye.neorism.common.util.ModLogger;

/**
 * Integration with VillageNames mod.
 * Supports:
 * - Procedural gothic and vampiric name generation for captured villages and crypts.
 */
public class VillageNamesIntegration {

    private static final String[] GOTHIC_PREFIXES = { "Castle of ", "Blood Keep of ", "Shadows of ", "Crypt of ",
        "Fortress of ", "Barony of " };

    private static final String[] VAMPIRIC_FALLBACKS = { "Barovia", "Ravenloft", "Sylvania", "Karasburg", "Drachenfels",
        "Mortheim", "Karnstein", "Mirkwood", "Shadowglen", "Vampyria", "Blutstein" };

    public static void init() {
        ModLogger.debug("VillageNames integration active: Procedural gothic naming enabled");
    }

    /**
     * Generates a procedural gothic village or structure name.
     */
    /**
     * Isolated class-loading delegate so the optional VillageNames classes are only resolved when the mod is present.
     */
    private static final class VillageNamesDelegate {

        static String newRandomName(Random random) {
            String[] generated = astrotibs.villagenames.name.NameGenerator.newRandomName("village", random);
            if (generated != null && generated.length >= 4) {
                StringBuilder sb = new StringBuilder();
                for (int i = 1; i <= 3; i++) {
                    String part = generated[i];
                    if (part == null) continue;
                    part = part.trim();
                    if (part.isEmpty()) continue;
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(part);
                }
                if (sb.length() > 0) return sb.toString();
            }
            return null;
        }
    }

    public static String generateGothicName(Random random) {
        if (random == null) random = new Random();
        try {
            String generated = VillageNamesDelegate.newRandomName(random);
            if (generated != null) {
                return generated;
            }
        } catch (Throwable ignored) {}

        // Fallback procedural generator
        String prefix = GOTHIC_PREFIXES[random.nextInt(GOTHIC_PREFIXES.length)];
        String base = VAMPIRIC_FALLBACKS[random.nextInt(VAMPIRIC_FALLBACKS.length)];
        return prefix + base;
    }

    /**
     * Generates a gothic crypt name.
     */
    public static String generateCryptName(Random random) {
        if (random == null) random = new Random();
        String base = VAMPIRIC_FALLBACKS[random.nextInt(VAMPIRIC_FALLBACKS.length)];
        return base + " Crypt";
    }
}
