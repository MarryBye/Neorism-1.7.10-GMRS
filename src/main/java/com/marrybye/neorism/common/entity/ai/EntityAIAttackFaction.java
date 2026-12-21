package com.marrybye.neorism.common.entity.ai;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;

import com.marrybye.neorism.api.entity.IBiteableEntity;
import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
import com.marrybye.neorism.common.entity.hunter.EntityHunterTrainer;
import com.marrybye.neorism.common.entity.hunter.EntityTaskmaster;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityVampireTaskmaster;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * AI target selector for faction-based hostility between Vampires, Hunters, Neutral mercenaries
 * and village golems. Sight-based targeting rejects enemies hidden deep underground (outside
 * raids) unless they are within 14 blocks and within 6 blocks vertically.
 */
public class EntityAIAttackFaction extends EntityAINearestAttackableTarget {

    private final EntityCreature attacker;
    private final IFaction faction;

    public EntityAIAttackFaction(final EntityCreature creature, final IFaction faction, final boolean checkSight) {
        super(creature, EntityLivingBase.class, 0, checkSight, false, new IEntitySelector() {

            @Override
            public boolean isEntityApplicable(Entity entity) {
                if (!(entity instanceof EntityLivingBase) || entity == creature) return false;
                EntityLivingBase living = (EntityLivingBase) entity;
                if (!living.isEntityAlive()) return false;
                if (UnreachableTargetTracker.isIgnored(creature, living)) return false;
                if (isParticipatingInActiveRaid(creature)) return false;
                if (isUtilityNpc(living)) return false;

                if (!checkSight) {
                    boolean seen = creature.canEntityBeSeen(living);
                    double distSq = creature.getDistanceSqToEntity(living);
                    boolean closeAndNearSameLevel = distSq <= 196.0D && Math.abs(living.posY - creature.posY) <= 6.0D;
                    if (!seen && !closeAndNearSameLevel) return false;
                }

                boolean isBaronOrBoss = creature instanceof com.marrybye.neorism.common.entity.vampire.EntityVampireBaron
                    || creature instanceof com.marrybye.neorism.common.entity.vampire.EntityDracula
                    || creature instanceof com.marrybye.neorism.common.entity.vampire.EntityVampireMother;

                if (living instanceof EntityPlayer) {
                    EntityPlayer p = (EntityPlayer) living;
                    if (p.capabilities.isCreativeMode) return false;
                    if (faction == ModFactions.VAMPIRE) {
                        if (isBaronOrBoss) return true;
                        return !Helper.appearsAsVampire(p, creature);
                    } else if (faction == ModFactions.HUNTER) {
                        return Helper.appearsAsVampire(p, creature);
                    } else if (faction == ModFactions.NEUTRAL) {
                        return Helper.appearsAsVampire(p, creature);
                    }
                    return false;
                }

                if (faction == ModFactions.VAMPIRE) {
                    if (living instanceof IVampireEntity || Helper.isVampire(living)) {
                        return false;
                    }
                    if (living instanceof IHunterEntity || Helper.isHunter(living)
                        || living instanceof EntityNeutralMercenary) {
                        return true;
                    }
                    if (living instanceof EntityIronGolem) {
                        return EntityAIGolemDefense.getGolemFaction((EntityIronGolem) living)
                            != TileEntityTotem.FACTION_VAMPIRE;
                    }
                    // Villagers hide in houses during an active raid and are ignored by faction NPCs.
                    if (living instanceof net.minecraft.entity.passive.EntityVillager) {
                        if (TileEntityTotem
                            .isVillagerProtectedInActiveRaid((net.minecraft.entity.passive.EntityVillager) living)) {
                            return false;
                        }
                        TileEntityTotem totem = com.marrybye.neorism.common.events.VillageFactionHandler
                            .getNearbyTotem(living.worldObj, living.posX, living.posY, living.posZ, 96.0D);
                        if (totem != null && totem.getControllingFactionId() == TileEntityTotem.FACTION_VAMPIRE) {
                            return false;
                        }
                        // Vampires are hostile to all non-vampires; protected and vampire-village
                        // villagers were excluded above.
                        return true;
                    }
                    // Canonical BasicVampireEntity: biteable non-vampire creatures when hungry for blood.
                    if (!isBaronOrBoss && creature instanceof IVampireEntity
                        && ((IVampireEntity) creature).wantsBlood()) {
                        if (living instanceof IVampireEntity) return false;
                        ExtendedCreature ext = ExtendedCreature.get(living);
                        if (ext != null && ext.canBeBitten((IVampireEntity) creature)) return true;
                        if (living instanceof IBiteableEntity
                            && ((IBiteableEntity) living).canBeBitten((IVampireEntity) creature)) return true;
                    }
                } else if (faction == ModFactions.HUNTER) {
                    if (living instanceof IVampireEntity && !(living instanceof EntityConvertedVillager)) {
                        return true;
                    }
                    if (living instanceof EntityIronGolem) {
                        return EntityAIGolemDefense.getGolemFaction((EntityIronGolem) living)
                            == TileEntityTotem.FACTION_VAMPIRE;
                    }
                    if (living instanceof EntityZombie) {
                        return true;
                    }
                } else if (faction == ModFactions.NEUTRAL) {
                    if (living instanceof EntityNeutralMercenary) return false;
                    if (living instanceof IHunterEntity || Helper.isHunter(living)) return false;
                    if (living instanceof IVampireEntity && !(living instanceof EntityConvertedVillager)) {
                        return true;
                    }
                    if (living instanceof EntityIronGolem) {
                        return EntityAIGolemDefense.getGolemFaction((EntityIronGolem) living)
                            == TileEntityTotem.FACTION_VAMPIRE;
                    }
                    if (living instanceof EntityZombie) {
                        return true;
                    }
                }

                return false;
            }
        });
        this.attacker = creature;
        this.faction = faction;
    }

    private static boolean isUtilityNpc(EntityLivingBase living) {
        return living instanceof EntityHunterTrainer || living instanceof EntityTaskmaster
            || living instanceof EntityVampireTaskmaster;
    }

    private static boolean isParticipatingInActiveRaid(EntityCreature creature) {
        if (!(creature instanceof IVillageCaptureEntity)) return false;
        IVillageCaptureEntity capture = (IVillageCaptureEntity) creature;
        if (!capture.isAttackingVillage() && !capture.isDefendingVillage()) return false;
        ICaptureAttributes info = capture.getCaptureInfo();
        if (info instanceof TileEntityTotem) {
            return ((TileEntityTotem) info).isRaidActive();
        }
        return true;
    }

    @Override
    public boolean shouldExecute() {
        if (isParticipatingInActiveRaid(this.attacker)) return false;
        return super.shouldExecute();
    }

    @Override
    public boolean continueExecuting() {
        if (isParticipatingInActiveRaid(this.attacker)) return false;
        EntityLivingBase target = this.taskOwner.getAttackTarget();
        if (target != null && UnreachableTargetTracker.isIgnored(this.attacker, target)) {
            return false;
        }
        return super.continueExecuting();
    }
}
