package com.marrybye.neorism.common.integration;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Integration with Combat Backport mod (1.9+ combat mechanics).
 * Supports:
 * - Registering custom weapon attack speeds (Heartseeker, Heartstriker, Hunter Axe).
 * - Sweeping Edge / area sweep attacks for Heartseeker and Heartstriker.
 */
public class CombatBackportIntegration {

    public static final UUID ATTACK_SPEED_MODIFIER_UUID = UUID.fromString("FA233E1C-4180-4865-B01B-BCCE9785ACA3");

    private static final String WEAPON_REGISTRY = "com.marrybye.combatbackport.combat.WeaponRegistry";

    public static void init() {
        try {
            Class<?> registry = Class.forName(WEAPON_REGISTRY);

            // Register custom weapon speeds for 1.9 combat balance
            Map<String, Float> speeds = getField(registry, "CUSTOM_SPEEDS");
            speeds.put("neorism:heart_seeker", 1.6F);
            speeds.put("neorism:heart_striker", 1.6F);
            speeds.put("neorism:hunter_axe", 1.0F);

            // Register sweeping edge weapons
            Set<String> sweepItems = getField(registry, "CUSTOM_SWEEP_ITEMS");
            sweepItems.add("neorism:heart_seeker");
            sweepItems.add("neorism:heart_striker");

            ModLogger.debug("Combat Backport integration active: Registered weapon speeds and sweeping weapons");
        } catch (Throwable t) {
            ModLogger.error("Error initializing Combat Backport integration: %s", t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T getField(Class<?> owner, String name) throws ReflectiveOperationException {
        Field field = owner.getField(name);
        return (T) field.get(null);
    }

    /**
     * Executes sweep attack when a player attacks with Heartseeker or Heartstriker.
     */
    public static void triggerSweepAttack(EntityPlayer player, EntityLivingBase target, float baseDamage) {
        if (player == null || target == null || player.worldObj.isRemote) return;

        ItemStack held = player.getHeldItem();
        if (held == null) return;

        boolean isSweepBlade = held.getItem() == ModItems.heartSeeker || held.getItem() == ModItems.heartStriker;
        if (!isSweepBlade) return;

        // Sweep attack area (1.0 block around target)
        AxisAlignedBB sweepBox = target.boundingBox.expand(1.0D, 0.25D, 1.0D);
        List<EntityLivingBase> list = player.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, sweepBox);

        float sweepDamage = Math.max(1.0F, baseDamage * 0.5F);

        for (EntityLivingBase entity : list) {
            if (entity != player && entity != target && !player.isOnSameTeam(entity)) {
                entity.attackEntityFrom(DamageSource.causePlayerDamage(player), sweepDamage);
                entity.knockBack(player, 0.4F, player.posX - entity.posX, player.posZ - entity.posZ);
            }
        }

        // Sweep particle effect
        player.worldObj
            .spawnParticle("crit", target.posX, target.posY + target.height * 0.5D, target.posZ, 0.0D, 0.0D, 0.0D);
    }
}
