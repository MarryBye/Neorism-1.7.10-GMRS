package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** Tells clients that a player begins or stops to drink, so that the sound lasts exactly as long. */
public class FeedingPacket implements IMessage {

    public int entityId;
    public boolean feeding;

    public FeedingPacket() {}

    public FeedingPacket(int entityId, boolean feeding) {
        this.entityId = entityId;
        this.feeding = feeding;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        feeding = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeBoolean(feeding);
    }

    public static class Handler implements IMessageHandler<FeedingPacket, IMessage> {

        @Override
        public IMessage onMessage(FeedingPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
