package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client request for the Lord minion management list.
 */
public class RequestMinionListPacket implements IMessage {

    public RequestMinionListPacket() {}

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<RequestMinionListPacket, IMessage> {

        @Override
        public IMessage onMessage(RequestMinionListPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player != null) {
                SyncMinionListPacket.sendList(player);
            }
            return null;
        }
    }
}
