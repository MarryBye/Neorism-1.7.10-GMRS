package com.marrybye.neorism.common.world.gen;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.MapGenStructureData;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.world.gen.VillageTotemCreationHandler.ComponentVillageTotem;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Gives a totem plaza to villages that have none. The layout of a village is random, so the plaza can miss its turn or
 * find no free road slot. The saved village layouts are read from the "Village" structure data, which vanilla, Village
 * Names and other generators all share, and the plaza is built on free ground next to the village centre as soon as the
 * area around it is generated. This covers villages of existing worlds as well.
 */
public class VillageTotemPlacer {

    private static final int CHECK_INTERVAL = 100;
    private static final int VILLAGE_RANGE = 160;
    private static final int SEARCH_RADIUS = 40;
    private static final int PLAZA_SIZE = 5;
    /** Allowed height difference below the plaza. The last pass also accepts bare stone, tree cover and shallows. */
    private static final int[] MAX_SLOPE = { 1, 3, 8 };

    private static final int GRID = 2 * SEARCH_RADIUS + 1;
    private static final byte BLOCKED = 0;
    private static final byte ROUGH = 1;
    private static final byte OPEN = 2;

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (event.phase != TickEvent.Phase.END || world.isRemote
            || world.provider.dimensionId != 0
            || world.playerEntities.isEmpty()
            || world.getTotalWorldTime() % CHECK_INTERVAL != 0) return;

        MapGenStructureData structures = (MapGenStructureData) world.perWorldStorage
            .loadData(MapGenStructureData.class, "Village");
        if (structures == null) return;

        NBTTagCompound villages = structures.func_143041_a();
        for (Object key : villages.func_150296_c()) {
            NBTTagCompound village = villages.getCompoundTag((String) key);
            if (village.getBoolean("Valid")) checkVillage(world, (String) key, village);
        }
    }

    private static void checkVillage(World world, String key, NBTTagCompound village) {
        NBTTagList pieces = village.getTagList("Children", 10);
        if (pieces.tagCount() == 0) return;
        StructureBoundingBox centre = readBox(pieces.getCompoundTagAt(0));
        if (centre == null) return;
        int x = centre.getCenterX();
        int z = centre.getCenterZ();
        if (!isPlayerNear(world, x, z)) return;

        VillageTotemWorldData data = VillageTotemWorldData.get(world);
        if (data.contains(key) || !isAreaGenerated(world, x, z)) return;

        if (hasPlaza(pieces) || hasTotem(world, readBox(village))) {
            data.add(key);
            return;
        }

        int[] spot = findSpot(world, x, z, pieces);
        if (spot == null) {
            ModLogger.spawn("No free ground for a totem in the village at (%d, %d)", x, z);
            return;
        }
        StructureBoundingBox box = new StructureBoundingBox(
            spot[0],
            64,
            spot[1],
            spot[0] + PLAZA_SIZE - 1,
            69,
            spot[1] + PLAZA_SIZE - 1);
        ComponentVillageTotem.createDetached(box, world.getBiomeGenForCoords(x, z))
            .addComponentParts(world, world.rand, new StructureBoundingBox(box.minX, box.minZ, box.maxX, box.maxZ));
        data.add(key);
    }

    private static boolean isPlayerNear(World world, int x, int z) {
        for (Object obj : world.playerEntities) {
            EntityPlayer player = (EntityPlayer) obj;
            if (Math.abs(player.posX - x) <= VILLAGE_RANGE && Math.abs(player.posZ - z) <= VILLAGE_RANGE) return true;
        }
        return false;
    }

    private static boolean hasPlaza(NBTTagList pieces) {
        for (int i = 0; i < pieces.tagCount(); i++) {
            if (VillageTotemCreationHandler.COMPONENT_ID.equals(
                pieces.getCompoundTagAt(i)
                    .getString("id")))
                return true;
        }
        return false;
    }

    private static boolean hasTotem(World world, StructureBoundingBox village) {
        if (village == null) return false;
        for (TileEntityTotem totem : TileEntityTotem.getActiveTotems(world)) {
            if (totem != null && totem.getWorldObj() == world
                && !totem.isInvalid()
                && village.intersectsWith(totem.xCoord, totem.zCoord, totem.xCoord, totem.zCoord)) return true;
        }
        return false;
    }

    private static StructureBoundingBox readBox(NBTTagCompound tag) {
        int[] box = tag.getIntArray("BB");
        return box.length == 6 ? new StructureBoundingBox(box) : null;
    }

    /** The search area plus one chunk, so building the plaza never generates chunks. */
    private static boolean isAreaGenerated(World world, int x, int z) {
        int range = SEARCH_RADIUS + 16;
        for (int cx = x - range >> 4; cx <= x + range >> 4; cx++) {
            for (int cz = z - range >> 4; cz <= z + range >> 4; cz++) {
                if (!world.getChunkProvider()
                    .chunkExists(cx, cz) || !world.getChunkFromChunkCoords(cx, cz).isTerrainPopulated) return false;
            }
        }
        return true;
    }

    /** Returns the north-west corner of the free plaza spot closest to the centre, preferring flat open ground. */
    private static int[] findSpot(World world, int centreX, int centreZ, NBTTagList pieces) {
        int minX = centreX - SEARCH_RADIUS;
        int minZ = centreZ - SEARCH_RADIUS;
        int[] heights = new int[GRID * GRID];
        byte[] ground = new byte[GRID * GRID];
        for (int x = 0; x < GRID; x++) {
            for (int z = 0; z < GRID; z++) {
                int i = x * GRID + z;
                heights[i] = Math
                    .max(world.getTopSolidOrLiquidBlock(minX + x, minZ + z), world.provider.getAverageGroundLevel());
                ground[i] = classify(world, minX + x, heights[i], minZ + z);
            }
        }
        // Keep one block between the plaza and the houses and roads
        for (int p = 0; p < pieces.tagCount(); p++) {
            StructureBoundingBox box = readBox(pieces.getCompoundTagAt(p));
            if (box == null) continue;
            for (int x = Math.max(0, box.minX - 1 - minX); x <= Math.min(GRID - 1, box.maxX + 1 - minX); x++) {
                for (int z = Math.max(0, box.minZ - 1 - minZ); z <= Math.min(GRID - 1, box.maxZ + 1 - minZ); z++) {
                    ground[x * GRID + z] = BLOCKED;
                }
            }
        }

        for (int pass = 0; pass < MAX_SLOPE.length; pass++) {
            byte required = pass == MAX_SLOPE.length - 1 ? ROUGH : OPEN;
            int bestDistance = Integer.MAX_VALUE;
            int[] best = null;
            for (int x = 0; x <= GRID - PLAZA_SIZE; x++) {
                for (int z = 0; z <= GRID - PLAZA_SIZE; z++) {
                    int dx = x + PLAZA_SIZE / 2 - SEARCH_RADIUS;
                    int dz = z + PLAZA_SIZE / 2 - SEARCH_RADIUS;
                    int distance = dx * dx + dz * dz;
                    if (distance < bestDistance && fits(heights, ground, x, z, MAX_SLOPE[pass], required)) {
                        bestDistance = distance;
                        best = new int[] { minX + x, minZ + z };
                    }
                }
            }
            if (best != null) return best;
        }
        return null;
    }

    private static boolean fits(int[] heights, byte[] ground, int x, int z, int maxSlope, byte required) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (int dx = 0; dx < PLAZA_SIZE; dx++) {
            for (int dz = 0; dz < PLAZA_SIZE; dz++) {
                int i = (x + dx) * GRID + z + dz;
                if (ground[i] < required) return false;
                low = Math.min(low, heights[i]);
                high = Math.max(high, heights[i]);
            }
        }
        return high - low <= maxSlope;
    }

    /** Only natural ground counts, so houses, trunks, fields and player builds are never replaced. */
    private static byte classify(World world, int x, int y, int z) {
        Block above = world.getBlock(x, y, z);
        if (above.getMaterial()
            .isLiquid()
            || !above.isAir(world, x, y, z) && !above.isReplaceable(world, x, y, z)
                && above.getMaterial() != Material.plants)
            return BLOCKED;

        Block block = world.getBlock(x, y - 1, z);
        Material material = block.getMaterial();
        if (block == Blocks.stone || material.isLiquid() || block.isAir(world, x, y - 1, z)) return ROUGH;
        if (block == Blocks.farmland || material != Material.grass && material != Material.ground
            && material != Material.sand
            && material != Material.clay
            && material != Material.craftedSnow) return BLOCKED;
        return world.canBlockSeeTheSky(x, y, z) ? OPEN : ROUGH;
    }
}
