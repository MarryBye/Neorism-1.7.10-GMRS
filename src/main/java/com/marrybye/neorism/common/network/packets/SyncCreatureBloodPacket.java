package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server to client sync of a creature's blood level and poisonous blood state for the fang crosshair.
 */
public class SyncCreatureBloodPacket implements IMessage {

    private int entityId;
    private int blood;
    private int maxBlood;
    private boolean poisonous;

    public SyncCreatureBloodPacket() {}

    public SyncCreatureBloodPacket(int entityId, int blood, int maxBlood, boolean poisonous) {
        this.entityId = entityId;
        this.blood = blood;
        this.maxBlood = maxBlood;
        this.poisonous = poisonous;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.entityId = buf.readInt();
        this.blood = buf.readInt();
        this.maxBlood = buf.readInt();
        this.poisonous = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(entityId);
        buf.writeInt(blood);
        buf.writeInt(maxBlood);
        buf.writeBoolean(poisonous);
    }

    public int getEntityId() {
        return entityId;
    }

    public int getBlood() {
        return blood;
    }

    public int getMaxBlood() {
        return maxBlood;
    }

    public boolean isPoisonous() {
        return poisonous;
    }

    public static class Handler implements IMessageHandler<SyncCreatureBloodPacket, IMessage> {

        @Override
        public IMessage onMessage(SyncCreatureBloodPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
