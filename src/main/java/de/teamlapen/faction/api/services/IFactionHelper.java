package de.teamlapen.faction.api.services;

import net.minecraft.entity.Entity;

import de.teamlapen.faction.api.factions.IFaction;

public interface IFactionHelper {

    IFaction getFaction(Entity entity);
}
