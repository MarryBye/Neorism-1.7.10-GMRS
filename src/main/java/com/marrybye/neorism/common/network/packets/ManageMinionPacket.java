package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;

import com.marrybye.neorism.common.entity.minion.EntityHunterMinion;
import com.marrybye.neorism.common.entity.minion.EntityMinionBase;
import com.marrybye.neorism.common.entity.minion.EntityVampireMinion;
import com.marrybye.neorism.common.entity.minion.MinionData;
import com.marrybye.neorism.common.entity.minion.MinionInventory;
import com.marrybye.neorism.common.entity.minion.MinionWorldData;
import com.marrybye.neorism.common.entity.minion.PlayerMinionController;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.util.Helper;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Lord minion management actions: summon, recall, or free a slot.
 */
public class ManageMinionPacket implements IMessage {

    public static final int ACTION_SUMMON = 0;
    public static final int ACTION_RECALL = 1;
    public static final int ACTION_FREE = 2;

    private int slot;
    private int action;

    public ManageMinionPacket() {}

    public ManageMinionPacket(int slot, int action) {
        this.slot = slot;
        this.action = action;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.slot = buf.readInt();
        this.action = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.slot);
        buf.writeInt(this.action);
    }

    private static EntityMinionBase findActive(EntityPlayerMP player, int slot) {
        return EntityMinionBase.findActiveMinion(player.getUniqueID(), slot);
    }

    public static class Handler implements IMessageHandler<ManageMinionPacket, IMessage> {

        @Override
        public IMessage onMessage(ManageMinionPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null || player.worldObj == null) return null;
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            if (fph == null || fph.getLordLevel() <= 0) return null;
            PlayerMinionController controller = fph.getMinionController();
            if (controller == null) return null;
            int slot = message.slot;
            if (slot < 0 || slot >= controller.getMaxMinions()) return null;
            EntityMinionBase active = findActive(player, slot);
            MinionData data = controller.getMinionData(slot);

            if (message.action == ACTION_SUMMON) {
                if (active != null || data == null) return null;
                if (data.getDeathCooldown() > 0) {
                    player.addChatMessage(
                        new ChatComponentTranslation("chat.neorism.minion_recovering", data.getDeathCooldown()));
                    return null;
                }
                if (data.getHealth() <= 0.0F) data.setHealth(data.getMaxHealth());
                EntityMinionBase minion;
                if (Helper.isVampire(player)) {
                    minion = new EntityVampireMinion(player.worldObj);
                } else if (Helper.isHunter(player)) {
                    minion = new EntityHunterMinion(player.worldObj);
                } else {
                    return null;
                }
                if (data.getEntityUUID() == null) {
                    data.setEntityUUID(java.util.UUID.randomUUID());
                }
                data.setDimension(player.dimension);
                double angle = player.worldObj.rand.nextDouble() * Math.PI * 2.0D;
                double x = player.posX + Math.cos(angle) * 2.0D;
                double z = player.posZ + Math.sin(angle) * 2.0D;
                minion.setLocationAndAngles(x, player.posY, z, player.rotationYaw, 0.0F);
                minion.setStableUniqueID(data.getEntityUUID());
                // Summoning a minion interrupts any passive background task such as resource collection.
                de.teamlapen.faction.api.world.entities.minion.IMinionTask.IMinionTaskDesc stayDesc = com.marrybye.neorism.common.entity.minion.tasks.ModMinionTasks.STAY
                    .activateTask(player, minion, data);
                if (stayDesc != null) {
                    data.setCurrentTaskDesc(stayDesc);
                }
                minion.bindMinion(player.getUniqueID(), slot, data);
                minion.syncTaskFromData();
                minion.setHealth(Math.max(1.0F, data.getHealth()));
                player.worldObj.spawnEntityInWorld(minion);
                MinionWorldData.get(player.worldObj)
                    .markDirty();
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.minion_summoned", slot + 1));
            } else if (message.action == ACTION_RECALL) {
                if (active == null) return null;
                active.recallMinion();
                MinionWorldData.get(player.worldObj)
                    .markDirty();
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.minion_recalled", slot + 1));
            } else if (message.action == ACTION_FREE) {
                if (data == null) return null;
                if (active != null) active.recallMinion();
                MinionInventory inv = data.getInventory();
                for (int i = 0; i < inv.getSizeInventory(); i++) {
                    ItemStack stack = inv.getStackInSlot(i);
                    if (stack != null) {
                        Helper.giveItemOrDrop(player, stack);
                        inv.setInventorySlotContents(i, null);
                    }
                }
                if (controller.removeMinion(slot)) {
                    EntityMinionBase.reindexSlotsAfterRemoval(player.getUniqueID(), slot);
                    MinionWorldData.get(player.worldObj)
                        .markDirty();
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.minion_slot_freed", slot + 1));
                }
            }
            SyncMinionListPacket.sendList(player);
            return null;
        }
    }
}
