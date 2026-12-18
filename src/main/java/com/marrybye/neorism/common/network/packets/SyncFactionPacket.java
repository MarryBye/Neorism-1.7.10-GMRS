package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Network packet to synchronize player faction, level, lord rank, and disguise state to clients.
 */
public class SyncFactionPacket implements IMessage {

    private int entityId;
    private String factionId;
    private int level;
    private int lordLevel;
    private boolean disguised;
    private byte titleGender;

    public SyncFactionPacket() {}

    public SyncFactionPacket(int entityId, String factionId, int level, int lordLevel, boolean disguised) {
        this(entityId, factionId, level, lordLevel, disguised, (byte) 0);
    }

    public SyncFactionPacket(int entityId, String factionId, int level, int lordLevel, boolean disguised,
        byte titleGender) {
        this.entityId = entityId;
        this.factionId = factionId;
        this.level = level;
        this.lordLevel = lordLevel;
        this.disguised = disguised;
        this.titleGender = titleGender;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        factionId = ByteBufUtils.readUTF8String(buf);
        level = buf.readInt();
        lordLevel = buf.readInt();
        disguised = buf.readBoolean();
        if (buf.isReadable()) {
            titleGender = buf.readByte();
        } else {
            titleGender = 0;
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        ByteBufUtils.writeUTF8String(buf, factionId != null ? factionId : "neutral");
        buf.writeInt(level);
        buf.writeInt(lordLevel);
        buf.writeBoolean(disguised);
        buf.writeByte(titleGender);
    }

    public int getEntityId() {
        return entityId;
    }

    public String getFactionId() {
        return factionId;
    }

    public int getLevel() {
        return level;
    }

    public int getLordLevel() {
        return lordLevel;
    }

    public boolean isDisguised() {
        return disguised;
    }

    public byte getTitleGender() {
        return titleGender;
    }

    public static class Handler implements IMessageHandler<SyncFactionPacket, IMessage> {

        @Override
        public IMessage onMessage(SyncFactionPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
