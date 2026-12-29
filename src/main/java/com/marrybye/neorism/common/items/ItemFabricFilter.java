package com.marrybye.neorism.common.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Fabric Filter for blood sieves and blood grinders, which have no function here.
 * Ported 1:1 from TeamLapen's fabric_filter item.
 */
public class ItemFabricFilter extends ItemNeorism {

    public ItemFabricFilter() {
        super("fabric_filter");
        setMaxStackSize(1);
        setMaxDamage(4800);
    }

    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("unchecked")
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        com.marrybye.neorism.client.events.TooltipEventHandler
            .addWrappedTranslation(tooltip, "tooltip.neorism.fabric_filter", EnumChatFormatting.GRAY);
    }
}
