package com.marrybye.neorism.common.potion;

import net.minecraft.entity.SharedMonsterAttributes;

/**
 * Sanguinare Vampiris - the vampirism infection effect.
 * Slows the victim and transforms them into a vampire upon duration expiry.
 */
public class PotionSanguinare extends PotionVampirismBase {

    public PotionSanguinare(int id) {
        super(id, true, 0x6A0888, "sanguinare");
        // The original also takes 4 attack damage, which leaves a stone sword with a third of its strength.
        registerModifier(SharedMonsterAttributes.movementSpeed, "3c36c4b2-2997-40fa-ba69-158a25bb7e20", -0.15D, 2);
    }

    /**
     * In 1.7.10 Forge the curative items list lives on PotionEffect; all Sanguinare effects are kept
     * uncurable by the tick handler.
     */
    public static net.minecraft.potion.PotionEffect createEffect(int duration) {
        net.minecraft.potion.PotionEffect effect = new net.minecraft.potion.PotionEffect(
            com.marrybye.neorism.common.core.ModPotions.sanguinare.id,
            duration,
            0);
        if (effect.getCurativeItems() != null) {
            effect.getCurativeItems()
                .clear();
        }
        return effect;
    }
}
