package com.marrybye.neorism.common.network.packets;

import net.minecraft.item.ItemStack;

import com.marrybye.neorism.Neorism;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server to client synchronization of the three refinement slots.
 */
public class SyncRefinementsPacket implements IMessage {

    private ItemStack[] stacks = new ItemStack[3];

    public SyncRefinementsPacket() {}

    public SyncRefinementsPacket(ItemStack[] stacks) {
        for (int i = 0; i < 3 && stacks != null && i < stacks.length; i++) {
            this.stacks[i] = stacks[i] != null ? stacks[i].copy() : null;
        }
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        for (int i = 0; i < 3; i++) {
            if (buf.readBoolean()) {
                this.stacks[i] = ItemStack.loadItemStackFromNBT(ByteBufUtils.readTag(buf));
            } else {
                this.stacks[i] = null;
            }
        }
    }

    @Override
    public void toBytes(ByteBuf buf) {
        for (int i = 0; i < 3; i++) {
            if (stacks[i] != null) {
                buf.writeBoolean(true);
                net.minecraft.nbt.NBTTagCompound tag = new net.minecraft.nbt.NBTTagCompound();
                stacks[i].writeToNBT(tag);
                ByteBufUtils.writeTag(buf, tag);
            } else {
                buf.writeBoolean(false);
            }
        }
    }

    public ItemStack[] getStacks() {
        return stacks;
    }

    public static class Handler implements IMessageHandler<SyncRefinementsPacket, IMessage> {

        @Override
        public IMessage onMessage(SyncRefinementsPacket message, MessageContext ctx) {
            Neorism.proxy.handleClientPacket(message, ctx);
            return null;
        }
    }
}
