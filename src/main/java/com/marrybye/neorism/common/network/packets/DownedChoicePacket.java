package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/** GIVE_UP and RESURRECT of the original ServerboundSimpleInputEvent. */
public class DownedChoicePacket implements IMessage {

    private boolean resurrect;

    public DownedChoicePacket() {}

    public DownedChoicePacket(boolean resurrect) {
        this.resurrect = resurrect;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        resurrect = buf.readBoolean();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(resurrect);
    }

    public static class Handler implements IMessageHandler<DownedChoicePacket, IMessage> {

        @Override
        public IMessage onMessage(DownedChoicePacket message, MessageContext ctx) {
            VampirePlayer vampire = VampirePlayer.get(ctx.getServerHandler().playerEntity);
            if (vampire == null) return null;
            if (message.resurrect) vampire.tryResurrect();
            else vampire.giveUp();
            return null;
        }
    }
}
