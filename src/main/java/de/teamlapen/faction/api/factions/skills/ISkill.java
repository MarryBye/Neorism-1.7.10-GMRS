package de.teamlapen.faction.api.factions.skills;

import net.minecraft.util.ResourceLocation;

import de.teamlapen.faction.api.factions.IPlayableFaction;
import de.teamlapen.faction.api.factions.actions.IAction;

/**
 * Individual skill definition within FactionAPI.
 */
public interface ISkill {

    String getSkillId();

    String getTranslationKey();

    String getDescriptionTranslationKey();

    ResourceLocation getIcon();

    IPlayableFaction getFaction();

    int getRequiredLevel();

    int getSkillPointCost();

    boolean isPassive();

    default boolean isActionSkill() {
        return getAction() != null;
    }

    default IAction getAction() {
        return null;
    }
}
