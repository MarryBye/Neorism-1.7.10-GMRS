package com.marrybye.neorism.common.entity.neutral;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.VillageBoundHelper;
import com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction;
import com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction;
import com.marrybye.neorism.common.entity.ai.EntityAIMoveToTotem;
import com.marrybye.neorism.common.entity.ai.EntityAINpcMeleeAttack;
import com.marrybye.neorism.common.entity.ai.EntityAIVillageCapture;
import com.marrybye.neorism.common.entity.ai.UnreachableTargetTracker;
import com.marrybye.neorism.common.tileentity.TileEntityTotem;
import com.marrybye.neorism.common.util.Helper;

import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * Neutral village mercenary: a paid village defender that is neither a hunter nor a vampire.
 * Basic mercenaries carry a pitchfork; veterans carry an iron sword and have improved stats.
 * Participates in village capture raids as a defender and maintains a peacetime village garrison.
 */
public class EntityNeutralMercenary extends EntityCreature implements IVillageCaptureEntity {

    private static final int DATA_SKIN = 20;
    private static final int DATA_VETERAN = 21;

    private ICaptureAttributes captureInfo;
    private boolean isAttackingVillage;
    private boolean isDefendingVillage;
    private boolean pendingCaptureInfo;
    private int pendingCaptureX;
    private int pendingCaptureY;
    private int pendingCaptureZ;

    public EntityNeutralMercenary(World world) {
        super(world);
        this.experienceValue = 8;
        this.setSize(0.6F, 1.9F);
        this.setupAI();
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(DATA_SKIN, (byte) this.rand.nextInt(4));
        this.dataWatcher.addObject(DATA_VETERAN, (byte) 0);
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

        this.targetTasks.addTask(1, new EntityAIVillageCapture(this));
        this.targetTasks.addTask(2, new EntityAIHurtByTargetFaction(this, ModFactions.NEUTRAL));
        this.targetTasks.addTask(3, new EntityAIAttackFaction(this, ModFactions.NEUTRAL, false));
    }

    @Override
    public void setAttackTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
        super.setAttackTarget(target);
    }

    @Override
    public void setRevengeTarget(EntityLivingBase target) {
        if (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode) {
            return;
        }
        super.setRevengeTarget(target);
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
            .setBaseValue(32.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.29D);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(3.5D);
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(22.0D * NpcBalance.HEALTH);
    }

    public int getSkinType() {
        return this.dataWatcher.getWatchableObjectByte(DATA_SKIN) & 0xFF;
    }

    public void setSkinType(int skin) {
        this.dataWatcher.updateObject(DATA_SKIN, (byte) (Math.abs(skin) % 4));
    }

    public boolean isVeteran() {
        return this.dataWatcher.getWatchableObjectByte(DATA_VETERAN) != 0;
    }

    public void setVeteran(boolean veteran) {
        this.dataWatcher.updateObject(DATA_VETERAN, (byte) (veteran ? 1 : 0));
        if (!this.worldObj.isRemote) {
            this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
                .setBaseValue((veteran ? 34.0D : 22.0D) * NpcBalance.HEALTH);
            this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
                .setBaseValue(veteran ? 5.0D : 3.5D);
            this.setHealth(this.getMaxHealth());
            if (veteran) {
                this.setCurrentItemOrArmor(0, new ItemStack(net.minecraft.init.Items.iron_sword));
            } else {
                this.setCurrentItemOrArmor(0, new ItemStack(ModItems.pitchfork));
            }
            this.equipmentDropChances[0] = 0.0F;
        }
    }

    @Override
    public IEntityLivingData onSpawnWithEgg(IEntityLivingData data) {
        data = super.onSpawnWithEgg(data);
        if (!this.worldObj.isRemote) {
            this.setSkinType(this.rand.nextInt(4));
            this.setVeteran(this.isVeteran());
        }
        return data;
    }

    @Override
    protected String getLivingSound() {
        return "mob.villager.idle";
    }

    @Override
    protected String getHurtSound() {
        return "mob.villager.hit";
    }

    @Override
    protected String getDeathSound() {
        return "mob.villager.death";
    }

    @Override
    protected boolean canDespawn() {
        return !this.hasHome();
    }

    @Override
    public boolean getCanSpawnHere() {
        if (this.worldObj.difficultySetting == net.minecraft.world.EnumDifficulty.PEACEFUL) return false;
        int x = net.minecraft.util.MathHelper.floor_double(this.posX);
        int y = net.minecraft.util.MathHelper.floor_double(this.boundingBox.minY);
        int z = net.minecraft.util.MathHelper.floor_double(this.posZ);
        return this.worldObj.getBlock(x, y - 1, z)
            .getMaterial()
            .isSolid() && this.worldObj.isAirBlock(x, y, z)
            && this.worldObj.isAirBlock(x, y + 1, z)
            && super.getCanSpawnHere();
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue() * NpcBalance.DAMAGE;
        boolean flag = target.attackEntityFrom(DamageSource.causeMobDamage(this), damage);
        if (flag) {
            this.swingItem();
        }
        return flag;
    }

    private EntityLivingBase resolveLivingAttacker(DamageSource source) {
        if (source == null) return null;
        Entity entity = source.getEntity();
        if (entity instanceof EntityLivingBase) return (EntityLivingBase) entity;
        Entity direct = source.getSourceOfDamage();
        return direct instanceof EntityLivingBase ? (EntityLivingBase) direct : null;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        EntityLivingBase livingAttacker = resolveLivingAttacker(source);
        if (livingAttacker != null && !(livingAttacker instanceof EntityPlayer)) {
            // Neutral mercenaries never hurt each other.
            if (livingAttacker instanceof EntityNeutralMercenary) {
                return false;
            }
            ICaptureAttributes info = this.getCaptureInfo();
            boolean activeRaid = info instanceof TileEntityTotem && ((TileEntityTotem) info).isRaidActive();
            if (activeRaid) {
                TileEntityTotem totem = (TileEntityTotem) info;
                int selfSide = totem.getRaidSide(this);
                int attackerSide = totem.getRaidSide(livingAttacker);
                if (selfSide != 0 && selfSide == attackerSide) {
                    return false;
                }
            } else {
                // Outside raids neutral mercenaries are allied with hunters and neutral/hunter golems.
                if (livingAttacker instanceof IHunterEntity || Helper.isHunter(livingAttacker)) {
                    return false;
                }
                if (livingAttacker instanceof net.minecraft.entity.monster.EntityIronGolem
                    && com.marrybye.neorism.common.entity.ai.EntityAIGolemDefense
                        .getGolemFaction((net.minecraft.entity.monster.EntityIronGolem) livingAttacker)
                        != TileEntityTotem.FACTION_VAMPIRE) {
                    return false;
                }
            }
        }
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !this.worldObj.isRemote && source != null) {
            if (livingAttacker != null && livingAttacker != this && livingAttacker.isEntityAlive()) {
                if (this.getDistanceSqToEntity(livingAttacker) <= 16.0D && this.canEntityBeSeen(livingAttacker)) {
                    UnreachableTargetTracker.clearIgnore(this, livingAttacker);
                }
                if (!UnreachableTargetTracker.isIgnored(this, livingAttacker)) {
                    EntityLivingBase current = this.getAttackTarget();
                    if (current == null || !current.isEntityAlive()) {
                        this.setAttackTarget(livingAttacker);
                    }
                }
            }
        }
        return hurt;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound tag) {
        super.writeEntityToNBT(tag);
        VillageBoundHelper.writeHome(this, tag);
        tag.setByte("MercenarySkin", (byte) this.getSkinType());
        tag.setBoolean("MercenaryVeteran", this.isVeteran());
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
        if (tag.hasKey("MercenarySkin")) {
            this.setSkinType(tag.getByte("MercenarySkin") & 0xFF);
        }
        boolean veteran = tag.getBoolean("MercenaryVeteran");
        this.dataWatcher.updateObject(DATA_VETERAN, (byte) (veteran ? 1 : 0));
        if (!this.worldObj.isRemote && this.getEquipmentInSlot(0) == null) {
            this.setCurrentItemOrArmor(
                0,
                new ItemStack(veteran ? net.minecraft.init.Items.iron_sword : ModItems.pitchfork));
            this.equipmentDropChances[0] = 0.0F;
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
    public IFaction getFaction() {
        return ModFactions.NEUTRAL;
    }

    @Override
    public EntityLivingBase asEntity() {
        return this;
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
        ICaptureAttributes info = this.getCaptureInfo();
        return info != null ? info.getVillageArea() : null;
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
