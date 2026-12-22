package com.marrybye.neorism.common.entity.minion;

import net.minecraft.nbt.NBTTagCompound;

import com.marrybye.neorism.common.entity.minion.tasks.ModMinionTasks;

import de.teamlapen.faction.api.world.entities.minion.IMinionTask;

/**
 * Persistent data model for a minion.
 * Minion entities in the world are temporary shells; all stats, inventory, and tasks
 * are preserved here.
 */
public class MinionData {

    private static final int DEATH_RECOVERY_SECONDS = 220;

    private String name = "Minion";
    private float health = 20.0F;
    private int level = 1;
    private boolean taskLocked = false;
    private int skinType = 0;
    private java.util.UUID entityUUID;
    private int dimension = 0;

    // Stat levels (0 to 5)
    private int statHealth = 0;
    private int statDamage = 0;
    private int statSpeed = 0;
    private int statInventory = 0; // 0: 9 slots, 1: 12 slots, 2: 15 slots

    private final MinionInventory inventory = new MinionInventory(9);
    private IMinionTask.IMinionTaskDesc currentTaskDesc;
    private Runnable changeCallback;
    private boolean skillStatsBonus;
    private boolean skillRecovery;
    /** Seconds until a fallen minion can be summoned again. */
    private int deathCooldown = 0;

    public MinionData() {
        this("Minion");
    }

    public MinionData(String name) {
        this.name = name;
        this.currentTaskDesc = ModMinionTasks.FOLLOW_LORD.activateTask(null, null, this);
        this.inventory.setDirtyCallback(new Runnable() {

            @Override
            public void run() {
                markDirty();
            }
        });
    }

    public void setChangeCallback(Runnable callback) {
        this.changeCallback = callback;
    }

    public void markDirty() {
        if (this.changeCallback != null) this.changeCallback.run();
    }

    public void setSkillStatsBonus(boolean bonus) {
        this.skillStatsBonus = bonus;
    }

    public void setSkillRecovery(boolean recovery) {
        this.skillRecovery = recovery;
    }

    public boolean hasSkillRecovery() {
        return skillRecovery;
    }

    public int getDeathCooldown() {
        return deathCooldown;
    }

    public void markDead() {
        this.health = 0.0F;
        this.deathCooldown = this.skillRecovery ? DEATH_RECOVERY_SECONDS * 4 / 5 : DEATH_RECOVERY_SECONDS;
        markDirty();
    }

    /** @return true when the minion has just recovered */
    public boolean tickDeathCooldown() {
        if (this.deathCooldown <= 0 || --this.deathCooldown > 0) return false;
        this.health = getMaxHealth();
        markDirty();
        return true;
    }

    public MinionData(String name, int skinType) {
        this(name);
        this.skinType = skinType;
    }

    public java.util.UUID getEntityUUID() {
        return entityUUID;
    }

    public void setEntityUUID(java.util.UUID entityUUID) {
        if (entityUUID == null ? this.entityUUID != null : !entityUUID.equals(this.entityUUID)) {
            this.entityUUID = entityUUID;
            markDirty();
        }
    }

    public int getDimension() {
        return dimension;
    }

    public void setDimension(int dimension) {
        if (this.dimension != dimension) {
            this.dimension = dimension;
            markDirty();
        }
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        String newName = (name != null && !name.trim()
            .isEmpty()) ? name.trim() : "Minion";
        if (!newName.equals(this.name)) {
            this.name = newName;
            markDirty();
        }
    }

    public float getHealth() {
        return health;
    }

    public void setHealth(float health) {
        float clamped = Math.max(0, Math.min(health, getMaxHealth()));
        if (clamped != this.health) {
            this.health = clamped;
            markDirty();
        }
    }

    public float getMaxHealth() {
        return 20.0F + (statHealth * 4.0F) + (skillStatsBonus ? 6.0F : 0.0F);
    }

    public float getAttackDamage() {
        return 4.0F + (statDamage * 1.5F) + (skillStatsBonus ? 2.0F : 0.0F);
    }

    public double getMovementSpeedModifier() {
        return 0.28D + (statSpeed * 0.02D); // up to 0.38
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        int clamped = Math.max(1, level);
        if (clamped != this.level) {
            this.level = clamped;
            markDirty();
        }
    }

    public boolean isTaskLocked() {
        return taskLocked;
    }

    public void setTaskLocked(boolean taskLocked) {
        if (this.taskLocked != taskLocked) {
            this.taskLocked = taskLocked;
            markDirty();
        }
    }

    public int getSkinType() {
        return skinType;
    }

    public void setSkinType(int skinType) {
        int clamped = Math.max(0, skinType);
        if (clamped != this.skinType) {
            this.skinType = clamped;
            markDirty();
        }
    }

    public MinionInventory getInventory() {
        return inventory;
    }

    public IMinionTask.IMinionTaskDesc getCurrentTaskDesc() {
        if (currentTaskDesc == null) {
            currentTaskDesc = ModMinionTasks.FOLLOW_LORD.activateTask(null, null, this);
        }
        return currentTaskDesc;
    }

    public void setCurrentTaskDesc(IMinionTask.IMinionTaskDesc taskDesc) {
        if (this.currentTaskDesc != null && this.currentTaskDesc.getTask() != null) {
            this.currentTaskDesc.getTask()
                .deactivateTask(this.currentTaskDesc);
        }
        this.currentTaskDesc = taskDesc;
        markDirty();
    }

    public int getStatHealth() {
        return statHealth;
    }

    public int getStatDamage() {
        return statDamage;
    }

    public int getStatSpeed() {
        return statSpeed;
    }

    public int getStatInventory() {
        return statInventory;
    }

    public int getSpentSkillPoints() {
        return statHealth + statDamage + statSpeed + statInventory;
    }

    public int getRemainingSkillPoints() {
        // 2 skill points per minion level
        int totalPoints = (level - 1) * 2;
        return Math.max(0, totalPoints - getSpentSkillPoints());
    }

    public boolean upgradeStat(String statName) {
        if (getRemainingSkillPoints() <= 0) return false;
        boolean changed = false;
        if ("health".equalsIgnoreCase(statName) && statHealth < 5) {
            statHealth++;
            changed = true;
        } else if ("damage".equalsIgnoreCase(statName) && statDamage < 5) {
            statDamage++;
            changed = true;
        } else if ("speed".equalsIgnoreCase(statName) && statSpeed < 5) {
            statSpeed++;
            changed = true;
        } else if ("inventory".equalsIgnoreCase(statName) && statInventory < 2) {
            statInventory++;
            inventory.setAvailableSize(9 + statInventory * 3);
            changed = true;
        }
        if (changed) markDirty();
        return changed;
    }

    public void resetStats() {
        statHealth = 0;
        statDamage = 0;
        statSpeed = 0;
        statInventory = 0;
        inventory.setAvailableSize(9);
        markDirty();
    }

    public void writeToNBT(NBTTagCompound tag) {
        tag.setString("Name", name);
        tag.setFloat("Health", health);
        tag.setInteger("Level", level);
        tag.setBoolean("TaskLocked", taskLocked);
        tag.setInteger("SkinType", skinType);
        tag.setInteger("StatHealth", statHealth);
        tag.setInteger("StatDamage", statDamage);
        tag.setInteger("StatSpeed", statSpeed);
        tag.setInteger("StatInventory", statInventory);
        tag.setInteger("Dimension", dimension);
        tag.setInteger("DeathCooldown", deathCooldown);
        if (entityUUID != null) {
            tag.setLong("EntityUUIDMost", entityUUID.getMostSignificantBits());
            tag.setLong("EntityUUIDLeast", entityUUID.getLeastSignificantBits());
        }

        NBTTagCompound invTag = new NBTTagCompound();
        inventory.writeToNBT(invTag);
        tag.setTag("Inventory", invTag);

        if (currentTaskDesc != null) {
            NBTTagCompound taskTag = new NBTTagCompound();
            currentTaskDesc.writeToNBT(taskTag);
            tag.setTag("Task", taskTag);
        }
    }

    public void readFromNBT(NBTTagCompound tag) {
        if (tag.hasKey("Name")) this.name = tag.getString("Name");
        if (tag.hasKey("Health")) this.health = tag.getFloat("Health");
        if (tag.hasKey("Level")) this.level = tag.getInteger("Level");
        if (tag.hasKey("TaskLocked")) this.taskLocked = tag.getBoolean("TaskLocked");
        if (tag.hasKey("SkinType")) this.skinType = tag.getInteger("SkinType");
        if (tag.hasKey("StatHealth")) this.statHealth = tag.getInteger("StatHealth");
        if (tag.hasKey("StatDamage")) this.statDamage = tag.getInteger("StatDamage");
        if (tag.hasKey("StatSpeed")) this.statSpeed = tag.getInteger("StatSpeed");
        if (tag.hasKey("StatInventory")) {
            this.statInventory = tag.getInteger("StatInventory");
            this.inventory.setAvailableSize(9 + statInventory * 3);
        }
        this.deathCooldown = tag.getInteger("DeathCooldown");
        if (tag.hasKey("Dimension")) {
            this.dimension = tag.getInteger("Dimension");
        }
        if (tag.hasKey("EntityUUIDMost") && tag.hasKey("EntityUUIDLeast")) {
            this.entityUUID = new java.util.UUID(tag.getLong("EntityUUIDMost"), tag.getLong("EntityUUIDLeast"));
        }

        if (tag.hasKey("Inventory")) {
            inventory.readFromNBT(tag.getCompoundTag("Inventory"));
        }

        if (tag.hasKey("Task")) {
            NBTTagCompound taskTag = tag.getCompoundTag("Task");
            String taskId = taskTag.getString("Task");
            IMinionTask task = ModMinionTasks.getTask(taskId);
            if (task != null) {
                this.currentTaskDesc = task.activateTask(null, null, this);
                if (this.currentTaskDesc != null) {
                    this.currentTaskDesc.readFromNBT(taskTag);
                }
            }
        }
        if (this.currentTaskDesc == null) {
            this.currentTaskDesc = ModMinionTasks.FOLLOW_LORD.activateTask(null, null, this);
        }
    }
}
