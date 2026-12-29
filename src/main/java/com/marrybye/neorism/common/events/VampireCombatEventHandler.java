package com.marrybye.neorism.common.events;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import com.marrybye.neorism.common.core.ModDamageSource;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.vampire.EntityDracula;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.entity.vampire.EntityVampireMother;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.vampire.LevelAttributeModifier;
import com.marrybye.neorism.common.vampire.VampireLeveling;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * Event handler managing combat interactions for Vampires:
 * - Sanguinare Vampiris transmission to neutral players from Barons and bosses.
 * - Increased fire vulnerability for vampires based on level.
 * - Diagnostic combat logging.
 */
public class VampireCombatEventHandler {

    @SubscribeEvent
    public void onLivingHurt(LivingHurtEvent event) {
        if (event.entityLiving.worldObj == null || event.entityLiving.worldObj.isRemote) return;

        EntityLivingBase target = event.entityLiving;
        DamageSource source = event.source;

        // 1. Vampire Fire Vulnerability: Vampires take increased damage from fire
        if (target instanceof EntityPlayer && Helper.isVampire((EntityPlayer) target)) {
            if (source.isFireDamage() && source != ModDamageSource.SUN_DAMAGE) {
                int level = Helper.getLevel((EntityPlayer) target);
                double extraMod = LevelAttributeModifier
                    .calculateModifierValue(level, VampireLeveling.MAX_LEVEL, 0.5D, 0.5D);
                float oldAmt = event.ammount;
                event.ammount *= (float) (1.0D + extraMod);
                ModLogger.combat(
                    "Vampire player %s took increased fire damage: %.1f -> %.1f (+%.0f%%)",
                    target.getCommandSenderName(),
                    oldAmt,
                    event.ammount,
                    extraMod * 100.0D);
            }

            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get((EntityPlayer) target);
            // Bat Form grants no benefit from worn armor: compensate for vanilla armor reduction.
            // Unblockable damage ignores armor in the first place, so it must not be amplified.
            if (ah != null && ah.isBatFormActive() && !source.isUnblockable()) {
                int armor = Math.min(20, ((EntityPlayer) target).getTotalArmorValue());
                if (armor > 0) {
                    event.ammount *= 25.0F / (25 - armor);
                }
            }
        }

        // Quarrel special bolt effects (handled before armor / damage application)
        if (source.getSourceOfDamage() instanceof com.marrybye.neorism.common.entity.projectile.EntityQuarrel) {
            com.marrybye.neorism.common.entity.projectile.EntityQuarrel bolt = (com.marrybye.neorism.common.entity.projectile.EntityQuarrel) source
                .getSourceOfDamage();
            int btype = bolt.getQuarrelType();
            if (btype == 4
                && (Helper.isVampire(target) || target instanceof com.marrybye.neorism.api.entity.IVampireEntity)) {
                event.ammount *= 1.5F;
            } else if (btype == 2) {
                target.setFire(5);
            } else if (btype == 3
                && (Helper.isVampire(target) || target instanceof com.marrybye.neorism.api.entity.IVampireEntity)) {
                    target.addPotionEffect(new PotionEffect(ModPotions.garlic.id, 140, 1));
                } else if (btype == 6) {
                    target.addPotionEffect(new PotionEffect(ModPotions.bleeding.id, 100, 0));
                } else if (btype == 5 && bolt.shootingEntity instanceof EntityPlayer) {
                    EntityPlayer shooter = (EntityPlayer) bolt.shootingEntity;
                    shooter.setPositionAndUpdate(target.posX, target.posY, target.posZ);
                    shooter.fallDistance = 0.0F;
                }
        }

        // Hunter Axe bonus damage against vampires (applied before armor so i-frames never eat it)
        if (source.getEntity() instanceof EntityPlayer && "player".equals(source.damageType)) {
            EntityPlayer axeWielder = (EntityPlayer) source.getEntity();
            net.minecraft.item.ItemStack axe = axeWielder.getHeldItem();
            if (axe != null && axe.getItem() instanceof com.marrybye.neorism.common.items.ItemHunterAxe) {
                boolean isVampire = Helper.isVampire(target)
                    || target instanceof com.marrybye.neorism.api.entity.IVampireEntity
                    || target.getClass()
                        .getName()
                        .toLowerCase()
                        .contains("vampire");
                if (isVampire) {
                    int tier = Math.max(0, Math.min(2, axe.getItemDamage()));
                    float mult = tier == 2 ? 1.4F : (tier == 1 ? 1.3F : 1.2F);
                    event.ammount *= mult;
                    ModSounds.playAtEntity(target, ModSounds.STAKE, 1.0F, 0.8F);
                }
            }
        }

        // Shield blocking check (Et-Futurum shield mitigation)
        if (com.marrybye.neorism.common.integration.IntegrationManager.isEtFuturumLoaded()) {
            if (com.marrybye.neorism.common.integration.EtFuturumIntegration.isBlockingWithShield(target)) {
                if (source.isProjectile() || source.damageType.equals("neorism.stake")) {
                    event.ammount *= 0.25F; // 75% damage mitigation on shield block
                    ModLogger.combat(
                        "Entity %s blocked attack with shield: remaining damage %.1f",
                        target.getCommandSenderName(),
                        event.ammount);
                }
            }
        }

        // Crossbow Technique Hunter skill bonus damage (crossbow quarrels only, not vanilla bows)
        if (source.getSourceOfDamage() instanceof com.marrybye.neorism.common.entity.projectile.EntityQuarrel
            && source.getEntity() instanceof EntityPlayer) {
            EntityPlayer shooter = (EntityPlayer) source.getEntity();
            if (Helper.isHunter(shooter)) {
                com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
                    .get(shooter);
                if (sh != null && sh.isSkillUnlocked("crossbow_technique")) {
                    float oldAmt = event.ammount;
                    event.ammount *= 1.25F;
                    ModLogger.combat(
                        "Hunter %s hit %s with Crossbow Technique (+25%% damage: %.1f -> %.1f)",
                        shooter.getCommandSenderName(),
                        target.getCommandSenderName(),
                        oldAmt,
                        event.ammount);
                }
            }
        }

        // Sweeping attack for Heartseeker / Heartstriker & Sword Finisher / Stake2
        if (source.getEntity() instanceof EntityPlayer) {
            EntityPlayer attacker = (EntityPlayer) source.getEntity();
            com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
                .get(attacker);
            if (sh != null) {
                if (sh.isSkillUnlocked("stake2") && Helper.isVampire(target)) {
                    if (attacker.getHeldItem() != null && attacker.getHeldItem()
                        .getItem() instanceof com.marrybye.neorism.common.items.ItemStake) {
                        event.ammount *= 1.40F;
                        target.addPotionEffect(new PotionEffect(ModPotions.bleeding.id, 100, 0));
                    }
                }
            }
        }

        // Half Invulnerable skill: cap incoming hits exceeding 40% max HP.
        // Applied after all other damage bonuses so the final amount is capped.
        if (target instanceof EntityPlayer && Helper.isVampire((EntityPlayer) target)) {
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get((EntityPlayer) target);
            if (ah != null
                && ah.isActive(com.marrybye.neorism.common.action.ActionRegistry.getAction("half_invulnerable"))) {
                float threshold = target.getMaxHealth() * 0.40F;
                if (event.ammount > threshold && event.ammount < 999.0F) {
                    com.marrybye.neorism.common.vampire.VampirePlayer vp = com.marrybye.neorism.common.vampire.VampirePlayer
                        .get((EntityPlayer) target);
                    if (vp != null && vp.getBloodStats()
                        .getBloodLevel() >= 4) {
                        vp.getBloodStats()
                            .consumeBlood(4);
                        event.ammount = Math.min(event.ammount, threshold);
                        ModSounds.playAtEntity(target, ModSounds.BEAM_ENTER, 0.8F, 1.2F);
                        ModLogger.combat(
                            "Vampire %s mitigated large hit via Half Invulnerable: capped at %.1f",
                            target.getCommandSenderName(),
                            event.ammount);
                    } else {
                        ah.deactivateAction(
                            com.marrybye.neorism.common.action.ActionRegistry.getAction("half_invulnerable"));
                    }
                }
            }
        }

        // 2. Sanguinare Vampiris infection of neutral players. Hits of ordinary vampires, bats, minions and vampire
        // players leave no effects.
        if (target instanceof EntityPlayer && source.getEntity() instanceof EntityLivingBase) {
            EntityPlayer targetPlayer = (EntityPlayer) target;
            EntityLivingBase attacker = (EntityLivingBase) source.getEntity();

            if (isInfectious(attacker.getClass())) {
                FactionPlayerHandler targetFaction = FactionPlayerHandler.get(targetPlayer);
                if (targetFaction != null && targetFaction.canJoin(ModFactions.VAMPIRE)) {
                    if (!targetPlayer.isPotionActive(ModPotions.sanguinare)) {
                        // 14% chance per vampire strike to contract Sanguinare Vampiris
                        if (target.worldObj.rand.nextInt(7) == 0) {
                            // 24000 ticks = 20 minutes (1 in-game Minecraft day)
                            targetPlayer.addPotionEffect(new PotionEffect(ModPotions.sanguinare.id, 24000, 0));
                            ModSounds.playAtEntity(targetPlayer, ModSounds.HEARTBEAT, 1.0F, 1.0F);
                            targetPlayer
                                .addChatMessage(new ChatComponentTranslation("chat.neorism.contracted_sanguinare"));
                            ModLogger.combat(
                                "Neutral player %s contracted Sanguinare Vampiris from %s",
                                targetPlayer.getCommandSenderName(),
                                attacker.getCommandSenderName());
                        }
                    }
                }
            }
        }
    }

    /** Only Barons and bosses infect with their hits. */
    static boolean isInfectious(Class<?> attacker) {
        return EntityVampireBaron.class.isAssignableFrom(attacker) || EntityDracula.class.isAssignableFrom(attacker)
            || EntityVampireMother.class.isAssignableFrom(attacker);
    }
}
