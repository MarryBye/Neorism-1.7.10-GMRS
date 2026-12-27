package com.marrybye.neorism.common.entity;

import java.util.HashMap;
import java.util.Map;

/**
 * How much blood mobs have, by their name in {@code EntityList}. What is not listed is decided by its class and its
 * size
 * in {@link ExtendedCreature}.
 *
 * <p>
 * The animals of modern versions have the values of the original. Deviations: people have 24 instead of 15 and give 4
 * with every bite, and small animals that the original leaves out have a little.
 */
public final class BloodValues {

    /** Villagers, traders, hunters, mercenaries, illagers, witches and players. */
    public static final int HUMAN = 24;
    /** So many bites empty anybody. */
    private static final int BITES = 6;

    private static final String RETROMC = "retromcrenewed.";
    private static final Map<String, Integer> VALUES = new HashMap<String, Integer>();

    static {
        put("rabbit", 2);
        put("killer_bunny", 2);
        put("camel", 15);
        put("armadillo", 3);
        put("turtle", 5);
        put("frog", 1);
        put("axolotl", 1);
        put("strider", 5);
        put("piglin", 15);
        put("piglin_brute", 15);
        put("hoglin", 13);
        put("ravager", 20);
        put("wandering_trader", HUMAN);
        put("armor_stand", 0);
        put("bee", 0);
        put("tadpole", 0);
        put("happy_ghast", 0);
        VALUES.put("Witch", HUMAN);
        VALUES.put("Chicken", 2);
    }

    private BloodValues() {}

    private static void put(String name, int blood) {
        VALUES.put(RETROMC + name, blood);
    }

    /** @return null if the name says nothing */
    public static Integer get(String name) {
        if (name == null) return null;
        Integer blood = VALUES.get(name);
        if (blood != null || !name.startsWith(RETROMC)) return blood;
        // Illagers have a kind for every type of village.
        if (name.endsWith("pillager") || name.endsWith("vindicator") || name.endsWith("evoker")) return HUMAN;
        return name.endsWith("ravager") ? VALUES.get(RETROMC + "ravager") : null;
    }

    /** What a bite of a player takes. */
    public static int getBite(int maxBlood) {
        return Math.max(1, maxBlood / BITES);
    }
}
