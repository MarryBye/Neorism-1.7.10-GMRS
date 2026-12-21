package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.entity.minion.MinionData;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client request to spend one minion stat point.
 */
public class UpgradeMinionStatPacket implements IMessage {

    private int entityId;
    private String stat;

    public UpgradeMinionStatPacket() {}

    public UpgradeMinionStatPacket(int entityId, String stat) {
        this.entityId = entityId;
        this.stat = stat;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.entityId = buf.readInt();
        this.stat = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.entityId);
        ByteBufUtils.writeUTF8String(buf, this.stat != null ? this.stat : "");
    }

    public static class Handler implements IMessageHandler<UpgradeMinionStatPacket, IMessage> {

        @Override
        public IMessage onMessage(UpgradeMinionStatPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || player.worldObj == null) return null;
            Entity entity = player.worldObj.getEntityByID(message.entityId);
            if (!(entity instanceof EntityMinionBase)) return null;
            EntityMinionBase minion = (EntityMinionBase) entity;
            if (!minion.isLord(player) || player.getDistanceSqToEntity(minion) > 64.0D) return null;
            MinionData data = minion.getMinionData();
            if (data == null) return null;
            if (data.upgradeStat(message.stat)) {
                data.markDirty();
                com.marrybye.neorism.common.entity.minion.MinionWorldData wd = com.marrybye.neorism.common.entity.minion.MinionWorldData
                    .get(player.worldObj);
                if (wd != null) {
                    wd.markDirty();
                }
                minion.updateAttributesFromData();
                minion.syncTaskFromData();
                minion.getDataWatcher()
                    .updateObject(
                        EntityMinionBase.DW_EXTRA_SLOTS,
                        data.getInventory()
                            .getAvailableSize());
            }
            return null;
        }
    }
}
