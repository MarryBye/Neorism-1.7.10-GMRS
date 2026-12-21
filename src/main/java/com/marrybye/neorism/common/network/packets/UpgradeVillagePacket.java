package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;

import com.marrybye.neorism.common.tileentity.TileEntityTotem;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client-to-server packet requesting a defense level upgrade on a village totem.
 */
public class UpgradeVillagePacket implements IMessage {

    private int x;
    private int y;
    private int z;

    public UpgradeVillagePacket() {}

    public UpgradeVillagePacket(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.x = buf.readInt();
        this.y = buf.readInt();
        this.z = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.x);
        buf.writeInt(this.y);
        buf.writeInt(this.z);
    }

    public static class Handler implements IMessageHandler<UpgradeVillagePacket, IMessage> {

        @Override
        public IMessage onMessage(UpgradeVillagePacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || player.worldObj == null || !player.isEntityAlive()) return null;
            if (player.getDistanceSq(message.x + 0.5D, message.y + 0.5D, message.z + 0.5D) > 100.0D) return null;
            if (!player.worldObj.blockExists(message.x, message.y, message.z)) return null;
            TileEntity te = player.worldObj.getTileEntity(message.x, message.y, message.z);
            if (te instanceof TileEntityTotem) {
                ((TileEntityTotem) te).tryUpgradeVillage(player);
            }
            return null;
        }
    }
}
