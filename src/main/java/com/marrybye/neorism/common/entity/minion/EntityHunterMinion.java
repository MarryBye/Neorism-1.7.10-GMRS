package com.marrybye.neorism.common.entity.minion;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModFactions;

import de.teamlapen.faction.api.factions.IFaction;

/**
 * Hunter minion entity serving Hunter Lords.
 */
public class EntityHunterMinion extends EntityMinionBase {

    public EntityHunterMinion(World world) {
        super(world);
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.HUNTER;
    }

    @Override
    protected Item getDropItem() {
        return Items.arrow;
    }
}
