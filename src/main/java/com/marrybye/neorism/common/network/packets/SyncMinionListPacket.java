package com.marrybye.neorism.common.network.packets;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;

import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.entity.minion.MinionData;
import com.marrybye.neorism.common.entity.minion.PlayerMinionController;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.network.PacketHandler;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server to client snapshot of a Lord's persistent minion slots.
 */
public class SyncMinionListPacket implements IMessage {

    public static class Entry {

        public String name;
        public String task;
        public int level;
        public float health;
        public float maxHealth;
        public boolean hasData;
        public boolean active;
        public boolean locked;
        /** Seconds until a fallen minion can be summoned again. */
        public int recovery;
    }

    private int maxSlots;
    private final List<Entry> entries = new ArrayList<Entry>();

    public SyncMinionListPacket() {}

    public SyncMinionListPacket(int maxSlots, List<Entry> entries) {
        this.maxSlots = maxSlots;
        if (entries != null) this.entries.addAll(entries);
    }

    public int getMaxSlots() {
        return maxSlots;
    }

    public List<Entry> getEntries() {
        return entries;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.maxSlots = buf.readInt();
        int count = buf.readInt();
        entries.clear();
        for (int i = 0; i < count; i++) {
            Entry e = new Entry();
            e.name = ByteBufUtils.readUTF8String(buf);
            e.task = ByteBufUtils.readUTF8String(buf);
            e.level = buf.readInt();
            e.health = buf.readFloat();
            e.maxHealth = buf.readFloat();
            e.recovery = buf.readInt();
            e.hasData = buf.readBoolean();
            e.active = buf.readBoolean();
            e.locked = buf.readBoolean();
            entries.add(e);
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(maxSlots);
        buf.writeInt(entries.size());
        for (Entry e : entries) {
            ByteBufUtils.writeUTF8String(buf, e.name != null ? e.name : "");
            ByteBufUtils.writeUTF8String(buf, e.task != null ? e.task : "follow_lord");
            buf.writeInt(e.level);
            buf.writeFloat(e.health);
            buf.writeFloat(e.maxHealth);
            buf.writeInt(e.recovery);
            buf.writeBoolean(e.hasData);
            buf.writeBoolean(e.active);
            buf.writeBoolean(e.locked);
        }
    }

    public static void sendList(EntityPlayerMP player) {
        if (player == null) return;
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null || fph.getLordLevel() <= 0) {
            PacketHandler.sendTo(new SyncMinionListPacket(0, null), player);
            return;
        }
        PlayerMinionController controller = fph.getMinionController();
        int max = controller != null ? controller.getMaxMinions() : 0;
        List<Entry> list = new ArrayList<Entry>();
        UUID lordId = player.getUniqueID();
        for (int slot = 0; slot < max; slot++) {
            Entry e = new Entry();
            MinionData data = controller.getMinionData(slot);
            EntityMinionBase active = EntityMinionBase.findActiveMinion(lordId, slot);
            e.active = active != null;
            e.hasData = data != null;
            if (data != null) {
                e.name = data.getName();
                e.level = data.getLevel();
                e.locked = data.isTaskLocked();
                e.recovery = data.getDeathCooldown();
                e.maxHealth = data.getMaxHealth();
                e.health = active != null ? active.getHealth() : data.getHealth();
                if (data.getCurrentTaskDesc() != null && data.getCurrentTaskDesc()
                    .getTask() != null) {
                    e.task = data.getCurrentTaskDesc()
                        .getTask()
                        .getId();
                }
            } else if (active != null) {
                e.name = active.getCustomNameTag();
                e.level = active.getMinionLevel();
                e.locked = active.isTaskLocked();
                e.maxHealth = active.getMaxHealth();
                e.health = active.getHealth();
                e.task = active.getCurrentTaskId();
            } else {
                e.name = "";
                e.level = 1;
                e.task = "follow_lord";
            }
            list.add(e);
        }
        PacketHandler.sendTo(new SyncMinionListPacket(max, list), player);
    }

    public static class Handler implements IMessageHandler<SyncMinionListPacket, IMessage> {

        @Override
        public IMessage onMessage(final SyncMinionListPacket message, MessageContext ctx) {
            com.marrybye.neorism.Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
