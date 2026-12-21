package com.marrybye.neorism.common.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Blood Finder / Baron Dowsing Instrument.
 * Searches and tracks Vampire Barons across the Vampire Forest by level (0..4).
 */
public class ItemBloodFinder extends ItemNeorism {

    public ItemBloodFinder() {
        super("blood_finder", ModCreativeTabs.tabVampirism);
        setMaxStackSize(1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(net.minecraft.client.renderer.texture.IIconRegister register) {
        this.itemIcon = register.registerIcon(Neorism.MODID + ":garlic_finder");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int pass) {
        return 0xD62828;
    }

    public static int getTargetLevel(ItemStack stack) {
        if (stack.hasTagCompound() && stack.getTagCompound()
            .hasKey("targetLevel")) {
            return stack.getTagCompound()
                .getInteger("targetLevel");
        }
        return -1;
    }

    public static void setTargetLevel(ItemStack stack, int level) {
        if (!stack.hasTagCompound()) {
            stack.setTagCompound(new NBTTagCompound());
        }
        stack.getTagCompound()
            .setInteger("targetLevel", level);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) {
            return stack;
        }

        if (player.isSneaking()) {
            int current = getTargetLevel(stack);
            int next = (current + 2) % 6 - 1;
            setTargetLevel(stack, next);
            if (next < 0) {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.blood_finder.cycle_any"));
            } else {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.blood_finder.cycle_level", next + 1));
            }
            world.playSoundAtEntity(player, "random.click", 0.6F, 1.4F);
            return stack;
        }

        int targetLvl = getTargetLevel(stack);
        double searchRadius = 160.0D;
        AxisAlignedBB searchBox = AxisAlignedBB.getBoundingBox(
            player.posX - searchRadius,
            player.posY - 48.0D,
            player.posZ - searchRadius,
            player.posX + searchRadius,
            player.posY + 64.0D,
            player.posZ + searchRadius);

        @SuppressWarnings("unchecked")
        List<EntityVampireBaron> barons = world.getEntitiesWithinAABB(EntityVampireBaron.class, searchBox);
        EntityVampireBaron best = null;
        double bestDistSq = Double.MAX_VALUE;

        for (EntityVampireBaron baron : barons) {
            if (baron == null || !baron.isEntityAlive()) continue;
            if (targetLvl >= 0 && baron.getEntityLevel() != targetLvl) continue;

            double distSq = player.getDistanceSqToEntity(baron);
            if (distSq < bestDistSq) {
                bestDistSq = distSq;
                best = baron;
            }
        }

        if (best != null) {
            int dist = (int) Math.round(Math.sqrt(bestDistSq));
            int bLevel = best.getEntityLevel() + 1;
            double dx = best.posX - player.posX;
            double dz = best.posZ - player.posZ;
            String directionKey = getDirectionKey(dx, dz);

            player.addChatMessage(
                new ChatComponentTranslation(
                    "chat.neorism.blood_finder.found",
                    bLevel,
                    dist,
                    new ChatComponentTranslation(directionKey),
                    (int) best.posY));
            world.playSoundAtEntity(player, "random.orb", 1.0F, 0.7F);

            if (world instanceof WorldServer) {
                WorldServer ws = (WorldServer) world;
                for (double py = 1.0D; py <= 8.0D; py += 0.5D) {
                    ws.func_147487_a("reddust", best.posX, best.posY + py, best.posZ, 4, 0.2D, 0.2D, 0.2D, 0.0D);
                    ws.func_147487_a("flame", best.posX, best.posY + py, best.posZ, 2, 0.1D, 0.1D, 0.1D, 0.01D);
                }
            }
        } else {
            if (targetLvl < 0) {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.blood_finder.not_found_any"));
            } else {
                player.addChatMessage(
                    new ChatComponentTranslation("chat.neorism.blood_finder.not_found_level", targetLvl + 1));
            }
            world.playSoundAtEntity(player, "random.fizz", 0.4F, 1.2F);
        }

        return stack;
    }

    public static String getDirectionKey(double dx, double dz) {
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        if (angle < 0) angle += 360.0D;
        if (angle >= 337.5D || angle < 22.5D) return "direction.neorism.north";
        if (angle < 67.5D) return "direction.neorism.north_east";
        if (angle < 112.5D) return "direction.neorism.east";
        if (angle < 157.5D) return "direction.neorism.south_east";
        if (angle < 202.5D) return "direction.neorism.south";
        if (angle < 247.5D) return "direction.neorism.south_west";
        if (angle < 292.5D) return "direction.neorism.west";
        return "direction.neorism.north_west";
    }

    public static String getDirectionString(double dx, double dz) {
        return StatCollector.translateToLocal(getDirectionKey(dx, dz));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        int targetLvl = getTargetLevel(stack);
        if (targetLvl < 0) {
            list.add(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("tooltip.neorism.blood_finder.target")
                    + ": "
                    + EnumChatFormatting.GOLD
                    + StatCollector.translateToLocal("tooltip.neorism.blood_finder.target_any"));
        } else {
            list.add(
                EnumChatFormatting.GRAY + StatCollector.translateToLocal("tooltip.neorism.blood_finder.target")
                    + ": "
                    + EnumChatFormatting.GOLD
                    + StatCollector
                        .translateToLocalFormatted("tooltip.neorism.blood_finder.target_level", targetLvl + 1));
        }
        list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("tooltip.neorism.blood_finder.usage"));
        list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("tooltip.neorism.blood_finder.cycle"));
    }
}
