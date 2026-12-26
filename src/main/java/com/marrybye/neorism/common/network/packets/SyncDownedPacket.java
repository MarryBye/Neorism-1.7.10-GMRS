package com.marrybye.neorism.common.network.packets;

import net.minecraft.util.IChatComponent;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** The "down but not out" timer of a player, -1 when they are up again. */
public class SyncDownedPacket implements IMessage {

    public int entityId;
    public int timer;
    /** What would have killed them, or null. */
    public IChatComponent cause;

    public SyncDownedPacket() {}

    public SyncDownedPacket(int entityId, int timer, IChatComponent cause) {
        this.entityId = entityId;
        this.timer = timer;
        this.cause = cause;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        timer = buf.readInt();
        if (buf.readBoolean()) cause = IChatComponent.Serializer.func_150699_a(ByteBufUtils.readUTF8String(buf));
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeInt(timer);
        buf.writeBoolean(cause != null);
        if (cause != null) ByteBufUtils.writeUTF8String(buf, IChatComponent.Serializer.func_150696_a(cause));
    }

    public static class Handler implements IMessageHandler<SyncDownedPacket, IMessage> {

        @Override
        public IMessage onMessage(SyncDownedPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
