package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.items.ItemCrossbow;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client to server request to select the active crossbow ammo type (-1 = any, 0..6 = specific quarrel meta).
 */
public class SelectAmmoPacket implements IMessage {

    private int ammoType;

    public SelectAmmoPacket() {}

    public SelectAmmoPacket(int ammoType) {
        this.ammoType = ammoType;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.ammoType = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(ammoType);
    }

    public static class Handler implements IMessageHandler<SelectAmmoPacket, IMessage> {

        @Override
        public IMessage onMessage(SelectAmmoPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null) return null;
            if (message.ammoType < -1 || message.ammoType >= 7) return null;
            ItemStack held = player.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemCrossbow)) return null;
            ItemCrossbow.setSelectedAmmoType(held, message.ammoType);
            if (player.inventoryContainer != null) {
                player.inventoryContainer.detectAndSendChanges();
            }
            return null;
        }
    }
}
