package com.marrybye.neorism.common.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Garlic Finder item helping detect garlic sources.
 */
public class ItemGarlicFinder extends ItemNeorism {

    public ItemGarlicFinder() {
        super("garlic_finder");
        setMaxStackSize(1);
        setCreativeTab(ModCreativeTabs.tabVampirism);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) {
            int px = MathHelper.floor_double(player.posX);
            int py = MathHelper.floor_double(player.posY);
            int pz = MathHelper.floor_double(player.posZ);
            int radius = 16;
            int found = 0;

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dy = -4; dy <= 4; dy++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        net.minecraft.block.Block block = world.getBlock(px + dx, py + dy, pz + dz);
                        if (block != null && (block == ModBlocks.garlicDiffuser || block == ModBlocks.garlicDiffuserLong
                            || block == ModBlocks.garlicDiffuserStrong
                            || block == ModBlocks.garlic)) {
                            found++;
                        }
                    }
                }
            }

            if (found > 0) {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.garlic_detected", found));
                world.playSoundAtEntity(player, "random.orb", 0.5F, 1.2F);
            } else {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.no_garlic_detected"));
            }
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        String key = "tooltip.vampirism.garlic_finder";
        if (StatCollector.canTranslate(key)) {
            list.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(key));
        }
    }
}
