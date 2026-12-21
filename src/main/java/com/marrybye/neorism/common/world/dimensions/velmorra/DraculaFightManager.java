package com.marrybye.neorism.common.world.dimensions.velmorra;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.common.achievement.ModAchievements;
import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.projectile.EntityDarkBloodProjectile;
import com.marrybye.neorism.common.entity.vampire.EntityBloodBat;
import com.marrybye.neorism.common.entity.vampire.EntityDracula;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Manages the canonical Lord Dracula boss encounter in Velmorra.
 * Controls ritual chalices, Dracula summoning, phase tracking, return portal opening,
 * and the 10-minute realm collapse timer upon victory.
 * Ported 1:1 from TeamLapen's DraculaFightData.java.
 */
public class DraculaFightManager extends WorldSavedData {

    public static final String DATA_NAME = "Neorism_DraculaFight";
    public static final int COLLAPSE_DURATION = 10 * 60 * 20; // 12000 ticks = 10 minutes
    private static final int FIGHT_MISSING_TIMEOUT = 200; // 10 seconds without a loaded Dracula

    private static final int THRONE_Y = 67;
    private static final double THRONE_X = 0.5D;
    private static final double THRONE_Z = 21.5D;
    private static final int PORTAL_X = 0;
    private static final int PORTAL_Y = 65;
    private static final int PORTAL_Z = -31;

    public enum State {
        NONE,
        FIGHTING,
        DEAD
    }

    private static class CollapseWarning {

        final int tick;
        final String translationKey;

        CollapseWarning(int tick, String translationKey) {
            this.tick = tick;
            this.translationKey = translationKey;
        }
    }

    private static final CollapseWarning[] WARNINGS = new CollapseWarning[] {
        new CollapseWarning(1, "message.vampirism.velmorra.crumblin"),
        new CollapseWarning(COLLAPSE_DURATION - 5 * 60 * 20, "message.vampirism.velmorra.collapse.5min"),
        new CollapseWarning(COLLAPSE_DURATION - 2 * 60 * 20, "message.vampirism.velmorra.collapse.2min"),
        new CollapseWarning(COLLAPSE_DURATION - 60 * 20, "message.vampirism.velmorra.crumblin2"),
        new CollapseWarning(COLLAPSE_DURATION - 30 * 20, "message.vampirism.velmorra.collapse.30s") };

    private World world;
    private State state = State.NONE;
    private int deathTicks = 0;
    private int warningsSent = 0;
    private int rumbleCooldown = 0;
    private int missingDraculaTicks = 0;
    private UUID draculaId = null;
    private final Set<ChunkCoordinates> chalicePositions = new HashSet<ChunkCoordinates>();

    public DraculaFightManager(String name) {
        super(name);
    }

    public DraculaFightManager() {
        super(DATA_NAME);
    }

    public static DraculaFightManager get(World world) {
        if (world == null || world.isRemote) return null;
        DraculaFightManager data = (DraculaFightManager) world.perWorldStorage
            .loadData(DraculaFightManager.class, DATA_NAME);
        if (data == null) {
            data = new DraculaFightManager(DATA_NAME);
            world.perWorldStorage.setData(DATA_NAME, data);
        }
        data.world = world;
        return data;
    }

    public State getState() {
        return state;
    }

    private static boolean isCastleChalice(int x, int y, int z) {
        return x >= -12 && x <= 12 && y >= 65 && y <= 71 && z >= 10 && z <= 26;
    }

    public void registerChalice(int x, int y, int z) {
        if (!isCastleChalice(x, y, z)) return;
        chalicePositions.add(new ChunkCoordinates(x, y, z));
        markDirty();
    }

    public void onChaliceFilled(int x, int y, int z) {
        registerChalice(x, y, z);
        if (state != State.NONE) return;

        // Collect every known and nearby arena chalice into one unique set before counting once.
        loadChunkRegion(world, -12, 12, 10, 26);
        Set<ChunkCoordinates> allChalices = new HashSet<ChunkCoordinates>();
        for (ChunkCoordinates pos : chalicePositions) {
            if (isCastleChalice(pos.posX, pos.posY, pos.posZ)) {
                allChalices.add(pos);
            }
        }
        boolean discovered = false;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dy = 0; dy <= 6; dy++) {
                for (int dz = 10; dz <= 26; dz++) {
                    if (world.getBlock(dx, 65 + dy, dz) == ModBlocks.chalice) {
                        ChunkCoordinates pos = new ChunkCoordinates(dx, 65 + dy, dz);
                        if (isCastleChalice(pos.posX, pos.posY, pos.posZ) && allChalices.add(pos)) {
                            discovered = true;
                        }
                    }
                }
            }
        }
        if (discovered) {
            chalicePositions.addAll(allChalices);
            markDirty();
        }

        int filled = 0;
        for (ChunkCoordinates pos : allChalices) {
            if (isCastleChalice(pos.posX, pos.posY, pos.posZ)
                && world.getBlock(pos.posX, pos.posY, pos.posZ) == ModBlocks.chalice
                && world.getBlockMetadata(pos.posX, pos.posY, pos.posZ) == 1) {
                filled++;
            }
        }

        if (filled >= 4) {
            startFight();
        }
    }

    public boolean debugStartFight() {
        if (state != State.NONE) return false;
        startFight();
        return true;
    }

    public void awakenDracula(EntityDracula existing) {
        if (state != State.NONE) return;
        activateFight(existing);
    }

    public void startFight() {
        if (state != State.NONE) return;
        AxisAlignedBB castleBB = AxisAlignedBB.getBoundingBox(-45, 50, -45, 45, 110, 45);
        List<?> existingList = world.getEntitiesWithinAABB(EntityDracula.class, castleBB);
        EntityDracula existing = null;
        for (Object o : existingList) {
            if (o instanceof EntityDracula && ((EntityDracula) o).isEntityAlive()) {
                existing = (EntityDracula) o;
                break;
            }
        }
        activateFight(existing);
    }

    private void activateFight(EntityDracula dracula) {
        state = State.FIGHTING;
        deathTicks = 0;
        warningsSent = 0;
        missingDraculaTicks = 0;

        // Reset chalices to empty (meta 0)
        for (ChunkCoordinates pos : chalicePositions) {
            if (world.getBlock(pos.posX, pos.posY, pos.posZ) == ModBlocks.chalice) {
                world.setBlockMetadataWithNotify(pos.posX, pos.posY, pos.posZ, 0, 3);
            }
        }

        int playerCount = Math.max(1, world.playerEntities.size());

        if (dracula == null) {
            // Spawn Dracula in front of the throne
            dracula = new EntityDracula(world);
            dracula.setLocationAndAngles(THRONE_X, THRONE_Y, THRONE_Z, 180.0F, 0.0F);
            dracula.onSpawnWithEgg(null);
            dracula.startFight(playerCount);
            world.spawnEntityInWorld(dracula);
        } else {
            dracula.startFight(playerCount);
        }
        this.draculaId = dracula.getPersistentID();

        // Theatrical summoning effects
        world.addWeatherEffect(new EntityLightningBolt(world, dracula.posX, dracula.posY + 1.0D, dracula.posZ));
        world.playSoundEffect(dracula.posX, dracula.posY, dracula.posZ, ModSounds.VAMPIRE_SCREAM, 2.0F, 0.6F);

        broadcastMessage("message.vampirism.dracula.summoned");
        ModLogger.combat("Dracula Fight started with %d players!", playerCount);
        markDirty();
    }

    public void onDraculaKilled(EntityDracula dracula) {
        if (state == State.DEAD) return;
        state = State.DEAD;
        deathTicks = 0;
        warningsSent = 0;
        missingDraculaTicks = 0;
        draculaId = null;

        // 1. Open return portal on the grand avenue in front of the gatehouse
        ChunkProviderVelmorra.placeReturnPortal(world, PORTAL_X, PORTAL_Y, PORTAL_Z);

        // 2. Broadcast victory and portal opened messages
        broadcastMessage("message.vampirism.dracula.defeated");
        broadcastMessage("message.vampirism.velmorra.portal_opened");

        // 3. Award all players in dimension
        for (Object pObj : world.playerEntities) {
            if (pObj instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) pObj;
                player.addExperience(1000);
                if (ModAchievements.defeatDracula != null) {
                    player.triggerAchievement(ModAchievements.defeatDracula);
                }
            }
        }

        ModLogger.combat("Lord Dracula defeated! Return portal opened. Realm collapse countdown begun.");
        markDirty();
    }

    /**
     * Called when a player enters Velmorra. If the previous visit ended after the victory but the
     * dimension unloaded before the collapse completed, restore the arena immediately.
     */
    public void onPlayerEnter(EntityPlayer entering) {
        if (world == null || world.isRemote || entering == null) return;
        if (state != State.DEAD) return;
        int otherPlayers = 0;
        for (Object pObj : world.playerEntities) {
            if (pObj instanceof EntityPlayer && pObj != entering) {
                otherPlayers++;
            }
        }
        if (otherPlayers == 0) {
            resetArena();
        }
    }

    public void tick() {
        if (world == null || world.isRemote) return;

        if (state == State.DEAD) {
            deathTicks++;

            // Canonical VelmorraCollapseHandler ambient rumble scaling with eased collapse progress
            if (--rumbleCooldown <= 0) {
                float progress = Math.min(1.0F, Math.max(0.0F, (float) deathTicks / (float) COLLAPSE_DURATION));
                float p = progress * progress;
                rumbleCooldown = 300 - (int) (200 * p) + world.rand.nextInt(100);
                float volume = 0.5F + 1.5F * p;
                float pitch = 0.5F + world.rand.nextFloat() * 0.3F;
                for (Object pObj : world.playerEntities) {
                    if (pObj instanceof EntityPlayer) {
                        world.playSoundAtEntity((EntityPlayer) pObj, ModSounds.VELMORRA_RUMBLE, volume, pitch);
                    }
                }
            }

            // Check staged warnings
            while (warningsSent < WARNINGS.length && deathTicks >= WARNINGS[warningsSent].tick) {
                broadcastMessage(WARNINGS[warningsSent].translationKey);
                warningsSent++;
                markDirty();
            }

            // Final 10 seconds countdown
            int remaining = COLLAPSE_DURATION - deathTicks;
            if (remaining > 0 && remaining <= 10 * 20 && remaining % 20 == 0) {
                broadcastMessage("message.vampirism.velmorra.collapse.countdown", String.valueOf(remaining / 20));
            }

            // If all players have already left Velmorra after defeating Dracula, finish collapse immediately so the
            // next visit finds a restored arena with a dormant Dracula.
            if (deathTicks >= 100 && world.playerEntities.isEmpty()) {
                collapseAndEvict();
                return;
            }

            // Time's up - collapse and evict all players
            if (deathTicks >= COLLAPSE_DURATION) {
                collapseAndEvict();
            }
        } else if (state == State.FIGHTING) {
            if (world.getTotalWorldTime() % 20 == 0) {
                EntityDracula found = findFightDracula();
                if (found != null) {
                    missingDraculaTicks = 0;
                    if (!found.isEntityAlive()) {
                        onDraculaKilled(found);
                        return;
                    }
                    if (!world.playerEntities.isEmpty()) {
                        AxisAlignedBB arena = AxisAlignedBB.getBoundingBox(-45, 50, -45, 45, 110, 45);
                        if (!arena.isVecInside(
                            net.minecraft.util.Vec3.createVectorHelper(found.posX, found.posY, found.posZ))) {
                            double[] safe = findSafeArenaSpot(found);
                            found.setPositionAndUpdate(safe[0], safe[1], safe[2]);
                        }
                    }
                } else {
                    missingDraculaTicks += 20;
                    if (missingDraculaTicks >= FIGHT_MISSING_TIMEOUT) {
                        ModLogger.combat("Dracula missing during active fight; resetting Velmorra arena.");
                        resetArena();
                    }
                }
            }
        }
    }

    private EntityDracula findFightDracula() {
        if (world == null) return null;
        for (Object obj : world.loadedEntityList) {
            if (obj instanceof EntityDracula) {
                EntityDracula candidate = (EntityDracula) obj;
                if (draculaId == null || draculaId.equals(candidate.getPersistentID())) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private double[] findSafeArenaSpot(EntityDracula dracula) {
        int[] safe = Helper
            .findSafeSpotNear(world, (int) Math.floor(THRONE_X), THRONE_Y, (int) Math.floor(THRONE_Z), 3, 3);
        if (safe != null) {
            return new double[] { safe[0] + 0.5D, safe[1], safe[2] + 0.5D };
        }
        return new double[] { THRONE_X, THRONE_Y, THRONE_Z };
    }

    private void broadcastMessage(String translationKey, Object... args) {
        if (world == null) return;
        for (Object pObj : world.playerEntities) {
            if (pObj instanceof EntityPlayer) {
                ((EntityPlayer) pObj).addChatMessage(new ChatComponentTranslation(translationKey, args));
            }
        }
    }

    private void loadChunkRegion(World targetWorld, int minX, int maxX, int minZ, int maxZ) {
        if (!(targetWorld instanceof WorldServer)) return;
        WorldServer ws = (WorldServer) targetWorld;
        for (int cx = minX >> 4; cx <= maxX >> 4; cx++) {
            for (int cz = minZ >> 4; cz <= maxZ >> 4; cz++) {
                ws.theChunkProviderServer.loadChunk(cx, cz);
            }
        }
    }

    /**
     * Fully restores Velmorra to its pre-fight state: closes the return portal, empties all castle
     * chalices, removes leftover combat entities and respawns the dormant Dracula in front of the throne.
     */
    public void resetArena() {
        if (world == null || world.isRemote) return;
        loadChunkRegion(world, -12, 12, 10, 26);
        loadChunkRegion(world, -2, 2, PORTAL_Z - 3, PORTAL_Z + 3);
        loadChunkRegion(world, -2, 2, 18, 25);

        // Remove leftover combat entities
        List<Entity> loaded = new ArrayList<Entity>(world.loadedEntityList);
        for (Entity entity : loaded) {
            if (entity instanceof EntityDracula || entity instanceof EntityBloodBat
                || entity instanceof EntityDarkBloodProjectile) {
                entity.setDead();
                world.removeEntity(entity);
            }
        }

        // Clear return portal interior
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = 1; dy <= 4; dy++) {
                if (world.getBlock(PORTAL_X + dx, PORTAL_Y + dy, PORTAL_Z) == ModBlocks.velmorraPortal) {
                    world.setBlockToAir(PORTAL_X + dx, PORTAL_Y + dy, PORTAL_Z);
                }
            }
        }

        // Empty every chalice inside the castle and rebuild the tracked set
        Set<ChunkCoordinates> foundChalices = new HashSet<ChunkCoordinates>();
        for (int dx = -12; dx <= 12; dx++) {
            for (int dy = 0; dy <= 6; dy++) {
                for (int dz = 10; dz <= 26; dz++) {
                    int wx = dx;
                    int wy = 65 + dy;
                    int wz = dz;
                    if (world.getBlock(wx, wy, wz) == ModBlocks.chalice) {
                        foundChalices.add(new ChunkCoordinates(wx, wy, wz));
                        if (world.getBlockMetadata(wx, wy, wz) != 0) {
                            world.setBlockMetadataWithNotify(wx, wy, wz, 0, 3);
                        }
                    }
                }
            }
        }
        chalicePositions.clear();
        chalicePositions.addAll(foundChalices);

        // Restore the dormant Dracula in front of the throne
        EntityDracula dracula = new EntityDracula(world);
        dracula.setLocationAndAngles(THRONE_X, THRONE_Y, THRONE_Z, 180.0F, 0.0F);
        dracula.onSpawnWithEgg(null);
        dracula.setDormant(true);
        world.spawnEntityInWorld(dracula);

        state = State.NONE;
        deathTicks = 0;
        warningsSent = 0;
        missingDraculaTicks = 0;
        rumbleCooldown = 0;
        draculaId = null;
        markDirty();
        ModLogger.info("Velmorra arena reset: portal closed, chalices emptied, dormant Dracula restored.");
    }

    private void collapseAndEvict() {
        ModLogger.info("Velmorra dimension collapsed. Evicting players to Overworld.");
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;

        WorldServer overworld = server.worldServerForDimension(0);
        if (overworld == null) return;

        List<EntityPlayerMP> players = new ArrayList<EntityPlayerMP>();
        for (Object pObj : world.playerEntities) {
            if (pObj instanceof EntityPlayerMP) {
                players.add((EntityPlayerMP) pObj);
            }
        }

        for (EntityPlayerMP player : players) {
            int returnDim = player.getEntityData()
                .hasKey("VelmorraReturnDim")
                    ? player.getEntityData()
                        .getInteger("VelmorraReturnDim")
                    : 0;
            WorldServer targetWorld = server.worldServerForDimension(returnDim);
            if (targetWorld == null) {
                returnDim = 0;
                targetWorld = overworld;
            }
            if (targetWorld == null) continue;
            double tx, ty, tz;
            boolean found = false;
            tx = ty = tz = 0.0D;
            if (player.getEntityData()
                .hasKey("VelmorraReturnX")) {
                int rx = player.getEntityData()
                    .getInteger("VelmorraReturnX");
                int ry = player.getEntityData()
                    .getInteger("VelmorraReturnY");
                int rz = player.getEntityData()
                    .getInteger("VelmorraReturnZ");
                int[] safe = Helper.findSafeSpotNear(targetWorld, rx, ry, rz, 4, 4);
                if (safe != null) {
                    tx = safe[0] + 0.5D;
                    ty = safe[1];
                    tz = safe[2] + 0.5D;
                    found = true;
                }
            }
            if (!found) {
                int sx = targetWorld.getSpawnPoint().posX;
                int sz = targetWorld.getSpawnPoint().posZ;
                int sy = targetWorld.getTopSolidOrLiquidBlock(sx, sz);
                tx = sx + 0.5D;
                ty = sy;
                tz = sz + 0.5D;
            }
            player.timeUntilPortal = 100;
            server.getConfigurationManager()
                .transferPlayerToDimension(player, returnDim, new TeleporterVelmorra(targetWorld, tx, ty, tz));
            player.timeUntilPortal = 100;
        }

        resetArena();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        String stateStr = nbt.getString("State");
        try {
            state = State.valueOf(stateStr);
        } catch (Exception e) {
            state = State.NONE;
        }
        deathTicks = nbt.getInteger("DeathTicks");
        warningsSent = nbt.getInteger("WarningsSent");
        missingDraculaTicks = nbt.getInteger("MissingDraculaTicks");

        if (nbt.hasKey("DraculaIdMost") && nbt.hasKey("DraculaIdLeast")) {
            draculaId = new UUID(nbt.getLong("DraculaIdMost"), nbt.getLong("DraculaIdLeast"));
        } else {
            draculaId = null;
        }

        chalicePositions.clear();
        NBTTagList list = nbt.getTagList("Chalices", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound cTag = list.getCompoundTagAt(i);
            ChunkCoordinates pos = new ChunkCoordinates(
                cTag.getInteger("X"),
                cTag.getInteger("Y"),
                cTag.getInteger("Z"));
            if (isCastleChalice(pos.posX, pos.posY, pos.posZ)) {
                chalicePositions.add(pos);
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        nbt.setString("State", state.name());
        nbt.setInteger("DeathTicks", deathTicks);
        nbt.setInteger("WarningsSent", warningsSent);
        nbt.setInteger("MissingDraculaTicks", missingDraculaTicks);

        if (draculaId != null) {
            nbt.setLong("DraculaIdMost", draculaId.getMostSignificantBits());
            nbt.setLong("DraculaIdLeast", draculaId.getLeastSignificantBits());
        }

        NBTTagList list = new NBTTagList();
        for (ChunkCoordinates pos : chalicePositions) {
            NBTTagCompound cTag = new NBTTagCompound();
            cTag.setInteger("X", pos.posX);
            cTag.setInteger("Y", pos.posY);
            cTag.setInteger("Z", pos.posZ);
            list.appendTag(cTag);
        }
        nbt.setTag("Chalices", list);
    }
}
