package com.marrybye.neorism.common.entity.minion;

import java.util.UUID;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import com.marrybye.neorism.Neorism;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction;
import com.marrybye.neorism.common.entity.minion.ai.DefendLordGoal;
import com.marrybye.neorism.common.entity.minion.ai.FollowLordGoal;
import com.marrybye.neorism.common.entity.minion.tasks.DefendAreaTask;
import com.marrybye.neorism.common.entity.minion.tasks.ModMinionTasks;
import com.marrybye.neorism.common.entity.minion.tasks.StayTask;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.skills.SkillHandler;

import de.teamlapen.faction.api.factions.lord.ILordPlayer;
import de.teamlapen.faction.api.world.entities.minion.IMinionEntity;
import de.teamlapen.faction.api.world.entities.minion.IMinionInventory;
import de.teamlapen.faction.api.world.entities.minion.IMinionTask;

/**
 * Base minion entity acting as a living shell for MinionData.
 */
public abstract class EntityMinionBase extends EntityCreature implements IMinionEntity {

    public static final int DW_LORD_UUID = 20;
    public static final int DW_SLOT = 21;
    public static final int DW_SKIN = 22;
    public static final int DW_TASK_LOCKED = 23;
    public static final int DW_CURRENT_TASK = 24;
    public static final int DW_EXTRA_SLOTS = 25;
    public static final int DW_LEVEL = 26;
    public static final int DW_SKILL_POINTS = 27;

    protected MinionData minionData;

    public EntityMinionBase(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        for (int i = 0; i < this.equipmentDropChances.length; i++) {
            this.equipmentDropChances[i] = 0.0F;
        }
        this.getNavigator()
            .setAvoidsWater(true);
        this.getNavigator()
            .setBreakDoors(true);

        this.tasks.addTask(1, new EntityAISwimming(this));
        this.tasks.addTask(2, new EntityAIOpenDoor(this, true));
        this.tasks.addTask(3, new EntityAIAttackOnCollide(this, 1.2D, false));
        this.tasks.addTask(4, new FollowLordGoal(this, 1.25D));
        this.tasks.addTask(5, new EntityAIWander(this, 0.8D) {

            @Override
            public boolean shouldExecute() {
                return !isStaying() && super.shouldExecute();
            }

            @Override
            public boolean continueExecuting() {
                return !isStaying() && super.continueExecuting();
            }
        });
        this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));

        this.targetTasks.addTask(1, new DefendLordGoal(this));
        this.targetTasks.addTask(2, new EntityAIAttackFaction(this, getFaction(), true));
        this.targetTasks.addTask(3, new EntityAIHurtByTarget(this, true));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(DW_LORD_UUID, "");
        this.dataWatcher.addObject(DW_SLOT, 0);
        this.dataWatcher.addObject(DW_SKIN, 0);
        this.dataWatcher.addObject(DW_TASK_LOCKED, (byte) 0);
        this.dataWatcher.addObject(DW_CURRENT_TASK, "follow_lord");
        this.dataWatcher.addObject(DW_EXTRA_SLOTS, 9);
        this.dataWatcher.addObject(DW_LEVEL, 1);
        this.dataWatcher.addObject(DW_SKILL_POINTS, 0);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(20.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.28D);
        this.getAttributeMap()
            .registerAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(4.0D);
    }

    public void setStableUniqueID(UUID id) {
        if (id != null) {
            this.entityUniqueID = id;
        }
    }

    /**
     * Finds an active minion of the given Lord/slot in any loaded dimension.
     */
    public static EntityMinionBase findActiveMinion(UUID lordUUID, int slot) {
        if (lordUUID == null) return null;
        net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
        if (server != null) {
            for (net.minecraft.world.WorldServer ws : server.worldServers) {
                if (ws == null) continue;
                for (Object obj : ws.loadedEntityList) {
                    if (obj instanceof EntityMinionBase) {
                        EntityMinionBase minion = (EntityMinionBase) obj;
                        if (lordUUID.equals(minion.getLordUUID()) && minion.getMinionId() == slot
                            && minion.isEntityAlive()) {
                            return minion;
                        }
                    }
                }
            }
        }
        return null;
    }

    public static void reindexSlotsAfterRemoval(UUID lordUUID, int removedSlot) {
        if (lordUUID == null) return;
        net.minecraft.server.MinecraftServer server = net.minecraft.server.MinecraftServer.getServer();
        if (server == null) return;
        for (net.minecraft.world.WorldServer ws : server.worldServers) {
            if (ws == null) continue;
            for (Object obj : ws.loadedEntityList) {
                if (obj instanceof EntityMinionBase) {
                    EntityMinionBase other = (EntityMinionBase) obj;
                    if (lordUUID.equals(other.getLordUUID()) && other.getMinionId() > removedSlot) {
                        other.getDataWatcher()
                            .updateObject(DW_SLOT, other.getMinionId() - 1);
                    }
                }
            }
        }
    }

    public void bindMinion(UUID lordUUID, int slot, MinionData data) {
        this.minionData = data;
        this.dataWatcher.updateObject(DW_LORD_UUID, lordUUID != null ? lordUUID.toString() : "");
        this.dataWatcher.updateObject(DW_SLOT, slot);
        if (data != null) {
            this.dataWatcher.updateObject(DW_SKIN, data.getSkinType());
            this.dataWatcher.updateObject(DW_TASK_LOCKED, (byte) (data.isTaskLocked() ? 1 : 0));
            this.setCustomNameTag(data.getName());
            syncTaskFromData();
            this.updateAttributesFromData();
        }
    }

    public void syncTaskFromData() {
        MinionData data = getMinionData();
        if (data != null) {
            IMinionTask.IMinionTaskDesc desc = data.getCurrentTaskDesc();
            String taskId = desc != null && desc.getTask() != null ? desc.getTask()
                .getId() : "follow_lord";
            this.dataWatcher.updateObject(DW_CURRENT_TASK, taskId);
            this.dataWatcher.updateObject(
                DW_EXTRA_SLOTS,
                data.getInventory()
                    .getAvailableSize());
            this.dataWatcher.updateObject(DW_TASK_LOCKED, (byte) (data.isTaskLocked() ? 1 : 0));
            this.dataWatcher.updateObject(DW_LEVEL, data.getLevel());
            this.dataWatcher.updateObject(DW_SKILL_POINTS, data.getRemainingSkillPoints());
        }
    }

    public int getMinionLevel() {
        MinionData data = getMinionData();
        if (data != null) return data.getLevel();
        return Math.max(1, this.dataWatcher.getWatchableObjectInt(DW_LEVEL));
    }

    public int getRemainingSkillPoints() {
        MinionData data = getMinionData();
        if (data != null) return data.getRemainingSkillPoints();
        return Math.max(0, this.dataWatcher.getWatchableObjectInt(DW_SKILL_POINTS));
    }

    public boolean isStaying() {
        IMinionTask.IMinionTaskDesc desc = getCurrentTask();
        return desc != null && desc.getTask() != null
            && StayTask.ID.equals(
                desc.getTask()
                    .getId());
    }

    public String getCurrentTaskId() {
        String watcherTask = this.dataWatcher.getWatchableObjectString(DW_CURRENT_TASK);
        if (watcherTask != null && !watcherTask.isEmpty()) {
            return watcherTask;
        }
        return "follow_lord";
    }

    public int getAvailableStorageSlots() {
        if (!worldObj.isRemote && getMinionData() != null) {
            return getMinionData().getInventory()
                .getAvailableSize();
        }
        return Math.max(9, Math.min(15, this.dataWatcher.getWatchableObjectInt(DW_EXTRA_SLOTS)));
    }

    public void updateAttributesFromData() {
        if (minionData != null) {
            this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
                .setBaseValue(minionData.getMaxHealth());
            this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
                .setBaseValue(minionData.getMovementSpeedModifier());
            this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .setBaseValue(minionData.getAttackDamage());
            if (this.getHealth() > this.getMaxHealth()) {
                this.setHealth(this.getMaxHealth());
            }
            this.dataWatcher.updateObject(DW_LEVEL, minionData.getLevel());
            this.dataWatcher.updateObject(DW_SKILL_POINTS, minionData.getRemainingSkillPoints());
            applyEquipmentFromData();
        }
    }

    private void applyEquipmentFromData() {
        if (worldObj.isRemote) return;
        MinionData data = getMinionData();
        if (data == null) return;
        MinionInventory inv = data.getInventory();
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack existing = inv.getStackInSlot(i);
            if (existing != null && existing.stackSize <= 0) {
                inv.setInventorySlotContents(i, null);
            }
        }
        ItemStack mainhand = inv.getStackInSlot(MinionInventory.SLOT_MAINHAND);
        if (mainhand == null && this instanceof EntityHunterMinion) {
            EntityPlayer lord = getLordPlayerEntity();
            if (lord != null && SkillHandler.hasSkill(lord, "minion_tech_crossbows") && ModItems.crossbow != null) {
                mainhand = new ItemStack(ModItems.crossbow, 1, 0);
            }
        }
        this.setCurrentItemOrArmor(0, mainhand);
        this.setCurrentItemOrArmor(1, inv.getStackInSlot(MinionInventory.SLOT_FEET));
        this.setCurrentItemOrArmor(2, inv.getStackInSlot(MinionInventory.SLOT_LEGS));
        this.setCurrentItemOrArmor(3, inv.getStackInSlot(MinionInventory.SLOT_CHEST));
        this.setCurrentItemOrArmor(4, inv.getStackInSlot(MinionInventory.SLOT_HEAD));
    }

    public MinionData getMinionData() {
        if (minionData == null && !worldObj.isRemote) {
            UUID lordId = getLordUUID();
            if (lordId != null) {
                MinionWorldData wd = MinionWorldData.get(worldObj);
                if (wd != null) {
                    PlayerMinionController c = wd.getController(lordId);
                    if (c != null) {
                        this.minionData = c.getMinionData(getMinionId());
                    }
                }
            }
        }
        return minionData;
    }

    @Override
    public UUID getLordUUID() {
        String uuidStr = this.dataWatcher.getWatchableObjectString(DW_LORD_UUID);
        if (uuidStr != null && !uuidStr.isEmpty()) {
            try {
                return UUID.fromString(uuidStr);
            } catch (Exception ignored) {}
        }
        return null;
    }

    @Override
    public int getMinionId() {
        return this.dataWatcher.getWatchableObjectInt(DW_SLOT);
    }

    public int getSkinType() {
        return this.dataWatcher.getWatchableObjectInt(DW_SKIN);
    }

    @Override
    public boolean isTaskLocked() {
        return this.dataWatcher.getWatchableObjectByte(DW_TASK_LOCKED) == 1;
    }

    @Override
    public ILordPlayer getLord() {
        EntityPlayer p = getLordPlayerEntity();
        if (p != null) {
            return FactionPlayerHandler.get(p);
        }
        return null;
    }

    public EntityPlayer getLordPlayerEntity() {
        UUID id = getLordUUID();
        if (id != null) {
            return worldObj.func_152378_a(id);
        }
        return null;
    }

    public boolean isLord(EntityPlayer player) {
        if (player == null) return false;
        UUID id = getLordUUID();
        return id != null && id.equals(player.getUniqueID());
    }

    @Override
    public IMinionTask.IMinionTaskDesc getCurrentTask() {
        MinionData data = getMinionData();
        if (data != null) return data.getCurrentTaskDesc();
        IMinionTask task = ModMinionTasks.getTask(getCurrentTaskId());
        return task != null ? task.activateTask(null, null, null) : null;
    }

    @Override
    public IMinionInventory getInventory() {
        MinionData data = getMinionData();
        return data != null ? data.getInventory() : null;
    }

    @Override
    public EntityLivingBase asEntity() {
        return this;
    }

    @Override
    public void recallMinion() {
        if (!worldObj.isRemote) {
            syncDataToController();
            if (worldObj instanceof net.minecraft.world.WorldServer) {
                ((net.minecraft.world.WorldServer) worldObj)
                    .func_147487_a("smoke", posX, posY + 1.0D, posZ, 8, 0.3D, 0.3D, 0.3D, 0.02D);
            } else {
                for (int i = 0; i < 8; i++) {
                    worldObj.spawnParticle(
                        "smoke",
                        posX + (rand.nextDouble() - 0.5D) * 0.5D,
                        posY + 1.0D,
                        posZ + (rand.nextDouble() - 0.5D) * 0.5D,
                        0.0D,
                        0.1D,
                        0.0D);
                }
            }
            this.setDead();
        }
    }

    public void syncDataToController() {
        MinionData data = getMinionData();
        if (data != null) {
            data.setHealth(getHealth());
            data.setDimension(
                this.worldObj != null && this.worldObj.provider != null ? this.worldObj.provider.dimensionId
                    : data.getDimension());
            data.markDirty();
        }
    }

    @Override
    public boolean interact(EntityPlayer player) {
        if (isLord(player)) {
            if (!worldObj.isRemote) {
                ItemStack held = player.getHeldItem();
                if (held != null && held.getItem() instanceof com.marrybye.neorism.common.items.ItemMinionUpgrade) {
                    com.marrybye.neorism.common.items.ItemMinionUpgrade upgrade = (com.marrybye.neorism.common.items.ItemMinionUpgrade) held
                        .getItem();
                    if (upgrade.getFaction() == this.getFaction()) {
                        MinionData md = getMinionData();
                        if (md != null && md.getLevel() >= upgrade.getMinLevel()
                            && md.getLevel() <= upgrade.getMaxLevel()) {
                            if (!player.capabilities.isCreativeMode) {
                                held.stackSize--;
                                if (held.stackSize <= 0) {
                                    player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
                                }
                            }
                            md.setLevel(md.getLevel() + 1);
                            syncTaskFromData();
                            updateAttributesFromData();
                            this.setHealth(this.getMaxHealth());
                            worldObj.playSoundAtEntity(this, "random.levelup", 1.0F, 1.0F);
                            for (int i = 0; i < 12; i++) {
                                worldObj.spawnParticle(
                                    "heart",
                                    posX + (rand.nextDouble() - 0.5D) * 0.6D,
                                    posY + 1.2D + rand.nextDouble() * 0.5D,
                                    posZ + (rand.nextDouble() - 0.5D) * 0.6D,
                                    0.0D,
                                    0.1D,
                                    0.0D);
                            }
                            player.addChatMessage(
                                new net.minecraft.util.ChatComponentTranslation(
                                    "chat.neorism.minion_upgraded",
                                    md.getLevel()));
                            return true;
                        } else {
                            player.addChatMessage(
                                new net.minecraft.util.ChatComponentTranslation(
                                    "chat.neorism.minion_upgrade_invalid_level"));
                            return true;
                        }
                    }
                }
                syncDataToController();
                player.openGui(
                    Neorism.instance,
                    com.marrybye.neorism.common.network.ModGuiHandler.GUI_MINION,
                    worldObj,
                    this.getEntityId(),
                    0,
                    0);
            }
            return true;
        }
        return super.interact(player);
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
        return target.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
    }

    @Override
    public void onDeath(DamageSource source) {
        super.onDeath(source);
        if (!worldObj.isRemote) {
            MinionData data = getMinionData();
            if (data != null) {
                data.setHealth(0.0F);
                MinionInventory inv = data.getInventory();
                for (int i = 0; i < inv.getSizeInventory(); i++) {
                    ItemStack stack = inv.getStackInSlot(i);
                    if (stack != null) {
                        this.entityDropItem(stack, 0.5F);
                        inv.setInventorySlotContents(i, null);
                    }
                }
                UUID lordId = getLordUUID();
                if (lordId != null) {
                    MinionWorldData wd = MinionWorldData.get(worldObj);
                    if (wd != null) {
                        PlayerMinionController c = wd.getController(lordId);
                        if (c != null) {
                            int removedSlot = getMinionId();
                            if (c.removeMinion(removedSlot)) {
                                // Re-index any remaining loaded minions of this lord in every dimension.
                                reindexSlotsAfterRemoval(lordId, removedSlot);
                            }
                        }
                    }
                }
            }
        }
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (worldObj.isRemote) return;

        if (ticksExisted % 20 == 0) {
            MinionData data = getMinionData();
            if (data != null) {
                IMinionTask.IMinionTaskDesc desc = data.getCurrentTaskDesc();
                String taskId = desc != null && desc.getTask() != null ? desc.getTask()
                    .getId() : "follow_lord";
                int extra = data.getInventory()
                    .getAvailableSize();
                if (!taskId.equals(this.dataWatcher.getWatchableObjectString(DW_CURRENT_TASK))) {
                    this.dataWatcher.updateObject(DW_CURRENT_TASK, taskId);
                }
                if (extra != this.dataWatcher.getWatchableObjectInt(DW_EXTRA_SLOTS)) {
                    this.dataWatcher.updateObject(DW_EXTRA_SLOTS, extra);
                }
                if (data.getLevel() != this.dataWatcher.getWatchableObjectInt(DW_LEVEL)) {
                    this.dataWatcher.updateObject(DW_LEVEL, data.getLevel());
                }
                if (data.getRemainingSkillPoints() != this.dataWatcher.getWatchableObjectInt(DW_SKILL_POINTS)) {
                    this.dataWatcher.updateObject(DW_SKILL_POINTS, data.getRemainingSkillPoints());
                }
                updateAttributesFromData();
                data.setHealth(getHealth());
                if (this.worldObj.provider != null && data.getDimension() != this.worldObj.provider.dimensionId) {
                    data.setDimension(this.worldObj.provider.dimensionId);
                }
                if (!isTaskLocked() && data.isTaskLocked()) {
                    this.dataWatcher.updateObject(DW_TASK_LOCKED, (byte) 1);
                } else if (isTaskLocked() && !data.isTaskLocked()) {
                    this.dataWatcher.updateObject(DW_TASK_LOCKED, (byte) 0);
                }
            }
        }

        tickTaskAI();
    }

    private void tickTaskAI() {
        IMinionTask.IMinionTaskDesc desc = getCurrentTask();
        if (desc == null) return;
        if (desc instanceof StayTask.Desc) {
            StayTask.Desc stay = (StayTask.Desc) desc;
            this.getNavigator()
                .clearPathEntity();
            this.motionX = 0.0D;
            this.motionZ = 0.0D;
            double dx = posX - (stay.x + 0.5D);
            double dz = posZ - (stay.z + 0.5D);
            if (dx * dx + dz * dz > 6.25D || Math.abs(posY - stay.y) > 3.0D) {
                this.setPositionAndUpdate(stay.x + 0.5D, stay.y, stay.z + 0.5D);
            }
        } else if (desc instanceof DefendAreaTask.Desc) {
            DefendAreaTask.Desc area = (DefendAreaTask.Desc) desc;
            double dx = posX - (area.centerX + 0.5D);
            double dz = posZ - (area.centerZ + 0.5D);
            double distSq = dx * dx + dz * dz;
            if (getAttackTarget() == null) {
                if (distSq > (double) area.radius * area.radius) {
                    this.getNavigator()
                        .tryMoveToXYZ(area.centerX + 0.5D, area.centerY, area.centerZ + 0.5D, 0.8D);
                } else if (ticksExisted % 100 == 0) {
                    double angle = rand.nextDouble() * Math.PI * 2.0D;
                    double r = rand.nextDouble() * Math.max(2, area.radius - 2);
                    this.getNavigator()
                        .tryMoveToXYZ(posX + Math.cos(angle) * r, posY, posZ + Math.sin(angle) * r, 0.8D);
                }
            }
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        UUID lordId = getLordUUID();
        if (lordId != null) {
            tag.setString("LordUUID", lordId.toString());
        }
        tag.setInteger("MinionSlot", getMinionId());
        tag.setInteger("SkinType", getSkinType());
        tag.setBoolean("TaskLocked", isTaskLocked());
        tag.setString("CurrentTask", getCurrentTaskId());
        tag.setInteger("ExtraSlots", getAvailableStorageSlots());
        tag.setInteger("MinionLevel", getMinionLevel());
        tag.setInteger("SkillPoints", getRemainingSkillPoints());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        if (tag.hasKey("LordUUID")) {
            this.dataWatcher.updateObject(DW_LORD_UUID, tag.getString("LordUUID"));
        }
        this.dataWatcher.updateObject(DW_SLOT, tag.getInteger("MinionSlot"));
        this.dataWatcher.updateObject(DW_SKIN, tag.getInteger("SkinType"));
        this.dataWatcher.updateObject(DW_TASK_LOCKED, (byte) (tag.getBoolean("TaskLocked") ? 1 : 0));
        if (tag.hasKey("CurrentTask")) {
            this.dataWatcher.updateObject(DW_CURRENT_TASK, tag.getString("CurrentTask"));
        }
        if (tag.hasKey("ExtraSlots")) {
            this.dataWatcher.updateObject(DW_EXTRA_SLOTS, tag.getInteger("ExtraSlots"));
        }
        if (tag.hasKey("MinionLevel")) {
            this.dataWatcher.updateObject(DW_LEVEL, tag.getInteger("MinionLevel"));
        }
        if (tag.hasKey("SkillPoints")) {
            this.dataWatcher.updateObject(DW_SKILL_POINTS, tag.getInteger("SkillPoints"));
        }
        if (!worldObj.isRemote) {
            MinionData data = getMinionData();
            if (data != null) {
                syncTaskFromData();
            }
        }
        updateAttributesFromData();
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public boolean canDespawn() {
        return false;
    }

    @Override
    public abstract IFaction getFaction();
}
