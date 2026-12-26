package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server-to-client packet opening or refreshing the RetroMC Renewed Village Totem Upgrade screen.
 */
public class OpenTotemGuiPacket implements IMessage {

    private int x;
    private int y;
    private int z;
    private int controllingFactionId;
    private int villageLevel;
    private String villageName;

    public OpenTotemGuiPacket() {
        this.villageName = "";
    }

    public OpenTotemGuiPacket(int x, int y, int z, int controllingFactionId, int villageLevel, String villageName) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.controllingFactionId = controllingFactionId;
        this.villageLevel = villageLevel;
        this.villageName = villageName != null ? villageName : "";
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.x = buf.readInt();
        this.y = buf.readInt();
        this.z = buf.readInt();
        this.controllingFactionId = buf.readInt();
        this.villageLevel = buf.readInt();
        this.villageName = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.x);
        buf.writeInt(this.y);
        buf.writeInt(this.z);
        buf.writeInt(this.controllingFactionId);
        buf.writeInt(this.villageLevel);
        ByteBufUtils.writeUTF8String(buf, this.villageName != null ? this.villageName : "");
    }

    public int getX() {
        return this.x;
    }

    public int getY() {
        return this.y;
    }

    public int getZ() {
        return this.z;
    }

    public int getControllingFactionId() {
        return this.controllingFactionId;
    }

    public int getVillageLevel() {
        return this.villageLevel;
    }

    public String getVillageName() {
        return this.villageName;
    }

    public static class Handler implements IMessageHandler<OpenTotemGuiPacket, IMessage> {

        @Override
        public IMessage onMessage(OpenTotemGuiPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
