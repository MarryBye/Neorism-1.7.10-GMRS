package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.feature.WorldGenerator;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.core.ModBiomes;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.IWorldGenerator;
import cpw.mods.fml.common.registry.GameRegistry;

/**
 * Master World Generator for Neorism structures and landmarks.
 * Canonical port of TeamLapen's ModStructures RandomSpreadStructurePlacement and SingleOccurrenceStructurePlacement.
 */
public class ModWorldGen implements IWorldGenerator {

    // Canonical salts and grid spacing/separation from ModStructures.createStructureSets
    private static final int SALT_HUNTER_CAMP = 1724616580;
    private static final int SALT_HUNTER_OUTPOST = 36413509;
    private static final int SALT_VAMPIRE_ALTAR = 573190874;
    private static final int SALT_CRYPT = 643510199;
    private static final int SALT_VELMORRA_PORTAL = 362367473;
    private static final int SALT_VAMPIRE_HUT = 1937195837;
    public static final int SALT_MOTHER_TREE = 1897236459;
    /** 12 and 5 in the original, which are too many camps: these leave 44 of 100. */
    public static final int CAMP_SPACING = 18;
    public static final int CAMP_SEPARATION = 8;
    private static final int PORTAL_SPACING = 125;
    private static final int PORTAL_SEPARATION = 100;
    private static final int SITE_STEP = 4;

    private final WorldGenVampireCrypt cryptGen = new WorldGenVampireCrypt();
    private final WorldGenHunterCamp campGen = new WorldGenHunterCamp();
    private final WorldGenHunterTower towerGen = new WorldGenHunterTower();
    private final WorldGenVampireAltarRuins altarGen = new WorldGenVampireAltarRuins();
    private final WorldGenVelmorraPortal portalGen = new WorldGenVelmorraPortal();
    private final WorldGenVampireHut hutGen = new WorldGenVampireHut();
    private final WorldGenVampireDungeon dungeonGen = new WorldGenVampireDungeon();
    private final WorldGenMotherTree motherTreeGen = new WorldGenMotherTree();

    public static void init() {
        GameRegistry.registerWorldGenerator(new ModWorldGen(), 10);
        VillageTotemCreationHandler.init();
        VillageHunterTrainerCreationHandler.init();
    }

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world, IChunkProvider chunkGenerator,
        IChunkProvider chunkProvider) {
        if (world.provider.dimensionId != 0) {
            return;
        }

        long seed = world.getSeed();
        int centerX = chunkX * 16 + 8;
        int centerZ = chunkZ * 16 + 8;
        BiomeGenBase biome = world.getBiomeGenForCoords(centerX, centerZ);
        if (biome == null) {
            return;
        }

        boolean isVampireForest = isVampireBiome(biome);

        // 1. Velmorra Portal Ruins: Canonical VELMORRA_PORTAL_SET (spacing = 125, separation = 100, triangular,
        // salt = 362367473) in any overworld land biome
        if (Config.generateVelmorraPortal && isPortalBiome(biome)
            && isStructureChunk(seed, chunkX, chunkZ, PORTAL_SPACING, PORTAL_SEPARATION, SALT_VELMORRA_PORTAL, true)) {
            if (generateOnSite(portalGen, world, random, chunkX, chunkZ, 6)) {
                ModLogger.spawn("Generated Velmorra Portal Ruins at chunk (%d, %d)", chunkX, chunkZ);
            }
        }

        // 2. Vampire Crypt: Canonical CRYPT_SET (spacing = 32, separation = 8, salt = 643510199), ONLY in Vampire
        // Forest
        if (Config.generateVampireCrypt && isVampireForest) {
            if (isStructureChunk(seed, chunkX, chunkZ, 32, 8, SALT_CRYPT, false)) {
                if (generateOnSite(cryptGen, world, random, chunkX, chunkZ, 6)) {
                    ModLogger.spawn("Generated Vampire Crypt at chunk (%d, %d)", chunkX, chunkZ);
                }
            }
        }

        // 3. Vampire Altar Ruins: Canonical VAMPIRE_ALTAR_SET (spacing = 32, separation = 15, salt = 573190874)
        // Canonical ModBiomeTagsProvider.VAMPIRE_ALTAR: Vampire Forest, Spooky, Swamp, Wasteland, Mesa/Plateau, Rare
        if (Config.generateAltarRuins && isValidAltarBiome(biome, isVampireForest)) {
            if (isStructureChunk(seed, chunkX, chunkZ, 32, 15, SALT_VAMPIRE_ALTAR, false)) {
                if (generateOnSite(altarGen, world, random, chunkX, chunkZ, 5)) {
                    ModLogger.spawn("Generated Vampire Altar Ruins at (%d, %d)", centerX, centerZ);
                }
            }
        }

        // 4. Hunter Camp: HUNTER_CAMP_SET (salt = 1724616580), but rarer than in the original
        // Canonical ModBiomeTagsProvider.HUNTER_TENT & !IS_FACTION_BIOME
        if (Config.generateHunterCamp && !isVampireForest && isValidHunterCampBiome(biome)) {
            if (isStructureChunk(seed, chunkX, chunkZ, CAMP_SPACING, CAMP_SEPARATION, SALT_HUNTER_CAMP, false)) {
                // Exclude chunks near villages (canonical ExclusionZone(villageSet, 2))
                if (world.villageCollectionObj == null
                    || world.villageCollectionObj.findNearestVillage(centerX, 64, centerZ, 48) == null) {
                    if (generateOnSite(campGen, world, random, chunkX, chunkZ, 7)) {
                        ModLogger.spawn("Generated Hunter Camp at (%d, %d)", centerX, centerZ);
                    }
                }
            }
        }

        // 5. Hunter Outpost Tower: Canonical HUNTER_OUTPOST (spacing = 45, separation = 25, salt = 36413509)
        // Canonical biomes: Plains, Forest, Desert, Badlands, Vampire Forest
        if (Config.generateHunterTower && (isValidHunterCampBiome(biome) || isVampireForest)) {
            if (isStructureChunk(seed, chunkX, chunkZ, 45, 25, SALT_HUNTER_OUTPOST, false)) {
                if (world.villageCollectionObj == null
                    || world.villageCollectionObj.findNearestVillage(centerX, 64, centerZ, 48) == null) {
                    if (generateOnSite(towerGen, world, random, chunkX, chunkZ, 4)) {
                        ModLogger.spawn("Generated Hunter Outpost Tower at (%d, %d)", centerX, centerZ);
                    }
                }
            }
        }

        // 6. Vampire Hut: Canonical VAMPIRE_HUT (spacing = 32, separation = 10, salt = 1937195837) in Vampire Forest
        if (Config.generateVampireHut && isVampireForest) {
            if (isStructureChunk(seed, chunkX, chunkZ, 32, 10, SALT_VAMPIRE_HUT, false)) {
                generateOnSite(hutGen, world, random, chunkX, chunkZ, 4);
            }
        }

        // 7. Mother Tree Boss Structure: Canonical MOTHER (spacing = 48, separation = 6, salt = 1897236459, triangular)
        // in Vampire Forest
        if (Config.generateMotherTree && isVampireForest) {
            if (isStructureChunk(seed, chunkX, chunkZ, 48, 6, SALT_MOTHER_TREE, true)) {
                motherTreeGen.generate(world, random, centerX, 0, centerZ);
            }
        }

        // 8. Underground Vampire Dungeon: Canonical count = 3 attempts per Overworld chunk
        if (Config.generateVampireDungeon) {
            for (int attempt = 0; attempt < 3; attempt++) {
                int dx = chunkX * 16 + random.nextInt(16) + 8;
                int dy = 8 + random.nextInt(56);
                int dz = chunkZ * 16 + random.nextInt(16) + 8;
                dungeonGen.generate(world, random, dx, dy, dz);
            }
        }
    }

    /**
     * Tries the chunk centre first and then other spots of the 2x2 chunk population window, so a pond or a cliff in
     * the centre does not cancel the only structure of a large region. The margin keeps every block of the structure
     * inside the window.
     */
    private static boolean generateOnSite(WorldGenerator generator, World world, Random random, int chunkX, int chunkZ,
        int margin) {
        int startX = chunkX * 16;
        int startZ = chunkZ * 16;
        if (generator.generate(world, random, startX + 8, 0, startZ + 8)) return true;
        for (int dx = margin; dx <= 31 - margin; dx += SITE_STEP) {
            for (int dz = margin; dz <= 31 - margin; dz += SITE_STEP) {
                if (generator.generate(world, random, startX + dx, 0, startZ + dz)) return true;
            }
        }
        return false;
    }

    /**
     * Expected position of the closest portal ruins, read from the placement grid and the biome map without loading
     * chunks.
     */
    public static ChunkCoordinates predictNearestPortal(World world, int x, int z) {
        if (!Config.generateVelmorraPortal || world.provider.dimensionId != 0) return null;
        int regionX = Math.floorDiv(x >> 4, PORTAL_SPACING);
        int regionZ = Math.floorDiv(z >> 4, PORTAL_SPACING);
        ChunkCoordinates nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (int rx = regionX - 2; rx <= regionX + 2; rx++) {
            for (int rz = regionZ - 2; rz <= regionZ + 2; rz++) {
                ChunkCoordIntPair chunk = getStructureChunk(
                    world.getSeed(),
                    rx,
                    rz,
                    PORTAL_SPACING,
                    PORTAL_SEPARATION,
                    SALT_VELMORRA_PORTAL,
                    true);
                int px = chunk.chunkXPos * 16 + 8;
                int pz = chunk.chunkZPos * 16 + 8;
                if (!isPortalBiome(
                    world.getWorldChunkManager()
                        .getBiomeGenAt(px, pz)))
                    continue;
                double distance = (double) (px - x) * (px - x) + (double) (pz - z) * (pz - z);
                if (distance < nearestDistance) {
                    nearestDistance = distance;
                    nearest = new ChunkCoordinates(px, 64, pz);
                }
            }
        }
        return nearest;
    }

    private static boolean isPortalBiome(BiomeGenBase biome) {
        return biome != null && !BiomeDictionary.isBiomeOfType(biome, Type.OCEAN)
            && !BiomeDictionary.isBiomeOfType(biome, Type.RIVER)
            && !BiomeDictionary.isBiomeOfType(biome, Type.BEACH);
    }

    /**
     * Canonical port of Minecraft's RandomSpreadStructurePlacement.getPotentialStructureChunk.
     * Guarantees at most 1 structure per (spacing x spacing) chunk grid and at least (separation) chunks between
     * structures.
     */
    public static boolean isStructureChunk(long worldSeed, int chunkX, int chunkZ, int spacing, int separation,
        int salt, boolean triangular) {
        int regionX = Math.floorDiv(chunkX, spacing);
        int regionZ = Math.floorDiv(chunkZ, spacing);
        ChunkCoordIntPair chunk = getStructureChunk(worldSeed, regionX, regionZ, spacing, separation, salt, triangular);
        return chunk.chunkXPos == chunkX && chunk.chunkZPos == chunkZ;
    }

    private static ChunkCoordIntPair getStructureChunk(long worldSeed, int regionX, int regionZ, int spacing,
        int separation, int salt, boolean triangular) {
        long regionSeed = (long) regionX * 341873128712L + (long) regionZ * 132897987541L + worldSeed + (long) salt;
        Random rand = new Random(regionSeed);
        int bound = Math.max(1, spacing - separation);
        int offsetX;
        int offsetZ;
        if (triangular) {
            offsetX = (rand.nextInt(bound) + rand.nextInt(bound)) / 2;
            offsetZ = (rand.nextInt(bound) + rand.nextInt(bound)) / 2;
        } else {
            offsetX = rand.nextInt(bound);
            offsetZ = rand.nextInt(bound);
        }
        return new ChunkCoordIntPair(regionX * spacing + offsetX, regionZ * spacing + offsetZ);
    }

    public static boolean isVampireBiome(BiomeGenBase biome) {
        if (biome == null) return false;
        return biome == ModBiomes.vampireForest || (biome.biomeName != null && biome.biomeName.toLowerCase()
            .contains("vampire"));
    }

    private static boolean isValidAltarBiome(BiomeGenBase biome, boolean isVampireForest) {
        if (isVampireForest) return true;
        if (BiomeDictionary.isBiomeOfType(biome, Type.OCEAN) || BiomeDictionary.isBiomeOfType(biome, Type.RIVER)
            || BiomeDictionary.isBiomeOfType(biome, Type.BEACH)) {
            return false;
        }
        return BiomeDictionary.isBiomeOfType(biome, Type.SPOOKY) || BiomeDictionary.isBiomeOfType(biome, Type.SWAMP)
            || BiomeDictionary.isBiomeOfType(biome, Type.WASTELAND)
            || BiomeDictionary.isBiomeOfType(biome, Type.MESA)
            || BiomeDictionary.isBiomeOfType(biome, Type.MAGICAL);
    }

    private static boolean isValidHunterCampBiome(BiomeGenBase biome) {
        if (BiomeDictionary.isBiomeOfType(biome, Type.OCEAN) || BiomeDictionary.isBiomeOfType(biome, Type.RIVER)
            || BiomeDictionary.isBiomeOfType(biome, Type.BEACH)
            || BiomeDictionary.isBiomeOfType(biome, Type.SWAMP)
            || BiomeDictionary.isBiomeOfType(biome, Type.MUSHROOM)
            || BiomeDictionary.isBiomeOfType(biome, Type.SPOOKY)) {
            return false;
        }
        return BiomeDictionary.isBiomeOfType(biome, Type.PLAINS) || BiomeDictionary.isBiomeOfType(biome, Type.FOREST)
            || BiomeDictionary.isBiomeOfType(biome, Type.CONIFEROUS)
            || BiomeDictionary.isBiomeOfType(biome, Type.SANDY)
            || BiomeDictionary.isBiomeOfType(biome, Type.MESA)
            || BiomeDictionary.isBiomeOfType(biome, Type.SAVANNA)
            || BiomeDictionary.isBiomeOfType(biome, Type.SNOWY);
    }
}
