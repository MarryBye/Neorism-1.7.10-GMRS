package com.marrybye.neorism.common.entity.hunter;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackOnCollide;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAIOpenDoor;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Base class for all vampire hunter NPCs and patrol mobs.
 * Allied with human hunters, attacks vampires on sight, participates in village capture raids.
 */
public abstract class EntityHunterBase extends EntityCreature implements IHunterEntity, IVillageCaptureEntity {

    private ICaptureAttributes captureInfo;
    private boolean isAttackingVillage;
    private boolean isDefendingVillage;

    public EntityHunterBase(World world) {
        super(world);
        this.experienceValue = 6;
        this.setupAI();
    }

    protected void setupAI() {
        this.getNavigator()
            .setBreakDoors(true);
        this.getNavigator()
            .setAvoidsWater(true);
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new EntityAIOpenDoor(this, true));
        this.tasks.addTask(2, new EntityAIAttackOnCollide(this, EntityLivingBase.class, 1.15D, false));
        this.tasks.addTask(3, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(4, new EntityAIWander(this, 0.9D));
        this.tasks.addTask(5, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
        this.tasks.addTask(6, new EntityAILookIdle(this));

        this.targetTasks.addTask(
            1,
            new com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction(this, ModFactions.HUNTER));
        this.targetTasks.addTask(2, new com.marrybye.neorism.common.entity.ai.EntityAIVillageCapture(this));
        this.targetTasks.addTask(3, new EntityAIAttackFaction(this, ModFactions.HUNTER, true));
    }

    @Override
    public void setAttackTarget(EntityLivingBase target) {
        if (target != null && !(target instanceof net.minecraft.entity.player.EntityPlayer)
            && (target instanceof IHunterEntity || Helper.isHunter(target))) {
            return;
        }
        super.setAttackTarget(target);
    }

    @Override
    public void setRevengeTarget(EntityLivingBase target) {
        if (target != null && !(target instanceof net.minecraft.entity.player.EntityPlayer)
            && (target instanceof IHunterEntity || Helper.isHunter(target))) {
            return;
        }
        super.setRevengeTarget(target);
    }

    @Override
    public boolean attackEntityFrom(net.minecraft.util.DamageSource source, float amount) {
        if (source != null) {
            net.minecraft.entity.Entity attacker = source.getEntity();
            if (attacker instanceof EntityLivingBase && !(attacker instanceof net.minecraft.entity.player.EntityPlayer)
                && (attacker instanceof IHunterEntity || Helper.isHunter((EntityLivingBase) attacker))) {
                return false;
            }
            net.minecraft.entity.Entity direct = source.getSourceOfDamage();
            if (direct instanceof EntityLivingBase && !(direct instanceof net.minecraft.entity.player.EntityPlayer)
                && (direct instanceof IHunterEntity || Helper.isHunter((EntityLivingBase) direct))) {
                return false;
            }
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public void onLivingUpdate() {
        this.updateArmSwingProgress();
        super.onLivingUpdate();
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getAttributeMap()
            .registerAttribute(SharedMonsterAttributes.attackDamage);
        this.getEntityAttribute(SharedMonsterAttributes.followRange)
            .setBaseValue(30.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.28D);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(4.5D);
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(26.0D);
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.HUNTER;
    }

    @Override
    public EntityLivingBase asEntity() {
        return this;
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
        boolean flag = target.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(this), damage);
        if (flag) {
            this.swingItem();
            ModLogger.combat(
                "Hunter %s attacked %s for %.1f damage",
                this.getCommandSenderName(),
                target.getCommandSenderName(),
                damage);
        }
        return flag;
    }

    @Override
    protected String getHurtSound() {
        return "game.hostile.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "game.hostile.die";
    }

    /**
     * Canonical BasicHunterEntity.removeWhenFarAway:
     * Wild roaming hunters despawn normally; camp/village hunters with a home area do not despawn.
     */
    @Override
    protected boolean canDespawn() {
        return !this.hasHome();
    }

    /**
     * Canonical HunterBaseEntity.spawnPredicateHunter:
     * Must not be Peaceful difficulty, not in Vampire Forest, and on solid surface ground.
     */
    @Override
    public boolean getCanSpawnHere() {
        if (this.worldObj.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) {
            return false;
        }
        int x = net.minecraft.util.MathHelper.floor_double(this.posX);
        int y = net.minecraft.util.MathHelper.floor_double(this.boundingBox.minY);
        int z = net.minecraft.util.MathHelper.floor_double(this.posZ);
        if (com.marrybye.neorism.common.world.gen.ModWorldGen
            .isVampireBiome(this.worldObj.getBiomeGenForCoords(x, z))) {
            return false;
        }
        net.minecraft.block.Block below = this.worldObj.getBlock(x, y - 1, z);
        return y >= 60
            && (below == net.minecraft.init.Blocks.grass || below == net.minecraft.init.Blocks.dirt
                || below == net.minecraft.init.Blocks.sand)
            && super.getCanSpawnHere();
    }

    public boolean tryCureSanguinare(EntityPlayer player) {
        if (!this.worldObj.isRemote && player != null
            && player.isPotionActive(com.marrybye.neorism.common.core.ModPotions.sanguinare)) {
            player.removePotionEffect(com.marrybye.neorism.common.core.ModPotions.sanguinare.id);
            player.addChatMessage(
                new net.minecraft.util.ChatComponentTranslation("dialogue.vampirism.hunter.cured_sanguinare"));
            return true;
        }
        return false;
    }

    @Override
    public void attackVillage(ICaptureAttributes totem) {
        this.captureInfo = totem;
        this.isAttackingVillage = true;
        this.isDefendingVillage = false;
    }

    @Override
    public void defendVillage(ICaptureAttributes totem) {
        this.captureInfo = totem;
        this.isDefendingVillage = true;
        this.isAttackingVillage = false;
    }

    @Override
    public ICaptureAttributes getCaptureInfo() {
        return this.captureInfo;
    }

    @Override
    public AxisAlignedBB getTargetVillageArea() {
        return this.captureInfo != null ? this.captureInfo.getVillageArea() : null;
    }

    @Override
    public boolean isAttackingVillage() {
        return this.isAttackingVillage;
    }

    @Override
    public boolean isDefendingVillage() {
        return this.isDefendingVillage;
    }

    @Override
    public void stopVillageAttackDefense() {
        this.captureInfo = null;
        this.isAttackingVillage = false;
        this.isDefendingVillage = false;
    }
}
