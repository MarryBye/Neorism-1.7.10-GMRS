package com.marrybye.neorism.common.entity;

import net.minecraft.entity.Entity;

import com.marrybye.neorism.common.entity.hunter.EntityHunterBase;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;

/**
 * Strength of the faction NPCs compared with the values the raids were balanced with.
 *
 * <p>
 * Hunters, vampires and mercenaries share both factors, so a fight between them ends as before while a player with
 * early equipment can win against them. Change the factors here, never the values of a single side.
 */
public final class NpcBalance {

    public static final double HEALTH = 2.0D / 3.0D;
    /** Applies to the whole hit including the weapon, not only to the attack damage attribute. */
    public static final float DAMAGE = 0.6F;

    private NpcBalance() {}

    public static boolean isFactionNpc(Entity entity) {
        return entity instanceof EntityHunterBase || entity instanceof EntityVampireBase
            || entity instanceof EntityNeutralMercenary;
    }
}
