package com.marrybye.neorism.common.action.vampire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import com.marrybye.neorism.common.action.ActionBase;

/**
 * Vampire Invisibility stealth ability.
 * Canonical port of TeamLapen's InvisibilityVampireAction:
 * Grants complete visual invisibility (including armor and equipment hiding) for 25 seconds.
 */
public class InvisibilityAction extends ActionBase {

    public InvisibilityAction() {
        super("vampire_invisibility", 500, 500, false, 4);
    }

    private int getModifiedDuration(EntityPlayer player) {
        return com.marrybye.neorism.common.items.RefinementRegistry.modifyDuration(player, "vampire_invisibility", 500);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        player.addPotionEffect(new PotionEffect(Potion.invisibility.id, getModifiedDuration(player), 0, false));
        return true;
    }

    @Override
    public void onDeactivated(EntityPlayer player) {
        net.minecraft.potion.PotionEffect eff = player.getActivePotionEffect(Potion.invisibility);
        if (eff != null && eff.getAmplifier() <= 0 && eff.getDuration() <= getModifiedDuration(player)) {
            player.removePotionEffect(Potion.invisibility.id);
        }
    }
}
