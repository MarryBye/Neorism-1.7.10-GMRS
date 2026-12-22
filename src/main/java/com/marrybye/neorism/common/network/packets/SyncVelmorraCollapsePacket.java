package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Collapse progress of Velmorra from 0 to 1, or a negative value when the realm is stable.
 */
public class SyncVelmorraCollapsePacket implements IMessage {

    private float progress;

    public SyncVelmorraCollapsePacket() {}

    public SyncVelmorraCollapsePacket(float progress) {
        this.progress = progress;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.progress = buf.readFloat();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeFloat(this.progress);
    }

    public float getProgress() {
        return this.progress;
    }

    public static class Handler implements IMessageHandler<SyncVelmorraCollapsePacket, IMessage> {

        @Override
        public IMessage onMessage(SyncVelmorraCollapsePacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
