package com.marrybye.neorism.common.action.vampire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.util.Helper;

/**
 * Vampire Rage ability granting increased speed, strength, and attack rate.
 * Canonical port of TeamLapen's RageVampireAction.
 */
public class VampireRageAction extends ActionBase {

    public VampireRageAction() {
        super("vampire_rage", 1200, 360, false, 8);
    }

    @Override
    public int getDuration(EntityPlayer player) {
        int level = Helper.getLevel(player);
        return 20 * (10 + 2 * level);
    }

    private int getModifiedDuration(EntityPlayer player) {
        return com.marrybye.neorism.common.items.RefinementRegistry
            .modifyDuration(player, "vampire_rage", getDuration(player));
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        int duration = getModifiedDuration(player);
        player.addPotionEffect(new PotionEffect(Potion.damageBoost.id, duration, 0, false));
        player.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, duration, 1, false));
        player.addPotionEffect(new PotionEffect(Potion.digSpeed.id, duration, 0, false));
        return true;
    }

    @Override
    public void onDeactivated(EntityPlayer player) {
        int duration = getModifiedDuration(player);
        net.minecraft.potion.PotionEffect dmg = player.getActivePotionEffect(Potion.damageBoost);
        if (dmg != null && dmg.getAmplifier() <= 0 && dmg.getDuration() <= duration) {
            player.removePotionEffect(Potion.damageBoost.id);
        }
        net.minecraft.potion.PotionEffect spd = player.getActivePotionEffect(Potion.moveSpeed);
        if (spd != null && spd.getAmplifier() <= 2 && spd.getDuration() <= duration) {
            player.removePotionEffect(Potion.moveSpeed.id);
        }
        net.minecraft.potion.PotionEffect dig = player.getActivePotionEffect(Potion.digSpeed);
        if (dig != null && dig.getAmplifier() <= 0 && dig.getDuration() <= duration) {
            player.removePotionEffect(Potion.digSpeed.id);
        }
    }
}
