package com.marrybye.neorism.common.entity.hunter;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.VillageBoundHelper;
import com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction;
import com.marrybye.neorism.common.entity.ai.EntityAIMoveToTotem;
import com.marrybye.neorism.common.entity.ai.EntityAINpcMeleeAttack;
import com.marrybye.neorism.common.entity.ai.UnreachableTargetTracker;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Base class for all vampire hunter NPCs and patrol mobs.
 * Allied with human hunters, attacks vampires on sight, participates in village capture raids.
 */
public abstract class EntityHunterBase extends EntityCreature implements IHunterEntity, IVillageCaptureEntity {

    /** Hunters around a place that keep more from spawning there. */
    private static final int MAX_NEARBY = 3;

    private ICaptureAttributes captureInfo;
    private boolean isAttackingVillage;
    private boolean isDefendingVillage;
    private boolean pendingCaptureInfo;
    private int pendingCaptureX;
    private int pendingCaptureY;
    private int pendingCaptureZ;

    public EntityHunterBase(World world) {
        super(world);
        this.experienceValue = 6;
        this.setupAI();
    }

    protected void setupAI() {
        this.getNavigator()
            .setEnterDoors(true);
        this.getNavigator()
            .setBreakDoors(true);
        this.getNavigator()
            .setAvoidsWater(true);
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOpenDoorAndGate(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOvercomeObstacle(this));
        this.tasks.addTask(2, new EntityAINpcMeleeAttack(this, 1.15D));
        this.tasks.addTask(3, new EntityAIMoveToTotem(this));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(5, new EntityAIWander(this, 0.9D));
        this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));

        // Raid targets have top priority; ordinary attackers are handled as self-defence fallback.
        this.targetTasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIVillageCapture(this));
        this.targetTasks.addTask(
            2,
            new com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction(this, ModFactions.HUNTER));
        this.targetTasks.addTask(3, new EntityAIAttackFaction(this, ModFactions.HUNTER, false));
    }

    @Override
    public void setAttackTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
        if (target != null && !(target instanceof net.minecraft.entity.player.EntityPlayer)
            && (target instanceof IHunterEntity || Helper.isHunter(target))) {
            return;
        }
        super.setAttackTarget(target);
    }

    @Override
    public void setRevengeTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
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

    @Override
    protected boolean isAIEnabled() {
        return true;
    }

    @Override
    public void onLivingUpdate() {
        this.updateArmSwingProgress();
        super.onLivingUpdate();
        VillageBoundHelper.tickStaleRaidRole(this);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getAttributeMap()
            .registerAttribute(SharedMonsterAttributes.attackDamage);
        this.getEntityAttribute(SharedMonsterAttributes.followRange)
            .setBaseValue(30.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.28D * NpcBalance.SPEED);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(4.5D);
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(26.0D * NpcBalance.HEALTH);
    }

    /** Hunters are no {@code IMob}, so without this no mob cap ever limits them. They share the one of monsters. */
    @Override
    public boolean isCreatureType(EnumCreatureType type, boolean forSpawnCount) {
        return forSpawnCount && type == EnumCreatureType.monster || super.isCreatureType(type, forSpawnCount);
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
        float damage = NpcBalance.getHitDamage(this);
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
        // Daylight does not stop or burn hunters, so without a limit they would take every free place of the day.
        if (this.worldObj.getEntitiesWithinAABB(EntityHunterBase.class, this.boundingBox.expand(64.0D, 32.0D, 64.0D))
            .size() >= MAX_NEARBY) {
            return false;
        }
        net.minecraft.block.Block below = this.worldObj.getBlock(x, y - 1, z);
        // Surface only: compare with the real terrain height, not a fixed level, so tall worlds work as well.
        return y >= this.worldObj.getTopSolidOrLiquidBlock(x, z)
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
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        VillageBoundHelper.writeHome(this, tag);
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
