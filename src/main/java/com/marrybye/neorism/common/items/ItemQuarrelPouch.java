package com.marrybye.neorism.common.items;

import java.util.List;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.core.ModItems;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Quarrel Pouch that holds quarrel ammunition for crossbows, preserving each quarrel type.
 */
public class ItemQuarrelPouch extends ItemNeorism {

    public static final int MAX_QUARRELS = 128;
    public static final int TYPES = 7;

    @SideOnly(Side.CLIENT)
    private IIcon[] icons;

    public ItemQuarrelPouch() {
        super("quarrel_pouch");
        setMaxStackSize(1);
        setCreativeTab(ModCreativeTabs.tabHunter);
    }

    private static NBTTagCompound getCountTag(ItemStack stack, boolean create) {
        if (stack == null) return null;
        if (!stack.hasTagCompound()) {
            if (!create) return null;
            stack.setTagCompound(new NBTTagCompound());
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (!tag.hasKey("ammoCounts")) {
            if (!create) return null;
            tag.setTag("ammoCounts", new NBTTagCompound());
        }
        return tag.getCompoundTag("ammoCounts");
    }

    public static int getCount(ItemStack stack, int meta) {
        if (stack == null || meta < 0 || meta >= TYPES) return 0;
        NBTTagCompound counts = getCountTag(stack, false);
        if (counts != null) {
            return counts.getInteger(String.valueOf(meta));
        }
        if (meta == 0 && stack.hasTagCompound()) {
            return stack.getTagCompound()
                .getInteger("ammoCount");
        }
        return 0;
    }

    public static void setCount(ItemStack stack, int meta, int count) {
        if (stack == null || meta < 0 || meta >= TYPES) return;
        if (!stack.hasTagCompound()) stack.setTagCompound(new NBTTagCompound());
        NBTTagCompound root = stack.getTagCompound();
        if (!root.hasKey("ammoCounts")) {
            NBTTagCompound legacyCounts = new NBTTagCompound();
            legacyCounts.setInteger("0", root.getInteger("ammoCount"));
            root.setTag("ammoCounts", legacyCounts);
        }
        NBTTagCompound counts = root.getCompoundTag("ammoCounts");
        int totalOthers = 0;
        for (int i = 0; i < TYPES; i++) {
            if (i != meta) totalOthers += counts.getInteger(String.valueOf(i));
        }
        int allowed = Math.max(0, Math.min(count, MAX_QUARRELS - totalOthers));
        counts.setInteger(String.valueOf(meta), allowed);
        root.setTag("ammoCounts", counts);
        root.removeTag("ammoCount");
    }

    public static int addAmmo(ItemStack stack, int meta, int amount) {
        if (stack == null || amount <= 0 || meta < 0 || meta >= TYPES) return 0;
        int space = MAX_QUARRELS - getAmmoCount(stack);
        int added = Math.min(amount, space);
        if (added > 0) setCount(stack, meta, getCount(stack, meta) + added);
        return added;
    }

    public static int removeAmmo(ItemStack stack, int meta, int amount) {
        if (stack == null || amount <= 0 || meta < 0 || meta >= TYPES) return 0;
        int have = getCount(stack, meta);
        int removed = Math.min(have, amount);
        if (removed > 0) setCount(stack, meta, have - removed);
        return removed;
    }

    public static int getAmmoCount(ItemStack stack) {
        int total = 0;
        for (int i = 0; i < TYPES; i++) {
            total += getCount(stack, i);
        }
        return Math.min(total, MAX_QUARRELS);
    }

    public static void setAmmoCount(ItemStack stack, int count) {
        if (stack == null) return;
        for (int i = 0; i < TYPES; i++) {
            setCount(stack, i, 0);
        }
        setCount(stack, 0, Math.max(0, Math.min(count, MAX_QUARRELS)));
    }

    public static int[] getQuarrelCounts(ItemStack stack) {
        int[] counts = new int[TYPES];
        for (int i = 0; i < TYPES; i++) {
            counts[i] = getCount(stack, i);
        }
        return counts;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        icons = new IIcon[4];
        for (int i = 0; i < 4; i++) {
            icons[i] = register.registerIcon(Neorism.MODID + ":quarrel_pouch_" + i);
        }
        itemIcon = icons[0];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconIndex(ItemStack stack) {
        int count = getAmmoCount(stack);
        if (count == 0) return icons[0];
        if (count < MAX_QUARRELS / 3) return icons[1];
        if (count < (MAX_QUARRELS * 2) / 3) return icons[2];
        return icons[3];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int pass) {
        return getIconIndex(stack);
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) {
            int current = getAmmoCount(stack);
            if (player.isSneaking()) {
                if (current > 0) {
                    for (int meta = 0; meta < TYPES; meta++) {
                        int toGive = getCount(stack, meta);
                        while (toGive > 0) {
                            int amount = Math.min(toGive, 64);
                            ItemStack quarrels = new ItemStack(ModItems.quarrel, amount, meta);
                            if (!player.inventory.addItemStackToInventory(quarrels)) {
                                player.dropPlayerItemWithRandomChoice(quarrels, false);
                            }
                            toGive -= amount;
                        }
                        setCount(stack, meta, 0);
                    }
                    world.playSoundAtEntity(player, "random.pop", 0.5F, 1.2F);
                }
            } else {
                int space = MAX_QUARRELS - current;
                if (space > 0) {
                    int collected = 0;
                    for (int i = 0; i < player.inventory.mainInventory.length && space > 0; i++) {
                        ItemStack item = player.inventory.mainInventory[i];
                        if (item != null && item.getItem() == ModItems.quarrel) {
                            int meta = item.getItemDamage();
                            if (meta < 0 || meta >= TYPES) meta = 0;
                            int take = Math.min(item.stackSize, space);
                            int added = addAmmo(stack, meta, take);
                            if (added > 0) {
                                item.stackSize -= added;
                                if (item.stackSize <= 0) {
                                    player.inventory.setInventorySlotContents(i, null);
                                }
                                space -= added;
                                collected += added;
                            }
                        }
                    }
                    if (collected > 0) {
                        world.playSoundAtEntity(player, "random.pop", 0.5F, 1.0F);
                    }
                }
            }
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        int count = getAmmoCount(stack);
        list.add(
            EnumChatFormatting.GRAY + StatCollector.translateToLocal(
                "tooltip.neorism.quarrel_pouch.ammo") + ": " + EnumChatFormatting.YELLOW + count + "/" + MAX_QUARRELS);
        for (int meta = 0; meta < TYPES; meta++) {
            int c = getCount(stack, meta);
            if (c > 0) {
                String name = new ItemStack(ModItems.quarrel, 1, meta).getDisplayName();
                list.add(EnumChatFormatting.DARK_AQUA + "  " + name + ": " + c);
            }
        }
        list.add(EnumChatFormatting.DARK_GRAY + StatCollector.translateToLocal("tooltip.neorism.quarrel_pouch.hint"));
    }
}
