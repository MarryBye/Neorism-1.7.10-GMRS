package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client to server request to update the player's vampire appearance.
 * Values are validated, clamped, persisted and broadcast by the server.
 */
public class AppearanceUpdatePacket implements IMessage {

    private int fangType;
    private int eyeType;
    private boolean glowingEyes;
    private boolean wings;
    private int wingsType;

    public AppearanceUpdatePacket() {}

    public AppearanceUpdatePacket(int fangType, int eyeType, boolean glowingEyes, boolean wings, int wingsType) {
        this.fangType = fangType;
        this.eyeType = eyeType;
        this.glowingEyes = glowingEyes;
        this.wings = wings;
        this.wingsType = wingsType;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.fangType = buf.readInt();
        this.eyeType = buf.readInt();
        this.glowingEyes = buf.readBoolean();
        this.wings = buf.readBoolean();
        this.wingsType = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(fangType);
        buf.writeInt(eyeType);
        buf.writeBoolean(glowingEyes);
        buf.writeBoolean(wings);
        buf.writeInt(wingsType);
    }

    public static class Handler implements IMessageHandler<AppearanceUpdatePacket, IMessage> {

        @Override
        public IMessage onMessage(AppearanceUpdatePacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null) return null;
            if (!Helper.isVampire(player)) return null;
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            if (fph == null) return null;

            int fang = Math.max(0, Math.min(6, message.fangType));
            int eye = Math.max(0, Math.min(18, message.eyeType));
            int wingStyle = Math.max(0, Math.min(2, message.wingsType));

            fph.setFangType(fang);
            fph.setEyeType(eye);
            fph.setGlowingEyes(message.glowingEyes);
            fph.setWings(message.wings);
            fph.setWingsType(wingStyle);

            if (!message.wings && !player.capabilities.isCreativeMode) {
                player.capabilities.allowFlying = false;
                player.capabilities.isFlying = false;
                player.sendPlayerAbilities();
            }
            fph.syncAppearance();
            ModLogger.debug(
                "Updated vampire appearance for %s (fangs: %d, eyes: %d, glowing: %s, wings: %s, style: %d)",
                player.getCommandSenderName(),
                fang,
                eye,
                message.glowingEyes,
                message.wings,
                wingStyle);
            return null;
        }
    }
}
