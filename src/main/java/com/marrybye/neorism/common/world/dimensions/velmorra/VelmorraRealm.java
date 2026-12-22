package com.marrybye.neorism.common.world.dimensions.velmorra;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;

import org.apache.commons.io.FileUtils;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.SyncVelmorraCollapsePacket;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Life cycle of the Velmorra dimension, stored with the overworld because the dimension itself gets deleted.
 * Canonical port of the DEAD state of TeamLapen's DraculaFightData: ten minutes after Dracula's death everybody is
 * thrown out, all activated portals go out and the dimension is destroyed. The next visitor finds a new realm.
 */
public class VelmorraRealm extends WorldSavedData {

    public static final int COLLAPSE_DURATION = 10 * 60 * 20;

    private static final String DATA_NAME = "Neorism_VelmorraRealm";
    private static final int NOT_COLLAPSING = -1;
    private static final int MAX_DELETE_ATTEMPTS = 30;
    private static final int MAX_PORTAL_BLOCKS = 64;

    private static final int[] WARNING_TICKS = { 1, COLLAPSE_DURATION - 5 * 60 * 20, COLLAPSE_DURATION - 2 * 60 * 20,
        COLLAPSE_DURATION - 60 * 20, COLLAPSE_DURATION - 30 * 20 };
    private static final String[] WARNING_KEYS = { "message.vampirism.velmorra.crumblin",
        "message.vampirism.velmorra.collapse.5min", "message.vampirism.velmorra.collapse.2min",
        "message.vampirism.velmorra.crumblin2", "message.vampirism.velmorra.collapse.30s" };

    /** Activated portals as {dimension, x, y, z}. */
    private final List<int[]> portals = new ArrayList<int[]>();
    private int generation = 0;
    private int collapseTicks = NOT_COLLAPSING;
    private int warningsSent = 0;
    private boolean resetPending = false;

    private int rumbleCooldown = 0;
    private int resetTicks = 0;
    private int deleteAttempts = 0;

    public VelmorraRealm(String name) {
        super(name);
    }

    public static VelmorraRealm get() {
        World overworld = DimensionManager.getWorld(0);
        if (overworld == null || overworld.mapStorage == null) return null;
        VelmorraRealm data = (VelmorraRealm) overworld.mapStorage.loadData(VelmorraRealm.class, DATA_NAME);
        if (data == null) {
            data = new VelmorraRealm(DATA_NAME);
            overworld.mapStorage.setData(DATA_NAME, data);
        }
        return data;
    }

    /** Every recreated realm has its own terrain. */
    public static long getTerrainSeed(long worldSeed) {
        VelmorraRealm realm = get();
        return realm == null ? worldSeed : worldSeed + realm.generation * 0x9E3779B97F4A7C15L;
    }

    public int getGeneration() {
        return generation;
    }

    public boolean isCollapsing() {
        return collapseTicks != NOT_COLLAPSING;
    }

    public boolean isResetPending() {
        return resetPending;
    }

    public void registerPortal(World world, int x, int y, int z) {
        int dim = world.provider.dimensionId;
        for (int[] portal : portals) {
            // Blocks of one portal are at most three blocks apart
            if (portal[0] == dim && Math.abs(portal[1] - x) <= 3
                && Math.abs(portal[2] - y) <= 3
                && Math.abs(portal[3] - z) <= 3
                && world.getBlock(portal[1], portal[2], portal[3]) == ModBlocks.velmorraPortal) return;
        }
        portals.add(new int[] { dim, x, y, z });
        markDirty();
    }

    public void startCollapse() {
        if (isCollapsing() || resetPending) return;
        collapseTicks = 0;
        warningsSent = 0;
        rumbleCooldown = 0;
        markDirty();
    }

    /** Stops the countdown after the arena was restored by a command. */
    public void cancelCollapse() {
        if (!isCollapsing()) return;
        collapseTicks = NOT_COLLAPSING;
        markDirty();
        PacketHandler.sendToDimension(new SyncVelmorraCollapsePacket(-1.0F), Config.dimensionVelmorraId);
    }

    /** Called at the end of every server tick. The countdown goes on while nobody is in Velmorra. */
    public void tick() {
        if (resetPending) {
            tickReset();
            return;
        }
        if (isCollapsing()) tickCollapse();
        if (MinecraftServer.getServer()
            .getTickCounter() % 20 == 0) {
            for (EntityPlayerMP player : getPlayers()) {
                if (player.isEntityAlive() && VelmorraTravel.isFromOlderRealm(player, generation)) {
                    VelmorraTravel.leave(player);
                }
            }
        }
    }

    private void tickCollapse() {
        collapseTicks++;
        markDirty();
        if (collapseTicks >= COLLAPSE_DURATION) {
            destroy();
            return;
        }

        List<EntityPlayerMP> players = getPlayers();
        while (warningsSent < WARNING_TICKS.length && collapseTicks >= WARNING_TICKS[warningsSent]) {
            broadcast(players, WARNING_KEYS[warningsSent]);
            warningsSent++;
        }
        int remaining = COLLAPSE_DURATION - collapseTicks;
        if (remaining <= 10 * 20 && remaining % 20 == 0) {
            broadcast(players, "message.vampirism.velmorra.collapse.countdown", String.valueOf(remaining / 20));
        }
        // The regular sync covers players who enter during the collapse as well
        if (collapseTicks % 20 == 1) {
            SyncVelmorraCollapsePacket packet = new SyncVelmorraCollapsePacket(
                collapseTicks / (float) COLLAPSE_DURATION);
            for (EntityPlayerMP player : players) PacketHandler.sendTo(packet, player);
        }
        if (--rumbleCooldown <= 0) {
            float progress = collapseTicks / (float) COLLAPSE_DURATION;
            float eased = progress * progress;
            for (EntityPlayerMP player : players) {
                player.worldObj.playSoundAtEntity(
                    player,
                    ModSounds.VELMORRA_RUMBLE,
                    0.5F + 1.5F * eased,
                    0.5F + player.getRNG()
                        .nextFloat() * 0.3F);
            }
            rumbleCooldown = 300 - (int) (200 * eased) + DimensionManager.getWorld(0).rand.nextInt(100);
        }
    }

    /** Ends the current realm: throws everybody out, closes the portals and schedules the deletion of the dimension. */
    public void destroy() {
        if (resetPending) return;
        for (EntityPlayerMP player : getPlayers()) {
            if (player.isEntityAlive()) VelmorraTravel.leave(player);
        }
        closePortals();
        collapseTicks = NOT_COLLAPSING;
        generation++;
        resetPending = true;
        resetTicks = 0;
        deleteAttempts = 0;
        markDirty();
        ModLogger.info("Velmorra has collapsed; the dimension will be recreated.");
    }

    private void closePortals() {
        MinecraftServer server = MinecraftServer.getServer();
        for (int[] portal : portals) {
            if (portal[0] == Config.dimensionVelmorraId) continue;
            WorldServer world = server.worldServerForDimension(portal[0]);
            if (world == null || world.provider.dimensionId != portal[0]) continue;
            Deque<int[]> open = new ArrayDeque<int[]>();
            open.add(new int[] { portal[1], portal[2], portal[3] });
            int removed = 0;
            while (!open.isEmpty() && removed < MAX_PORTAL_BLOCKS) {
                int[] pos = open.poll();
                if (world.getBlock(pos[0], pos[1], pos[2]) != ModBlocks.velmorraPortal) continue;
                world.setBlockToAir(pos[0], pos[1], pos[2]);
                removed++;
                open.add(new int[] { pos[0] + 1, pos[1], pos[2] });
                open.add(new int[] { pos[0] - 1, pos[1], pos[2] });
                open.add(new int[] { pos[0], pos[1] + 1, pos[2] });
                open.add(new int[] { pos[0], pos[1] - 1, pos[2] });
                open.add(new int[] { pos[0], pos[1], pos[2] + 1 });
                open.add(new int[] { pos[0], pos[1], pos[2] - 1 });
            }
        }
        portals.clear();
    }

    private void tickReset() {
        if (resetTicks++ % 20 != 0) return;
        WorldServer world = DimensionManager.getWorld(Config.dimensionVelmorraId);
        if (world != null) {
            for (EntityPlayerMP player : getPlayers()) {
                if (player.isEntityAlive()) VelmorraTravel.leave(player);
            }
            if (world.playerEntities.isEmpty()) DimensionManager.unloadWorld(Config.dimensionVelmorraId);
            return;
        }
        File folder = new File(
            DimensionManager.getWorld(0)
                .getSaveHandler()
                .getWorldDirectory(),
            "DIM" + Config.dimensionVelmorraId);
        try {
            if (folder.isDirectory()) FileUtils.deleteDirectory(folder);
            ModLogger.info("Velmorra has been reset; the next visitor enters a new realm.");
        } catch (IOException e) {
            if (++deleteAttempts < MAX_DELETE_ATTEMPTS) return;
            ModLogger.warn("Could not delete the old Velmorra at %s: %s", folder, e);
        }
        resetPending = false;
        markDirty();
    }

    private static List<EntityPlayerMP> getPlayers() {
        List<EntityPlayerMP> players = new ArrayList<EntityPlayerMP>();
        WorldServer world = DimensionManager.getWorld(Config.dimensionVelmorraId);
        if (world == null) return players;
        for (Object player : world.playerEntities) {
            if (player instanceof EntityPlayerMP) players.add((EntityPlayerMP) player);
        }
        return players;
    }

    private static void broadcast(List<EntityPlayerMP> players, String key, Object... args) {
        for (EntityPlayerMP player : players) player.addChatMessage(new ChatComponentTranslation(key, args));
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        generation = nbt.getInteger("Generation");
        collapseTicks = nbt.hasKey("CollapseTicks") ? nbt.getInteger("CollapseTicks") : NOT_COLLAPSING;
        warningsSent = nbt.getInteger("WarningsSent");
        resetPending = nbt.getBoolean("ResetPending");
        portals.clear();
        NBTTagList list = nbt.getTagList("Portals", 11);
        for (int i = 0; i < list.tagCount(); i++) {
            int[] portal = list.func_150306_c(i);
            if (portal.length == 4) portals.add(portal);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound nbt) {
        nbt.setInteger("Generation", generation);
        nbt.setInteger("CollapseTicks", collapseTicks);
        nbt.setInteger("WarningsSent", warningsSent);
        nbt.setBoolean("ResetPending", resetPending);
        NBTTagList list = new NBTTagList();
        for (int[] portal : portals) list.appendTag(new net.minecraft.nbt.NBTTagIntArray(portal));
        nbt.setTag("Portals", list);
    }
}
