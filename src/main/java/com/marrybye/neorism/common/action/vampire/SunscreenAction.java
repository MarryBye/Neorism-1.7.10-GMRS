package com.marrybye.neorism.common.action.vampire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.PotionEffect;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.core.ModPotions;

/**
 * Vampire Sunscreen ability granting temporary sunlight immunity.
 * Canonical port of TeamLapen's SunscreenVampireAction.
 */
public class SunscreenAction extends ActionBase {

    public SunscreenAction() {
        super("sunscreen", 3000, 1000, false, 6);
    }

    private int getModifiedDuration(EntityPlayer player) {
        return com.marrybye.neorism.common.items.RefinementRegistry.modifyDuration(player, "sunscreen", 1000);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        player.addPotionEffect(new PotionEffect(ModPotions.sunscreen.id, getModifiedDuration(player), 0, false));
        return true;
    }

    @Override
    public void onDeactivated(EntityPlayer player) {
        net.minecraft.potion.PotionEffect eff = player.getActivePotionEffect(ModPotions.sunscreen);
        if (eff != null && eff.getAmplifier() <= 0 && eff.getDuration() <= getModifiedDuration(player)) {
            player.removePotionEffect(ModPotions.sunscreen.id);
        }
    }
}
