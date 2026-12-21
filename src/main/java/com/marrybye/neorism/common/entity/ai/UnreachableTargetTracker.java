package com.marrybye.neorism.common.entity.ai;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;

import com.marrybye.neorism.common.util.ModLogger;

/**
 * Lightweight per-mob temporary blacklist for targets that cannot be reached
 * (for example, enemies trapped underground in caves below a village).
 */
public final class UnreachableTargetTracker {

    /** Standard blacklist duration: 15 seconds. */
    public static final int DEFAULT_IGNORE_TICKS = 300;

    private static final WeakHashMap<EntityCreature, Map<Integer, Long>> IGNORED = new WeakHashMap<EntityCreature, Map<Integer, Long>>();

    private UnreachableTargetTracker() {}

    public static void ignore(EntityCreature mob, EntityLivingBase target, int durationTicks) {
        if (mob == null || target == null || mob.worldObj == null) return;
        long expireAt = mob.worldObj.getTotalWorldTime() + durationTicks;
        synchronized (IGNORED) {
            Map<Integer, Long> map = IGNORED.get(mob);
            if (map == null) {
                map = new HashMap<Integer, Long>();
                IGNORED.put(mob, map);
            }
            map.put(Integer.valueOf(target.getEntityId()), Long.valueOf(expireAt));
        }
    }

    public static boolean isIgnored(EntityCreature mob, EntityLivingBase target) {
        if (mob == null || target == null || mob.worldObj == null) return false;
        long now = mob.worldObj.getTotalWorldTime();
        synchronized (IGNORED) {
            Map<Integer, Long> map = IGNORED.get(mob);
            if (map == null || map.isEmpty()) return false;
            Long expireAt = map.get(Integer.valueOf(target.getEntityId()));
            if (expireAt == null) return false;
            if (now >= expireAt.longValue()) {
                map.remove(Integer.valueOf(target.getEntityId()));
                return false;
            }
            // Opportunistic prune if map grows
            if (map.size() > 8) {
                Iterator<Map.Entry<Integer, Long>> it = map.entrySet()
                    .iterator();
                while (it.hasNext()) {
                    if (now >= it.next()
                        .getValue()
                        .longValue()) {
                        it.remove();
                    }
                }
            }
            return true;
        }
    }

    public static void clearIgnore(EntityCreature mob, EntityLivingBase target) {
        if (mob == null || target == null) return;
        synchronized (IGNORED) {
            Map<Integer, Long> map = IGNORED.get(mob);
            if (map != null) {
                map.remove(Integer.valueOf(target.getEntityId()));
            }
        }
    }

    /**
     * Blacklists the target for the given duration, immediately drops it as current target and
     * clears the navigation path so the mob can switch to another task on the next tick.
     */
    public static void ignoreAndClearTarget(EntityCreature mob, EntityLivingBase target, int durationTicks) {
        if (mob == null || target == null) return;
        ignore(mob, target, durationTicks);
        if (mob.getAttackTarget() == target) {
            mob.setAttackTarget(null);
        }
        if (mob.getAITarget() == target) {
            mob.setRevengeTarget(null);
        }
        mob.getNavigator()
            .clearPathEntity();
        ModLogger.ai(
            "Marked %s unreachable for %s for %d ticks",
            ModLogger.formatEntity(target),
            ModLogger.formatEntity(mob),
            durationTicks);
    }
}
