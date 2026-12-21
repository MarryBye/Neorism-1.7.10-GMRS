package com.marrybye.neorism.common.network.packets;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server-to-client village raid HUD synchronization: timer, progress, factions, and village name.
 */
public class SyncVillageRaidPacket implements IMessage {

    private int x;
    private int y;
    private int z;
    private int dimension;
    private boolean active;
    private int ticksRemaining;
    private int totalTicks;
    private float captureProgress;
    private int attackingFactionId;
    private int defendingFactionId;
    private String villageName;

    public SyncVillageRaidPacket() {}

    public SyncVillageRaidPacket(int x, int y, int z, int dimension, boolean active, int ticksRemaining, int totalTicks,
        float captureProgress, int attackingFactionId, int defendingFactionId, String villageName) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.dimension = dimension;
        this.active = active;
        this.ticksRemaining = ticksRemaining;
        this.totalTicks = totalTicks;
        this.captureProgress = captureProgress;
        this.attackingFactionId = attackingFactionId;
        this.defendingFactionId = defendingFactionId;
        this.villageName = villageName != null ? villageName : "";
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.x = buf.readInt();
        this.y = buf.readInt();
        this.z = buf.readInt();
        this.dimension = buf.readInt();
        this.active = buf.readBoolean();
        this.ticksRemaining = buf.readInt();
        this.totalTicks = buf.readInt();
        this.captureProgress = buf.readFloat();
        this.attackingFactionId = buf.readInt();
        this.defendingFactionId = buf.readInt();
        this.villageName = ByteBufUtils.readUTF8String(buf);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.x);
        buf.writeInt(this.y);
        buf.writeInt(this.z);
        buf.writeInt(this.dimension);
        buf.writeBoolean(this.active);
        buf.writeInt(this.ticksRemaining);
        buf.writeInt(this.totalTicks);
        buf.writeFloat(this.captureProgress);
        buf.writeInt(this.attackingFactionId);
        buf.writeInt(this.defendingFactionId);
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

    public int getDimension() {
        return this.dimension;
    }

    public boolean isActive() {
        return this.active;
    }

    public int getTicksRemaining() {
        return this.ticksRemaining;
    }

    public int getTotalTicks() {
        return this.totalTicks;
    }

    public float getCaptureProgress() {
        return this.captureProgress;
    }

    public int getAttackingFactionId() {
        return this.attackingFactionId;
    }

    public int getDefendingFactionId() {
        return this.defendingFactionId;
    }

    public String getVillageName() {
        return this.villageName;
    }

    public static class Handler implements IMessageHandler<SyncVillageRaidPacket, IMessage> {

        @Override
        public IMessage onMessage(SyncVillageRaidPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
