package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

import com.marrybye.neorism.common.core.ModBlocks;

/**
 * Procedural Velmorra Portal Ruins of the overworld.
 * Canonical port of TeamLapen's velmorra_portal jigsaw structure.
 * Features a weathered gothic gateway arch, sacrificial dais, and Velmorra Altar.
 */
public class WorldGenVelmorraPortal extends WorldGenerator {

    /**
     * Nearest portal ruins: generated ones from the world data, or the expected position of the next ruins when none
     * were generated closer.
     */
    public static ChunkCoordinates getNearestPortal(World world, int px, int pz) {
        VelmorraPortalWorldData data = VelmorraPortalWorldData.get(world);
        ChunkCoordinates generated = data != null ? data.getNearest(px, pz) : null;
        ChunkCoordinates predicted = ModWorldGen.predictNearestPortal(world, px, pz);
        if (generated == null) return predicted;
        if (predicted == null) return generated;
        return distanceSq(predicted, px, pz) < distanceSq(generated, px, pz) ? predicted : generated;
    }

    private static double distanceSq(ChunkCoordinates pos, int px, int pz) {
        double dx = pos.posX - px;
        double dz = pos.posZ - pz;
        return dx * dx + dz * dz;
    }

    @Override
    public boolean generate(World world, Random rand, int x, int y, int z) {
        y = StructureSite.findBase(world, x, z, 3, 4, 8);
        if (y == StructureSite.NO_GROUND) {
            return false;
        }

        Block bricks = ModBlocks.darkStoneBricks != null ? ModBlocks.darkStoneBricks : Blocks.stonebrick;
        Block chiseled = ModBlocks.chiseledDarkStoneBricks != null ? ModBlocks.chiseledDarkStoneBricks
            : Blocks.stonebrick;
        Block cracked = ModBlocks.crackedDarkStoneBricks != null ? ModBlocks.crackedDarkStoneBricks : Blocks.stonebrick;

        // 1. Level foundation (7x7)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                StructureSite.prepareColumn(world, x + dx, y, z + dz, 7, bricks);
                Block floorBlock = (rand.nextInt(3) == 0) ? cracked : bricks;
                world.setBlock(x + dx, y - 1, z + dz, floorBlock, 0, 2);
            }
        }

        // 2. Corner Weathered Pillars
        int[][] corners = { { -3, -3 }, { 3, -3 }, { -3, 3 }, { 3, 3 } };
        for (int[] c : corners) {
            int pillarH = 2 + rand.nextInt(3);
            for (int py = 0; py < pillarH; py++) {
                world.setBlock(x + c[0], y + py, z + c[1], (py == 0 ? chiseled : bricks), 0, 2);
            }
            world.setBlock(x + c[0], y + pillarH, z + c[1], Blocks.redstone_torch, 5, 2);
        }

        // 3. Gothic Portal Arch at Z = -1
        int portalZ = z - 1;
        // Left pillar (dx = -2)
        for (int py = 0; py <= 4; py++) {
            world.setBlock(x - 2, y + py, portalZ, (py == 0 || py == 4 ? chiseled : bricks), 0, 2);
        }
        // Right pillar (dx = +2)
        for (int py = 0; py <= 4; py++) {
            world.setBlock(x + 2, y + py, portalZ, (py == 0 || py == 4 ? chiseled : bricks), 0, 2);
        }
        // Top arch
        world.setBlock(x - 1, y + 5, portalZ, chiseled, 0, 2);
        world.setBlock(x, y + 5, portalZ, bricks, 0, 2);
        world.setBlock(x + 1, y + 5, portalZ, chiseled, 0, 2);
        // Base sill
        world.setBlock(x - 1, y, portalZ, chiseled, 0, 2);
        world.setBlock(x, y, portalZ, chiseled, 0, 2);
        world.setBlock(x + 1, y, portalZ, chiseled, 0, 2);

        // 4. Sacrificial Dais and Velmorra Altar at Z = +2
        int altarZ = z + 2;
        // Small raised step
        world.setBlock(x, y, altarZ, ModBlocks.velmorraAltar != null ? ModBlocks.velmorraAltar : bricks, 0, 3);
        world.setBlock(x - 1, y, altarZ, chiseled, 0, 2);
        world.setBlock(x + 1, y, altarZ, chiseled, 0, 2);

        // Blood containers or soul lanterns flanking altar
        if (ModBlocks.vampireSoulLantern != null) {
            world.setBlock(x - 2, y, altarZ, ModBlocks.vampireSoulLantern, 0, 2);
            world.setBlock(x + 2, y, altarZ, ModBlocks.vampireSoulLantern, 0, 2);
        }

        VelmorraPortalWorldData data = VelmorraPortalWorldData.get(world);
        if (data != null) {
            data.addPortal(x, y, z);
        }
        return true;
    }
}
