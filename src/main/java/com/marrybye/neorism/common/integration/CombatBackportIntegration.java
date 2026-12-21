package com.marrybye.neorism.common.integration;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.marrybye.neorism.common.util.ModLogger;

/**
 * Integration with Combat Backport mod (1.9+ combat mechanics).
 * Supports:
 * - Registering custom weapon attack speeds (Heartseeker, Heartstriker, Hunter Axe).
 * - Registering Heartseeker and Heartstriker for Combat Backport's built-in sweep attacks.
 */
public class CombatBackportIntegration {

    public static final UUID ATTACK_SPEED_MODIFIER_UUID = UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3");

    private static final String WEAPON_REGISTRY = "com.marrybye.combatbackport.combat.WeaponRegistry";

    public static void init() {
        try {
            Class<?> registry = Class.forName(WEAPON_REGISTRY);

            // Register custom weapon speeds for 1.9 combat balance
            Map<String, Float> speeds = getField(registry, "CUSTOM_SPEEDS");
            speeds.put("neorism:heart_seeker", 1.6F);
            speeds.put("neorism:heart_striker", 1.6F);
            speeds.put("neorism:hunter_axe", 1.0F);

            // Register sweeping edge weapons (Combat Backport performs the sweep itself)
            Set<String> sweepItems = getField(registry, "CUSTOM_SWEEP_ITEMS");
            sweepItems.add("neorism:heart_seeker");
            sweepItems.add("neorism:heart_striker");

            ModLogger.debug("Combat Backport integration active: Registered weapon speeds and sweeping weapons");
        } catch (Throwable t) {
            ModLogger.error("Error initializing Combat Backport integration: %s", t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T getField(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getField(name);
        return (T) field.get(null);
    }
}
