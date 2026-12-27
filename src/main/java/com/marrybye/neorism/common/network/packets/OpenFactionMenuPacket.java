package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.network.ModGuiHandler;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** The player wants to see the faction menu. It has slots, so the server opens it. */
public class OpenFactionMenuPacket implements IMessage {

    @Override
    public void fromBytes(ByteBuf buf) {}

    @Override
    public void toBytes(ByteBuf buf) {}

    public static class Handler implements IMessageHandler<OpenFactionMenuPacket, IMessage> {

        @Override
        public IMessage onMessage(OpenFactionMenuPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player != null && player.isEntityAlive() && player.openContainer == player.inventoryContainer)
                player.openGui(Neorism.instance, ModGuiHandler.GUI_FACTION_MENU, player.worldObj, 0, 0, 0);
            return null;
        }
    }
}
