package com.marrybye.neorism.common.entity;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.item.ItemStack;

import com.marrybye.neorism.common.entity.hunter.EntityHunterBase;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;

import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Strength of the faction NPCs compared with the values the raids were balanced with.
 *
 * <p>
 * Hunters, vampires and mercenaries share these factors, so a fight between them ends as before while a player with
 * early equipment can win against them. Change the factors here, never the values of a single side.
 */
public final class NpcBalance {

    public static final double HEALTH = 2.0D / 3.0D;
    /** Applies to the whole hit including the weapon, not only to the attack damage attribute. */
    public static final float DAMAGE = 0.6F;
    /** On top of {@link #DAMAGE} for garrisons and raiders of villages, equally for all sides. */
    public static final float VILLAGE_DAMAGE = 0.78F;
    /** Pauses between the shots of NPCs: 27% fewer shots. */
    public static final float SHOT_PAUSE = 1.37F;
    /**
     * For NPCs in the wild. At full speed an ordinary vampire is twice as fast as a zombie, and a walking player cannot
     * get away. Village troops keep the full speed.
     */
    public static final double SPEED = 0.85D;
    /**
     * Part of the weapon bonus that counts for an NPC in the wild. The full bonus of a stone sword or a hunter axe
     * would double the hit of a basic NPC and make the unarmed veterans the weaker ones. Village troops keep the full
     * bonus, because the raids are balanced with it.
     */
    private static final double WEAPON = 0.25D;

    private static final String VILLAGE_TROOP = "NeorismVillageTroop";

    private NpcBalance() {}

    /** Garrisons and raiders keep the strength that the raids are balanced with. */
    public static void markVillageTroop(EntityCreature npc) {
        if (npc.getEntityData()
            .getBoolean(VILLAGE_TROOP)) return;
        npc.getEntityData()
            .setBoolean(VILLAGE_TROOP, true);
        // The Baron is a boss and was never slowed down.
        if (!isFactionNpc(npc) || npc instanceof EntityVampireBaron) return;
        IAttributeInstance speed = npc.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        speed.setBaseValue(speed.getBaseValue() / SPEED);
    }

    /** Damage of a melee hit of an ordinary faction NPC. */
    public static float getHitDamage(EntityCreature npc) {
        double damage = npc.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
        if (!isVillageTroop(npc)) damage -= getWeaponBonus(npc.getHeldItem()) * (1.0D - WEAPON);
        return (float) damage * getDamageFactor(npc);
    }

    /** The factor of everything an ordinary faction NPC hits with, melee or bolts. */
    public static float getDamageFactor(EntityCreature npc) {
        return isVillageTroop(npc) ? DAMAGE * VILLAGE_DAMAGE : DAMAGE;
    }

    /** @return the pause in ticks before the next shot */
    public static int getShotPause(int ticks) {
        return Math.round(ticks * SHOT_PAUSE);
    }

    private static boolean isVillageTroop(EntityCreature npc) {
        if (npc.getEntityData()
            .getBoolean(VILLAGE_TROOP)) return true;
        // Troops of worlds from before the mark.
        return npc instanceof IVillageCaptureEntity troop && (troop.isAttackingVillage() || troop.isDefendingVillage());
    }

    private static double getWeaponBonus(ItemStack weapon) {
        if (weapon == null) return 0.0D;
        double bonus = 0.0D;
        for (Object modifier : weapon.getAttributeModifiers()
            .get(SharedMonsterAttributes.attackDamage.getAttributeUnlocalizedName())) {
            if (((AttributeModifier) modifier).getOperation() == 0) bonus += ((AttributeModifier) modifier).getAmount();
        }
        return Math.max(0.0D, bonus);
    }

    public static boolean isFactionNpc(Entity entity) {
        return entity instanceof EntityHunterBase || entity instanceof EntityVampireBase
            || entity instanceof EntityNeutralMercenary;
    }
}
