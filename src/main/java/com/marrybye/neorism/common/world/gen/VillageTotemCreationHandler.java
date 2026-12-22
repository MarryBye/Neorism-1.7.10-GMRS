package com.marrybye.neorism.common.world.gen;

import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.BiomeGenDesert;
import net.minecraft.world.gen.structure.MapGenStructureIO;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureComponent;
import net.minecraft.world.gen.structure.StructureVillagePieces;
import net.minecraft.world.gen.structure.StructureVillagePieces.PieceWeight;
import net.minecraft.world.gen.structure.StructureVillagePieces.Start;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.BiomeEvent;

import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.Event.Result;
import cpw.mods.fml.common.registry.VillagerRegistry;
import cpw.mods.fml.common.registry.VillagerRegistry.IVillageCreationHandler;

/**
 * Canonical port of TeamLapen's VanillaStructureModifications (village/totem + totem_faction processor)
 * adapted for 1.7.10 VillagerRegistry and VillageNames compatibility.
 * Generates the Faction Totem plaza in every village (1 per village) with canonical 60% faction probability
 * (30% Vampire, 30% Hunter, 40% Neutral; or 100% Vampire in Vampire Forest), and populates initial faction
 * villagers/guards.
 */
public class VillageTotemCreationHandler implements IVillageCreationHandler {

    static final String COMPONENT_ID = "Neorism:VillageTotem";

    public static void init() {
        MapGenStructureIO.func_143031_a(ComponentVillageTotem.class, COMPONENT_ID);
        VillagerRegistry.instance()
            .registerVillageCreationHandler(new VillageTotemCreationHandler());
        FMLCommonHandler.instance()
            .bus()
            .register(new VillageTotemPlacer());
    }

    @Override
    public PieceWeight getVillagePieceWeight(Random random, int size) {
        // The high weight puts the plaza on one of the first road slots. VillageTotemPlacer covers the villages where
        // no slot fits.
        return new PieceWeight(ComponentVillageTotem.class, 200, 1);
    }

    @Override
    public Class<?> getComponentClass() {
        return ComponentVillageTotem.class;
    }

    @Override
    public Object buildComponent(PieceWeight villagePiece, Start startPiece, @SuppressWarnings("rawtypes") List pieces,
        Random random, int p1, int p2, int p3, int p4, int p5) {
        return ComponentVillageTotem.buildComponent(startPiece, pieces, random, p1, p2, p3, p4, p5);
    }

    /**
     * Deterministically selects the initial controlling faction for a village at (wx, wz).
     * 100% Vampire in Vampire Forest; otherwise 30% Vampire, 30% Hunter, 40% Neutral.
     */
    public static int chooseVillageFaction(World world, int wx, int wz) {
        BiomeGenBase biome = world.getBiomeGenForCoords(wx, wz);
        if (ModWorldGen.isVampireBiome(biome)) {
            return TileEntityTotem.FACTION_VAMPIRE;
        }
        long seed = world.getSeed() ^ ((long) (wx >> 5) * 341873128712L + (long) (wz >> 5) * 132897987541L);
        Random seededRand = new Random(seed);
        int roll = seededRand.nextInt(100);
        if (roll < 30) {
            return TileEntityTotem.FACTION_VAMPIRE;
        } else if (roll < 60) {
            return TileEntityTotem.FACTION_HUNTER;
        }
        return TileEntityTotem.FACTION_NEUTRAL;
    }

    /**
     * Places a complete 2-block Totem structure at (wx, wy, wz) and initializes the village population.
     */
    public static TileEntityTotem placeTotemAt(World world, int wx, int wy, int wz, Random rand) {
        int factionId = chooseVillageFaction(world, wx, wz);

        world.setBlock(wx, wy - 1, wz, Blocks.cobblestone, 0, 2);
        world.setBlock(wx, wy, wz, ModBlocks.totem, 0, 2);
        world.setBlock(wx, wy + 1, wz, ModBlocks.totemTop, factionId, 2);

        TileEntity te = world.getTileEntity(wx, wy + 1, wz);
        if (te instanceof TileEntityTotem) {
            TileEntityTotem totem = (TileEntityTotem) te;
            totem.setControllingFactionId(factionId);
            totem.initializeGeneratedVillage(rand);
            ModLogger
                .spawn("Generated Village Totem at (%d, %d, %d) controlled by factionId=%d", wx, wy + 1, wz, factionId);
            return totem;
        }
        return null;
    }

    public static class ComponentVillageTotem extends StructureVillagePieces.Village {

        private boolean hasPlacedTotem = false;
        /** Biome used for the building materials when there is no village start piece to ask. */
        private BiomeGenBase detachedBiome;

        public ComponentVillageTotem() {}

        public ComponentVillageTotem(Start startPiece, int type, Random rand, StructureBoundingBox box,
            int coordBaseMode) {
            super(startPiece, type);
            this.coordBaseMode = coordBaseMode;
            this.boundingBox = box;
        }

        public static ComponentVillageTotem buildComponent(Start startPiece, @SuppressWarnings("rawtypes") List pieces,
            Random rand, int x, int y, int z, int coordBaseMode, int type) {
            StructureBoundingBox box = StructureBoundingBox
                .getComponentToAddBoundingBox(x, y, z, 0, 0, 0, 5, 6, 5, coordBaseMode);
            if (!canVillageGoDeeper(box) || StructureComponent.findIntersecting(pieces, box) != null) {
                return null;
            }
            // The generator drops pieces in a foreign biome but still counts them as built, which would use up the
            // only plaza of the village.
            if (!startPiece.getWorldChunkManager()
                .areBiomesViable(box.getCenterX(), box.getCenterZ(), 6, MapGenVillage.villageSpawnBiomes)) {
                return null;
            }
            return new ComponentVillageTotem(startPiece, type, rand, box, coordBaseMode);
        }

        /** Creates a plaza that is not part of a village layout; its height is taken from the terrain. */
        static ComponentVillageTotem createDetached(StructureBoundingBox box, BiomeGenBase biome) {
            ComponentVillageTotem totem = new ComponentVillageTotem(null, 0, null, box, 0);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("HPos", -1);
            tag.setBoolean("Desert", biome instanceof BiomeGenDesert);
            totem.func_143011_b(tag);
            totem.detachedBiome = biome;
            return totem;
        }

        @Override
        protected Block func_151558_b(Block block, int meta) {
            if (this.detachedBiome != null) {
                BiomeEvent.GetVillageBlockID event = new BiomeEvent.GetVillageBlockID(this.detachedBiome, block, meta);
                MinecraftForge.TERRAIN_GEN_BUS.post(event);
                if (event.getResult() == Result.DENY) return event.replacement;
            }
            return super.func_151558_b(block, meta);
        }

        @Override
        protected void func_143012_a(NBTTagCompound tag) {
            super.func_143012_a(tag);
            tag.setBoolean("HasPlacedTotem", this.hasPlacedTotem);
            tag.setInteger("AverageGroundLevel", this.field_143015_k);
        }

        @Override
        protected void func_143011_b(NBTTagCompound tag) {
            super.func_143011_b(tag);
            this.hasPlacedTotem = tag.getBoolean("HasPlacedTotem");
            if (tag.hasKey("AverageGroundLevel")) {
                this.field_143015_k = tag.getInteger("AverageGroundLevel");
            }
        }

        @Override
        public boolean addComponentParts(World world, Random rand, StructureBoundingBox sbb) {
            if (this.field_143015_k < 0) {
                this.field_143015_k = this.getAverageGroundLevel(world, sbb);
                if (this.field_143015_k < 0) {
                    return true;
                }
                this.boundingBox.offset(0, this.field_143015_k - this.boundingBox.maxY + 6 - 1, 0);
            }

            // Clear air above 5x5 plaza
            this.fillWithBlocks(world, sbb, 0, 1, 0, 4, 5, 4, Blocks.air, Blocks.air, false);

            // Base foundation (biome-adapted via func_151558_b for VillageNames compatibility)
            Block cobble = this.func_151558_b(Blocks.cobblestone, 0);
            Block planks = this.func_151558_b(Blocks.planks, 0);
            Block fence = this.func_151558_b(Blocks.fence, 0);

            for (int x = 0; x <= 4; x++) {
                for (int z = 0; z <= 4; z++) {
                    this.func_151554_b(world, cobble, 0, x, -1, z, sbb);
                    if (x >= 1 && x <= 3 && z >= 1 && z <= 3) {
                        this.placeBlockAtCurrentPosition(world, planks, 0, x, 0, z, sbb);
                    } else {
                        this.placeBlockAtCurrentPosition(world, cobble, 0, x, 0, z, sbb);
                    }
                }
            }

            // Corner pillars with torches at (0,0), (0,4), (4,0), (4,4)
            int[][] corners = { { 0, 0 }, { 0, 4 }, { 4, 0 }, { 4, 4 } };
            for (int[] c : corners) {
                this.placeBlockAtCurrentPosition(world, cobble, 0, c[0], 1, c[1], sbb);
                this.placeBlockAtCurrentPosition(world, fence, 0, c[0], 2, c[1], sbb);
                this.placeBlockAtCurrentPosition(world, Blocks.torch, 0, c[0], 3, c[1], sbb);
            }

            // Place the Totem multiblock at center (2, 1, 2) and (2, 2, 2)
            int wx = this.getXWithOffset(2, 2);
            int wy = this.getYWithOffset(1);
            int wz = this.getZWithOffset(2, 2);

            if (sbb.isVecInside(wx, wy, wz) && !this.hasPlacedTotem) {
                this.hasPlacedTotem = true;
                placeTotemAt(world, wx, wy, wz, rand);
            }

            return true;
        }
    }
}
