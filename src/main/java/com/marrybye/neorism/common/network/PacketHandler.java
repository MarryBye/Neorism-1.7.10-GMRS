package com.marrybye.neorism.common.network;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.network.packets.SyncFactionPacket;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;

/**
 * Network pipeline for Neorism client-server packet communication.
 */
public class PacketHandler {

    private static SimpleNetworkWrapper INSTANCE;
    private static int packetId = 0;

    public static void init() {
        INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel(Neorism.MODID);
        ModLogger.debug("Initialized network channel '%s'", Neorism.MODID);

        // Packet registrations
        registerMessage(SyncFactionPacket.Handler.class, SyncFactionPacket.class, Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncBloodPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncBloodPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncCreatureBloodPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncCreatureBloodPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.BiteRequestPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.BiteRequestPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ActionKeyPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ActionKeyPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncActionsPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncActionsPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.UnlockSkillPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.UnlockSkillPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncSkillsPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncSkillsPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SelectActionPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SelectActionPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ForgetSkillPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ForgetSkillPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ResetAllSkillsPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ResetAllSkillsPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ToggleActionPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ToggleActionPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SelectMinionTaskPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SelectMinionTaskPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.AppearanceUpdatePacket.Handler.class,
            com.marrybye.neorism.common.network.packets.AppearanceUpdatePacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.AppearancePacket.ClientHandler.class,
            com.marrybye.neorism.common.network.packets.AppearancePacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ToggleWingsPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ToggleWingsPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ToggleMinionTaskLockPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ToggleMinionTaskLockPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.EquipRefinementPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.EquipRefinementPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncRefinementsPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncRefinementsPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SelectAmmoPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SelectAmmoPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.OpenMinionGuiPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.OpenMinionGuiPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.UpgradeMinionStatPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.UpgradeMinionStatPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.ManageMinionPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.ManageMinionPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.RequestMinionListPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.RequestMinionListPacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncMinionListPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncMinionListPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.UpgradeVillagePacket.Handler.class,
            com.marrybye.neorism.common.network.packets.UpgradeVillagePacket.class,
            Side.SERVER);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncVelmorraCollapsePacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncVelmorraCollapsePacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.FeedingPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.FeedingPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.SyncDownedPacket.Handler.class,
            com.marrybye.neorism.common.network.packets.SyncDownedPacket.class,
            Side.CLIENT);
        registerMessage(
            com.marrybye.neorism.common.network.packets.DownedChoicePacket.Handler.class,
            com.marrybye.neorism.common.network.packets.DownedChoicePacket.class,
            Side.SERVER);
    }

    public static <REQ extends IMessage, REPLY extends IMessage> void registerMessage(
        Class<? extends IMessageHandler<REQ, REPLY>> handler, Class<REQ> message, Side side) {
        INSTANCE.registerMessage(handler, message, packetId++, side);
    }

    public static void sendTo(IMessage message, EntityPlayerMP player) {
        if (player != null && INSTANCE != null) {
            INSTANCE.sendTo(message, player);
        }
    }

    public static void sendToAll(IMessage message) {
        if (INSTANCE != null) {
            INSTANCE.sendToAll(message);
        }
    }

    public static void sendToAllAround(IMessage message, NetworkRegistry.TargetPoint point) {
        if (INSTANCE != null) {
            INSTANCE.sendToAllAround(message, point);
        }
    }

    public static void sendToDimension(IMessage message, int dimensionId) {
        if (INSTANCE != null) {
            INSTANCE.sendToDimension(message, dimensionId);
        }
    }

    public static void sendToServer(IMessage message) {
        if (INSTANCE != null) {
            INSTANCE.sendToServer(message);
        }
    }

    /**
     * Sends a packet to every player currently tracking the given entity, including the entity itself
     * when it is a player. Uses EntityTracker so the range follows the server view distance.
     */
    public static void sendToAllTrackingAndSelf(IMessage message, net.minecraft.entity.Entity entity) {
        if (INSTANCE == null || message == null || entity == null || entity.worldObj == null) return;
        if (!(entity.worldObj instanceof net.minecraft.world.WorldServer)) return;
        net.minecraft.world.WorldServer world = (net.minecraft.world.WorldServer) entity.worldObj;
        net.minecraft.network.Packet packet = INSTANCE.getPacketFrom(message);
        if (packet != null) {
            world.getEntityTracker()
                .func_151248_b(entity, packet);
            if (entity instanceof EntityPlayerMP) {
                sendTo(message, (EntityPlayerMP) entity);
            }
        }
    }
}
