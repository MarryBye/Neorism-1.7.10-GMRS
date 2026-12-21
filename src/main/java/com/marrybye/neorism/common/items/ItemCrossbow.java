package com.marrybye.neorism.common.items;

import java.util.List;

import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumAction;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModCreativeTabs;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.projectile.EntityQuarrel;
import com.marrybye.neorism.common.faction.FactionRestriction;
import com.marrybye.neorism.common.faction.IFactionRestriction;
import com.marrybye.neorism.common.skills.SkillHandler;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Hunter Crossbow with all 6 canonical variants:
 * 0: Basic Crossbow
 * 1: Basic Double Crossbow
 * 2: Enhanced Crossbow
 * 3: Enhanced Double Crossbow
 * 4: Basic Tech Crossbow (Semi-Auto)
 * 5: Enhanced Tech Crossbow (Enhanced Semi-Auto)
 * Ported 1:1 from TeamLapen's ModItems.java and HunterCrossbowItem subclasses.
 */
public class ItemCrossbow extends ItemBow implements IFactionRestriction {

    public static final int TYPES = 6;
    private static final int[] DURABILITY = { 465, 465, 930, 930, 930, 1860 };
    private static final int[] DRAW_TICKS = { 20, 20, 15, 15, 40, 30 };
    private static final float[] VELOCITY = { 2.8F, 2.8F, 3.5F, 3.5F, 3.2F, 3.6F };

    public static final String[] NAMES = { "basic_crossbow", "basic_double_crossbow", "enhanced_crossbow",
        "enhanced_double_crossbow", "basic_tech_crossbow", "enhanced_tech_crossbow" };

    @SideOnly(Side.CLIENT)
    private IIcon[] icons;

    public ItemCrossbow() {
        super();
        setHasSubtypes(true);
        setMaxDamage(0);
        setFull3D();
        setUnlocalizedName("neorism.crossbow");
        setCreativeTab(ModCreativeTabs.tabHunter);
    }

    public int getTierMaxDamage(ItemStack stack) {
        int meta = Math.max(0, Math.min(stack != null ? stack.getItemDamage() : 0, TYPES - 1));
        return DURABILITY[meta];
    }

    @Override
    public int getMaxDamage(ItemStack stack) {
        return 0;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return DurabilityHelper.getWearDamage(stack) > 0;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return DurabilityHelper.getDurabilityForDisplay(stack, getTierMaxDamage(stack));
    }

    @Override
    public int getDisplayDamage(ItemStack stack) {
        return DurabilityHelper.getWearDamage(stack);
    }

    @Override
    public boolean isDamaged(ItemStack stack) {
        return DurabilityHelper.getWearDamage(stack) > 0;
    }

    @Override
    public boolean isItemTool(ItemStack stack) {
        return true;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.bow;
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 72000;
    }

    public static int getClipAmmo(ItemStack stack) {
        if (stack != null && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasKey("clipAmmo")) {
            return stack.getTagCompound()
                .getInteger("clipAmmo");
        }
        return 0;
    }

    public static void setClipAmmo(ItemStack stack, int ammo, boolean heavy) {
        if (stack == null) return;
        if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        stack.getTagCompound()
            .setInteger("clipAmmo", Math.max(0, ammo));
        stack.getTagCompound()
            .setBoolean("clipHeavy", heavy);
    }

    public static boolean isClipHeavy(ItemStack stack) {
        return stack != null && stack.hasTagCompound()
            && stack.getTagCompound()
                .getBoolean("clipHeavy");
    }

    public static boolean isTech(int meta) {
        return meta == 4 || meta == 5;
    }

    public static boolean isDouble(int meta) {
        return meta == 1 || meta == 3;
    }

    public static int getSelectedAmmoType(ItemStack stack) {
        if (stack != null && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasKey("selectedAmmoType")) {
            return stack.getTagCompound()
                .getInteger("selectedAmmoType");
        }
        return -1;
    }

    public static void setSelectedAmmoType(ItemStack stack, int ammoType) {
        if (stack == null) return;
        if (!stack.hasTagCompound()) stack.setTagCompound(new net.minecraft.nbt.NBTTagCompound());
        stack.getTagCompound()
            .setInteger("selectedAmmoType", Math.max(-1, Math.min(6, ammoType)));
    }

    private static void clearBrokenCrossbow(EntityPlayer player, ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) {
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
        }
    }

    private static int countAmmoOfType(EntityPlayer player, int type) {
        int total = 0;
        for (ItemStack item : player.inventory.mainInventory) {
            if (item == null) continue;
            if (item.getItem() == ModItems.quarrel && item.getItemDamage() == type) {
                total += item.stackSize;
            } else if (item.getItem() instanceof ItemQuarrelPouch) {
                total += ItemQuarrelPouch.getCount(item, type);
            }
        }
        return total;
    }

    private static int findAvailableAmmoType(EntityPlayer player, int selected) {
        if (selected >= 0) {
            return countAmmoOfType(player, selected) > 0 ? selected : -1;
        }
        for (int type = 0; type < ItemQuarrel.TYPES; type++) {
            if (countAmmoOfType(player, type) > 0) return type;
        }
        return -1;
    }

    private static void consumeAmmoOfType(EntityPlayer player, int type, int amount) {
        int remaining = amount;
        for (int i = 0; i < player.inventory.mainInventory.length && remaining > 0; i++) {
            ItemStack item = player.inventory.mainInventory[i];
            if (item != null && item.getItem() == ModItems.quarrel && item.getItemDamage() == type) {
                int take = Math.min(remaining, item.stackSize);
                item.stackSize -= take;
                remaining -= take;
                if (item.stackSize <= 0) {
                    player.inventory.setInventorySlotContents(i, null);
                }
            }
        }
        for (int i = 0; i < player.inventory.mainInventory.length && remaining > 0; i++) {
            ItemStack item = player.inventory.mainInventory[i];
            if (item != null && item.getItem() instanceof ItemQuarrelPouch) {
                int removed = ItemQuarrelPouch.removeAmmo(item, type, remaining);
                remaining -= removed;
            }
        }
    }

    private boolean reloadClipFromInventory(ItemStack crossbow, EntityPlayer player) {
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack != null && stack.getItem() instanceof ItemQuarrelClip) {
                int ammo = ItemQuarrelClip.getAmmoCount(stack);
                if (ammo > 0) {
                    boolean heavy = ItemQuarrelClip.isHeavy(stack);
                    setClipAmmo(crossbow, ammo, heavy);
                    ItemStack emptyClip = new ItemStack(stack.getItem(), 1, stack.getItemDamage());
                    ItemQuarrelClip.setAmmoCount(emptyClip, 0);
                    if (stack.stackSize > 1) {
                        stack.stackSize--;
                        if (!player.inventory.addItemStackToInventory(emptyClip)) {
                            player.dropPlayerItemWithRandomChoice(emptyClip, false);
                        }
                    } else {
                        player.inventory.setInventorySlotContents(i, emptyClip);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean hasLoadedClipInInventory(EntityPlayer player) {
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack != null && stack.getItem() instanceof ItemQuarrelClip
                && ItemQuarrelClip.getAmmoCount(stack) > 0) {
                return true;
            }
        }
        return false;
    }

    private static void configureBolt(EntityQuarrel bolt, EntityPlayer player) {
        bolt.canBePickedUp = player.capabilities.isCreativeMode ? 2 : 1;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!FactionRestriction.canUse(player, stack, true)) {
            return stack;
        }
        int meta = Math.max(0, Math.min(stack.getItemDamage(), TYPES - 1));

        // Tech Crossbow: Semi-automatic firing from loaded clip!
        if (isTech(meta)) {
            int clipAmmo = getClipAmmo(stack);
            if (clipAmmo > 0) {
                boolean isHeavy = isClipHeavy(stack);
                float vel = VELOCITY[meta];

                if (!world.isRemote) {
                    EntityQuarrel bolt = new EntityQuarrel(world, player, vel, isHeavy ? 1 : 0);
                    configureBolt(bolt, player);
                    world.spawnEntityInWorld(bolt);
                    ModLogger.combat(
                        "Player %s semi-auto fired Tech Crossbow (remaining clip: %d, heavy: %b)",
                        player.getCommandSenderName(),
                        clipAmmo - 1,
                        isHeavy);
                    world.playSoundAtEntity(player, "random.bow", 0.9F, 1.4F / (itemRand.nextFloat() * 0.2F + 0.9F));
                    player.swingItem();

                    if (!player.capabilities.isCreativeMode) {
                        setClipAmmo(stack, clipAmmo - 1, isHeavy);
                        DurabilityHelper.damageStack(stack, 1, player, getTierMaxDamage(stack));
                        clearBrokenCrossbow(player, stack);
                    }

                    // If clip emptied, try reloading next clip from inventory
                    if (stack.stackSize > 0 && clipAmmo - 1 <= 0 && !player.capabilities.isCreativeMode) {
                        reloadClipFromInventory(stack, player);
                    }
                    if (player.inventoryContainer != null) {
                        player.inventoryContainer.detectAndSendChanges();
                    }
                } else {
                    player.swingItem();
                }
                return stack;
            } else {
                // Clip reloading and inventory changes are server authoritative.
                if (!world.isRemote) {
                    if (reloadClipFromInventory(stack, player)) {
                        world.playSoundAtEntity(player, "tile.piston.in", 0.8F, 1.3F);
                        if (player.inventoryContainer != null) {
                            player.inventoryContainer.detectAndSendChanges();
                        }
                        return stack;
                    }
                } else if (hasLoadedClipInInventory(player)) {
                    return stack;
                }
            }
        }

        // Standard draw for other crossbows or Tech without clip
        if (player.capabilities.isCreativeMode || findAvailableAmmoType(player, getSelectedAmmoType(stack)) >= 0) {
            player.setItemInUse(stack, getMaxItemUseDuration(stack));
        }
        return stack;
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, EntityPlayer player, int timeLeft) {
        int useDuration = getMaxItemUseDuration(stack) - timeLeft;
        int meta = Math.max(0, Math.min(stack.getItemDamage(), TYPES - 1));
        int requiredDraw = DRAW_TICKS[meta];

        // Hunter skill: Crossbow Technique decreases draw time by 25%
        SkillHandler sh = SkillHandler.get(player);
        if (sh != null && sh.isSkillUnlocked("crossbow_technique")) {
            requiredDraw = Math.max(8, (int) (requiredDraw * 0.75F));
        }

        if (useDuration < requiredDraw && !player.capabilities.isCreativeMode) {
            return;
        }

        boolean creative = player.capabilities.isCreativeMode;
        int selected = getSelectedAmmoType(stack);
        int ammoType = findAvailableAmmoType(player, selected);
        if (creative && ammoType < 0) ammoType = 0;
        int available = creative ? 2 : (ammoType >= 0 ? countAmmoOfType(player, ammoType) : 0);
        int shots = isDouble(meta) ? Math.min(2, available) : Math.min(1, available);

        if (shots > 0) {
            boolean isHeavy = ammoType == 1;
            float vel = VELOCITY[meta];

            if (!world.isRemote) {
                if (shots >= 2) {
                    EntityQuarrel bolt1 = new EntityQuarrel(world, player, vel, ammoType);
                    EntityQuarrel bolt2 = new EntityQuarrel(world, player, vel, ammoType);
                    configureBolt(bolt1, player);
                    configureBolt(bolt2, player);
                    bolt2.motionX += (world.rand.nextDouble() - 0.5D) * 0.1D;
                    bolt2.motionZ += (world.rand.nextDouble() - 0.5D) * 0.1D;
                    world.spawnEntityInWorld(bolt1);
                    world.spawnEntityInWorld(bolt2);
                } else {
                    EntityQuarrel bolt = new EntityQuarrel(world, player, vel, ammoType);
                    configureBolt(bolt, player);
                    world.spawnEntityInWorld(bolt);
                }

                ModLogger.combat(
                    "Player %s fired Crossbow (type=%d, vel=%.1f, ammoType=%d, shots=%d)",
                    player.getCommandSenderName(),
                    meta,
                    vel,
                    ammoType,
                    shots);
            }

            world.playSoundAtEntity(player, "random.bow", 1.5F, 1.2F / (itemRand.nextFloat() * 0.2F + 0.9F));

            if (!creative) {
                consumeAmmoOfType(player, ammoType, shots);
            }

            if (!world.isRemote) {
                DurabilityHelper.damageStack(stack, 1, player, getTierMaxDamage(stack));
                clearBrokenCrossbow(player, stack);
                if (player.inventoryContainer != null) {
                    player.inventoryContainer.detectAndSendChanges();
                }
            }
        }
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        int meta = Math.max(0, Math.min(stack != null ? stack.getItemDamage() : 0, TYPES - 1));
        return "item.neorism." + NAMES[meta];
    }

    @Override
    public String getItemStackDisplayName(ItemStack stack) {
        int meta = Math.max(0, Math.min(stack != null ? stack.getItemDamage() : 0, TYPES - 1));
        String specificKey = "item.neorism." + NAMES[meta] + ".name";
        if (StatCollector.canTranslate(specificKey)) {
            return StatCollector.translateToLocal(specificKey)
                .trim();
        }
        String vampKey = "item.vampirism." + NAMES[meta] + ".name";
        if (StatCollector.canTranslate(vampKey)) {
            return StatCollector.translateToLocal(vampKey)
                .trim();
        }
        return super.getItemStackDisplayName(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerIcons(IIconRegister register) {
        icons = new IIcon[TYPES];
        icons[0] = register.registerIcon(Neorism.MODID + ":crossbow");
        icons[1] = register.registerIcon(Neorism.MODID + ":crossbow_double");
        icons[2] = register.registerIcon(Neorism.MODID + ":crossbow_enhanced");
        icons[3] = register.registerIcon(Neorism.MODID + ":crossbow_double_enhanced");
        icons[4] = register.registerIcon(Neorism.MODID + ":tech_crossbow");
        icons[5] = register.registerIcon(Neorism.MODID + ":tech_crossbow_enhanced");
        itemIcon = icons[0];
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconFromDamage(int meta) {
        int idx = Math.max(0, Math.min(meta, TYPES - 1));
        return icons != null ? icons[idx] : itemIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIconIndex(ItemStack stack) {
        return getIconFromDamage(stack != null ? stack.getItemDamage() : 0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int pass) {
        return getIconIndex(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(ItemStack stack, int renderPass, EntityPlayer player, ItemStack usingItem, int useRemaining) {
        return getIconIndex(stack);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        for (int i = 0; i < TYPES; i++) {
            list.add(new ItemStack(item, 1, i));
        }
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        int meta = Math.max(0, Math.min(stack.getItemDamage(), TYPES - 1));
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal("tooltip.neorism.crossbow.desc"));
        tooltip.add(
            EnumChatFormatting.DARK_GREEN
                + StatCollector.translateToLocalFormatted("tooltip.neorism.crossbow.velocity", VELOCITY[meta]));
        if (isTech(meta)) {
            int clipAmmo = getClipAmmo(stack);
            boolean heavy = isClipHeavy(stack);
            if (clipAmmo > 0) {
                String typeStr = heavy ? StatCollector.translateToLocal("item.neorism.quarrel.heavy.name")
                    : StatCollector.translateToLocal("item.neorism.quarrel.normal.name");
                tooltip.add(
                    EnumChatFormatting.GOLD + StatCollector.translateToLocal("tooltip.neorism.tech_crossbow.loaded")
                        + ": "
                        + EnumChatFormatting.YELLOW
                        + clipAmmo
                        + "/"
                        + ItemQuarrelClip.MAX_AMMO
                        + " ("
                        + typeStr
                        + ")");
            } else {
                tooltip.add(
                    EnumChatFormatting.RED + StatCollector.translateToLocal("tooltip.neorism.tech_crossbow.empty"));
            }
        }
        FactionRestriction.addTooltipIfExist(player, stack, tooltip);
    }

    @Override
    public IFaction getRequiredFaction(ItemStack stack) {
        return ModFactions.HUNTER;
    }

    @Override
    public int getMinLevel(ItemStack stack) {
        return 0;
    }

    @Override
    public String getRequiredSkill(ItemStack stack) {
        if (stack == null) return null;
        int meta = Math.max(0, Math.min(stack.getItemDamage(), TYPES - 1));
        switch (meta) {
            case 0:
                return "weapon_table";
            case 1:
                return "double_it";
            case 2:
                return "master_craftsmanship";
            case 3:
                return "double_it";
            case 4:
                return "master_craftsmanship";
            case 5:
                return "artisan_craftsmanship";
            default:
                return null;
        }
    }

    @Override
    public String getCustomMessageKey(ItemStack stack) {
        return null;
    }
}
