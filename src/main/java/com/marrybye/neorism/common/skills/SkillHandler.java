package com.marrybye.neorism.common.skills;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;
import net.minecraftforge.common.util.Constants;

import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.SyncSkillsPacket;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import de.teamlapen.faction.api.factions.skills.ISkill;
import de.teamlapen.faction.api.factions.skills.ISkillSegment;
import de.teamlapen.faction.api.factions.skills.ISkillTree;

/**
 * Extended entity property managing player skill points, unlocked skill nodes, and action bindings.
 */
public class SkillHandler implements IExtendedEntityProperties {

    public static final String PROPERTY_ID = "neorism:skill_handler";

    private final EntityPlayer player;
    private int skillPoints = 0;
    private final Set<String> unlockedSkills = new HashSet<String>();
    private final Set<String> forceUnlockedSkills = new HashSet<String>();
    private String primaryAction = "";
    private String secondaryAction = "";

    public SkillHandler(EntityPlayer player) {
        this.player = player;
    }

    public static SkillHandler get(EntityPlayer player) {
        if (player == null) return null;
        return (SkillHandler) player.getExtendedProperties(PROPERTY_ID);
    }

    public static boolean hasSkill(EntityPlayer player, String skillId) {
        SkillHandler sh = get(player);
        return sh != null && sh.isSkillUnlocked(skillId);
    }

    public static void register(EntityPlayer player) {
        if (player != null && player.getExtendedProperties(PROPERTY_ID) == null) {
            player.registerExtendedProperties(PROPERTY_ID, new SkillHandler(player));
        }
    }

    @Override
    public void init(Entity entity, World world) {}

    @Override
    public void saveNBTData(NBTTagCompound compound) {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("skillPoints", skillPoints);
        tag.setString("primaryAction", primaryAction != null ? primaryAction : "");
        tag.setString("secondaryAction", secondaryAction != null ? secondaryAction : "");

        NBTTagList list = new NBTTagList();
        for (String skillId : unlockedSkills) {
            list.appendTag(new NBTTagString(skillId));
        }
        tag.setTag("unlockedSkills", list);

        NBTTagList forcedList = new NBTTagList();
        for (String skillId : forceUnlockedSkills) {
            forcedList.appendTag(new NBTTagString(skillId));
        }
        tag.setTag("ForceUnlockedSkills", forcedList);

        compound.setTag("NeorismSkills", tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        if (compound.hasKey("NeorismSkills")) {
            NBTTagCompound tag = compound.getCompoundTag("NeorismSkills");
            this.skillPoints = tag.getInteger("skillPoints");
            this.primaryAction = tag.getString("primaryAction");
            this.secondaryAction = tag.getString("secondaryAction");

            this.unlockedSkills.clear();
            NBTTagList list = tag.getTagList("unlockedSkills", Constants.NBT.TAG_STRING);
            for (int i = 0; i < list.tagCount(); i++) {
                this.unlockedSkills.add(list.getStringTagAt(i));
            }

            this.forceUnlockedSkills.clear();
            if (tag.hasKey("ForceUnlockedSkills")) {
                NBTTagList forcedList = tag.getTagList("ForceUnlockedSkills", Constants.NBT.TAG_STRING);
                for (int i = 0; i < forcedList.tagCount(); i++) {
                    this.forceUnlockedSkills.add(forcedList.getStringTagAt(i));
                }
            }
        }
    }

    public void copyFrom(SkillHandler old) {
        if (old != null) {
            this.skillPoints = old.skillPoints;
            this.primaryAction = old.primaryAction;
            this.secondaryAction = old.secondaryAction;
            this.unlockedSkills.clear();
            this.unlockedSkills.addAll(old.unlockedSkills);
            this.forceUnlockedSkills.clear();
            this.forceUnlockedSkills.addAll(old.forceUnlockedSkills);
        }
    }

    public int getSkillPoints() {
        return skillPoints;
    }

    public void setSkillPoints(int points) {
        this.skillPoints = Math.max(0, points);
        sync();
    }

    public void addSkillPoints(int points) {
        if (points > 0) {
            this.skillPoints += points;
            sync();
        }
    }

    public int getSpentSkillPoints() {
        int spent = 0;
        for (String skillId : unlockedSkills) {
            if (!forceUnlockedSkills.contains(skillId)) {
                ISkill skill = SkillRegistry.getSkill(skillId);
                if (skill != null) {
                    spent += skill.getSkillPointCost();
                }
            }
        }
        return spent;
    }

    public boolean isSkillUnlocked(String skillId) {
        if (skillId == null || skillId.isEmpty()) return false;
        if ("vampire_level_root".equals(skillId) || "vampire".equals(skillId)) {
            return Helper.isVampire(player);
        }
        if ("hunter_level_root".equals(skillId) || "hunter".equals(skillId)) {
            return Helper.isHunter(player);
        }
        if ("vampire_lord_root".equals(skillId) || "vampire_lord".equals(skillId)) {
            return Helper.isVampire(player) && Helper.getLordLevel(player) > 0;
        }
        if ("hunter_lord_root".equals(skillId) || "hunter_lord".equals(skillId)) {
            return Helper.isHunter(player) && Helper.getLordLevel(player) > 0;
        }
        ISkill skill = SkillRegistry.getSkill(skillId);
        if (skill != null && skill.getFaction() != null) {
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            if (fph == null || fph.getCurrentFaction() == null
                || !fph.getCurrentFaction()
                    .equals(skill.getFaction())) {
                return false;
            }
        }
        return unlockedSkills.contains(skillId);
    }

    public boolean canSkillBeEnabled(ISkill skill) {
        if (skill == null) return false;
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null) return false;
        if (skill.getFaction() != null && !skill.getFaction()
            .equals(fph.getCurrentFaction())) {
            return false;
        }
        if (isSkillUnlocked(skill.getSkillId())) return false;
        if (skillPoints < skill.getSkillPointCost()) return false;

        if (fph.getCurrentFaction() == null) return false;
        for (ISkillTree tree : SkillRegistry.getTreesForFaction(fph.getCurrentFaction())) {
            if (tree == null) continue;
            boolean lordTree = "vampire_lord".equals(tree.getTreeId()) || "hunter_lord".equals(tree.getTreeId());
            for (ISkillSegment iseg : tree.getAllSegments()) {
                if (!(iseg instanceof SkillSegment)) continue;
                SkillSegment seg = (SkillSegment) iseg;
                for (ISkill s : seg.getSkills()) {
                    if (s == null) continue;
                    if (s.getSkillId()
                        .equals(skill.getSkillId())) {
                        int currentLevel = lordTree ? Helper.getLordLevel(player) : Helper.getLevel(player);
                        if (currentLevel < skill.getRequiredLevel()) return false;
                        // Check exclusive segments
                        for (ISkillSegment ex : seg.getExclusiveSegments()) {
                            for (ISkill exSkill : ex.getSkills()) {
                                if (isSkillUnlocked(exSkill.getSkillId())) {
                                    return false; // Locked by exclusive choice
                                }
                            }
                        }
                        // Check parents
                        if (seg.isRoot()) return true;
                        for (ISkillSegment parent : seg.getParents()) {
                            for (ISkill pSkill : parent.getSkills()) {
                                if (isSkillUnlocked(pSkill.getSkillId())) {
                                    return true; // Parent unlocked!
                                }
                            }
                        }
                        return false; // No parent unlocked yet
                    }
                }
            }
        }
        return false;
    }

    public boolean isActionUnlocked(String actionId) {
        if (actionId == null || actionId.isEmpty()) return false;

        // Lord actions are available to both factions but require the matching lord tree skill.
        if ("lord_speed".equals(actionId) || "lord_attack_speed".equals(actionId)) {
            if (Helper.getLordLevel(player) <= 0) return false;
            if (Helper.isVampire(player)) {
                return isSkillUnlocked(
                    "lord_speed".equals(actionId) ? "vampire_lord_speed" : "vampire_lord_attack_speed");
            }
            if (Helper.isHunter(player)) {
                return isSkillUnlocked(
                    "lord_speed".equals(actionId) ? "hunter_lord_speed" : "hunter_lord_attack_speed");
            }
            return false;
        }

        // Vampire actions check
        if (isVampireAction(actionId)) {
            if (!Helper.isVampire(player)) return false;
            if ("regen".equals(actionId) || "vampire_regen".equals(actionId)) {
                return isSkillUnlocked("vampire_regen") || isSkillUnlocked("vampire_regeneration");
            }
            if ("bat".equals(actionId) || "bat_form".equals(actionId)) {
                return isSkillUnlocked("no_longer_fledgling") || isSkillUnlocked("fledgling")
                    || isSkillUnlocked("bat")
                    || isSkillUnlocked("bat_form");
            }
            if ("disguise_vampire".equals(actionId) || "vampire_disguise".equals(actionId)) {
                return isSkillUnlocked("vampire_disguise") || isSkillUnlocked("disguise_vampire");
            }
            if ("invisibility".equals(actionId) || "vampire_invisibility".equals(actionId)) {
                return isSkillUnlocked("vampire_invisibility") || isSkillUnlocked("invisibility");
            }
            if ("summon_bats".equals(actionId) || "summon_bat".equals(actionId)) {
                return isSkillUnlocked("summon_bats") || isSkillUnlocked("summon_bat");
            }
            if ("jump_boost".equals(actionId)) {
                return isSkillUnlocked("vampire_jump") || isSkillUnlocked("jump_boost");
            }
            if ("dark_stalker".equals(actionId)) {
                return isSkillUnlocked("dark_stalker");
            }
            if ("infect".equals(actionId)) {
                return isSkillUnlocked("no_longer_fledgling") || isSkillUnlocked("fledgling");
            }
            if ("blood_vision".equals(actionId)) {
                return isSkillUnlocked("blood_vision");
            }
            if ("half_invulnerable".equals(actionId)) {
                return isSkillUnlocked("half_invulnerable");
            }
            if ("hissing".equals(actionId)) {
                return isSkillUnlocked("hissing");
            }
            return isSkillUnlocked(actionId);
        }

        // Hunter actions check
        if (isHunterAction(actionId)) {
            if (!Helper.isHunter(player)) return false;
            if ("awareness_hunter".equals(actionId) || "hunter_awareness".equals(actionId)) {
                return isSkillUnlocked("awareness_hunter") || isSkillUnlocked("hunter_awareness");
            }
            if ("potion_resistance_hunter".equals(actionId) || "potion_resistance".equals(actionId)) {
                return isSkillUnlocked("potion_resistance_hunter") || isSkillUnlocked("potion_resistance");
            }
            if ("disguise_hunter".equals(actionId) || "hunter_disguise".equals(actionId)) {
                return isSkillUnlocked("hunter_disguise") || isSkillUnlocked("disguise_hunter");
            }
            return isSkillUnlocked(actionId);
        }

        return false;
    }

    public static boolean isVampireAction(String actionId) {
        if (actionId == null) return false;
        switch (actionId) {
            case "night_vision":
            case "regen":
            case "vampire_regen":
            case "vampire_rage":
            case "bat":
            case "bat_form":
            case "teleport":
            case "freeze":
            case "dark_blood_projectile":
            case "sunscreen":
            case "invisibility":
            case "vampire_invisibility":
            case "summon_bat":
            case "summon_bats":
            case "blood_vision":
            case "disguise_vampire":
            case "vampire_disguise":
            case "half_invulnerable":
            case "hissing":
            case "jump_boost":
            case "dark_stalker":
            case "infect":
                return true;
            default:
                return false;
        }
    }

    public static boolean isHunterAction(String actionId) {
        if (actionId == null) return false;
        switch (actionId) {
            case "awareness_hunter":
            case "hunter_awareness":
            case "potion_resistance":
            case "potion_resistance_hunter":
            case "disguise_hunter":
            case "hunter_disguise":
                return true;
            default:
                return false;
        }
    }

    public boolean unlockSkill(String skillId) {
        ISkill skill = SkillRegistry.getSkill(skillId);
        if (skill == null) return false;
        if (!canSkillBeEnabled(skill)) return false;
        int cost = skill.getSkillPointCost();
        if (skillPoints < cost || isSkillUnlocked(skillId)) return false;

        unlockedSkills.add(skillId);
        skillPoints -= cost;
        refreshSkillAttributes();
        ModLogger.leveling(
            "Player %s unlocked skill '%s' (cost: %d, remaining points: %d)",
            player.getCommandSenderName(),
            skillId,
            cost,
            skillPoints);
        sync();
        return true;
    }

    private void refreshSkillAttributes() {
        if (player.worldObj != null && player.worldObj.isRemote) return;
        if (Helper.isVampire(player)) {
            com.marrybye.neorism.common.vampire.LevelAttributeModifier.applySkillModifiers(player);
        } else if (Helper.isHunter(player)) {
            com.marrybye.neorism.common.hunter.HunterPlayer.applyHunterSkillModifiers(player);
        }
    }

    /**
     * Force-unlocks a registered skill for the player's current faction, bypassing skill point,
     * level, and prerequisite checks (used by admin/debug commands with 'force' or 'enable all').
     */
    public boolean forceUnlockSkill(String skillId) {
        return forceUnlockSkill(skillId, true);
    }

    /**
     * Force-unlocks a registered skill for the player's current faction with optional network sync.
     */
    public boolean forceUnlockSkill(String skillId, boolean doSync) {
        if (skillId == null || skillId.isEmpty()) return false;
        ISkill skill = SkillRegistry.getSkill(skillId);
        if (skill == null) return false;
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null) return false;
        if (skill.getFaction() != null && !skill.getFaction()
            .equals(fph.getCurrentFaction())) {
            return false;
        }
        if (isSkillUnlocked(skillId)) return false;

        unlockedSkills.add(skillId);
        forceUnlockedSkills.add(skillId);
        refreshSkillAttributes();
        ModLogger.leveling("Player %s force-unlocked skill '%s'", player.getCommandSenderName(), skillId);
        if (doSync) {
            sync();
        }
        return true;
    }

    /**
     * Force-unlocks a batch of skills and sends a single sync packet at the end.
     */
    public int forceUnlockAllSkills(java.util.Collection<ISkill> skills) {
        if (skills == null || skills.isEmpty()) return 0;
        int count = 0;
        for (ISkill skill : skills) {
            if (skill != null && forceUnlockSkill(skill.getSkillId(), false)) {
                count++;
            }
        }
        if (count > 0) {
            refreshSkillAttributes();
            sync();
        }
        return count;
    }

    public boolean forgetSkill(String skillId) {
        if (!unlockedSkills.contains(skillId)) return false;
        ISkill skill = SkillRegistry.getSkill(skillId);
        if (skill == null) return false;
        // Refuse to forget a parent while any dependent child skill remains unlocked.
        for (ISkillTree tree : SkillRegistry.getTreesForFaction(
            FactionPlayerHandler.get(player)
                .getCurrentFaction())) {
            for (ISkillSegment iseg : tree.getAllSegments()) {
                SkillSegment seg = (SkillSegment) iseg;
                boolean ownsSkill = false;
                for (ISkill s : seg.getSkills()) {
                    if (skillId.equals(s.getSkillId())) {
                        ownsSkill = true;
                        break;
                    }
                }
                if (!ownsSkill) continue;
                for (ISkillSegment child : seg.getChildren()) {
                    for (ISkill childSkill : child.getSkills()) {
                        if (isSkillUnlocked(childSkill.getSkillId())) {
                            return false;
                        }
                    }
                }
            }
        }
        unlockedSkills.remove(skillId);
        forceUnlockedSkills.remove(skillId);
        if (skill.getAction() != null) {
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get(player);
            if (ah != null) {
                com.marrybye.neorism.api.action.IAction registered = com.marrybye.neorism.common.action.ActionRegistry
                    .getAction(
                        skill.getAction()
                            .getActionId());
                if (registered != null) {
                    ah.deactivateAction(registered);
                }
            }
        }
        recalculateRemainingPoints();
        refreshSkillAttributes();
        ModLogger.leveling(
            "Player %s forgot skill '%s' (total points: %d)",
            player.getCommandSenderName(),
            skillId,
            skillPoints);
        sync();
        return true;
    }

    public void resetSkills() {
        unlockedSkills.clear();
        forceUnlockedSkills.clear();
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(player);
        if (ah != null) {
            ah.deactivateAll();
        }
        recalculateRemainingPoints();
        refreshSkillAttributes();
        ModLogger.leveling("Player %s reset skills (total points: %d)", player.getCommandSenderName(), skillPoints);
        sync();
    }

    private int getTotalAllowedPoints() {
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        if (fph == null || fph.getCurrentFaction() == null || fph.isNeutral()) return 0;
        return Math.max(0, fph.getCurrentLevel() - 1) * 2 + Math.max(0, fph.getLordLevel() - 1) * 2;
    }

    private void recalculateRemainingPoints() {
        skillPoints = Math.max(0, getTotalAllowedPoints() - getSpentSkillPoints());
    }

    public String getPrimaryAction() {
        if (primaryAction != null && !primaryAction.isEmpty()) {
            if (isActionUnlocked(primaryAction)) {
                return primaryAction;
            }
        }
        return Helper.isVampire(player) ? "vampire_rage" : (Helper.isHunter(player) ? "awareness_hunter" : "");
    }

    public void setPrimaryAction(String action) {
        this.primaryAction = action != null ? action : "";
        sync();
    }

    public String getSecondaryAction() {
        if (secondaryAction != null && !secondaryAction.isEmpty()) {
            if (isActionUnlocked(secondaryAction)) {
                return secondaryAction;
            }
        }
        return Helper.isVampire(player) ? "bat" : (Helper.isHunter(player) ? "potion_resistance_hunter" : "");
    }

    public void setSecondaryAction(String action) {
        this.secondaryAction = action != null ? action : "";
        sync();
    }

    public Set<String> getUnlockedSkills() {
        return unlockedSkills;
    }

    public void setClientData(int points, String primary, String secondary, Set<String> skills) {
        this.skillPoints = points;
        this.primaryAction = primary;
        this.secondaryAction = secondary;
        this.unlockedSkills.clear();
        if (skills != null) {
            this.unlockedSkills.addAll(skills);
        }
    }

    public void sync() {
        if (!player.worldObj.isRemote && player instanceof EntityPlayerMP) {
            SyncSkillsPacket packet = new SyncSkillsPacket(
                skillPoints,
                getPrimaryAction(),
                getSecondaryAction(),
                unlockedSkills);
            PacketHandler.sendTo(packet, (EntityPlayerMP) player);
        }
    }
}
