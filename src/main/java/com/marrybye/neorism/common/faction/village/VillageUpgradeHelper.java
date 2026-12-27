package com.marrybye.neorism.common.faction.village;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.hunter.EntityAdvancedHunter;
import com.marrybye.neorism.common.entity.hunter.EntityHunter;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityAdvancedVampire;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

/**
 * Scaling tables, faction upgrade costs, and unit loadout helpers for the 8-level village defense
 * and raid difficulty system.
 */
public final class VillageUpgradeHelper {

    public static final int MIN_LEVEL = 1;
    public static final int MAX_LEVEL = 8;

    /**
     * Shares in percent of the levels among generated villages. Most of them are guarded well enough that a player
     * cannot take them in passing, and the strongest ones are rare.
     */
    private static final int[] GENERATED_LEVELS = { 5, 13, 26, 24, 15, 9, 5, 3 };

    /**
     * Health and damage multipliers per level that put both factions on par with neutral mercenaries of the same
     * level. Weapons, armour and unit types change with the level, so one factor per faction cannot do it: the values
     * were measured in mass 6 vs 6 fights and complete raids.
     */
    private static final float[] VAMPIRE_BALANCE = { 1.50F, 1.35F, 0.93F, 0.86F, 0.72F, 0.62F, 0.63F, 0.74F };
    private static final float[] HUNTER_BALANCE = { 0.80F, 0.92F, 0.86F, 0.84F, 0.90F, 1.05F, 1.12F, 1.20F };

    private VillageUpgradeHelper() {}

    public static int clampLevel(int level) {
        return MathHelper.clamp_int(level, MIN_LEVEL, MAX_LEVEL);
    }

    /** Level of the defenders of a newly generated village. */
    public static int getRandomVillageLevel(Random random) {
        int roll = random.nextInt(100);
        int level = MIN_LEVEL;
        for (int share : GENERATED_LEVELS) {
            roll -= share;
            if (roll < 0) {
                break;
            }
            level++;
        }
        return clampLevel(level);
    }

    /**
     * Derives an attacker raid level (1..8) from the initiating player's faction level and lord rank.
     */
    public static int getRaidLevelForPlayer(EntityPlayer player) {
        if (player == null) return MIN_LEVEL;
        int factionLv = Helper.getLevel(player);
        int lordLv = Helper.getLordLevel(player);
        int lv = (factionLv + 1) / 2 + (lordLv > 0 ? 1 : 0);
        return clampLevel(lv);
    }

    /** How long a village waits outside of raids after it lost a fighter or got a new one, before it sends the next. */
    public static final int GUARD_PAUSE_TICKS = 40 * 20;

    public static boolean isGuardPauseOver(long now, long lastChange) {
        // World time can be set back by commands.
        return now < lastChange || now - lastChange >= GUARD_PAUSE_TICKS;
    }

    /**
     * Wave spawn cooldown in ticks for a side at the given level (1..8).
     * Scales from 360 ticks (18.0s) at Lv.1 down to 205 ticks (10.3s) at Lv.8. Low levels are slowed down
     * less, because they send few fighters anyway.
     */
    public static int getWaveIntervalTicks(int level) {
        int lv = clampLevel(level);
        return Math.round((180 - (lv - 1) * 14) * (2.0F + (lv - 1) / 14.0F));
    }

    /**
     * Maximum concurrent alive NPCs for a side at the given level (1..8).
     */
    public static int getMaxAlive(int level, int configCap) {
        int lv = clampLevel(level);
        int scaled = reduced(5 + lv);
        if (configCap > 0) {
            return Math.min(scaled, configCap);
        }
        return scaled;
    }

    /**
     * Base squad size spawned per wave at the given level (1..8).
     */
    public static int getSquadSize(int level) {
        int lv = clampLevel(level);
        return reduced(2 + (lv - 1) / 2);
    }

    /**
     * Peacetime garrison size at the given level (1..8): 2 guards at Lv.1 up to 5 at Lv.8.
     */
    public static int getGarrisonSize(int level) {
        return reduced(4 + clampLevel(level) / 2);
    }

    /** Villages and raids have one and a half to two times fewer fighters than they were designed with. */
    private static int reduced(int fighters) {
        return Math.round(fighters / 1.75F);
    }

    /**
     * Kills that fill the capture bar. Never more than half of the defenders who can come during the raid, because
     * small
     * and rare squads could not bring the configured number at low levels.
     */
    public static int getKillsToFill(int defenderLevel, int configured, int raidTicks) {
        int waves = 1 + raidTicks / getWaveIntervalTicks(defenderLevel);
        int defenders = getGarrisonSize(defenderLevel) + waves * getSquadSize(defenderLevel);
        return Math.max(1, Math.min(configured, defenders / 2));
    }

    public static float getHpMultiplier(int level) {
        int lv = clampLevel(level);
        return 1.0F + (lv - 1) * 0.10F;
    }

    public static float getDamageMultiplier(int level) {
        int lv = clampLevel(level);
        return 1.0F + (lv - 1) * 0.08F;
    }

    /**
     * Chance (0..1) of spawning an advanced unit (Advanced Vampire / Advanced Hunter / Veteran Mercenary).
     */
    public static float getAdvancedChance(int level) {
        int lv = clampLevel(level);
        switch (lv) {
            case 1:
                return 0.0F;
            case 2:
                return 0.10F;
            case 3:
                return 0.25F;
            case 4:
                return 0.40F;
            case 5:
                return 0.55F;
            case 6:
                return 0.70F;
            case 7:
                return 0.85F;
            default:
                return 0.95F;
        }
    }

    /**
     * Chance (0..1) of spawning an elite champion unit (Vampire Baron for Vampires, Iron Golem for Neutrals).
     */
    public static float getChampionChance(int level) {
        int lv = clampLevel(level);
        if (lv == 6) return 0.10F;
        if (lv == 7) return 0.16F;
        if (lv >= 8) return 0.24F;
        return 0.0F;
    }

    /**
     * Applies level-based stat multipliers and faction-specific equipment upgrades to a raid/guard NPC.
     */
    public static void applyUnitScaling(EntityCreature entity, int factionId, int level) {
        if (entity == null || entity.worldObj == null || entity.worldObj.isRemote) return;
        int lv = clampLevel(level);
        float hpMult = getHpMultiplier(lv);
        float dmgMult = getDamageMultiplier(lv);

        // Set entity level BEFORE applying village-level stat multipliers so setEntityLevel does not wipe them.
        if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            if (entity instanceof EntityVampire) {
                int vLevel = MathHelper.clamp_int((lv - 1) / 2, 0, 2);
                ((EntityVampire) entity).setEntityLevel(vLevel);
            } else if (entity instanceof EntityVampireBaron) {
                int baronLevel = lv >= 8 ? 2 : (lv == 7 ? 2 : 1);
                ((EntityVampireBaron) entity).setEntityLevel(baronLevel);
            }
        }

        // Cap Baron level multipliers before applying faction balance so champions also feel the nerf.
        if (entity instanceof EntityVampireBaron) {
            // Barons keep their full strength in the wild, but a raid champion is weakened like the troops around it.
            hpMult = Math.min(hpMult, 1.0F) * (float) NpcBalance.HEALTH;
            dmgMult = Math.min(dmgMult, 1.0F) * NpcBalance.DAMAGE * NpcBalance.VILLAGE_DAMAGE;
        }

        if (factionId == TileEntityTotem.FACTION_HUNTER) {
            hpMult *= HUNTER_BALANCE[lv - 1];
            dmgMult *= HUNTER_BALANCE[lv - 1];
        } else if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            hpMult *= VAMPIRE_BALANCE[lv - 1];
            dmgMult *= VAMPIRE_BALANCE[lv - 1];
        }

        IAttributeInstance maxHp = entity.getEntityAttribute(SharedMonsterAttributes.maxHealth);
        if (maxHp != null) {
            maxHp.setBaseValue(maxHp.getBaseValue() * hpMult);
            entity.setHealth(entity.getMaxHealth());
        }
        IAttributeInstance dmg = entity.getEntityAttribute(SharedMonsterAttributes.attackDamage);
        if (dmg != null) {
            dmg.setBaseValue(dmg.getBaseValue() * dmgMult);
        }

        NpcBalance.markVillageTroop(entity);

        if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            if (entity instanceof EntityAdvancedVampire) {
                if (lv >= 2) entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.vampireBoots));
                if (lv >= 3) entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.vampireCloak, 1, 0));
                if (lv >= 4) entity.setCurrentItemOrArmor(2, new ItemStack(ModItems.vampireLegs));
                if (lv >= 5) entity.setCurrentItemOrArmor(
                    0,
                    new ItemStack(lv >= 7 ? ModItems.heartStriker : ModItems.heartSeeker, 1, 0));
                if (lv >= 6) entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.vampireHat));
                for (int slot = 0; slot < 5; slot++) entity.setEquipmentDropChance(slot, 0.0F);
            }
        } else if (factionId == TileEntityTotem.FACTION_HUNTER) {
            if (entity instanceof EntityHunter) {
                // Smooth Lv.1..8 melee Hunter vanguard progression up to full Hunter Coat T2 + Hunter Axe T2
                if (lv == 1) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.pitchfork));
                } else if (lv == 2) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.stake));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                } else if (lv == 3) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 0));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 0));
                } else if (lv == 4) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 0));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 0));
                    entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.hunterCoatFeet, 1, 0));
                } else if (lv == 5) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 1));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 0));
                    entity.setCurrentItemOrArmor(2, new ItemStack(ModItems.hunterCoatLegs, 1, 0));
                    entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.hunterCoatFeet, 1, 0));
                } else if (lv == 6) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 1));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 1));
                    entity.setCurrentItemOrArmor(2, new ItemStack(ModItems.hunterCoatLegs, 1, 0));
                    entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.hunterCoatFeet, 1, 0));
                } else if (lv == 7) {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 2));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 1));
                    entity.setCurrentItemOrArmor(2, new ItemStack(ModItems.hunterCoatLegs, 1, 1));
                    entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.hunterCoatFeet, 1, 1));
                } else {
                    entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 2));
                    entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                    entity.setCurrentItemOrArmor(3, new ItemStack(ModItems.hunterCoatChest, 1, 2));
                    entity.setCurrentItemOrArmor(2, new ItemStack(ModItems.hunterCoatLegs, 1, 2));
                    entity.setCurrentItemOrArmor(1, new ItemStack(ModItems.hunterCoatFeet, 1, 2));
                }
                for (int slot = 0; slot < 5; slot++) entity.setEquipmentDropChance(slot, 0.0F);
            } else if (entity instanceof EntityAdvancedHunter) {
                // Smooth Lv.1..8 ranged Hunter marksman progression with full armor set scaling gradually
                int weaponTier = lv >= 7 ? 2 : (lv >= 5 ? 1 : 0);
                entity.setCurrentItemOrArmor(0, new ItemStack(ModItems.crossbow, 1, weaponTier));
                entity.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
                entity.setCurrentItemOrArmor(
                    3,
                    new ItemStack(ModItems.hunterCoatChest, 1, lv >= 8 ? 2 : (lv >= 5 ? 1 : 0)));
                entity.setCurrentItemOrArmor(
                    2,
                    lv >= 4 ? new ItemStack(ModItems.hunterCoatLegs, 1, lv >= 7 ? 2 : (lv >= 6 ? 1 : 0)) : null);
                entity.setCurrentItemOrArmor(
                    1,
                    lv >= 3 ? new ItemStack(ModItems.hunterCoatFeet, 1, lv >= 8 ? 2 : (lv >= 6 ? 1 : 0)) : null);
                for (int slot = 0; slot < 5; slot++) entity.setEquipmentDropChance(slot, 0.0F);
            }
        } else if (factionId == TileEntityTotem.FACTION_NEUTRAL && entity instanceof EntityNeutralMercenary) {
            // Smooth piece-by-piece Lv.1..8 progression for Neutral Mercenaries
            EntityNeutralMercenary merc = (EntityNeutralMercenary) entity;
            if (lv == 2) {
                merc.setCurrentItemOrArmor(0, new ItemStack(merc.isVeteran() ? Items.iron_sword : Items.stone_sword));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.leather_boots));
            } else if (lv == 3) {
                merc.setCurrentItemOrArmor(0, new ItemStack(merc.isVeteran() ? Items.iron_sword : Items.stone_sword));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.leather_chestplate));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.leather_boots));
            } else if (lv == 4) {
                merc.setCurrentItemOrArmor(0, new ItemStack(Items.iron_sword));
                merc.setCurrentItemOrArmor(4, new ItemStack(Items.leather_helmet));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.leather_chestplate));
                merc.setCurrentItemOrArmor(2, new ItemStack(Items.leather_leggings));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.leather_boots));
            } else if (lv == 5) {
                merc.setCurrentItemOrArmor(0, new ItemStack(Items.iron_sword));
                merc.setCurrentItemOrArmor(4, new ItemStack(Items.leather_helmet));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.chainmail_chestplate));
                merc.setCurrentItemOrArmor(2, new ItemStack(Items.chainmail_leggings));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.iron_boots));
            } else if (lv == 6) {
                merc.setCurrentItemOrArmor(0, new ItemStack(Items.iron_sword));
                merc.setCurrentItemOrArmor(4, new ItemStack(Items.iron_helmet));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.chainmail_chestplate));
                merc.setCurrentItemOrArmor(2, new ItemStack(Items.chainmail_leggings));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.iron_boots));
            } else if (lv == 7) {
                merc.setCurrentItemOrArmor(0, new ItemStack(Items.iron_sword));
                merc.setCurrentItemOrArmor(4, new ItemStack(Items.iron_helmet));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.iron_chestplate));
                merc.setCurrentItemOrArmor(2, new ItemStack(Items.iron_leggings));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.iron_boots));
            } else if (lv >= 8) {
                merc.setCurrentItemOrArmor(0, new ItemStack(Items.diamond_sword));
                merc.setCurrentItemOrArmor(4, new ItemStack(Items.iron_helmet));
                merc.setCurrentItemOrArmor(3, new ItemStack(Items.diamond_chestplate));
                merc.setCurrentItemOrArmor(2, new ItemStack(Items.iron_leggings));
                merc.setCurrentItemOrArmor(1, new ItemStack(Items.iron_boots));
            }
            for (int slot = 0; slot < 5; slot++) merc.setEquipmentDropChance(slot, 0.0F);
        }
    }

    /**
     * Returns the faction resource items required to upgrade a village from {@code currentLevel} to
     * {@code currentLevel + 1}. Empty list if already at max level.
     */
    public static List<ItemStack> getUpgradeCost(int factionId, int currentLevel) {
        List<ItemStack> cost = new ArrayList<ItemStack>();
        if (currentLevel < MIN_LEVEL || currentLevel >= MAX_LEVEL) {
            return cost;
        }
        int next = currentLevel + 1;
        if (factionId == TileEntityTotem.FACTION_VAMPIRE) {
            switch (next) {
                case 2:
                    cost.add(new ItemStack(ModItems.vampireFang, 4));
                    cost.add(new ItemStack(ModItems.humanHeart, 2));
                    break;
                case 3:
                    cost.add(new ItemStack(ModItems.vampireFang, 8));
                    cost.add(new ItemStack(ModItems.humanHeart, 4));
                    cost.add(new ItemStack(Items.gold_ingot, 4));
                    break;
                case 4:
                    cost.add(new ItemStack(ModItems.humanHeart, 6));
                    cost.add(new ItemStack(ModItems.pureBlood, 1, 0));
                    cost.add(new ItemStack(Items.gold_ingot, 8));
                    break;
                case 5:
                    cost.add(new ItemStack(ModItems.humanHeart, 8));
                    cost.add(new ItemStack(ModItems.pureBlood, 1, 1));
                    cost.add(new ItemStack(Items.gold_ingot, 12));
                    break;
                case 6:
                    cost.add(new ItemStack(ModItems.humanHeart, 10));
                    cost.add(new ItemStack(ModItems.pureBlood, 1, 2));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.gold_block), 2));
                    break;
                case 7:
                    cost.add(new ItemStack(ModItems.humanHeart, 12));
                    cost.add(new ItemStack(ModItems.pureBlood, 1, 3));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.gold_block), 3));
                    break;
                default: // 8
                    cost.add(new ItemStack(ModItems.humanHeart, 16));
                    cost.add(new ItemStack(ModItems.pureBlood, 1, 4));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.gold_block), 4));
                    break;
            }
        } else if (factionId == TileEntityTotem.FACTION_HUNTER) {
            switch (next) {
                case 2:
                    cost.add(new ItemStack(ModItems.garlic, 8));
                    cost.add(new ItemStack(Items.iron_ingot, 8));
                    break;
                case 3:
                    cost.add(new ItemStack(ModItems.garlic, 12));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 3));
                    cost.add(new ItemStack(Items.iron_ingot, 12));
                    break;
                case 4:
                    cost.add(new ItemStack(ModItems.purifiedGarlic, 6));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 4));
                    cost.add(new ItemStack(Items.gold_ingot, 8));
                    break;
                case 5:
                    cost.add(new ItemStack(ModItems.purifiedGarlic, 8));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 6));
                    cost.add(new ItemStack(ModItems.hunterIntel, 1, 1));
                    break;
                case 6:
                    cost.add(new ItemStack(ModItems.purifiedGarlic, 10));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 8));
                    cost.add(new ItemStack(ModItems.hunterIntel, 1, 3));
                    cost.add(new ItemStack(Items.diamond, 2));
                    break;
                case 7:
                    cost.add(new ItemStack(ModItems.purifiedGarlic, 14));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 10));
                    cost.add(new ItemStack(ModItems.hunterIntel, 2, 5));
                    cost.add(new ItemStack(Items.diamond, 3));
                    break;
                default: // 8
                    cost.add(new ItemStack(ModItems.purifiedGarlic, 18));
                    cost.add(new ItemStack(ModItems.holyWaterBottle, 12));
                    cost.add(new ItemStack(ModItems.hunterIntel, 2, 7));
                    cost.add(new ItemStack(Items.diamond, 5));
                    break;
            }
        } else {
            // Neutral village economy
            switch (next) {
                case 2:
                    cost.add(new ItemStack(Items.emerald, 4));
                    cost.add(new ItemStack(Items.iron_ingot, 8));
                    break;
                case 3:
                    cost.add(new ItemStack(Items.emerald, 6));
                    cost.add(new ItemStack(Items.iron_ingot, 12));
                    break;
                case 4:
                    cost.add(new ItemStack(Items.emerald, 8));
                    cost.add(new ItemStack(Items.gold_ingot, 8));
                    break;
                case 5:
                    cost.add(new ItemStack(Items.emerald, 10));
                    cost.add(new ItemStack(Items.gold_ingot, 12));
                    cost.add(new ItemStack(Items.diamond, 2));
                    break;
                case 6:
                    cost.add(new ItemStack(Items.emerald, 12));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.iron_block), 3));
                    cost.add(new ItemStack(Items.diamond, 2));
                    break;
                case 7:
                    cost.add(new ItemStack(Items.emerald, 16));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.gold_block), 3));
                    cost.add(new ItemStack(Items.diamond, 3));
                    break;
                default: // 8
                    cost.add(new ItemStack(Items.emerald, 20));
                    cost.add(new ItemStack(Item.getItemFromBlock(Blocks.gold_block), 4));
                    cost.add(new ItemStack(Items.diamond, 5));
                    break;
            }
        }
        return cost;
    }

    public static int countMatchingItems(EntityPlayer player, ItemStack required) {
        if (player == null || required == null || required.getItem() == null) return 0;
        int total = 0;
        for (int i = 0; i < player.inventory.mainInventory.length; i++) {
            ItemStack slot = player.inventory.mainInventory[i];
            if (matchesCostItem(slot, required)) {
                total += slot.stackSize;
            }
        }
        return total;
    }

    public static boolean canAffordUpgrade(EntityPlayer player, int factionId, int currentLevel) {
        if (player == null || currentLevel < MIN_LEVEL || currentLevel >= MAX_LEVEL) return false;
        if (player.capabilities.isCreativeMode) return true;
        List<ItemStack> cost = getUpgradeCost(factionId, currentLevel);
        for (ItemStack req : cost) {
            if (countMatchingItems(player, req) < req.stackSize) {
                return false;
            }
        }
        return true;
    }

    public static boolean consumeUpgradeCost(EntityPlayer player, int factionId, int currentLevel) {
        if (!canAffordUpgrade(player, factionId, currentLevel)) return false;
        if (player.capabilities.isCreativeMode) return true;
        List<ItemStack> cost = getUpgradeCost(factionId, currentLevel);
        for (ItemStack req : cost) {
            int remaining = req.stackSize;
            for (int i = 0; i < player.inventory.mainInventory.length && remaining > 0; i++) {
                ItemStack slot = player.inventory.mainInventory[i];
                if (matchesCostItem(slot, req)) {
                    int take = Math.min(remaining, slot.stackSize);
                    slot.stackSize -= take;
                    remaining -= take;
                    if (slot.stackSize <= 0) {
                        player.inventory.mainInventory[i] = null;
                    }
                }
            }
        }
        if (player.inventoryContainer != null) {
            player.inventoryContainer.detectAndSendChanges();
        }
        return true;
    }

    private static boolean matchesCostItem(ItemStack slot, ItemStack required) {
        if (slot == null || required == null || slot.getItem() != required.getItem()) return false;
        // For Hunter Intel, require at least the target tier metadata; for Pure Blood, match exact purity.
        if (required.getItem() == ModItems.hunterIntel) {
            return slot.getItemDamage() >= required.getItemDamage();
        }
        return slot.getItemDamage() == required.getItemDamage();
    }
}
