package com.marrybye.neorism.common.core;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.BiomeManager;
import net.minecraftforge.common.BiomeManager.BiomeEntry;
import net.minecraftforge.common.BiomeManager.BiomeType;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.world.biomes.BiomeGenVampireForest;

/**
 * Biomes registry for Neorism.
 * Registers Vampire Forest and adds it to the Overworld biome generation.
 */
public class ModBiomes {

    public static BiomeGenVampireForest vampireForest;
    public static com.marrybye.neorism.common.world.biomes.BiomeGenVelmorra velmorra;

    private static int findAvailableBiomeId(int preferred, int excluded, String name) {
        if (preferred >= 40 && preferred <= 127 && preferred != excluded && BiomeGenBase.getBiome(preferred) == null) {
            return preferred;
        }
        ModLogger.warn("Biome ID %d for %s is unavailable; scanning valid 1.7.10 range 40..127...", preferred, name);
        for (int i = 40; i <= 127; i++) {
            if (i != excluded && BiomeGenBase.getBiome(i) == null) {
                return i;
            }
        }
        String message = "No free biome ID in range 40..127 for " + name
            + ". Free a biome ID (mysterious biomes/other mods) or adjust the config.";
        ModLogger.error(message);
        throw new IllegalStateException(message);
    }

    public static void init() {
        int biomeId = findAvailableBiomeId(Config.biomeVampireForestId, -1, "Vampire Forest");
        if (biomeId != Config.biomeVampireForestId) {
            ModLogger.warn("Vampire Forest biome ID moved from %d to %d", Config.biomeVampireForestId, biomeId);
        }

        vampireForest = new BiomeGenVampireForest(biomeId);

        // Register to BiomeDictionary (canonical: cold spooky dense coniferous forest)
        BiomeDictionary.registerBiomeType(
            vampireForest,
            Type.SPOOKY,
            Type.FOREST,
            Type.MAGICAL,
            Type.DENSE,
            Type.COLD,
            Type.CONIFEROUS);

        if (Config.generateVampireForest) {
            // Register to Overworld BiomeManager with canonical weight 4 (rare taiga replacement)
            BiomeManager.addBiome(BiomeType.COOL, new BiomeEntry(vampireForest, 4));
            ModLogger.info("Initialized Vampire Forest biome with ID %d and Overworld weight 4", biomeId);
        } else {
            BiomeManager.removeStrongholdBiome(vampireForest);
            ModLogger.info("Initialized Vampire Forest biome with ID %d (Overworld generation disabled)", biomeId);
        }

        // Initialize dedicated Velmorra Dimension Biome
        int velmorraBiomeId = findAvailableBiomeId(Config.biomeVelmorraId, biomeId, "Velmorra");
        if (velmorraBiomeId != Config.biomeVelmorraId) {
            ModLogger.warn("Velmorra biome ID moved from %d to %d", Config.biomeVelmorraId, velmorraBiomeId);
        }
        velmorra = new com.marrybye.neorism.common.world.biomes.BiomeGenVelmorra(velmorraBiomeId);
        BiomeDictionary.registerBiomeType(velmorra, Type.SPOOKY, Type.MAGICAL, Type.WASTELAND, Type.END);
        // Vanilla strongholds accept every biome with a positive height; Velmorra never exists in the overworld.
        BiomeManager.removeStrongholdBiome(velmorra);
        ModLogger.info("Initialized Velmorra biome with ID %d", velmorraBiomeId);
    }
}
