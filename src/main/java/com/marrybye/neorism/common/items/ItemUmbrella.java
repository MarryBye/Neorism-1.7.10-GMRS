package com.marrybye.neorism.common.items;

import java.util.List;
import java.util.UUID;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.marrybye.neorism.common.core.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Umbrella portable sunshade item.
 * When held in hand, shields vampires from daylight burn and sun damage.
 * Ported from TeamLapen's UmbrellaItem.java, but it can be dyed and does not slow down.
 */
public class ItemUmbrella extends ItemNeorism {

    /** Slowdowns of older versions, in the main and in the second hand. Players may still have them saved. */
    public static final UUID[] OLD_SPEED_UUIDS = { UUID.fromString("ce7b303b-d245-4293-9426-53843572adcf"),
        UUID.fromString("ce7b303b-d245-4293-9426-53843572add0") };

    /** By the damage value, which is that of the dye. The umbrella of the original is the black one. */
    private static final String[] COLORS = { "black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
        "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white" };
    public static final int COLOR_COUNT = COLORS.length;

    public ItemUmbrella() {
        super("umbrella");
        setHasSubtypes(true);
        setMaxDamage(0);
        setMaxStackSize(1);
        setFull3D();
        setCreativeTab(ModCreativeTabs.tabVampire);
    }

    /** @return the damage value of the dye */
    public static int getColor(ItemStack stack) {
        int color = stack.getItemDamage();
        return color > 0 && color < COLOR_COUNT ? color : 0;
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        int color = getColor(stack);
        return color == 0 ? super.getUnlocalizedName(stack) : "item.neorism." + COLORS[color] + "_umbrella";
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        for (int color = 0; color < COLOR_COUNT; color++) list.add(new ItemStack(item, 1, color));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tooltip.neorism.umbrella.desc"));
        tooltip
            .add(EnumChatFormatting.GOLD + StatCollector.translateToLocal("tooltip.neorism.umbrella.sun_protection"));
    }
}
