package com.marrybye.neorism.common.entity.vampire;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModDamageSource;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.VillageBoundHelper;
import com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction;
import com.marrybye.neorism.common.entity.ai.EntityAIBiteLiving;
import com.marrybye.neorism.common.entity.ai.EntityAIMoveToTotem;
import com.marrybye.neorism.common.entity.ai.EntityAINpcMeleeAttack;
import com.marrybye.neorism.common.entity.ai.EntityAISunFlee;
import com.marrybye.neorism.common.entity.ai.UnreachableTargetTracker;
import com.marrybye.neorism.common.tileentity.TileEntityFogDiffuser;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Base class for all vampire mobs in Neorism.
 * Implements sunlight burning, dark vision, blood thirst, faction hostility, and village capture raids.
 */
public abstract class EntityVampireBase extends EntityCreature implements IVampireEntity, IMob, IVillageCaptureEntity {

    private static final int DATA_BAT_LEAP = 28;

    private boolean ignoringSundamage = false;
    private int bloodLevel = 20;
    private int maxBloodLevel = 20;
    private ICaptureAttributes captureInfo;
    private boolean isAttackingVillage;
    private boolean isDefendingVillage;
    private boolean pendingCaptureInfo;
    private int pendingCaptureX;
    private int pendingCaptureY;
    private int pendingCaptureZ;

    public EntityVampireBase(World world) {
        super(world);
        this.experienceValue = 5;
        this.setupAI();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(DATA_BAT_LEAP, Byte.valueOf((byte) 0));
    }

    public boolean isBatLeaping() {
        return this.dataWatcher.getWatchableObjectByte(DATA_BAT_LEAP) != 0;
    }

    public void setBatLeaping(boolean leaping) {
        this.dataWatcher.updateObject(DATA_BAT_LEAP, Byte.valueOf((byte) (leaping ? 1 : 0)));
    }

    protected void setupAI() {
        this.getNavigator()
            .setEnterDoors(true);
        this.getNavigator()
            .setBreakDoors(true);
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOpenDoorAndGate(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOvercomeObstacle(this));
        this.tasks.addTask(1, new EntityAISunFlee(this, 1.25D));
        this.tasks.addTask(2, new EntityAIBiteLiving(this, 1.15D));
        this.tasks.addTask(3, new EntityAINpcMeleeAttack(this, 1.15D));
        this.tasks.addTask(4, new EntityAIMoveToTotem(this));
        this.tasks.addTask(5, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(6, new EntityAIWander(this, 0.9D));
        this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
        this.tasks.addTask(8, new EntityAILookIdle(this));

        // Raid targets have top priority; ordinary attackers are handled as self-defence fallback.
        this.targetTasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIVillageCapture(this));
        this.targetTasks.addTask(
            2,
            new com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction(this, ModFactions.VAMPIRE));
        this.targetTasks.addTask(3, new EntityAIAttackFaction(this, ModFactions.VAMPIRE, false));
    }

    /** Vampires never fight each other, except for barons; players decide for themselves. */
    protected boolean isAlly(EntityLivingBase other) {
        if (other instanceof EntityPlayer) return false;
        if (!Helper.isVampire(other) && !(other instanceof IVampireEntity)) return false;
        return !(this instanceof EntityVampireBaron && other instanceof EntityVampireBaron);
    }

    @Override
    public void setAttackTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
        if (target != null && isAlly(target)) {
            return;
        }
        if (target instanceof net.minecraft.entity.passive.EntityVillager) {
            if (TileEntityTotem.isVillagerProtectedInActiveRaid((net.minecraft.entity.passive.EntityVillager) target)) {
                return;
            }
            // Only thralls of an established vampire village are off-limits outside active raids.
            com.marrybye.neorism.common.tileentity.TileEntityTotem totem = com.marrybye.neorism.common.events.VillageFactionHandler
                .getNearbyTotem(target.worldObj, target.posX, target.posY, target.posZ, 96.0D);
            if (totem != null && totem.getControllingFactionId()
                == com.marrybye.neorism.common.tileentity.TileEntityTotem.FACTION_VAMPIRE) {
                return;
            }
        }
        super.setAttackTarget(target);
    }

    @Override
    public void setRevengeTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
        if (target != null && isAlly(target)) {
            return;
        }
        if (target instanceof net.minecraft.entity.passive.EntityVillager) {
            if (TileEntityTotem.isVillagerProtectedInActiveRaid((net.minecraft.entity.passive.EntityVillager) target)) {
                return;
            }
            com.marrybye.neorism.common.tileentity.TileEntityTotem totem = com.marrybye.neorism.common.events.VillageFactionHandler
                .getNearbyTotem(target.worldObj, target.posX, target.posY, target.posZ, 96.0D);
            if (totem != null && totem.getControllingFactionId()
                == com.marrybye.neorism.common.tileentity.TileEntityTotem.FACTION_VAMPIRE) {
                return;
            }
        }
        super.setRevengeTarget(target);
    }

    @Override
    public boolean attackEntityFrom(net.minecraft.util.DamageSource source, float amount) {
        if (source != null) {
            // Prevent mob-vs-mob friendly fire within vampire faction, but NEVER block player attacks
            Entity attacker = source.getEntity();
            if (attacker instanceof EntityLivingBase && isAlly((EntityLivingBase) attacker)) return false;
            Entity direct = source.getSourceOfDamage();
            if (direct instanceof EntityLivingBase && isAlly((EntityLivingBase) direct)) return false;
        }
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !this.worldObj.isRemote && source != null) {
            EntityLivingBase attacker = resolveLivingAttacker(source);
            if (attacker != null && attacker != this && attacker.isEntityAlive()) {
                if (this.getDistanceSqToEntity(attacker) <= 16.0D && this.canEntityBeSeen(attacker)) {
                    UnreachableTargetTracker.clearIgnore(this, attacker);
                }
                if (!UnreachableTargetTracker.isIgnored(this, attacker)) {
                    EntityLivingBase current = this.getAttackTarget();
                    if (current == null || !current.isEntityAlive()) {
                        this.setAttackTarget(attacker);
                    }
                }
            }
        }
        return hurt;
    }

    private EntityLivingBase resolveLivingAttacker(net.minecraft.util.DamageSource source) {
        Entity entity = source.getEntity();
        if (entity instanceof EntityLivingBase) return (EntityLivingBase) entity;
        Entity direct = source.getSourceOfDamage();
        return direct instanceof EntityLivingBase ? (EntityLivingBase) direct : null;
    }

    public void onDrinkBlood(int amt, float saturationMod) {
        this.bloodLevel = Math.min(this.maxBloodLevel, this.bloodLevel + amt);
        this.addPotionEffect(
            new net.minecraft.potion.PotionEffect(net.minecraft.potion.Potion.regeneration.id, amt * 20, 0));
    }

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getAttributeMap()
            .registerAttribute(SharedMonsterAttributes.attackDamage);
        this.getEntityAttribute(SharedMonsterAttributes.followRange)
            .setBaseValue(35.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.28D);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(4.0D);
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(24.0D * NpcBalance.HEALTH);
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.VAMPIRE;
    }

    @Override
    public EntityLivingBase asEntity() {
        return this;
    }

    @Override
    public boolean isGettingSundamage() {
        if (isIgnoringSundamage() || this.worldObj.isRemote) return false;
        if (this.isPotionActive(com.marrybye.neorism.common.core.ModPotions.sunscreen)) return false;
        if (!this.worldObj.isDaytime()) return false;
        // Same rule as SundamageRegistry: only the overworld sun burns vampires.
        if (this.worldObj.provider.dimensionId != 0) return false;
        if (this.worldObj.isRaining()) return false;
        if (this.isInWater()) return false;

        int x = MathHelper.floor_double(this.posX);
        int y = MathHelper.floor_double(this.posY + 0.5D);
        int z = MathHelper.floor_double(this.posZ);

        // Canonical VampirismBiomes: Vampire Forest has ModEnvironmentAttributes.SUN_DAMAGE = false
        if (com.marrybye.neorism.common.world.gen.ModWorldGen
            .isVampireBiome(this.worldObj.getBiomeGenForCoords(x, z))) {
            return false;
        }
        if (TileEntityFogDiffuser.isEntityProtected(this)) return false;
        if (com.marrybye.neorism.common.tileentity.TileEntityTotem.isEntityProtectedByVampireVillage(this))
            return false;

        return this.worldObj.canBlockSeeTheSky(x, y, z);
    }

    @Override
    public boolean isIgnoringSundamage() {
        return ignoringSundamage;
    }

    public void setIgnoringSundamage(boolean ignoring) {
        this.ignoringSundamage = ignoring;
    }

    @Override
    public boolean wantsBlood() {
        return this.getHealth() < this.getMaxHealth() || this.bloodLevel < (this.maxBloodLevel / 2);
    }

    @Override
    public void onLivingUpdate() {
        this.updateArmSwingProgress();
        super.onLivingUpdate();
        VillageBoundHelper.tickStaleRaidRole(this);

        if (!this.worldObj.isRemote && this.isEntityAlive()) {
            if (this.ticksExisted % 200 == 0 && this.bloodLevel > 0) {
                this.bloodLevel--;
            }
            if (this.isGettingSundamage()) {
                this.setFire(8);
                this.attackEntityFrom(ModDamageSource.SUN_DAMAGE, 2.0F);
                if (this.ticksExisted % 40 == 0) {
                    ModLogger.combat(
                        "Vampire entity %s taking sundamage at (%.1f, %.1f, %.1f)",
                        this.getCommandSenderName(),
                        this.posX,
                        this.posY,
                        this.posZ);
                }
            }
        }
    }

    /** Bosses hit with their full strength. */
    protected float getDamageScale() {
        return NpcBalance.DAMAGE;
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue() * this.getDamageScale();
        boolean flag = target.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(this), damage);
        if (flag) {
            this.swingItem();
        }
        return flag;
    }

    /**
     * Wild vampires despawn normally; guards bound to a village or a structure stay.
     */
    @Override
    protected boolean canDespawn() {
        return !this.hasHome();
    }

    @Override
    protected String getHurtSound() {
        return "game.hostile.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "game.hostile.die";
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        VillageBoundHelper.writeHome(this, tag);
        tag.setBoolean("IgnoringSundamage", this.ignoringSundamage);
        tag.setInteger("BloodLevel", this.bloodLevel);
        tag.setBoolean("NeorismCaptureAttacking", this.isAttackingVillage);
        tag.setBoolean("NeorismCaptureDefending", this.isDefendingVillage);
        ICaptureAttributes info = this.getCaptureInfo();
        if (info instanceof TileEntityTotem) {
            TileEntityTotem totem = (TileEntityTotem) info;
            tag.setBoolean("NeorismCaptureHasTotem", true);
            tag.setInteger("NeorismCaptureX", totem.xCoord);
            tag.setInteger("NeorismCaptureY", totem.yCoord);
            tag.setInteger("NeorismCaptureZ", totem.zCoord);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound tag) {
        super.readEntityFromNBT(tag);
        VillageBoundHelper.readHome(this, tag);
        this.ignoringSundamage = tag.getBoolean("IgnoringSundamage");
        if (tag.hasKey("BloodLevel")) {
            this.bloodLevel = tag.getInteger("BloodLevel");
        }
        this.isAttackingVillage = tag.getBoolean("NeorismCaptureAttacking");
        this.isDefendingVillage = tag.getBoolean("NeorismCaptureDefending");
        if (tag.getBoolean("NeorismCaptureHasTotem")) {
            this.pendingCaptureInfo = true;
            this.pendingCaptureX = tag.getInteger("NeorismCaptureX");
            this.pendingCaptureY = tag.getInteger("NeorismCaptureY");
            this.pendingCaptureZ = tag.getInteger("NeorismCaptureZ");
            this.resolveCaptureInfo();
        }
    }

    private void resolveCaptureInfo() {
        if (this.captureInfo != null || !this.pendingCaptureInfo || this.worldObj == null) return;
        if (!this.worldObj.blockExists(this.pendingCaptureX, this.pendingCaptureY, this.pendingCaptureZ)) return;
        TileEntity te = this.worldObj.getTileEntity(this.pendingCaptureX, this.pendingCaptureY, this.pendingCaptureZ);
        if (te instanceof TileEntityTotem) {
            this.captureInfo = (TileEntityTotem) te;
            this.pendingCaptureInfo = false;
        } else {
            this.pendingCaptureInfo = false;
            this.isAttackingVillage = false;
            this.isDefendingVillage = false;
        }
    }

    @Override
    public boolean getCanSpawnHere() {
        return this.worldObj.difficultySetting != net.minecraft.world.EnumDifficulty.PEACEFUL
            && !this.isGettingSundamage()
            && isValidLightLevel()
            && super.getCanSpawnHere();
    }

    /**
     * Canonical port of VampireBaseEntity.getCanSpawnHereRestricted & spawnPredicateVampire:
     * Checks if light level is dark enough, OR if inside Vampire Forest on Cursed Grass / Cursed Earth.
     */
    protected boolean isValidLightLevel() {
        int x = MathHelper.floor_double(this.posX);
        int y = MathHelper.floor_double(this.boundingBox.minY);
        int z = MathHelper.floor_double(this.posZ);

        if (com.marrybye.neorism.common.world.gen.ModWorldGen.isVampireBiome(this.worldObj.getBiomeGenForCoords(x, z))
            || TileEntityFogDiffuser.isEntityProtected(this)) {
            net.minecraft.block.Block below = this.worldObj.getBlock(x, y - 1, z);
            if (below == com.marrybye.neorism.common.core.ModBlocks.cursedGrass
                || below == com.marrybye.neorism.common.core.ModBlocks.cursedEarth
                || below == net.minecraft.init.Blocks.grass
                || below == net.minecraft.init.Blocks.dirt) {
                return true;
            }
        }

        if (this.worldObj.getSavedLightValue(net.minecraft.world.EnumSkyBlock.Sky, x, y, z) > this.rand.nextInt(32)) {
            return false;
        }
        int light = this.worldObj.getBlockLightValue(x, y, z);
        return light <= 7;
    }

    @Override
    public void attackVillage(ICaptureAttributes totem) {
        this.captureInfo = totem;
        this.pendingCaptureInfo = false;
        this.isAttackingVillage = true;
        this.isDefendingVillage = false;
    }

    @Override
    public void defendVillage(ICaptureAttributes totem) {
        this.captureInfo = totem;
        this.pendingCaptureInfo = false;
        this.isDefendingVillage = true;
        this.isAttackingVillage = false;
    }

    @Override
    public ICaptureAttributes getCaptureInfo() {
        resolveCaptureInfo();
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
        this.pendingCaptureInfo = false;
        this.isAttackingVillage = false;
        this.isDefendingVillage = false;
    }
}
