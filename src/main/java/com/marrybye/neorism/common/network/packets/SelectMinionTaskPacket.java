package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.entity.minion.MinionData;
import com.marrybye.neorism.common.entity.minion.tasks.ModMinionTasks;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import de.teamlapen.faction.api.world.entities.minion.IMinionTask;
import io.netty.buffer.ByteBuf;

/**
 * Serverbound packet when Lord selects a new task for a minion.
 */
public class SelectMinionTaskPacket implements IMessage {

    private int entityId;
    private String taskId;

    public SelectMinionTaskPacket() {}

    public SelectMinionTaskPacket(int entityId, String taskId) {
        this.entityId = entityId;
        this.taskId = taskId;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        entityId = buf.readInt();
        taskId = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        ByteBufUtils.writeUTF8String(buf, taskId != null ? taskId : "");
    }

    public static class Handler implements IMessageHandler<SelectMinionTaskPacket, IMessage> {

        @Override
        public IMessage onMessage(SelectMinionTaskPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player != null && player.worldObj != null) {
                Entity entity = player.worldObj.getEntityByID(message.entityId);
                if (entity instanceof EntityMinionBase) {
                    EntityMinionBase minion = (EntityMinionBase) entity;
                    if (minion.isLord(player) && player.getDistanceSqToEntity(minion) <= 256.0D) {
                        IMinionTask task = ModMinionTasks.getTask(message.taskId);
                        if (task == null) return null;
                        MinionData data = minion.getMinionData();
                        if (data == null || data.isTaskLocked()) return null;
                        if (!task.isAvailable(com.marrybye.neorism.common.faction.FactionPlayerHandler.get(player))) {
                            return null;
                        }
                        if (task instanceof com.marrybye.neorism.common.entity.minion.tasks.CollectResourcesTask
                            && !((com.marrybye.neorism.common.entity.minion.tasks.CollectResourcesTask) task)
                                .getFaction()
                                .equals(minion.getFaction())) {
                            return null;
                        }
                        IMinionTask.IMinionTaskDesc desc = task.activateTask(player, minion, data);
                        if (desc != null) {
                            data.setCurrentTaskDesc(desc);
                            minion.syncTaskFromData();
                            com.marrybye.neorism.common.entity.minion.MinionWorldData.get(player.worldObj)
                                .markDirty();
                        }
                    }
                }
            }
            return null;
        }
    }
}
