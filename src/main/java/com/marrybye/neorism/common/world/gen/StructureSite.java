package com.marrybye.neorism.common.world.gen;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.marrybye.neorism.common.core.ModBlocks;

/**
 * Terrain checks and ground preparation shared by the surface structures. Heights are always read from the world, so
 * structures work on any terrain between bedrock and the build limit.
 */
public final class StructureSite {

    /** Returned when a column has no usable natural ground: water, lava, ice or somebody's building. */
    public static final int NO_GROUND = -1;

    private static final int MAX_FOUNDATION_DEPTH = 24;
    private static final int SOLID_LAYERS_REQUIRED = 3;

    private StructureSite() {}

    /**
     * Height of the first block above natural ground, looking through trees and plants.
     */
    public static int groundLevel(World world, int x, int z) {
        int top = world.getChunkFromBlockCoords(x, z)
            .getTopFilledSegment() + 15;
        for (int y = Math.min(255, top); y > 0; y--) {
            Block block = world.getBlock(x, y, z);
            if (isCover(world, block, x, y, z)) continue;
            return isNaturalGround(world, block, x, y, z) ? y + 1 : NO_GROUND;
        }
        return NO_GROUND;
    }

    /**
     * Base height for a square structure centred at (x, z), or NO_GROUND when the ground is under water, too steep
     * or the structure would not fit below the build limit.
     */
    public static int findBase(World world, int x, int z, int radius, int maxSlope, int height) {
        int base = groundLevel(world, x, z);
        if (base == NO_GROUND || base < 8 || base + height > 255) return NO_GROUND;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int level = groundLevel(world, x + dx, z + dz);
                if (level == NO_GROUND || Math.abs(level - base) > maxSlope) return NO_GROUND;
            }
        }
        return base;
    }

    /**
     * Clears the space for a structure standing on y and closes the ground below it, including caves right under the
     * surface.
     */
    public static void prepareColumn(World world, int x, int y, int z, int height, Block fill) {
        for (int cy = y; cy <= 255; cy++) {
            Block block = world.getBlock(x, cy, z);
            // Above the structure only the rest of a cut tree is removed.
            if (cy >= y + height && (block.getMaterial() == Material.air || !isCover(world, block, x, cy, z))) break;
            if (block.getMaterial() != Material.air) world.setBlock(x, cy, z, Blocks.air, 0, 2);
        }
        fillBelow(world, x, y - 1, z, fill);
    }

    public static void fillBelow(World world, int x, int y, int z, Block fill) {
        int solidLayers = 0;
        for (int fy = y; fy > 0 && fy > y - MAX_FOUNDATION_DEPTH && solidLayers < SOLID_LAYERS_REQUIRED; fy--) {
            Block block = world.getBlock(x, fy, z);
            if (block.getMaterial()
                .isSolid() && !isCover(world, block, x, fy, z)) {
                solidLayers++;
            } else {
                world.setBlock(x, fy, z, fill, 0, 2);
                solidLayers = 0;
            }
        }
    }

    private static boolean isCover(World world, Block block, int x, int y, int z) {
        Material material = block.getMaterial();
        if (material.isLiquid()) return false;
        return !material.blocksMovement() || material == Material.leaves
            || material == Material.cactus
            || material == Material.gourd
            || block.isWood(world, x, y, z)
            || block == Blocks.brown_mushroom_block
            || block == Blocks.red_mushroom_block;
    }

    private static boolean isNaturalGround(World world, Block block, int x, int y, int z) {
        BiomeGenBase biome = world.getBiomeGenForCoords(x, z);
        if (block == biome.topBlock || block == biome.fillerBlock) return true;
        // Village roads and fields
        if (block == Blocks.gravel || block == Blocks.farmland) return false;
        Material material = block.getMaterial();
        return material == Material.grass || material == Material.ground
            || material == Material.sand
            || material == Material.clay
            || material == Material.craftedSnow
            || block == Blocks.hardened_clay
            || block == Blocks.stained_hardened_clay
            || block == ModBlocks.darkStone
            || block.isReplaceableOreGen(world, x, y, z, Blocks.stone);
    }
}
