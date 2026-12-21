package com.marrybye.neorism.common.action.vampire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import com.marrybye.neorism.common.action.ActionBase;

/**
 * Vampire Regeneration active ability consuming blood.
 * Canonical port of TeamLapen's RegenVampireAction.
 */
public class VampireRegenAction extends ActionBase {

    public VampireRegenAction() {
        super("regen", 1200, 400, false, 4);
    }

    private int getModifiedDuration(EntityPlayer player) {
        return com.marrybye.neorism.common.items.RefinementRegistry.modifyDuration(player, "regen", 400);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        player.addPotionEffect(new PotionEffect(Potion.regeneration.id, getModifiedDuration(player), 1, false));
        return true;
    }

    @Override
    public void onDeactivated(EntityPlayer player) {
        net.minecraft.potion.PotionEffect eff = player.getActivePotionEffect(Potion.regeneration);
        if (eff != null && eff.getAmplifier() <= 1 && eff.getDuration() <= getModifiedDuration(player)) {
            player.removePotionEffect(Potion.regeneration.id);
        }
    }
}
