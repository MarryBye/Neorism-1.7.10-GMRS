package com.marrybye.neorism.common.action.vampire;

import java.util.UUID;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;

import com.marrybye.neorism.common.action.ActionBase;
import com.marrybye.neorism.common.action.ActionHandler;
import com.marrybye.neorism.common.action.ActionRegistry;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.events.PlayerCapabilityEventHandler;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.vampire.SundamageRegistry;
import com.marrybye.neorism.common.vampire.VampirePlayer;

/**
 * Bat Form transformation ability granting agile flight.
 * Canonical port of TeamLapen's BatVampireAction:
 * Applies -90% health reduction, -100% armor, canonical bat flight speed,
 * and restricts flight in sunlight, water, garlic, or when holding umbrellas.
 */
public class BatFormAction extends ActionBase {

    public static final UUID BAT_HEALTH_MOD_UUID = UUID.fromString("6a35d980-9ec8-49f9-b883-2f08a54101e9");

    public BatFormAction() {
        super("bat", 140, -1, true, 3);
    }

    @Override
    public boolean canUse(EntityPlayer player) {
        if (!super.canUse(player)) return false;

        if (SundamageRegistry.instance()
            .isGettingSundamage(player)) {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.bat.in_sun"));
            }
            return false;
        }
        if (SundamageRegistry.instance()
            .isHoldingUmbrella(player)) {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.bat.has_umbrella"));
            }
            return false;
        }
        if (player.isPotionActive(ModPotions.garlic)) {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.bat.effected_by_garlic"));
            }
            return false;
        }
        if (player.isInWater()) {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.bat.in_water"));
            }
            return false;
        }
        if (player.ridingEntity != null) {
            if (!player.worldObj.isRemote) {
                player.addChatMessage(new ChatComponentTranslation("message.vampirism.action.bat.in_vehicle"));
            }
            return false;
        }

        ActionHandler ah = ActionHandler.get(player);
        if (ah != null && ah.isActive(ActionRegistry.getAction("vampire_rage"))) {
            return false;
        }

        return true;
    }

    @Override
    public boolean onActivated(EntityPlayer player) {
        net.minecraft.nbt.NBTTagCompound data = player.getEntityData();
        data.setBoolean("NeorismBatPrevAllowFlying", player.capabilities.allowFlying);
        data.setBoolean("NeorismBatPrevIsFlying", player.capabilities.isFlying);
        float healthFraction = player.getMaxHealth() > 0.0F ? player.getHealth() / player.getMaxHealth() : 1.0F;
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        Helper.setFlySpeed(player, 0.05F);
        player.sendPlayerAbilities();

        // -90% health modifier in bat form
        IAttributeInstance healthAttr = player.getEntityAttribute(SharedMonsterAttributes.maxHealth);
        if (healthAttr != null) {
            AttributeModifier mod = healthAttr.getModifier(BAT_HEALTH_MOD_UUID);
            if (mod != null) healthAttr.removeModifier(mod);
            healthAttr.applyModifier(new AttributeModifier(BAT_HEALTH_MOD_UUID, "Bat Health Reduction", -0.90D, 2));
            player.setHealth(Math.max(0.0F, Math.min(player.getMaxHealth(), player.getMaxHealth() * healthFraction)));
        }

        PlayerCapabilityEventHandler.applyBatDimensions(player);
        ModSounds.playAtEntity(player, ModSounds.BAT_SWARM, 0.8F, 1.2F);
        if (!player.worldObj.isRemote && com.marrybye.neorism.common.achievement.ModAchievements.vampireBat != null) {
            player.triggerAchievement(com.marrybye.neorism.common.achievement.ModAchievements.vampireBat);
        }
        return true;
    }

    @Override
    public void onUpdate(EntityPlayer player, int activeTicksLeft) {
        if (!player.capabilities.allowFlying) {
            player.capabilities.allowFlying = true;
            player.sendPlayerAbilities();
        }
        if (!player.onGround && !player.capabilities.isFlying) {
            player.capabilities.isFlying = true;
            player.sendPlayerAbilities();
        }

        // Drop out if conditions violated. Expensive sun/umbrella checks are throttled.
        boolean sunBlocked = player.ticksExisted % 20 == 0 && (SundamageRegistry.instance()
            .isGettingSundamage(player)
            || SundamageRegistry.instance()
                .isHoldingUmbrella(player));
        if (player.isInWater() || sunBlocked
            || player.isPotionActive(ModPotions.garlic)
            || player.ridingEntity != null) {
            ActionHandler ah = ActionHandler.get(player);
            if (ah != null) ah.deactivateAction(this);
            return;
        }

        // Blood upkeep: 1 blood every 60 ticks
        if (!player.worldObj.isRemote && player.ticksExisted % 60 == 0) {
            VampirePlayer vp = VampirePlayer.get(player);
            if (vp != null) {
                if (vp.getBloodStats()
                    .getBloodLevel() <= 1) {
                    ActionHandler ah = ActionHandler.get(player);
                    if (ah != null) ah.deactivateAction(this);
                    return;
                }
                vp.getBloodStats()
                    .consumeBlood(1);
            }
        }
    }

    @Override
    public void onDeactivated(EntityPlayer player) {
        net.minecraft.nbt.NBTTagCompound data = player.getEntityData();
        boolean prevAllow = data.getBoolean("NeorismBatPrevAllowFlying");
        boolean prevFlying = data.getBoolean("NeorismBatPrevIsFlying");
        data.removeTag("NeorismBatPrevAllowFlying");
        data.removeTag("NeorismBatPrevIsFlying");
        if (!player.capabilities.isCreativeMode) {
            player.capabilities.allowFlying = prevAllow;
            player.capabilities.isFlying = prevFlying && prevAllow;
        }
        Helper.setFlySpeed(player, 0.05F);
        player.sendPlayerAbilities();

        // Capture current proportional health in bat form BEFORE removing the max-HP reduction.
        boolean alive = player.getHealth() > 0.0F && !player.isDead;
        float currentRatio = (alive && player.getMaxHealth() > 0.0F)
            ? Math.max(0.0F, Math.min(1.0F, player.getHealth() / player.getMaxHealth()))
            : 0.0F;

        IAttributeInstance healthAttr = player.getEntityAttribute(SharedMonsterAttributes.maxHealth);
        if (healthAttr != null) {
            AttributeModifier mod = healthAttr.getModifier(BAT_HEALTH_MOD_UUID);
            if (mod != null) healthAttr.removeModifier(mod);
        }
        data.removeTag("NeorismBatHealthFraction");
        if (alive && player.getMaxHealth() > 0.0F) {
            player.setHealth(Math.max(1.0F, Math.min(player.getMaxHealth(), player.getMaxHealth() * currentRatio)));
        }

        PlayerCapabilityEventHandler.resetBatDimensions(player);

        // Safe landing cushion if reverting mid-air without granting 100% immunity.
        if (!player.onGround) {
            player.fallDistance = 0.0F;
            player.addPotionEffect(new PotionEffect(Potion.resistance.id, 40, 1, false));
        }

        ModSounds.playAtEntity(player, ModSounds.BAT_SWARM, 0.8F, 0.9F);
    }
}
