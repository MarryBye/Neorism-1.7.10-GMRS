package com.marrybye.neorism.common.entity.hunter;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Faction Taskmaster NPC offering bounties and supplies in exchange for vampire spoils.
 */
public class EntityTaskmaster extends EntityHunterBase {

    public EntityTaskmaster(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        this.setCustomNameTag("Hunter Taskmaster");
        this.setAlwaysRenderNameTag(true);
    }

    @Override
    protected void setupAI() {
        this.tasks.addTask(1, new net.minecraft.entity.ai.EntityAISwimming(this));
        this.tasks.addTask(2, new net.minecraft.entity.ai.EntityAIOpenDoor(this, true));
        this.tasks.addTask(5, new net.minecraft.entity.ai.EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(8, new net.minecraft.entity.ai.EntityAIWander(this, 0.7D));
        this.tasks.addTask(9, new net.minecraft.entity.ai.EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(10, new net.minecraft.entity.ai.EntityAILookIdle(this));
        this.targetTasks.addTask(
            1,
            new com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction(
                this,
                com.marrybye.neorism.common.core.ModFactions.HUNTER));
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onSpawnWithEgg(net.minecraft.entity.IEntityLivingData data) {
        data = super.onSpawnWithEgg(data);
        this.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
        this.equipmentDropChances[4] = 0.0F;
        return data;
    }

    @Override
    public boolean interact(EntityPlayer player) {
        if (this.worldObj.isRemote) {
            return true;
        }

        if (tryCureSanguinare(player)) {
            return true;
        }

        if (Helper.isVampire(player)) {
            player.addChatMessage(
                com.marrybye.neorism.common.faction.FactionRestriction
                    .getFactionRestrictionMessage(com.marrybye.neorism.common.core.ModFactions.HUNTER));
            return true;
        }

        // Hunter Lord Advancement for Level 14 Hunters
        if (Helper.isHunter(player) && Helper.getLevel(player) >= 14) {
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            int lordLvl = fph != null ? fph.getLordLevel() : 0;

            if (lordLvl >= 1) {
                tryGrantMinionEquipment(player, fph);
            }

            if (lordLvl == 0) {
                if (countItem(player, Items.gold_ingot) >= 32 && countItem(player, ModItems.vampireFang) >= 16) {
                    consumeItem(player, Items.gold_ingot, 32);
                    consumeItem(player, ModItems.vampireFang, 16);
                    fph.setLordLevel(1);
                    Helper.giveItemOrDrop(player, new ItemStack(ModItems.hunterMinionEquipment, 1));
                    advanceHunterLord(player, 1);
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_lord_req_1"));
                }
                return true;
            } else if (lordLvl == 1) {
                if (countItem(player, Items.gold_ingot) >= 32 && countItem(player, ModItems.vampireFang) >= 24) {
                    consumeItem(player, Items.gold_ingot, 32);
                    consumeItem(player, ModItems.vampireFang, 24);
                    fph.setLordLevel(2);
                    Helper.giveItemOrDrop(player, new ItemStack(ModItems.hunterMinionUpgradeSimple, 1));
                    advanceHunterLord(player, 2);
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_lord_req_2"));
                }
                return true;
            } else if (lordLvl == 2) {
                if (countItem(player, Items.gold_ingot) >= 32 && countItem(player, ModItems.vampireFang) >= 32) {
                    consumeItem(player, Items.gold_ingot, 32);
                    consumeItem(player, ModItems.vampireFang, 32);
                    fph.setLordLevel(3);
                    Helper.giveItemOrDrop(player, new ItemStack(ModItems.hunterMinionUpgradeEnhanced, 1));
                    advanceHunterLord(player, 3);
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_lord_req_3"));
                }
                return true;
            } else if (lordLvl == 3) {
                if (countItem(player, Items.gold_ingot) >= 64 && countItem(player, ModItems.vampireFang) >= 48) {
                    consumeItem(player, Items.gold_ingot, 64);
                    consumeItem(player, ModItems.vampireFang, 48);
                    fph.setLordLevel(4);
                    advanceHunterLord(player, 4);
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_lord_req_4"));
                }
                return true;
            } else if (lordLvl == 4) {
                if (countItem(player, Items.gold_ingot) >= 64
                    && countItem(player, Item.getItemFromBlock(net.minecraft.init.Blocks.gold_block)) >= 16) {
                    consumeItem(player, Items.gold_ingot, 64);
                    consumeItem(player, Item.getItemFromBlock(net.minecraft.init.Blocks.gold_block), 16);
                    fph.setLordLevel(5);
                    Helper.giveItemOrDrop(player, new ItemStack(ModItems.hunterMinionUpgradeSpecial, 1));
                    advanceHunterLord(player, 5);
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_lord_req_5"));
                }
                return true;
            } else {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.lord_max_rank"));
                return true;
            }
        }

        // Bounty Turn-in: 12 Vampire Fangs -> 1 Emerald (no free Hunter Intel bypass)
        if (countItem(player, ModItems.vampireFang) >= 12) {
            consumeItem(player, ModItems.vampireFang, 12);
            Helper.giveItemOrDrop(player, new ItemStack(Items.emerald, 1));
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.taskmaster_bounty_reward"));
            this.worldObj.playSoundAtEntity(player, "random.orb", 1.0F, 1.0F);
            ModLogger.trade(
                "Player %s exchanged 12 Vampire Fangs for 1 Emerald with Taskmaster",
                player.getCommandSenderName());
            return true;
        } else {
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.taskmaster_need_fangs"));
        }

        return super.interact(player);
    }

    private void tryGrantMinionEquipment(EntityPlayer player, FactionPlayerHandler fph) {
        com.marrybye.neorism.common.entity.minion.MinionWorldData wd = com.marrybye.neorism.common.entity.minion.MinionWorldData
            .get(this.worldObj);
        if (wd == null) return;
        com.marrybye.neorism.common.entity.minion.PlayerMinionController controller = wd
            .getOrCreateController(player.getUniqueID());
        if (controller == null) return;
        controller.setMaxMinions(fph.getMaxMinions());
        if (!controller.hasFreeMinionSlot()) return;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == ModItems.hunterMinionEquipment) return;
        }
        Helper.giveItemOrDrop(player, new ItemStack(ModItems.hunterMinionEquipment, 1));
        player.addChatMessage(new ChatComponentTranslation("chat.neorism.minion_binding_received"));
    }

    private void advanceHunterLord(EntityPlayer player, int rank) {
        this.worldObj.playSoundAtEntity(player, "random.levelup", 1.0F, 1.0F);
        player.addChatMessage(new ChatComponentTranslation("chat.neorism.lord_advancement", rank));
        ModLogger.leveling(
            "Player %s promoted to Hunter Lord Rank %d by Hunter Taskmaster",
            player.getCommandSenderName(),
            rank);
    }

    private int countItem(EntityPlayer player, Item item) {
        int count = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == item) {
                count += stack.stackSize;
            }
        }
        return count;
    }

    private void consumeItem(EntityPlayer player, Item item, int amount) {
        int left = amount;
        for (int i = 0; i < player.inventory.mainInventory.length; ++i) {
            ItemStack stack = player.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == item) {
                if (stack.stackSize > left) {
                    stack.stackSize -= left;
                    return;
                } else {
                    left -= stack.stackSize;
                    player.inventory.mainInventory[i] = null;
                    if (left <= 0) return;
                }
            }
        }
    }

    @Override
    protected boolean canDespawn() {
        return false;
    }
}
