package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server-to-client packet that temporarily highlights enemy raid entities (NPCs and players)
 * through walls when a player right-clicks an active village totem.
 */
public class HighlightRaidEntitiesPacket implements IMessage {

    private int[] entityIds;
    private int durationTicks;
    private int colorRgb;

    public HighlightRaidEntitiesPacket() {
        this.entityIds = new int[0];
    }

    public HighlightRaidEntitiesPacket(int[] entityIds, int durationTicks, int colorRgb) {
        this.entityIds = entityIds != null ? entityIds : new int[0];
        this.durationTicks = durationTicks;
        this.colorRgb = colorRgb;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.durationTicks = buf.readInt();
        this.colorRgb = buf.readInt();
        int count = Math.max(0, Math.min(256, buf.readInt()));
        this.entityIds = new int[count];
        for (int i = 0; i < count; i++) {
            this.entityIds[i] = buf.readInt();
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.durationTicks);
        buf.writeInt(this.colorRgb);
        int count = Math.min(256, this.entityIds.length);
        buf.writeInt(count);
        for (int i = 0; i < count; i++) {
            buf.writeInt(this.entityIds[i]);
        }
    }

    public int[] getEntityIds() {
        return this.entityIds;
    }

    public int getDurationTicks() {
        return this.durationTicks;
    }

    public int getColorRgb() {
        return this.colorRgb;
    }

    public static class Handler implements IMessageHandler<HighlightRaidEntitiesPacket, IMessage> {

        @Override
        public IMessage onMessage(HighlightRaidEntitiesPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
