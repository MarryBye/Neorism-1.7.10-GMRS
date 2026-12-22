package com.marrybye.neorism.common.world.gen;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModFluids;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.vampire.EntityAdvancedVampire;
import com.marrybye.neorism.common.entity.vampire.EntityDracula;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;
import com.marrybye.neorism.common.world.dimensions.velmorra.DraculaFightManager;
import com.marrybye.neorism.common.world.dimensions.velmorra.WorldProviderVelmorra;

/**
 * Grand Gothic Citadel of Lord Dracula in the Velmorra Dimension.
 * Canonical port of TeamLapen's DraculaCastlePieces expanded into a full
 * multi-wing fortress: gatehouse, 4 corner bastion towers, blood-fountain courtyard,
 * cathedral nave with stained-glass rose window, crypt & library wings, 4 ritual chalices,
 * and dormant Lord Dracula awaiting challengers on his throne.
 */
public class WorldGenDraculaCastle extends WorldGenerator {

    private static final int BASE_Y = 65;

    private final int chunkX;
    private final int chunkZ;

    /**
     * The castle spans several chunks. Every chunk runs the same plan and keeps only its own blocks, so generation
     * never loads neighbours.
     */
    public WorldGenDraculaCastle(int chunkX, int chunkZ) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
    }

    @Override
    public boolean generate(World world, Random random, int originX, int originY, int originZ) {
        if (!(world.provider instanceof WorldProviderVelmorra)) {
            return false;
        }
        Site site = new Site(world, chunkX, chunkZ);
        if (!site.intersects(-31, -40, 31, 35)) {
            return false;
        }
        // Walls crossing a chunk border need the same dice in both chunks
        Random rand = new Random(world.getSeed());

        Block stone = blockOr(ModBlocks.darkStone, Blocks.stone);
        Block bricks = blockOr(ModBlocks.darkStoneBricks, Blocks.stonebrick);
        Block cracked = blockOr(ModBlocks.crackedDarkStoneBricks, bricks);
        Block chiseled = blockOr(ModBlocks.chiseledDarkStoneBricks, bricks);
        Block polished = blockOr(ModBlocks.polishedDarkStone, Blocks.stonebrick);
        Block tiles = blockOr(ModBlocks.darkStoneTiles, polished);
        Block purpleBricks = blockOr(ModBlocks.purpleStoneBricks, bricks);
        Block purpleTiles = blockOr(ModBlocks.purpleStoneTiles, purpleBricks);
        Block wall = blockOr(ModBlocks.darkStoneBricksWall, Blocks.cobblestone_wall);
        Block stairs = blockOr(ModBlocks.darkStoneBricksStairs, Blocks.stone_brick_stairs);
        Block woodLog = blockOr(ModBlocks.darkSpruceLog, Blocks.log);
        Block planks = blockOr(ModBlocks.darkSprucePlanks, Blocks.planks);

        // 1. Solid foundation + interior airspace clear
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -26; dz <= 34; dz++) {
                for (int fy = 58; fy < BASE_Y; fy++) {
                    Block fBlock = fy >= 63 ? bricks : stone;
                    place(site, dx, fy, dz, fBlock);
                }
                clearColumn(site, dx, dz, BASE_Y, 98);
            }
        }

        // Grand Avenue leading from spawn/portal (0, 65, -34) to Gatehouse (z = -26)
        buildGrandAvenue(site, stone, bricks, polished, tiles, wall);

        // 2. Outer Curtain Walls & Battlements ([-30..30] x [-26..34])
        buildCurtainWalls(site, rand, bricks, cracked, chiseled, wall);

        // 3. 4 Corner Bastion Towers (9x9, y = 65..95)
        buildCornerTower(site, rand, -26, -22, bricks, chiseled, polished, purpleBricks, purpleTiles, tiles, stairs);
        buildCornerTower(site, rand, 26, -22, bricks, chiseled, polished, purpleBricks, purpleTiles, tiles, stairs);
        buildCornerTower(site, rand, -26, 30, bricks, chiseled, polished, purpleBricks, purpleTiles, tiles, stairs);
        buildCornerTower(site, rand, 26, 30, bricks, chiseled, polished, purpleBricks, purpleTiles, tiles, stairs);

        // 4. Twin Gatehouse & Courtyard Blood Fountains
        buildGatehouse(site, bricks, chiseled, polished, purpleBricks, tiles, wall);
        buildCourtyard(site, bricks, chiseled, polished, tiles, wall);

        // 5. Central Gothic Cathedral Keep, Nave, Throne Apse & Spire
        buildCathedralKeep(
            site,
            rand,
            bricks,
            cracked,
            chiseled,
            polished,
            tiles,
            purpleBricks,
            purpleTiles,
            stairs,
            planks);

        // 6. East & West Castle Wings (Royal Crypt & Alchemical Library)
        buildWestCryptWing(site, rand, bricks, chiseled, polished, tiles, purpleBricks, woodLog, planks);
        buildEastLibraryWing(site, rand, bricks, chiseled, polished, tiles, purpleBricks, woodLog, planks);

        // 7. Register Chalices & Spawn Dormant Lord Dracula + Sentries
        registerChalicesAndEntities(site, rand);

        return true;
    }

    private static void place(Site site, int x, int y, int z, Block block) {
        if (site.getBlock(x, y, z) == block) {
            return;
        }
        site.setBlock(x, y, z, block, 0, 2);
    }

    private static void clear(Site site, int x, int y, int z) {
        if (site.getBlock(x, y, z) == Blocks.air) {
            return;
        }
        site.setBlock(x, y, z, Blocks.air, 0, 2);
    }

    private static void clearColumn(Site site, int x, int z, int fromY, int toY) {
        int minY = Math.min(fromY, toY);
        int maxY = Math.max(fromY, toY);
        for (int y = minY; y <= maxY; y++) {
            clear(site, x, y, z);
        }
    }

    private void buildGrandAvenue(Site site, Block stone, Block bricks, Block polished, Block tiles, Block wall) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -40; dz <= -27; dz++) {
                for (int fy = 60; fy < BASE_Y; fy++) {
                    place(site, dx, fy, dz, fy >= 63 ? bricks : stone);
                }
                clearColumn(site, dx, dz, BASE_Y, 76);
                if (Math.abs(dx) <= 2) {
                    site.setBlock(dx, BASE_Y - 1, dz, (Math.abs(dx) == 0 || dz % 2 == 0) ? polished : tiles, 0, 2);
                } else if (Math.abs(dx) == 3) {
                    site.setBlock(dx, BASE_Y - 1, dz, bricks, 0, 2);
                    if (dz % 4 != 0) {
                        site.setBlock(dx, BASE_Y, dz, wall, 0, 2);
                    }
                }
            }
        }
        int[] obeliskZ = { -38, -32 };
        for (int oz : obeliskZ) {
            for (int side : new int[] { -4, 4 }) {
                site.setBlock(side, BASE_Y, oz, bricks, 0, 2);
                site.setBlock(side, BASE_Y + 1, oz, bricks, 0, 2);
                site.setBlock(side, BASE_Y + 2, oz, wall, 0, 2);
                if (ModBlocks.vampireSoulLantern != null) {
                    site.setBlock(side, BASE_Y + 3, oz, ModBlocks.vampireSoulLantern, 0, 2);
                }
            }
        }
    }

    private void buildCurtainWalls(Site site, Random rand, Block bricks, Block cracked, Block chiseled, Block wall) {
        int wallTop = BASE_Y + 9;
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -26; dz <= 34; dz++) {
                boolean outerRing = (dx == -30 || dx == 30 || dz == -26 || dz == 34);
                boolean innerWalk = (!outerRing && (Math.abs(dx) >= 28 || dz == -25 || dz == -24 || dz >= 32));
                if (outerRing) {
                    for (int y = BASE_Y; y <= wallTop; y++) {
                        boolean isTopTrim = (y == wallTop);
                        Block b = isTopTrim ? chiseled : (rand.nextInt(7) == 0 ? cracked : bricks);
                        site.setBlock(dx, y, dz, b, 0, 2);
                    }
                    // Crenellations
                    if ((dx + dz) % 2 == 0) {
                        site.setBlock(dx, wallTop + 1, dz, wall, 0, 2);
                    }
                } else if (innerWalk) {
                    site.setBlock(dx, wallTop - 2, dz, bricks, 0, 2);
                    if ((Math.abs(dx) == 28 || dz == -24 || dz == 32) && (dx + dz) % 8 == 0
                        && ModBlocks.vampireSoulLantern != null) {
                        site.setBlock(dx, wallTop - 1, dz, ModBlocks.vampireSoulLantern, 0, 2);
                    }
                }
            }
        }
    }

    private void buildCornerTower(Site site, Random rand, int cx, int cz, Block bricks, Block chiseled, Block polished,
        Block purpleBricks, Block purpleTiles, Block tiles, Block stairs) {
        int topY = BASE_Y + 22;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                int wx = cx + dx;
                int wz = cz + dz;
                boolean edge = (Math.abs(dx) == 4 || Math.abs(dz) == 4);
                boolean corner = (Math.abs(dx) == 4 && Math.abs(dz) == 4);
                for (int y = BASE_Y; y <= topY; y++) {
                    if (edge) {
                        boolean window = (y == BASE_Y + 4 || y == BASE_Y + 5 || y == BASE_Y + 12 || y == BASE_Y + 13)
                            && (dx == 0 || dz == 0);
                        if (window) {
                            site.setBlock(wx, y, wz, Blocks.iron_bars, 0, 2);
                        } else {
                            site.setBlock(wx, y, wz, (y == BASE_Y || y == topY || corner) ? chiseled : bricks, 0, 2);
                        }
                    } else {
                        if (y == BASE_Y || y == BASE_Y + 8 || y == BASE_Y + 16 || y == topY) {
                            site.setBlock(wx, y, wz, (y == topY) ? purpleTiles : tiles, 0, 2);
                        } else {
                            clear(site, wx, y, wz);
                        }
                    }
                }
                if (edge && (dx + dz) % 2 == 0) {
                    site.setBlock(wx, topY + 1, wz, purpleBricks, 0, 2);
                }
            }
        }

        // Pointed Gothic Roof Spire
        for (int layer = 0; layer < 5; layer++) {
            int r = 4 - layer;
            int ry = topY + 2 + layer;
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) == r || Math.abs(dz) == r || layer >= 3) {
                        site.setBlock(cx + dx, ry, cz + dz, purpleBricks, 0, 2);
                    }
                }
            }
        }
        site.setBlock(cx, topY + 7, cz, chiseled, 0, 2);
        if (ModBlocks.vampireSoulLantern != null) {
            site.setBlock(cx, topY + 8, cz, ModBlocks.vampireSoulLantern, 0, 2);
        }

        // Interior ground doorway facing courtyard & ladder up
        int doorDirX = cx < 0 ? 4 : -4;
        int doorDirZ = cz < 0 ? 4 : -4;
        for (int y = BASE_Y; y <= BASE_Y + 2; y++) {
            clear(site, cx + doorDirX, y, cz);
            clear(site, cx, y, cz + doorDirZ);
        }
        for (int y = BASE_Y; y < topY; y++) {
            site.setBlock(cx, y, cz, polished, 0, 2);
            site.setBlock(cx + 1, y, cz, Blocks.ladder, 5, 2);
        }
        if (ModBlocks.candelabra != null) {
            site.setBlock(cx - 2, BASE_Y + 1, cz - 2, ModBlocks.candelabra, 0, 2);
            site.setBlock(cx - 2, BASE_Y + 9, cz - 2, ModBlocks.candelabra, 0, 2);
        }
        if (cz > 0) {
            placeLootChest(site, rand, cx - 2, BASE_Y + 17, cz + 2, 2);
        }
    }

    private void buildGatehouse(Site site, Block bricks, Block chiseled, Block polished, Block purpleBricks,
        Block tiles, Block wall) {
        // Flanking Gate Towers (x = -8..-4 and 4..8, z = -27..-21)
        for (int side : new int[] { -6, 6 }) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    int wx = side + dx;
                    int wz = -24 + dz;
                    boolean outer = (Math.abs(dx) == 2 || Math.abs(dz) == 3);
                    for (int y = BASE_Y; y <= BASE_Y + 19; y++) {
                        if (outer) {
                            boolean arrowSlit = (dx == 0 && (y == BASE_Y + 6 || y == BASE_Y + 7 || y == BASE_Y + 13));
                            site.setBlock(
                                wx,
                                y,
                                wz,
                                arrowSlit ? Blocks.iron_bars : (y % 6 == 0 ? chiseled : bricks),
                                0,
                                2);
                        } else if (y == BASE_Y || y == BASE_Y + 10 || y == BASE_Y + 19) {
                            site.setBlock(wx, y, wz, tiles, 0, 2);
                        } else {
                            clear(site, wx, y, wz);
                        }
                    }
                    if (outer && (dx + dz) % 2 == 0) {
                        site.setBlock(wx, BASE_Y + 20, wz, purpleBricks, 0, 2);
                    }
                }
            }
            if (ModBlocks.vampireSoulLantern != null) {
                site.setBlock(side, BASE_Y + 21, -24, ModBlocks.vampireSoulLantern, 0, 2);
                site.setBlock(side > 0 ? 4 : -4, BASE_Y + 3, -27, ModBlocks.vampireSoulLantern, 0, 2);
            }
        }

        // Gatehouse Arch Bridge (x = -3..3, z = -27..-21)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -27; dz <= -21; dz++) {
                site.setBlock(dx, BASE_Y - 1, dz, Math.abs(dx) <= 1 ? polished : tiles, 0, 2);
                for (int y = BASE_Y; y <= BASE_Y + 7; y++) {
                    clear(site, dx, y, dz);
                }
                for (int y = BASE_Y + 8; y <= BASE_Y + 13; y++) {
                    site.setBlock(dx, y, dz, y == BASE_Y + 8 ? chiseled : bricks, 0, 2);
                }
                if ((dz == -27 || dz == -21) && Math.abs(dx) % 2 == 0) {
                    site.setBlock(dx, BASE_Y + 14, dz, wall, 0, 2);
                }
            }
        }
        // Raised Portcullis Teeth & Arch Brackets
        for (int dx = -3; dx <= 3; dx++) {
            site.setBlock(dx, BASE_Y + 7, -25, Blocks.iron_bars, 0, 2);
            if (Math.abs(dx) == 3) {
                site.setBlock(dx, BASE_Y + 6, -25, chiseled, 0, 2);
                site.setBlock(dx, BASE_Y + 6, -22, chiseled, 0, 2);
            }
        }
    }

    private void buildCourtyard(Site site, Block bricks, Block chiseled, Block polished, Block tiles, Block wall) {
        // Paved Courtyard Floor (x = -27..27, z = -20..-7)
        for (int dx = -27; dx <= 27; dx++) {
            for (int dz = -20; dz <= -7; dz++) {
                boolean centerPath = Math.abs(dx) <= 2;
                Block floor = centerPath ? polished : (((dx + dz) & 1) == 0 ? tiles : bricks);
                site.setBlock(dx, BASE_Y - 1, dz, floor, 0, 2);
                if (centerPath && dz % 2 == 0) {
                    site.setBlock(
                        dx,
                        BASE_Y - 1,
                        dz,
                        ModBlocks.purpleStoneTiles != null ? ModBlocks.purpleStoneTiles : polished,
                        0,
                        2);
                }
            }
        }

        // Twin Blood Fountains in Courtyard (x = +-15, z = -14)
        Block bloodBlock = ModFluids.blockBlood != null ? ModFluids.blockBlood : Blocks.water;
        for (int fx : new int[] { -15, 15 }) {
            int fz = -14;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    boolean rim = (Math.abs(dx) == 3 || Math.abs(dz) == 3);
                    if (rim) {
                        site.setBlock(fx + dx, BASE_Y, fz + dz, chiseled, 0, 2);
                        if (Math.abs(dx) == 3 && Math.abs(dz) == 3) {
                            site.setBlock(fx + dx, BASE_Y + 1, fz + dz, wall, 0, 2);
                            if (ModBlocks.candelabra != null) {
                                site.setBlock(fx + dx, BASE_Y + 2, fz + dz, ModBlocks.candelabra, 0, 2);
                            }
                        }
                    } else if (dx == 0 && dz == 0) {
                        site.setBlock(fx, BASE_Y, fz, chiseled, 0, 2);
                        site.setBlock(fx, BASE_Y + 1, fz, bricks, 0, 2);
                        site.setBlock(fx, BASE_Y + 2, fz, chiseled, 0, 2);
                        site.setBlock(fx, BASE_Y + 3, fz, bloodBlock, 0, 2);
                    } else {
                        site.setBlock(fx + dx, BASE_Y, fz + dz, bloodBlock, 0, 2);
                    }
                }
            }
        }

        // Courtyard Grave Alcoves along inner North walls
        if (ModBlocks.tombstoneCross != null && ModBlocks.vampireOrchid != null) {
            for (int gx : new int[] { -22, -19, 19, 22 }) {
                site.setBlock(gx, BASE_Y, -21, ModBlocks.tombstoneCross, 0, 2);
                site.setBlock(gx, BASE_Y, -20, ModBlocks.vampireOrchid, 0, 2);
            }
        }
    }

    private void buildCathedralKeep(Site site, Random rand, Block bricks, Block cracked, Block chiseled, Block polished,
        Block tiles, Block purpleBricks, Block purpleTiles, Block stairs, Block planks) {
        int wallHeight = 14; // y = 65..78
        int naveHalfW = 11;

        for (int dx = -naveHalfW; dx <= naveHalfW; dx++) {
            for (int dz = -6; dz <= 28; dz++) {
                boolean isSideWall = Math.abs(dx) == naveHalfW;
                boolean isFrontOrBack = (dz == -6 || dz == 28);
                boolean isCornerPillar = (Math.abs(dx) == naveHalfW && (dz == -6 || dz == 28 || dz % 6 == 0));

                // Floor
                site.setBlock(dx, BASE_Y - 1, dz, ((dx + dz) & 1) == 0 ? tiles : polished, 0, 2);
                if (Math.abs(dx) <= 1 && dz >= -6 && dz <= 18) {
                    site.setBlock(dx, BASE_Y, dz, Blocks.carpet, 14, 2); // Crimson runner
                }

                // Walls
                if (isSideWall || isFrontOrBack) {
                    for (int y = BASE_Y; y <= BASE_Y + wallHeight; y++) {
                        boolean entranceDoor = (dz == -6 && Math.abs(dx) <= 3
                            && y <= BASE_Y + 7 - (Math.abs(dx) == 3 ? 2 : 0));
                        boolean wingDoor = (isSideWall && ((dz >= 4 && dz <= 6) || (dz >= 15 && dz <= 17))
                            && y <= BASE_Y + 4);
                        boolean clerestoryWindow = (isSideWall && !isCornerPillar
                            && (dz % 6 == 3 || dz % 6 == -3)
                            && y >= BASE_Y + 5
                            && y <= BASE_Y + 10);
                        boolean roseWindow = (dz == 28 && Math.abs(dx) <= 3
                            && y >= BASE_Y + 6
                            && y <= BASE_Y + 12
                            && (dx * dx + (y - (BASE_Y + 9)) * (y - (BASE_Y + 9)) <= 10));

                        if (entranceDoor || wingDoor) {
                            clear(site, dx, y, dz);
                        } else if (clerestoryWindow) {
                            site.setBlock(dx, y, dz, Blocks.stained_glass_pane, (y % 2 == 0) ? 14 : 10, 2);
                        } else if (roseWindow) {
                            int paneColor = (dx == 0 || y == BASE_Y + 9) ? 14 : 10;
                            site.setBlock(dx, y, dz, Blocks.stained_glass_pane, paneColor, 2);
                        } else if (isCornerPillar || y == BASE_Y || y == BASE_Y + wallHeight) {
                            site.setBlock(dx, y, dz, chiseled, 0, 2);
                        } else {
                            site.setBlock(dx, y, dz, rand.nextInt(8) == 0 ? cracked : bricks, 0, 2);
                        }
                    }
                }
            }
        }

        // Ribbed Interior Nave Pillars (x = +-6) & Hanging Chandeliers
        for (int pz = 0; pz <= 18; pz += 6) {
            for (int px : new int[] { -6, 6 }) {
                for (int y = BASE_Y; y <= BASE_Y + wallHeight; y++) {
                    site.setBlock(px, y, pz, (y == BASE_Y || y == BASE_Y + wallHeight) ? chiseled : bricks, 0, 2);
                }
                if (ModBlocks.candelabra != null) {
                    site.setBlock(px + (px < 0 ? 1 : -1), BASE_Y + 3, pz, ModBlocks.candelabra, 0, 2);
                }
            }
            if (ModBlocks.chandelier != null) {
                site.setBlock(0, BASE_Y + wallHeight - 2, pz, ModBlocks.chandelier, 0, 2);
            }
        }

        // Pitched Gothic Roof over Nave (y = 79..86)
        for (int dz = -7; dz <= 29; dz++) {
            for (int step = 0; step <= 6; step++) {
                int rx = naveHalfW + 1 - step * 2;
                int ry = BASE_Y + wallHeight + 1 + step;
                for (int dx = -rx; dx <= rx; dx++) {
                    if (Math.abs(dx) >= rx - 1 || step == 6) {
                        site.setBlock(dx, ry, dz, (Math.abs(dx) == rx) ? purpleBricks : bricks, 0, 2);
                    }
                }
            }
        }

        // Central Gothic Bell Spire above Throne Apse (x = -4..4, z = 14..22, y = 85..97)
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = 14; dz <= 22; dz++) {
                boolean rim = (Math.abs(dx) == 4 || Math.abs(dz - 18) == 4);
                for (int y = BASE_Y + wallHeight + 5; y <= BASE_Y + wallHeight + 13; y++) {
                    if (rim) {
                        boolean lancet = (dx == 0 || dz == 18) && y >= BASE_Y + wallHeight + 7
                            && y <= BASE_Y + wallHeight + 10;
                        site.setBlock(dx, y, dz, lancet ? Blocks.iron_bars : chiseled, 0, 2);
                    }
                }
            }
        }
        for (int s = 0; s < 5; s++) {
            int sr = 4 - s;
            int sy = BASE_Y + wallHeight + 14 + s;
            for (int dx = -sr; dx <= sr; dx++) {
                for (int dz = 18 - sr; dz <= 18 + sr; dz++) {
                    site.setBlock(dx, sy, dz, purpleTiles, 0, 2);
                }
            }
        }
        if (ModBlocks.vampireSoulLantern != null) {
            site.setBlock(0, BASE_Y + wallHeight + 19, 18, ModBlocks.vampireSoulLantern, 0, 2);
        }

        // Elevated Throne Dais (x = -5..5, z = 19..26)
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = 19; dz <= 26; dz++) {
                site.setBlock(dx, BASE_Y, dz, chiseled, 0, 2);
                if (dz >= 21 && Math.abs(dx) <= 3) {
                    site.setBlock(dx, BASE_Y + 1, dz, purpleTiles, 0, 2);
                }
                if (Math.abs(dx) <= 1 && dz >= 21 && dz <= 24) {
                    site.setBlock(dx, BASE_Y + 2, dz, Blocks.carpet, 14, 2);
                }
            }
        }
        // Steps onto Dais
        for (int dx = -2; dx <= 2; dx++) {
            site.setBlock(dx, BASE_Y, 18, stairs, 2, 2);
            site.setBlock(dx, BASE_Y + 1, 20, stairs, 2, 2);
        }

        // Throne + Royal Regalia
        if (ModBlocks.throne != null) {
            site.setBlock(0, BASE_Y + 2, 24, ModBlocks.throne, 0, 2);
        }
        if (ModBlocks.ancientTrophy != null) {
            site.setBlock(-2, BASE_Y + 2, 25, ModBlocks.ancientTrophy, 0, 2);
            site.setBlock(2, BASE_Y + 2, 25, ModBlocks.ancientTrophy, 0, 2);
        }
        if (ModBlocks.vampireRack != null) {
            site.setBlock(-4, BASE_Y + 1, 25, ModBlocks.vampireRack, 0, 2);
            site.setBlock(4, BASE_Y + 1, 25, ModBlocks.vampireRack, 0, 2);
        }
        if (ModBlocks.candelabra != null) {
            site.setBlock(-3, BASE_Y + 2, 24, ModBlocks.candelabra, 0, 2);
            site.setBlock(3, BASE_Y + 2, 24, ModBlocks.candelabra, 0, 2);
        }

        // 4 Ritual Blood Chalices on Pedestals
        int[][] chaliceCoords = { { -5, 16 }, { 5, 16 }, { -5, 22 }, { 5, 22 } };
        for (int[] c : chaliceCoords) {
            site.setBlock(c[0], BASE_Y, c[1], chiseled, 0, 2);
            site.setBlock(c[0], BASE_Y + 1, c[1], chiseled, 0, 2);
            if (ModBlocks.chalice != null) {
                site.setBlock(c[0], BASE_Y + 2, c[1], ModBlocks.chalice, 0, 2);
            }
        }
    }

    private void buildWestCryptWing(Site site, Random rand, Block bricks, Block chiseled, Block polished, Block tiles,
        Block purpleBricks, Block log, Block planks) {
        for (int dx = -19; dx <= -12; dx++) {
            for (int dz = 0; dz <= 22; dz++) {
                boolean outerWall = (dx == -19 || dz == 0 || dz == 22);
                site.setBlock(dx, BASE_Y - 1, dz, tiles, 0, 2);
                site.setBlock(dx, BASE_Y + 6, dz, polished, 0, 2);
                site.setBlock(dx, BASE_Y + 12, dz, purpleBricks, 0, 2);

                if (outerWall) {
                    for (int y = BASE_Y; y <= BASE_Y + 11; y++) {
                        boolean window = (dx == -19 && (dz == 6 || dz == 11 || dz == 16)
                            && ((y >= BASE_Y + 2 && y <= BASE_Y + 4) || (y >= BASE_Y + 8 && y <= BASE_Y + 10)));
                        site.setBlock(dx, y, dz, window ? Blocks.iron_bars : bricks, 0, 2);
                    }
                }
            }
        }
        // Coffins & Candelabras inside Crypt Wing
        if (ModBlocks.coffin != null) {
            site.setBlock(-17, BASE_Y, 6, ModBlocks.coffin, 0, 2);
            site.setBlock(-17, BASE_Y, 15, ModBlocks.coffin, 0, 2);
        }
        if (ModBlocks.batCage != null) {
            site.setBlock(-16, BASE_Y + 4, 11, ModBlocks.batCage, 0, 2);
        }
        if (ModBlocks.vampireSoulLantern != null) {
            site.setBlock(-15, BASE_Y + 7, 11, ModBlocks.vampireSoulLantern, 0, 2);
        }
        // Stairs connecting ground & upper gallery
        for (int i = 0; i < 6; i++) {
            site.setBlock(-14, BASE_Y + i, 2 + i, planks, 0, 2);
            if (i > 0) {
                clear(site, -14, BASE_Y + 6, 2 + i);
            }
        }
        placeLootChest(site, rand, -17, BASE_Y, 20, 4);
        placeLootChest(site, rand, -17, BASE_Y + 7, 11, 4);
    }

    private void buildEastLibraryWing(Site site, Random rand, Block bricks, Block chiseled, Block polished, Block tiles,
        Block purpleBricks, Block log, Block planks) {
        for (int dx = 12; dx <= 19; dx++) {
            for (int dz = 0; dz <= 22; dz++) {
                boolean outerWall = (dx == 19 || dz == 0 || dz == 22);
                site.setBlock(dx, BASE_Y - 1, dz, tiles, 0, 2);
                site.setBlock(dx, BASE_Y + 6, dz, polished, 0, 2);
                site.setBlock(dx, BASE_Y + 12, dz, purpleBricks, 0, 2);

                if (outerWall) {
                    for (int y = BASE_Y; y <= BASE_Y + 11; y++) {
                        boolean window = (dx == 19 && (dz == 6 || dz == 11 || dz == 16)
                            && ((y >= BASE_Y + 2 && y <= BASE_Y + 4) || (y >= BASE_Y + 8 && y <= BASE_Y + 10)));
                        site.setBlock(dx, y, dz, window ? Blocks.stained_glass_pane : bricks, window ? 14 : 0, 2);
                    }
                }
            }
        }
        // Blood Alchemical Library Shelves & Pedestals
        for (int bz : new int[] { 4, 8, 12, 16 }) {
            for (int y = BASE_Y; y <= BASE_Y + 2; y++) {
                site.setBlock(18, y, bz, Blocks.bookshelf, 0, 2);
                site.setBlock(18, y, bz + 1, Blocks.bookshelf, 0, 2);
            }
        }
        if (ModBlocks.bloodContainer != null) {
            site.setBlock(16, BASE_Y, 10, ModBlocks.bloodContainer, 0, 2);
        }
        if (ModBlocks.bloodPedestal != null) {
            site.setBlock(16, BASE_Y, 14, ModBlocks.bloodPedestal, 0, 2);
        }
        if (ModBlocks.candelabra != null) {
            site.setBlock(15, BASE_Y, 12, ModBlocks.candelabra, 0, 2);
            site.setBlock(15, BASE_Y + 7, 12, ModBlocks.candelabra, 0, 2);
        }
        for (int i = 0; i < 6; i++) {
            site.setBlock(14, BASE_Y + i, 2 + i, planks, 0, 2);
            if (i > 0) {
                clear(site, 14, BASE_Y + 6, 2 + i);
            }
        }
        placeLootChest(site, rand, 17, BASE_Y, 20, 4);
        placeLootChest(site, rand, 17, BASE_Y + 7, 11, 4);
    }

    private void registerChalicesAndEntities(Site site, Random rand) {
        World world = site.world;
        DraculaFightManager mgr = DraculaFightManager.get(world);
        if (mgr != null) {
            int[][] chaliceCoords = { { -5, 16 }, { 5, 16 }, { -5, 22 }, { 5, 22 } };
            for (int[] c : chaliceCoords) {
                if (site.contains(c[0], c[1])) mgr.registerChalice(c[0], BASE_Y + 2, c[1]);
            }
        }

        // Spawn Dormant Lord Dracula right in front of his Throne so players see him immediately
        if (site.contains(0, 21)) {
            EntityDracula dracula = new EntityDracula(world);
            dracula.setLocationAndAngles(0.5D, BASE_Y + 2.0D, 21.5D, 180.0F, 0.0F);
            dracula.onSpawnWithEgg(null);
            dracula.setDormant(true);
            world.spawnEntityInWorld(dracula);
        }

        // Spawn Vampire Castle Sentries in Courtyard & Wings
        int[][] sentries = { { -8, -14 }, { 8, -14 }, { -15, 11 }, { 15, 11 } };
        for (int i = 0; i < sentries.length; i++) {
            int sx = sentries[i][0];
            int sz = sentries[i][1];
            if (!site.contains(sx, sz)) continue;
            EntityLiving guard = (i % 2 == 0) ? (EntityLiving) new EntityAdvancedVampire(world)
                : new EntityVampire(world);
            guard.setLocationAndAngles(sx + 0.5D, BASE_Y, sz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
            guard.onSpawnWithEgg(null);
            world.spawnEntityInWorld(guard);
        }
    }

    private void placeLootChest(Site site, Random rand, int x, int y, int z, int tier) {
        if (!site.contains(x, z)) return;
        World world = site.world;
        rand = new Random(world.rand.nextLong());
        site.setBlock(x, y, z, Blocks.chest, 0, 2);
        TileEntityChest chest = (TileEntityChest) world.getTileEntity(x, y, z);
        if (chest == null) return;

        ChestLoot.clear(chest);
        if (ModItems.pureBlood != null) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.pureBlood, 1 + rand.nextInt(2), Math.min(4, tier)));
        }
        if (ModItems.vampireBloodBottle != null) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireBloodBottle, 1 + rand.nextInt(3)));
        }
        if (ModItems.bloodInfusedDiamond != null && rand.nextInt(2) == 0) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.bloodInfusedDiamond, 1 + rand.nextInt(2)));
        } else if (ModItems.bloodInfusedIron != null) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.bloodInfusedIron, 2 + rand.nextInt(4)));
        }
        if (ModItems.vampireFang != null) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireFang, 2 + rand.nextInt(3)));
        }
        if (ModItems.heartSeeker != null && rand.nextInt(4) == 0) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.heartSeeker, 1));
        } else if (ModItems.vampireCloak != null && rand.nextInt(3) == 0) {
            ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireCloak, 1));
        }
        ChestLoot.put(chest, rand, new ItemStack(Items.diamond, 1 + rand.nextInt(3)));
        ChestLoot.put(chest, rand, new ItemStack(Items.gold_ingot, 3 + rand.nextInt(5)));

        // Mix in the castle's specialised vanilla/Vampirism pools: kitchen, library, bedroom and guard tower.
        ChestLoot.put(chest, rand, new ItemStack(ModItems.humanHeart, 1 + rand.nextInt(3)));
        if (rand.nextInt(100) < 50) ChestLoot.put(chest, rand, new ItemStack(ModItems.vampireBook, 1, 0));
        if (rand.nextInt(100) < 40) {
            int pick = rand.nextInt(3);
            ChestLoot.put(
                chest,
                rand,
                new ItemStack(pick == 0 ? ModItems.amulet : (pick == 1 ? ModItems.ring : ModItems.obiBelt)));
        }
        if (rand.nextInt(100) < 30) {
            ChestLoot.put(chest, rand, new ItemStack(rand.nextBoolean() ? ModItems.vampireCrown : ModItems.vampireHat));
        }

        int foodRolls = 1 + rand.nextInt(3);
        for (int i = 0; i < foodRolls; i++) {
            int roll = rand.nextInt(100);
            if (roll < 20) ChestLoot.put(chest, rand, new ItemStack(Items.bread, 1 + rand.nextInt(4)));
            else if (roll < 40) ChestLoot.put(chest, rand, new ItemStack(Items.cooked_porkchop, 1 + rand.nextInt(3)));
            else if (roll < 60) ChestLoot.put(chest, rand, new ItemStack(Items.cooked_beef, 1 + rand.nextInt(3)));
            else if (roll < 75) ChestLoot.put(chest, rand, new ItemStack(Items.porkchop, 1 + rand.nextInt(3)));
            else if (roll < 90) ChestLoot.put(chest, rand, new ItemStack(Items.beef, 1 + rand.nextInt(3)));
            else ChestLoot.put(chest, rand, new ItemStack(Items.bowl, 1 + rand.nextInt(3)));
        }

        if (rand.nextInt(100) < 35) ChestLoot.put(chest, rand, new ItemStack(Items.iron_sword));
        if (rand.nextInt(100) < 25) ChestLoot.put(chest, rand, new ItemStack(Items.bow));
        if (rand.nextInt(100) < 35) ChestLoot.put(chest, rand, new ItemStack(Items.arrow, 8 + rand.nextInt(9)));
        if (rand.nextInt(100) < 20) ChestLoot.put(chest, rand, new ItemStack(Items.iron_helmet));
        if (rand.nextInt(100) < 20) ChestLoot.put(chest, rand, new ItemStack(Items.iron_chestplate));
    }

    private static Block blockOr(Block preferred, Block fallback) {
        return preferred != null ? preferred : fallback;
    }

    /** One chunk of the world; everything outside is ignored. */
    private static final class Site {

        final World world;
        private final int minX;
        private final int minZ;

        Site(World world, int chunkX, int chunkZ) {
            this.world = world;
            this.minX = chunkX << 4;
            this.minZ = chunkZ << 4;
        }

        boolean contains(int x, int z) {
            return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16;
        }

        boolean intersects(int fromX, int fromZ, int toX, int toZ) {
            return minX <= toX && minX + 15 >= fromX && minZ <= toZ && minZ + 15 >= fromZ;
        }

        /** Null outside of the chunk. */
        Block getBlock(int x, int y, int z) {
            return contains(x, z) ? world.getBlock(x, y, z) : null;
        }

        void setBlock(int x, int y, int z, Block block, int meta, int flags) {
            if (contains(x, z)) world.setBlock(x, y, z, block, meta, flags);
        }
    }
}
