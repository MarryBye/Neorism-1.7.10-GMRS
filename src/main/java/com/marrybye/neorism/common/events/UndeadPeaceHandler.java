package com.marrybye.neorism.common.events;

import java.lang.reflect.Field;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.boss.EntityWither;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;

/**
 * The undead leave vampires alone, unless a vampire hits them first. The original has it for zombies, skeletons and
 * creepers;
 * deviation: here it counts for all undead except the Wither.
 */
public class UndeadPeaceHandler {

    private static final Field SELECTOR = findSelector();

    private static Field findSelector() {
        // By its type, because the name differs outside of the development environment.
        for (Field field : EntityAINearestAttackableTarget.class.getDeclaredFields()) {
            if (field.getType() != IEntitySelector.class) continue;
            field.setAccessible(true);
            return field;
        }
        ModLogger.warn("The undead choose targets in an unknown way, so they may overlook people next to vampires");
        return null;
    }

    static boolean isPeaceful(EntityLivingBase mob, Entity target) {
        return isUndead(mob) && Helper.isVampire(target) && mob.getAITarget() != target;
    }

    /** Vampires have rules of their own. */
    private static boolean isUndead(EntityLivingBase mob) {
        return mob.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD && !(mob instanceof EntityWither)
            && !(mob instanceof IVampireEntity);
    }

    /** Mobs attack the nearest target they accept, so without this a vampire would shield everybody behind them. */
    @SubscribeEvent
    public void onJoinWorld(EntityJoinWorldEvent event) {
        if (event.world.isRemote || SELECTOR == null || !(event.entity instanceof EntityLiving)) return;
        final EntityLiving mob = (EntityLiving) event.entity;
        if (!isUndead(mob)) return;
        for (Object entry : mob.targetTasks.taskEntries) {
            Object task = ((EntityAITasks.EntityAITaskEntry) entry).action;
            if (!(task instanceof EntityAINearestAttackableTarget)) continue;
            try {
                final IEntitySelector before = (IEntitySelector) SELECTOR.get(task);
                SELECTOR.set(task, new IEntitySelector() {

                    @Override
                    public boolean isEntityApplicable(Entity target) {
                        return !isPeaceful(mob, target) && before.isEntityApplicable(target);
                    }
                });
            } catch (IllegalAccessException e) {
                ModLogger.warn("%s keeps attacking vampires: %s", mob, e);
            }
        }
    }

    /** For everything that chooses its targets in another way, and for those who are called for help. */
    @SubscribeEvent
    public void onTarget(LivingSetAttackTargetEvent event) {
        if (event.target != null && event.entityLiving instanceof EntityLiving
            && isPeaceful(event.entityLiving, event.target)) ((EntityLiving) event.entityLiving).setAttackTarget(null);
    }
}
