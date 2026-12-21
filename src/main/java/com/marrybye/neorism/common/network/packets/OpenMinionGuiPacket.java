package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.network.ModGuiHandler;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client request to open the server-validated minion container GUI.
 */
public class OpenMinionGuiPacket implements IMessage {

    private int entityId;

    public OpenMinionGuiPacket() {}

    public OpenMinionGuiPacket(int entityId) {
        this.entityId = entityId;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.entityId = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
    }

    public static class Handler implements IMessageHandler<OpenMinionGuiPacket, IMessage> {

        @Override
        public IMessage onMessage(OpenMinionGuiPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || player.worldObj == null) return null;
            Entity entity = player.worldObj.getEntityByID(message.entityId);
            if (entity instanceof EntityMinionBase) {
                EntityMinionBase minion = (EntityMinionBase) entity;
                if (minion.isLord(player) && player.getDistanceSqToEntity(minion) <= 64.0D) {
                    minion.syncDataToController();
                    player.openGui(Neorism.instance, ModGuiHandler.GUI_MINION, player.worldObj, message.entityId, 0, 0);
                }
            }
            return null;
        }
    }
}
