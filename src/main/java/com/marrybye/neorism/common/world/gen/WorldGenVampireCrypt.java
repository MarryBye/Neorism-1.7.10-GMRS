package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;

/**
 * Procedural Subterranean Vampire Crypt.
 * Canonical port of TeamLapen's CryptStructure.
 * Generates underground tombs with coffin chambers, vampire barons, and rare loot.
 */
public class WorldGenVampireCrypt extends WorldGenerator {

    @Override
    public boolean generate(World world, Random rand, int x, int y, int z) {
        // Room dimensions: 11x6x11
        int width = 5;
        int height = 5;
        int depth = 5;

        // Like the canonical crypt it starts at the surface: the chamber lies below solid ground and a shaft leads up.
        int surface = StructureSite.findBase(world, x, z, 6, 4, 4);
        if (surface == StructureSite.NO_GROUND) {
            return false;
        }
        y = surface - height - 8 - rand.nextInt(8);
        if (y < 6 || !isEnclosed(world, x, y, z, width, height, depth)) {
            return false;
        }

        // Hollow out chamber and lay dark stone brick walls
        for (int dx = -width; dx <= width; ++dx) {
            for (int dy = 0; dy <= height; ++dy) {
                for (int dz = -depth; dz <= depth; ++dz) {
                    int curX = x + dx;
                    int curY = y + dy;
                    int curZ = z + dz;

                    if (dx == -width || dx == width || dz == -depth || dz == depth) {
                        // Outer walls: mix of dark stone bricks, cobbled and cracked
                        int r = rand.nextInt(10);
                        Block wall = r < 5 ? ModBlocks.darkStoneBricks
                            : (r < 8 ? ModBlocks.cobbledDarkStone : ModBlocks.crackedDarkStoneBricks);
                        world.setBlock(curX, curY, curZ, wall, 0, 2);
                    } else if (dy == 0) {
                        // Floor: polished dark stone & chiseled patterns
                        Block floor = (Math.abs(dx) == 2 || Math.abs(dz) == 2) ? ModBlocks.chiseledDarkStoneBricks
                            : ModBlocks.polishedDarkStone;
                        world.setBlock(curX, curY, curZ, floor, 0, 2);
                    } else if (dy == height) {
                        // Vaulted ceiling
                        world.setBlock(curX, curY, curZ, ModBlocks.darkStoneBricks, 0, 2);
                    } else {
                        // Interior air
                        world.setBlock(curX, curY, curZ, Blocks.air, 0, 2);
                    }
                }
            }
        }

        // 4 Support Pillars
        int[][] pillarCoords = { { -3, -3 }, { 3, -3 }, { -3, 3 }, { 3, 3 } };
        for (int[] p : pillarCoords) {
            for (int dy = 1; dy < height; ++dy) {
                world.setBlock(
                    x + p[0],
                    y + dy,
                    z + p[1],
                    dy == 1 ? ModBlocks.chiseledDarkStoneBricks : ModBlocks.darkStoneBricks,
                    0,
                    2);
            }
            if (ModBlocks.candelabra != null) {
                world.setBlock(x + p[0], y + 1, z + p[1] + (p[1] < 0 ? 1 : -1), ModBlocks.candelabra, 0, 2);
            }
        }

        // Central Dais with 2-block multiblock coffin
        placeCoffin(world, x, y + 1, z - 1, 0, ModBlocks.coffin);

        // Decorative Tombstones and Bat Cages in alcoves
        if (ModBlocks.tombstoneCross != null) {
            world.setBlock(x - 3, y + 1, z, ModBlocks.tombstoneCross, 0, 2);
        }
        if (ModBlocks.tombstoneShort != null) {
            world.setBlock(x + 3, y + 1, z, ModBlocks.tombstoneShort, 0, 2);
        }
        if (ModBlocks.batCage != null) {
            world.setBlock(x, y + height - 1, z, ModBlocks.batCage, 0, 2);
        }

        // Side Tombs with Loot Chests
        placeCryptChest(world, rand, x - width + 1, y + 1, z);
        placeCryptChest(world, rand, x + width - 1, y + 1, z);
        placeCryptChest(world, rand, x, y + 1, z - depth + 1);
        placeCryptChest(world, rand, x, y + 1, z + depth - 1);

        buildEntrance(world, x + width - 1, y + 1, z - depth + 1, surface);

        // Spawn Vampire Baron or Baroness boss inside the chamber with canonical level
        com.marrybye.neorism.common.entity.vampire.EntityVampireBaron baron = rand.nextBoolean()
            ? new com.marrybye.neorism.common.entity.vampire.EntityVampireBaroness(world)
            : new EntityVampireBaron(world);
        baron.setLocationAndAngles(x + 0.5D, y + 1, z + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
        baron.onSpawnWithEgg(null);
        int bLevel = 2 + rand.nextInt(3); // Level 2, 3, or 4 in underground crypts
        baron.setEntityLevel(bLevel);
        baron.setHomeArea(x, y + 1, z, 8);
        baron.func_110163_bv();
        world.spawnEntityInWorld(baron);

        // Iron bars in entrance alcoves
        world.setBlock(x, y + 1, z - depth, Blocks.iron_bars, 0, 2);
        world.setBlock(x, y + 2, z - depth, Blocks.iron_bars, 0, 2);

        return true;
    }

    /**
     * The chamber must sit in solid ground, not hang in a large cave.
     */
    private static boolean isEnclosed(World world, int x, int y, int z, int width, int height, int depth) {
        int open = 0;
        int total = 0;
        for (int dx = -width; dx <= width; dx++) {
            for (int dy = -1; dy <= height + 1; dy++) {
                for (int dz = -depth; dz <= depth; dz++) {
                    if (Math.abs(dx) < width && Math.abs(dz) < depth && dy >= 0 && dy <= height) continue;
                    total++;
                    if (!world.getBlock(x + dx, y + dy, z + dz)
                        .getMaterial()
                        .isSolid()) open++;
                }
            }
        }
        return open * 5 <= total;
    }

    /**
     * Ladder shaft in a chamber corner, marked on the surface by a low dark stone rim with a gap to climb through.
     */
    private static void buildEntrance(World world, int x, int floorY, int z, int surface) {
        int top = Math.max(surface, StructureSite.groundLevel(world, x, z));
        for (int cy = floorY; cy <= top; cy++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    boolean shaft = dx == 0 && dz == 0;
                    boolean insideChamber = cy < floorY + 4 && (dx < 1 && dz > -1);
                    boolean gap = cy == top && dx == 0 && dz == 1;
                    if (shaft || insideChamber && dx == 0 && dz == 1) continue;
                    if (insideChamber || gap) continue;
                    world.setBlock(x + dx, cy, z + dz, ModBlocks.darkStoneBricks, 0, 2);
                }
            }
            // The ladder hangs on the north wall of the shaft
            world.setBlock(x, cy, z, Blocks.ladder, 3, 2);
        }
        for (int cy = top + 1; cy <= top + 3; cy++) {
            if (!world.isAirBlock(x, cy, z)) world.setBlock(x, cy, z, Blocks.air, 0, 2);
            if (!world.isAirBlock(x, cy, z + 1)) world.setBlock(x, cy, z + 1, Blocks.air, 0, 2);
        }
        if (!world.isAirBlock(x, top, z + 1)) world.setBlock(x, top, z + 1, Blocks.air, 0, 2);
    }

    /**
     * Canonical 2-block multiblock placement for Coffin: foot at (x, y, z) and head at (x+dx, y, z+dz).
     */
    public static void placeCoffin(World world, int x, int y, int z, int dir, Block coffinBlock) {
        if (coffinBlock == null) return;
        int dx = 0;
        int dz = 0;
        if (dir == 0) dz = 1; // South
        else if (dir == 1) dx = -1; // West
        else if (dir == 2) dz = -1; // North
        else if (dir == 3) dx = 1; // East

        world.setBlock(x, y, z, coffinBlock, dir, 2);
        world.setBlock(x + dx, y, z + dz, coffinBlock, dir | 8, 2);
    }

    private void placeCryptChest(World world, Random rand, int cx, int cy, int cz) {
        world.setBlock(cx, cy, cz, Blocks.chest, 0, 2);
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(cx, cy, cz);
        if (chest == null) return;
        ChestLoot.clear(chest);

        // Canonical crypt.json pool 1: 1-12 rolls.
        int rolls = 1 + rand.nextInt(12);
        for (int i = 0; i < rolls; i++) {
            int roll = rand.nextInt(133);
            if (roll < 3) {
                ChestLoot.put(chest, rand, new ItemStack(ModItems.oblivionPotion));
            } else if (roll < 43) {
                ChestLoot.put(chest, rand, new ItemStack(ModItems.bloodInfusedIron));
            } else if (roll < 83) {
                ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireFang));
            } else if (roll < 113) {
                ChestLoot.put(chest, rand, new ItemStack(ModBlocks.vampireOrchid));
            } else {
                ChestLoot.put(chest, rand, new ItemStack(ModItems.bloodBottle, 1, rand.nextInt(6)));
            }
        }

        // Canonical pool 2: 0-1 refinement.
        if (rand.nextBoolean()) {
            ChestLoot.put(
                chest,
                rand,
                com.marrybye.neorism.common.items.RefinementRegistry.createRandomRefinementStack(rand));
        }

        // Canonical pool 3: 30% vampire book.
        if (rand.nextInt(100) < 30) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireBook, 1, 0));
        }

        // Canonical pool 4: 1 roll for a vampire sword, otherwise empty.
        int sword = rand.nextInt(330);
        if (sword < 30) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartStriker, 1, 0));
        else if (sword < 50) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartStriker, 1, 1));
        else if (sword < 60) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartStriker, 1, 2));
        else if (sword < 90) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartSeeker, 1, 0));
        else if (sword < 110) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartSeeker, 1, 1));
        else if (sword < 120) ChestLoot.put(chest, rand, new ItemStack(ModItems.heartSeeker, 1, 2));
    }

}
