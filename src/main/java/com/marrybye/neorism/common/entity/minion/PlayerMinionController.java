package com.marrybye.neorism.common.entity.minion;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.Constants;

import com.marrybye.neorism.common.skills.SkillHandler;

import de.teamlapen.faction.api.world.entities.minion.IMinionTask;

/**
 * Controller managing all minion slots for a specific Lord player.
 */
public class PlayerMinionController {

    private final UUID lordUUID;
    private final List<MinionData> minions = new ArrayList<MinionData>();
    private int maxMinions = 2;
    private Runnable changeCallback;

    public PlayerMinionController(UUID lordUUID) {
        this.lordUUID = lordUUID;
    }

    public void setChangeCallback(Runnable callback) {
        this.changeCallback = callback;
        for (MinionData data : minions) {
            data.setChangeCallback(callback);
        }
    }

    public void markDirty() {
        if (changeCallback != null) changeCallback.run();
    }

    public UUID getLordUUID() {
        return lordUUID;
    }

    public int getMaxMinions() {
        return maxMinions;
    }

    public void setMaxMinions(int max) {
        int newMax = Math.max(0, max);
        if (newMax != this.maxMinions) {
            this.maxMinions = newMax;
            markDirty();
        }
    }

    public int getMinionCount() {
        return minions.size();
    }

    public MinionData getMinionData(int index) {
        if (index >= 0 && index < minions.size()) {
            return minions.get(index);
        }
        return null;
    }

    public boolean hasFreeMinionSlot() {
        return minions.size() < maxMinions;
    }

    public int createNewMinionSlot(MinionData data) {
        if (!hasFreeMinionSlot() || data == null) {
            return -1;
        }
        int slot = minions.size();
        data.setChangeCallback(changeCallback);
        minions.add(data);
        markDirty();
        return slot;
    }

    public MinionData createMinionSlot(String name) {
        if (minions.size() >= maxMinions) {
            return null;
        }
        MinionData data = new MinionData(name != null ? name : ("Minion #" + (minions.size() + 1)));
        data.setChangeCallback(changeCallback);
        minions.add(data);
        markDirty();
        return data;
    }

    public boolean removeMinion(int index) {
        if (index >= 0 && index < minions.size()) {
            minions.remove(index);
            markDirty();
            return true;
        }
        return false;
    }

    public void tick(EntityPlayer lord) {
        boolean changed = false;
        for (MinionData data : minions) {
            boolean vampLord = SkillHandler.hasSkill(lord, "vampire_minion_stats_increase");
            boolean hunterLord = SkillHandler.hasSkill(lord, "hunter_minion_stats_increase");
            boolean recovery = SkillHandler.hasSkill(lord, "vampire_minion_recovery")
                || SkillHandler.hasSkill(lord, "hunter_minion_recovery");
            data.setSkillStatsBonus(vampLord || hunterLord);
            data.setSkillRecovery(recovery);
            if (data.getDeathCooldown() > 0) {
                if (data.tickDeathCooldown()) {
                    lord.addChatMessage(new ChatComponentTranslation("chat.neorism.minion_recovered", data.getName()));
                }
                changed = true;
                continue;
            }
            if (recovery && data.getHealth() > 0.0F && data.getHealth() < data.getMaxHealth()) {
                data.setHealth(Math.min(data.getMaxHealth(), data.getHealth() + 2.0F));
                changed = true;
            }
            IMinionTask.IMinionTaskDesc taskDesc = data.getCurrentTaskDesc();
            if (taskDesc != null && taskDesc.getTask() != null) {
                taskDesc.getTask()
                    .tickBackground(taskDesc, data);
            }
        }
        if (changed) markDirty();
    }

    public void writeToNBT(NBTTagCompound tag) {
        tag.setString("LordUUID", lordUUID.toString());
        tag.setInteger("MaxMinions", maxMinions);

        NBTTagList list = new NBTTagList();
        for (int i = 0; i < minions.size(); i++) {
            NBTTagCompound minionTag = new NBTTagCompound();
            minionTag.setInteger("Slot", i);
            minions.get(i)
                .writeToNBT(minionTag);
            list.appendTag(minionTag);
        }
        tag.setTag("Minions", list);
    }

    public void readFromNBT(NBTTagCompound tag) {
        if (tag.hasKey("MaxMinions")) {
            this.maxMinions = tag.getInteger("MaxMinions");
        }
        minions.clear();
        NBTTagList list = tag.getTagList("Minions", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound minionTag = list.getCompoundTagAt(i);
            MinionData data = new MinionData();
            data.setChangeCallback(changeCallback);
            data.readFromNBT(minionTag);
            minions.add(data);
        }
    }
}
