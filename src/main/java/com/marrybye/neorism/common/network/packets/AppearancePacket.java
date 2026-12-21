package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server to client synchronization of a player's vampire appearance.
 */
public class AppearancePacket implements IMessage {

    private int entityId;
    private int fangType;
    private int eyeType;
    private boolean glowingEyes;
    private boolean wings;
    private int wingsType;

    public AppearancePacket() {}

    public AppearancePacket(int entityId, int fangType, int eyeType, boolean glowingEyes, boolean wings,
        int wingsType) {
        this.entityId = entityId;
        this.fangType = fangType;
        this.eyeType = eyeType;
        this.glowingEyes = glowingEyes;
        this.wings = wings;
        this.wingsType = wingsType;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.entityId = buf.readInt();
        this.fangType = buf.readInt();
        this.eyeType = buf.readInt();
        this.glowingEyes = buf.readBoolean();
        this.wings = buf.readBoolean();
        this.wingsType = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeInt(fangType);
        buf.writeInt(eyeType);
        buf.writeBoolean(glowingEyes);
        buf.writeBoolean(wings);
        buf.writeInt(wingsType);
    }

    public int getEntityId() {
        return entityId;
    }

    public int getFangType() {
        return fangType;
    }

    public int getEyeType() {
        return eyeType;
    }

    public boolean isGlowingEyes() {
        return glowingEyes;
    }

    public boolean isWings() {
        return wings;
    }

    public int getWingsType() {
        return wingsType;
    }

    public static class ClientHandler implements IMessageHandler<AppearancePacket, IMessage> {

        @Override
        public IMessage onMessage(AppearancePacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
