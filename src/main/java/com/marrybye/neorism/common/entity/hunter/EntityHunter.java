package com.marrybye.neorism.common.entity.hunter;

import net.minecraft.entity.IEntityLivingData;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Basic vampire hunter patrol mob armed with stakes and hunter axes.
 */
public class EntityHunter extends EntityHunterBase {

    private static final int DATA_SKIN = 20;
    /** Canonical {@code IBasicHunter.TYPES = 126} skin distribution count. */
    public static final int SKIN_TYPES = 126;

    public EntityHunter(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(DATA_SKIN, (byte) this.rand.nextInt(SKIN_TYPES));
    }

    public int getSkinType() {
        return this.dataWatcher.getWatchableObjectByte(DATA_SKIN) & 0xFF;
    }

    public void setSkinType(int skin) {
        int clamped = (skin < 0 ? Math.abs(skin) : skin) % SKIN_TYPES;
        this.dataWatcher.updateObject(DATA_SKIN, (byte) clamped);
    }

    @Override
    protected void setupAI() {
        super.setupAI();
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAICrossbowAttack(this, 1.0D, 16.0F));
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        data = super.onSpawnWithEgg(data);
        this.setSkinType(this.rand.nextInt(SKIN_TYPES));

        // Canonical BasicHunterEntity.randomEquipments:
        // 0: Stake, 1: Hunter Axe, 2: Single Crossbow, 3: Stake
        switch (this.rand.nextInt(4)) {
            case 1:
                this.setCurrentItemOrArmor(0, new ItemStack(ModItems.hunterAxe, 1, 0));
                break;
            case 2:
                this.setCurrentItemOrArmor(0, new ItemStack(ModItems.crossbow, 1, 0));
                break;
            case 0:
            case 3:
            default:
                this.setCurrentItemOrArmor(0, new ItemStack(ModItems.stake));
                break;
        }
        this.equipmentDropChances[0] = 0.0F;

        // Canonical hat roll (nextInt(5): 0=Tall, 1=Broad -> ModItems.hunterHat)
        if (this.rand.nextInt(5) < 2) {
            this.setCurrentItemOrArmor(4, new ItemStack(ModItems.hunterHat));
            this.equipmentDropChances[4] = 0.0F;
        }

        ModLogger.spawn(
            "Spawned Hunter patrol %s (skin=%d) at (%.1f, %.1f, %.1f)",
            this.getCommandSenderName(),
            this.getSkinType(),
            this.posX,
            this.posY,
            this.posZ);
        return data;
    }

    @Override
    public boolean interact(net.minecraft.entity.player.EntityPlayer player) {
        if (this.isEntityAlive() && !player.isSneaking()) {
            ItemStack heldItem = player.getHeldItem();
            if (heldItem != null && heldItem.getItem() == ModItems.hunterMinionEquipment) {
                if (!this.worldObj.isRemote) {
                    com.marrybye.neorism.common.faction.FactionPlayerHandler fph = com.marrybye.neorism.common.faction.FactionPlayerHandler
                        .get(player);
                    if (fph == null || !fph.isHunter() || fph.getLordLevel() < 1) {
                        player.addChatMessage(
                            new net.minecraft.util.ChatComponentTranslation(
                                "dialogue.vampirism.hunter_minion.require_lord"));
                        return true;
                    }
                    com.marrybye.neorism.common.entity.minion.MinionWorldData wd = com.marrybye.neorism.common.entity.minion.MinionWorldData
                        .get(this.worldObj);
                    if (wd != null) {
                        com.marrybye.neorism.common.entity.minion.PlayerMinionController controller = wd
                            .getOrCreateController(player.getUniqueID());
                        controller.setMaxMinions(fph.getMaxMinions());
                        if (!controller.hasFreeMinionSlot()) {
                            player.addChatMessage(
                                new net.minecraft.util.ChatComponentTranslation(
                                    "dialogue.vampirism.hunter_minion.no_free_slot"));
                            return true;
                        }
                        com.marrybye.neorism.common.entity.minion.MinionData data = new com.marrybye.neorism.common.entity.minion.MinionData(
                            "Hunter Minion",
                            this.getSkinType());
                        int slot = controller.createNewMinionSlot(data);
                        if (slot < 0) {
                            return true;
                        }
                        com.marrybye.neorism.common.entity.minion.EntityHunterMinion minion = new com.marrybye.neorism.common.entity.minion.EntityHunterMinion(
                            this.worldObj);
                        minion.setLocationAndAngles(
                            this.posX,
                            this.posY,
                            this.posZ,
                            this.rotationYaw,
                            this.rotationPitch);
                        minion.bindMinion(player.getUniqueID(), slot, data);
                        if (!player.capabilities.isCreativeMode) {
                            heldItem.stackSize--;
                            if (heldItem.stackSize <= 0) {
                                player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
                            }
                        }
                        this.worldObj.spawnEntityInWorld(minion);
                        for (int i = 0; i < 15; i++) {
                            this.worldObj.spawnParticle(
                                "smoke",
                                this.posX + (this.rand.nextDouble() - 0.5D),
                                this.posY + 1.0D,
                                this.posZ + (this.rand.nextDouble() - 0.5D),
                                0.0D,
                                0.1D,
                                0.0D);
                        }
                        this.worldObj.playSoundAtEntity(minion, "random.pop", 1.0F, 1.0F);
                        player.addChatMessage(
                            new net.minecraft.util.ChatComponentTranslation(
                                "dialogue.vampirism.hunter.minion.start_serving1"));
                        this.setDead();
                    }
                }
                return true;
            }
        }
        return super.interact(player);
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        if (this.rand.nextInt(2) == 0) {
            this.dropItem(ModItems.stake, 1 + this.rand.nextInt(2));
        }

        if (this.rand.nextInt(3) == 0) {
            this.entityDropItem(new ItemStack(ModItems.quarrel, 2 + this.rand.nextInt(4)), 0.0F);
        }

        if (this.rand.nextInt(4) == 0) {
            this.dropItem(ModItems.hunterCoatHead, 1);
        }

        // Canonical hunter.json: a human heart and a vampire refinement are part of the hunter's loot.
        if (this.rand.nextFloat() < 0.33F + looting * 0.005F) {
            this.dropItem(ModItems.humanHeart, 1);
        }
        if (this.rand.nextFloat() < 0.05F + looting * 0.02F) {
            this.dropItem(randomRefinement(), 1);
        }
    }

    private net.minecraft.item.Item randomRefinement() {
        int pick = this.rand.nextInt(3);
        return pick == 0 ? ModItems.amulet : (pick == 1 ? ModItems.ring : ModItems.obiBelt);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        tag.setByte("SkinType", (byte) this.getSkinType());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("SkinType")) {
            this.setSkinType(tag.getByte("SkinType") & 0xFF);
        }
    }
}
