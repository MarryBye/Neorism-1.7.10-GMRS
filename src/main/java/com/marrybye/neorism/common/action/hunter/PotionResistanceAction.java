package com.marrybye.neorism.common.action.hunter;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.core.ModSounds;

/**
 * Hunter Potion Resistance active ability cleansing harmful debuffs and healing slightly.
 */
public class PotionResistanceAction extends ActionBase {

    public PotionResistanceAction() {
        super("potion_resistance_hunter", 800, 0, false, 0);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        player.removePotionEffect(Potion.poison.id);
        player.removePotionEffect(Potion.wither.id);
        player.removePotionEffect(Potion.weakness.id);
        player.removePotionEffect(Potion.moveSlowdown.id);
        player.removePotionEffect(Potion.blindness.id);
        player.removePotionEffect(Potion.confusion.id);
        if (ModPotions.bleeding != null) {
            player.removePotionEffect(ModPotions.bleeding.id);
        }

        player.heal(2.0F);
        player.addExhaustion(4.0F);
        ModSounds.playAtEntity(player, ModSounds.BEAM_ENTER, 0.8F, 1.2F);
        return true;
    }
}
