package com.marrybye.neorism.common.action.lord;

import java.util.List;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;

import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.util.Helper;

/**
 * Lord Attack Speed Action. Canonical port of Vampirism AttackSpeedLordAction:
 * Grants beneficial combat haste aura to nearby allied faction members and minions.
 */
public class AttackSpeedLordAction extends ActionBase {

    public AttackSpeedLordAction() {
        super("lord_attack_speed", 2400, 600, false, 0);
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        FactionPlayerHandler fph = FactionPlayerHandler.get(player);
        int lordLevel = fph != null ? fph.getLordLevel() : 0;
        int amp = Math.max(0, lordLevel - 1);
        int duration = 600;

        double r = 10.0D;
        AxisAlignedBB aabb = AxisAlignedBB.getBoundingBox(
            player.posX - r,
            player.posY - r,
            player.posZ - r,
            player.posX + r,
            player.posY + r,
            player.posZ + r);
        List list = player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, aabb);
        IFaction playerFaction = Helper.getFaction(player);
        int applied = 0;

        for (Object obj : list) {
            if (obj instanceof EntityLivingBase) {
                EntityLivingBase living = (EntityLivingBase) obj;
                if (living instanceof EntityPlayer) {
                    EntityPlayer targetPlayer = (EntityPlayer) living;
                    if (targetPlayer != player) {
                        FactionPlayerHandler targetFph = FactionPlayerHandler.get(targetPlayer);
                        if (targetFph != null && targetFph.getLordLevel() >= lordLevel) {
                            continue;
                        }
                    }
                }
                if (Helper.getFaction(living)
                    .equals(playerFaction)) {
                    if (ModPotions.lordAttackSpeed != null) {
                        living.addPotionEffect(new PotionEffect(ModPotions.lordAttackSpeed.id, duration, amp));
                    }
                    living.addPotionEffect(new PotionEffect(Potion.digSpeed.id, duration, amp));
                    applied++;
                }
            }
        }

        if (applied > 0) {
            ModSounds.playAtEntity(player, ModSounds.BEAM_ENTER, 0.8F, 1.2F);
            return true;
        } else {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.lord_range.no_target"));
            }
            return false;
        }
    }

    @Override
    public boolean isUnlocked(EntityPlayer player) {
        com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
            .get(player);
        return Helper.getLordLevel(player) > 0 && sh != null
            && (sh.isSkillUnlocked("vampire_lord_attack_speed") || sh.isSkillUnlocked("hunter_lord_attack_speed"));
    }
}
