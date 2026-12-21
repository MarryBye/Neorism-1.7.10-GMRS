package com.marrybye.neorism.common.action.vampire;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.util.Helper;

/**
 * Blood Vision ability.
 * Canonical port of TeamLapen's BloodVision.
 * Allows vampire players to sense the crimson aura of warm-blooded creatures through walls.
 */
public class BloodVisionAction extends ActionBase {

    private static final ResourceLocation ICON = new ResourceLocation("neorism", "textures/skills/blood_vision.png");

    public BloodVisionAction() {
        super("blood_vision", 40, 0, true, 0);
    }

    @Override
    public ResourceLocation getIcon() {
        return ICON;
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        return Helper.isVampire(player);
    }

    @Override
    public void onDeactivated(EntityPlayer player) {}

    @Override
    public boolean isUnlocked(EntityPlayer player) {
        com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
            .get(player);
        return Helper.isVampire(player) && sh != null && sh.isSkillUnlocked("blood_vision");
    }
}
