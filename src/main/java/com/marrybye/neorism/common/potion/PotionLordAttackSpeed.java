package com.marrybye.neorism.common.potion;

/**
 * Lord Attack Speed effect. Canonical port of Vampirism ModEffects.LORD_ATTACK_SPEED (+5% attack speed per level).
 * The attribute is that of RetroMC Renewed.
 */
public class PotionLordAttackSpeed extends PotionVampirismBase {

    public PotionLordAttackSpeed(int id) {
        super(id, false, 0xFFFFFF, "lord_attack_speed");
        registerModifier(
            com.marrybye.retromcrenewed.modules.combat.CombatModule.ATTACK_SPEED,
            "0e5c1d3a-6a53-4f0e-9d0b-3a1c5d8e7f21",
            0.05D,
            2);
    }
}
