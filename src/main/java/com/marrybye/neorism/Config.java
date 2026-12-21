package com.marrybye.neorism;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

public class Config {

    public static Configuration configuration;

    // --- Debug & Diagnostic Logging ---
    public static final String CATEGORY_DEBUG = "debug";
    public static boolean enableDebugLogging = false;
    public static boolean debugCombat = false;
    public static boolean debugAI = false;
    public static boolean debugLeveling = false;
    public static boolean debugSpawning = false;
    public static boolean debugTrading = false;
    public static boolean debugRituals = false;

    // --- World Generation ---
    public static final String CATEGORY_WORLD = "world";
    public static int biomeVampireForestId = 115;
    public static int biomeVelmorraId = 116;
    public static int dimensionVelmorraId = -25;
    public static boolean generateVampireForest = true;
    public static boolean generateVampireCrypt = true;
    public static boolean generateHunterCamp = true;
    public static boolean generateHunterTower = true;
    public static boolean generateAltarRuins = true;
    public static boolean generateDraculaCastle = true;
    public static boolean generateVelmorraPortal = true;
    public static boolean generateVampireHut = true;
    public static boolean generateVampireDungeon = true;
    public static boolean generateMotherTree = true;

    // --- Garlic Diffuser Balance ---
    public static int garlicDiffuserStartupTime = 100;
    public static int garlicDiffuserNormalDist = 0;
    public static int garlicDiffuserEnhancedDist = 1;
    public static int garlicDiffuserWeakDist = 2;

    // --- Village Capture ---
    public static int villageCaptureDurationSeconds = 300;
    public static int villageCaptureKillsToFill = 30;
    public static int villageCaptureMaxAlivePerSide = 12;
    public static int villageRandomRaidMinIntervalSeconds = 600;
    public static int villageRandomRaidChancePerThousand = 5;

    public static void synchronizeConfiguration(File configFile) {
        configuration = new Configuration(configFile);
        configuration.load();

        // World settings
        biomeVampireForestId = configuration
            .getInt("biomeVampireForestId", CATEGORY_WORLD, 115, 40, 127, "Biome ID for the Vampire Forest");
        biomeVelmorraId = configuration
            .getInt("biomeVelmorraId", CATEGORY_WORLD, 116, 40, 127, "Biome ID for the Velmorra dimension");
        dimensionVelmorraId = configuration.getInt(
            "dimensionVelmorraId",
            CATEGORY_WORLD,
            -25,
            -1000,
            1000,
            "Dimension ID for Velmorra (Dracula's Realm)");
        generateVampireForest = configuration.getBoolean(
            "generateVampireForest",
            CATEGORY_WORLD,
            true,
            "Enable generation of Vampire Forest biome in the overworld");
        generateVampireCrypt = configuration.getBoolean(
            "generateVampireCrypt",
            CATEGORY_WORLD,
            true,
            "Enable generation of subterranean Vampire Crypt dungeons");
        generateHunterCamp = configuration.getBoolean(
            "generateHunterCamp",
            CATEGORY_WORLD,
            true,
            "Enable generation of surface Hunter Camps and Outposts");
        generateHunterTower = configuration.getBoolean(
            "generateHunterTower",
            CATEGORY_WORLD,
            true,
            "Enable generation of fortified Hunter Watchtowers");
        generateAltarRuins = configuration
            .getBoolean("generateAltarRuins", CATEGORY_WORLD, true, "Enable generation of ancient Vampire Altar Ruins");
        generateDraculaCastle = configuration.getBoolean(
            "generateDraculaCastle",
            CATEGORY_WORLD,
            true,
            "Enable generation of Dracula's Grand Castle in the Velmorra dimension. When disabled, the return portal is generated at the entry point instead.");
        generateVelmorraPortal = configuration.getBoolean(
            "generateVelmorraPortal",
            CATEGORY_WORLD,
            true,
            "Enable generation of Velmorra Portal Ruins in Vampire Forests");
        generateVampireHut = configuration.getBoolean(
            "generateVampireHut",
            CATEGORY_WORLD,
            true,
            "Enable generation of Vampire Huts in Vampire Forests");
        generateVampireDungeon = configuration.getBoolean(
            "generateVampireDungeon",
            CATEGORY_WORLD,
            true,
            "Enable generation of subterranean Vampire Dungeons");
        generateMotherTree = configuration.getBoolean(
            "generateMotherTree",
            CATEGORY_WORLD,
            true,
            "Enable generation of rare Mother Trees in Vampire Forests");

        garlicDiffuserStartupTime = configuration.getInt(
            "garlicDiffuserStartupTime",
            CATEGORY_WORLD,
            100,
            1,
            24000,
            "Time in seconds for a Garlic Diffuser to boot up (canonical 100s)");
        garlicDiffuserNormalDist = configuration.getInt(
            "garlicDiffuserNormalDist",
            CATEGORY_WORLD,
            0,
            0,
            5,
            "Chunk distance radius around a Normal Garlic Diffuser (0 = 1x1 chunk)");
        garlicDiffuserEnhancedDist = configuration.getInt(
            "garlicDiffuserEnhancedDist",
            CATEGORY_WORLD,
            1,
            0,
            5,
            "Chunk distance radius around a Strong Garlic Diffuser (1 = 3x3 chunks)");
        garlicDiffuserWeakDist = configuration.getInt(
            "garlicDiffuserWeakDist",
            CATEGORY_WORLD,
            2,
            0,
            5,
            "Chunk distance radius around a Long Garlic Diffuser (2 = 5x5 chunks)");

        villageCaptureDurationSeconds = configuration.getInt(
            "villageCaptureDurationSeconds",
            CATEGORY_WORLD,
            300,
            30,
            1200,
            "Fixed duration of a village capture battle in seconds");
        villageCaptureKillsToFill = configuration.getInt(
            "villageCaptureKillsToFill",
            CATEGORY_WORLD,
            30,
            1,
            100,
            "Enemy defender kills needed to fill the village capture bar (attacker kills roll it back by the same step)");
        villageCaptureMaxAlivePerSide = configuration.getInt(
            "villageCaptureMaxAlivePerSide",
            CATEGORY_WORLD,
            12,
            4,
            32,
            "Maximum number of live NPC combatants per side during a village capture battle");
        villageRandomRaidMinIntervalSeconds = configuration.getInt(
            "villageRandomRaidMinIntervalSeconds",
            CATEGORY_WORLD,
            180,
            30,
            7200,
            "Minimum seconds between automatic village raids without a player");
        villageRandomRaidChancePerThousand = configuration.getInt(
            "villageRandomRaidChancePerThousand",
            CATEGORY_WORLD,
            5,
            1,
            1000,
            "Per-second chance in permille to start an automatic raid once the minimum interval has elapsed");

        // Debug settings
        enableDebugLogging = configuration.getBoolean(
            "enableDebugLogging",
            CATEGORY_DEBUG,
            false,
            "Master switch for detailed diagnostic logging during development. Set false in production.");
        debugCombat = configuration.getBoolean(
            "debugCombat",
            CATEGORY_DEBUG,
            false,
            "Log combat events: weapon hits, damage formulas, knockback, armor reductions.");
        debugAI = configuration.getBoolean(
            "debugAI",
            CATEGORY_DEBUG,
            false,
            "Log entity AI events: target acquisition, pathfinding, behavior switching.");
        debugLeveling = configuration.getBoolean(
            "debugLeveling",
            CATEGORY_DEBUG,
            false,
            "Log leveling events: level changes, skill unlocks, stat modifications.");
        debugSpawning = configuration.getBoolean(
            "debugSpawning",
            CATEGORY_DEBUG,
            false,
            "Log entity spawning: vampires, hunters, minions, minibosses, bosses.");
        debugTrading = configuration.getBoolean(
            "debugTrading",
            CATEGORY_DEBUG,
            false,
            "Log trading events with hunter trainers, vampire barons, and converted villagers.");
        debugRituals = configuration.getBoolean(
            "debugRituals",
            CATEGORY_DEBUG,
            false,
            "Log altar and ritual state machine transitions, recipes, and errors.");

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }

    public static void save() {
        if (configuration == null) {
            return;
        }

        configuration.get(CATEGORY_DEBUG, "enableDebugLogging", false, "Master debug logging switch.")
            .set(enableDebugLogging);
        configuration.get(CATEGORY_DEBUG, "debugCombat", false, "Combat debug logging.")
            .set(debugCombat);
        configuration.get(CATEGORY_DEBUG, "debugAI", false, "AI debug logging.")
            .set(debugAI);
        configuration.get(CATEGORY_DEBUG, "debugLeveling", false, "Leveling debug logging.")
            .set(debugLeveling);
        configuration.get(CATEGORY_DEBUG, "debugSpawning", false, "Spawning debug logging.")
            .set(debugSpawning);
        configuration.get(CATEGORY_DEBUG, "debugTrading", false, "Trading debug logging.")
            .set(debugTrading);
        configuration.get(CATEGORY_DEBUG, "debugRituals", false, "Ritual debug logging.")
            .set(debugRituals);

        configuration.get(CATEGORY_WORLD, "generateVampireForest", true, "Generate the Vampire Forest.")
            .set(generateVampireForest);
        configuration.get(CATEGORY_WORLD, "generateVampireCrypt", true, "Generate vampire crypts.")
            .set(generateVampireCrypt);
        configuration.get(CATEGORY_WORLD, "generateHunterCamp", true, "Generate hunter camps.")
            .set(generateHunterCamp);
        configuration.get(CATEGORY_WORLD, "generateHunterTower", true, "Generate hunter towers.")
            .set(generateHunterTower);
        configuration.get(CATEGORY_WORLD, "generateAltarRuins", true, "Generate altar ruins.")
            .set(generateAltarRuins);
        configuration.get(CATEGORY_WORLD, "generateDraculaCastle", true, "Generate Dracula's castle.")
            .set(generateDraculaCastle);
        configuration.get(CATEGORY_WORLD, "generateVelmorraPortal", true, "Generate Velmorra portals.")
            .set(generateVelmorraPortal);
        configuration.get(CATEGORY_WORLD, "generateVampireHut", true, "Generate vampire huts.")
            .set(generateVampireHut);
        configuration.get(CATEGORY_WORLD, "generateVampireDungeon", true, "Generate vampire dungeons.")
            .set(generateVampireDungeon);
        configuration.get(CATEGORY_WORLD, "generateMotherTree", true, "Generate the Mother Tree.")
            .set(generateMotherTree);
        configuration.get(CATEGORY_WORLD, "biomeVampireForestId", 115, "Vampire Forest biome id.")
            .set(biomeVampireForestId);
        configuration.get(CATEGORY_WORLD, "biomeVelmorraId", 116, "Velmorra dimension biome id.")
            .set(biomeVelmorraId);
        configuration.get(CATEGORY_WORLD, "dimensionVelmorraId", -25, "Velmorra dimension id.")
            .set(dimensionVelmorraId);
        configuration.get(CATEGORY_WORLD, "garlicDiffuserStartupTime", 100, "Garlic diffuser startup time.")
            .set(garlicDiffuserStartupTime);
        configuration.get(CATEGORY_WORLD, "garlicDiffuserNormalDist", 0, "Normal garlic diffuser range.")
            .set(garlicDiffuserNormalDist);
        configuration.get(CATEGORY_WORLD, "garlicDiffuserEnhancedDist", 1, "Enhanced garlic diffuser range.")
            .set(garlicDiffuserEnhancedDist);
        configuration.get(CATEGORY_WORLD, "garlicDiffuserWeakDist", 2, "Weak garlic diffuser range.")
            .set(garlicDiffuserWeakDist);
        configuration.get(CATEGORY_WORLD, "villageCaptureDurationSeconds", 300, "Village capture duration in seconds.")
            .set(villageCaptureDurationSeconds);
        configuration.get(CATEGORY_WORLD, "villageCaptureKillsToFill", 30, "Kills needed to fill the capture bar.")
            .set(villageCaptureKillsToFill);
        configuration.get(CATEGORY_WORLD, "villageCaptureMaxAlivePerSide", 12, "Live NPC cap per side.")
            .set(villageCaptureMaxAlivePerSide);
        configuration
            .get(CATEGORY_WORLD, "villageRandomRaidMinIntervalSeconds", 600, "Minimum seconds between automatic raids.")
            .set(villageRandomRaidMinIntervalSeconds);
        configuration
            .get(
                CATEGORY_WORLD,
                "villageRandomRaidChancePerThousand",
                5,
                "Automatic raid chance per second in permille.")
            .set(villageRandomRaidChancePerThousand);

        configuration.save();
    }
}
