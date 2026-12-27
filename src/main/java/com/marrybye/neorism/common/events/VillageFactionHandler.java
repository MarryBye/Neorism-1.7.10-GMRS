package com.marrybye.neorism.common.events;

import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent;
import net.minecraftforge.event.entity.living.LivingSpawnEvent;
import net.minecraftforge.event.entity.player.EntityInteractEvent;

import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.hunter.EntityHunter;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Handles village faction territory mechanics:
 * - Peaceful blood feeding and golem pacification in Vampire-controlled villages.
 * - Hunter trade discounts and welcome in Hunter-controlled villages.
 * - Faction patrol spawning.
 */
public class VillageFactionHandler {

    private static final int MAX_VILLAGE_PATROLS = 4;
    private static final double TRADE_RADIUS = 64.0D;

    public static TileEntityTotem getNearbyTotem(World world, double x, double y, double z, double radius) {
        if (world == null) return null;
        double bestDistance = radius * radius;
        TileEntityTotem best = null;
        for (TileEntityTotem totem : TileEntityTotem.getActiveTotems(world)) {
            if (totem == null || totem.getWorldObj() != world || totem.isInvalid()) continue;
            double distance = totem.getDistanceFrom(x, y, z);
            if (distance <= bestDistance) {
                bestDistance = distance;
                best = totem;
            }
        }
        return best;
    }

    /** The nearest totem whose village the villager belongs to, or null. */
    public static TileEntityTotem getVillageTotem(EntityVillager villager) {
        double bestDistance = Double.MAX_VALUE;
        TileEntityTotem best = null;
        for (TileEntityTotem totem : TileEntityTotem.getActiveTotems(villager.worldObj)) {
            if (totem == null || totem.getWorldObj() != villager.worldObj || totem.isInvalid()) continue;
            double distance = totem.getDistanceFrom(villager.posX, villager.posY, villager.posZ);
            if (distance < bestDistance && (distance <= TRADE_RADIUS * TRADE_RADIUS || totem.getVillageArea()
                .intersectsWith(villager.boundingBox))) {
                bestDistance = distance;
                best = totem;
            }
        }
        return best;
    }

    @SubscribeEvent
    public void onEntityInteract(EntityInteractEvent event) {
        if (event.entityPlayer.worldObj.isRemote) return;
        if (!(event.target instanceof EntityVillager)) return;

        EntityPlayer player = event.entityPlayer;
        EntityVillager villager = (EntityVillager) event.target;
        World world = player.worldObj;

        TileEntityTotem totem = getVillageTotem(villager);
        int controllingFaction = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;

        boolean isVampire = Helper.isVampire(player);
        boolean appearsAsVampire = Helper.appearsAsVampire(player, villager);
        boolean isHunter = Helper.isHunter(player);
        if (isVampire && !appearsAsVampire) isVampire = false;

        // Rule 1: In neutral territory (no totem or FACTION_NEUTRAL), only Humans and Hunters can trade. Vampires
        // CANNOT, except their own converted villagers outside any totem radius.
        if (controllingFaction == TileEntityTotem.FACTION_NEUTRAL) {
            boolean convertedVillager = villager instanceof com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
            if (isVampire && !convertedVillager) {
                event.setCanceled(true);
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.villager_vampire_trade_refused"));
                return;
            }
        }
        // Rule 2: In Vampire territory, only Vampires can trade. Humans and Hunters CANNOT.
        else if (controllingFaction == TileEntityTotem.FACTION_VAMPIRE) {
            // Their own kind sees through a disguise.
            if (!Helper.isVampire(player)) {
                event.setCanceled(true);
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.converted_villager_refuse_human"));
                return;
            }

            // Vampire territory: shift-right-click feeds on villager peacefully
            if (player.isSneaking() && player.getCurrentEquippedItem() == null) {
                long now = world.getTotalWorldTime();
                long lastFeed = player.getEntityData()
                    .getLong("NeorismLastPeacefulFeed");
                if (lastFeed > 0L && now - lastFeed < VampirePlayer.FEED_TIMER) {
                    event.setCanceled(true);
                    return;
                }
                VampirePlayer vp = VampirePlayer.get(player);
                if (vp != null && vp.getBloodStats()
                    .getBloodLevel()
                    < vp.getBloodStats()
                        .getMaxBlood()) {
                    com.marrybye.neorism.common.entity.ExtendedCreature ext = com.marrybye.neorism.common.entity.ExtendedCreature
                        .get(villager);
                    if (ext != null && ext.canBeBitten(null)) {
                        int drained = ext.onBite(null);
                        if (drained > 0) {
                            vp.getBloodStats()
                                .addBlood(drained, ext.getBloodSaturation());
                            vp.syncBlood();
                            player.getEntityData()
                                .setLong("NeorismLastPeacefulFeed", now);
                            world.playSoundAtEntity(villager, "random.drink", 0.8F, 1.0F);
                            player.addChatMessage(new ChatComponentTranslation("chat.neorism.peaceful_feed"));
                            event.setCanceled(true);
                            ModLogger.debug(
                                "Vampire %s peacefully drank %d blood in Vampire village at [%d, %d, %d]",
                                player.getCommandSenderName(),
                                drained,
                                (int) villager.posX,
                                (int) villager.posY,
                                (int) villager.posZ);
                            return;
                        }
                    }
                }
            }
        }
        // Rule 3: In Hunter territory, only Hunters can trade.
        else if (controllingFaction == TileEntityTotem.FACTION_HUNTER) {
            if (!isHunter) {
                event.setCanceled(true);
                if (isVampire) {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_village_vampire_refused"));
                } else {
                    player.addChatMessage(new ChatComponentTranslation("chat.neorism.hunter_village_human_refused"));
                }
                return;
            }

            // Hunter territory: friendly greeting. The discount is part of the integration with RetroMC Renewed.
            if (world.rand.nextInt(10) == 0) {
                player.addChatMessage(new ChatComponentTranslation("chat.neorism.villager_hunter_greeting"));
            }
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        EntityLivingBase victim = event.entityLiving;
        if (victim == null || victim.worldObj == null || victim.worldObj.isRemote) return;

        TileEntityTotem totem = null;
        if (victim instanceof IVillageCaptureEntity) {
            ICaptureAttributes captureInfo = ((IVillageCaptureEntity) victim).getCaptureInfo();
            if (captureInfo instanceof TileEntityTotem && ((TileEntityTotem) captureInfo).isRaidActive()) {
                totem = (TileEntityTotem) captureInfo;
            }
        }
        if (totem == null) {
            totem = TileEntityTotem.getRaidTotemNear(victim.worldObj, victim.posX, victim.posY, victim.posZ, 32.0D);
        }
        if (totem != null) {
            totem.onEntityDeath(victim, event.source);
        } else if (NpcBalance.isFactionNpc(victim)) {
            TileEntityTotem home = getNearbyTotem(victim.worldObj, victim.posX, victim.posY, victim.posZ, 96.0D);
            if (home != null) home.onFighterDeath(victim);
        }
    }

    @SubscribeEvent
    public void onGolemJoinWorld(EntityJoinWorldEvent event) {
        if (event.world == null || event.world.isRemote) return;
        if (event.entity instanceof EntityIronGolem) {
            com.marrybye.neorism.common.entity.ai.EntityAIGolemDefense.ensureSmartAI((EntityIronGolem) event.entity);
        }
    }

    @SubscribeEvent
    public void onGolemHurt(LivingHurtEvent event) {
        if (event.source == null) return;
        // Golems keep their vanilla strength, so their fights against the weakened NPCs are scaled instead.
        if (event.entityLiving instanceof EntityIronGolem && NpcBalance.isFactionNpc(event.source.getEntity())) {
            event.ammount /= NpcBalance.getDamageFactor((net.minecraft.entity.EntityCreature) event.source.getEntity());
        }
        if (!(event.source.getEntity() instanceof EntityIronGolem)) return;
        if (NpcBalance.isFactionNpc(event.entityLiving)) event.ammount *= (float) NpcBalance.HEALTH;
        EntityIronGolem golem = (EntityIronGolem) event.source.getEntity();
        if (golem.worldObj == null || golem.worldObj.isRemote) return;
        int faction = com.marrybye.neorism.common.entity.ai.EntityAIGolemDefense.getGolemFaction(golem);
        if (faction == TileEntityTotem.FACTION_HUNTER) {
            event.ammount *= 1.15F;
        } else if (faction == TileEntityTotem.FACTION_VAMPIRE) {
            event.ammount *= 1.10F;
        }
    }

    @SubscribeEvent
    public void onGolemTarget(LivingSetAttackTargetEvent event) {
        if (!(event.entityLiving instanceof EntityIronGolem) || event.target == null) return;
        EntityIronGolem golem = (EntityIronGolem) event.entityLiving;
        World world = golem.worldObj;
        if (world == null || world.isRemote) return;

        if (event.target instanceof EntityPlayer && ((EntityPlayer) event.target).capabilities.isCreativeMode) {
            com.marrybye.neorism.common.entity.ai.EntityAIGolemDefense.setGolemTarget(golem, null);
            return;
        }

        TileEntityTotem totem = getNearbyTotem(world, golem.posX, golem.posY, golem.posZ, 80.0D);
        int controlling = totem != null ? totem.getControllingFactionId() : TileEntityTotem.FACTION_NEUTRAL;
        if (isGolemAlliedTarget(golem, event.target, controlling)) {
            golem.getEntityData()
                .setInteger("NeorismGolemTargetId", 0);
            com.marrybye.neorism.common.entity.ai.EntityAIGolemDefense.setGolemTarget(golem, null);
            golem.setRevengeTarget(null);
            return;
        }

        // Prevent vanilla EntityIronGolem.collideWithEntity from ping-ponging attackTarget every tick
        // while still allowing immediate switch when a much closer attacker hits from behind.
        net.minecraft.nbt.NBTTagCompound data = golem.getEntityData();
        if (!data.getBoolean("NeorismGolemTargetGuard")) {
            boolean smartTargetSet = data.getBoolean("NeorismGolemSmartTargetSet");
            long now = world.getTotalWorldTime();
            int prevId = data.getInteger("NeorismGolemTargetId");
            long lastSwitch = data.getLong("NeorismGolemTargetTick");
            if (!smartTargetSet && prevId != 0 && prevId != event.target.getEntityId() && now - lastSwitch < 16L) {
                net.minecraft.entity.Entity prevEnt = world.getEntityByID(prevId);
                if (prevEnt instanceof EntityLivingBase && prevEnt.isEntityAlive()
                    && !isGolemAlliedTarget(golem, (EntityLivingBase) prevEnt, controlling)) {
                    double prevDistSq = golem.getDistanceSqToEntity(prevEnt);
                    double newDistSq = golem.getDistanceSqToEntity(event.target);
                    if (prevDistSq < 25.0D && newDistSq >= prevDistSq * 0.70D) {
                        data.setBoolean("NeorismGolemTargetGuard", true);
                        try {
                            golem.setAttackTarget((EntityLivingBase) prevEnt);
                        } finally {
                            data.setBoolean("NeorismGolemTargetGuard", false);
                        }
                        return;
                    }
                }
            }
            if (prevId != event.target.getEntityId()) {
                data.setInteger("NeorismGolemTargetId", event.target.getEntityId());
                data.setLong("NeorismGolemTargetTick", now);
            }
        }
    }

    private boolean isGolemAlliedTarget(EntityIronGolem golem, EntityLivingBase target, int controlling) {
        if (controlling == TileEntityTotem.FACTION_VAMPIRE) {
            if (target instanceof EntityPlayer) {
                return Helper.appearsAsVampire((EntityPlayer) target, golem);
            }
            return Helper.isVampire(target) || target instanceof com.marrybye.neorism.api.entity.IVampireEntity;
        }
        if (controlling == TileEntityTotem.FACTION_HUNTER) {
            return Helper.isHunter(target) || target instanceof com.marrybye.neorism.api.entity.IHunterEntity;
        }
        return false;
    }

    /**
     * The mobs of the mod live in the overworld and in Velmorra only. The lists of the biomes cannot tell, because a
     * biome can be in several dimensions, and they are shared, so nothing may be taken out of them for one dimension.
     */
    @SubscribeEvent
    public void onSpawnInOtherDimension(LivingSpawnEvent.CheckSpawn event) {
        if (!isHome(event.world.provider.dimensionId) && isFromNeorism(event.entityLiving.getClass()))
            event.setResult(cpw.mods.fml.common.eventhandler.Event.Result.DENY);
    }

    static boolean isHome(int dimension) {
        return dimension == 0 || dimension == com.marrybye.neorism.Config.dimensionVelmorraId;
    }

    static boolean isFromNeorism(Class<?> mob) {
        return mob.getName()
            .startsWith("com.marrybye.neorism.");
    }

    @SubscribeEvent
    public void onSpawnCheck(LivingSpawnEvent.CheckSpawn event) {
        World world = event.world;
        if (world == null || world.isRemote || !isHome(world.provider.dimensionId)) return;
        // Only zombies can be converted below. Bail out before the totem lookup: CheckSpawn fires for every spawn
        // attempt in the world, and the lookup used to scan a 7x7 chunk area each time.
        if (!(event.entityLiving instanceof net.minecraft.entity.monster.EntityZombie)) return;

        TileEntityTotem totem = getNearbyTotem(world, event.x, event.y, event.z, 48.0D);
        if (totem == null || !totem.canReplaceGuard()) return;

        int controlling = totem.getControllingFactionId();
        if (controlling != TileEntityTotem.FACTION_VAMPIRE && controlling != TileEntityTotem.FACTION_HUNTER) return;
        // 20% chance to turn a zombie spawn near a faction village into a patrol of that faction
        if (world.rand.nextInt(5) != 0) return;

        EntityCreature patrol = controlling == TileEntityTotem.FACTION_VAMPIRE ? new EntityVampire(world)
            : new EntityHunter(world);
        patrol.setLocationAndAngles(event.x, event.y, event.z, world.rand.nextFloat() * 360.0F, 0.0F);
        // CheckSpawn fires for every attempt, valid or not, so the patrol has to pass its own spawn rules. Hunters do
        // not count towards the monster cap, hence the separate limit.
        if (!patrol.getCanSpawnHere() || countPatrols(totem, patrol.getClass()) >= MAX_VILLAGE_PATROLS) return;
        patrol.onSpawnWithEgg(null);
        if (world.spawnEntityInWorld(patrol)) totem.delayNextGuard();
        event.setResult(cpw.mods.fml.common.eventhandler.Event.Result.DENY);
    }

    private static int countPatrols(TileEntityTotem totem, Class<? extends EntityCreature> type) {
        int count = 0;
        for (Object obj : totem.getWorldObj()
            .getEntitiesWithinAABB(
                type,
                totem.getVillageArea()
                    .expand(48.0D, 64.0D, 48.0D))) {
            if (!((EntityCreature) obj).hasHome()) count++;
        }
        return count;
    }
}
