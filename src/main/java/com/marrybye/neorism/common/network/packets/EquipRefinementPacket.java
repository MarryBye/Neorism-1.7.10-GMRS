package com.marrybye.neorism.common.network.packets;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.items.ItemRefinement;
import com.marrybye.neorism.common.items.RefinementRegistry;
import com.marrybye.neorism.common.util.Helper;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Client to server request to equip or unequip one of the three refinement slots (0 amulet, 1 ring, 2 belt).
 */
public class EquipRefinementPacket implements IMessage {

    private int slotIndex;

    public EquipRefinementPacket() {}

    public EquipRefinementPacket(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.slotIndex = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(slotIndex);
    }

    public static class Handler implements IMessageHandler<EquipRefinementPacket, IMessage> {

        @Override
        public IMessage onMessage(EquipRefinementPacket message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player == null) return null;
            if (!Helper.isVampire(player) || message.slotIndex < 0 || message.slotIndex > 2) return null;
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            if (fph == null) return null;
            ItemRefinement.Type[] expected = { ItemRefinement.Type.AMULET, ItemRefinement.Type.RING,
                ItemRefinement.Type.OBI_BELT };
            int slot = message.slotIndex;
            ItemStack equipped = fph.getRefinement(slot);
            if (equipped != null) {
                if (player.inventory.addItemStackToInventory(equipped)) {
                    fph.setRefinement(slot, null);
                    player.inventoryContainer.detectAndSendChanges();
                }
            } else {
                for (int inv = 0; inv < player.inventory.mainInventory.length; inv++) {
                    ItemStack invStack = player.inventory.mainInventory[inv];
                    if (invStack != null && invStack.getItem() instanceof ItemRefinement) {
                        ItemRefinement refItem = (ItemRefinement) invStack.getItem();
                        if (refItem.getAccessoryType() == expected[slot]) {
                            RefinementRegistry.ensureRefinement(invStack);
                            fph.setRefinement(slot, invStack.copy());
                            player.inventory.setInventorySlotContents(inv, null);
                            player.inventoryContainer.detectAndSendChanges();
                            break;
                        }
                    }
                }
            }
            fph.onRefinementsChanged();
            return null;
        }
    }
}
