package com.marrybye.neorism.common.entity.vampire;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModDamageSource;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.tileentity.TileEntityFogDiffuser;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Hostile flying blood bat that swoops from the shadows, bites victims, and restores health.
 */
public class EntityBloodBat extends EntityBat implements IVampireEntity, IMob {

    /** Any weapon kills the bat with one good hit: it is hard enough to hit, and it comes in groups. */
    private static final double MAX_HEALTH = 3.0D;

    private ChunkCoordinates spawnPosition;
    private EntityLivingBase attackTarget;
    private int biteCooldown = 0;
    private int targetSearchCooldown = 0;
    private int scatterTicks = 0;
    private double scatterVx = 0.0D;
    private double scatterVy = 0.0D;
    private double scatterVz = 0.0D;
    private int flybyTicks = 0;
    private double flybyVx = 0.0D;
    private double flybyVy = 0.0D;
    private double flybyVz = 0.0D;

    public void startSwarmScatter(double vx, double vy, double vz, int ticks) {
        this.scatterVx = vx;
        this.scatterVy = vy;
        this.scatterVz = vz;
        this.scatterTicks = ticks;
        this.attackTarget = null;
    }

    public EntityBloodBat(World world) {
        super(world);
        this.setSize(0.5F, 0.9F);
        this.setIsBatHanging(false);
        this.experienceValue = 4;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(MAX_HEALTH);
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
        if (this.worldObj.isRemote || !this.worldObj.isDaytime()) return false;
        if (this.worldObj.isRaining()) return false;
        if (this.isInWater()) return false;
        if (this.isPotionActive(com.marrybye.neorism.common.core.ModPotions.sunscreen)) return false;
        if (TileEntityFogDiffuser.isEntityProtected(this)) return false;
        if (com.marrybye.neorism.common.tileentity.TileEntityTotem.isEntityProtectedByVampireVillage(this))
            return false;
        int x = MathHelper.floor_double(this.posX);
        int y = MathHelper.floor_double(this.posY);
        int z = MathHelper.floor_double(this.posZ);
        if (com.marrybye.neorism.common.world.gen.ModWorldGen
            .isVampireBiome(this.worldObj.getBiomeGenForCoords(x, z))) {
            return false;
        }
        return this.worldObj.canBlockSeeTheSky(x, y, z);
    }

    @Override
    public boolean isIgnoringSundamage() {
        return false;
    }

    @Override
    public boolean wantsBlood() {
        return this.getHealth() < this.getMaxHealth();
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        boolean hurt = super.attackEntityFrom(source, amount);
        if (hurt && !this.worldObj.isRemote && source != null && source.getEntity() instanceof EntityLivingBase) {
            EntityLivingBase attacker = (EntityLivingBase) source.getEntity();
            if (attacker instanceof EntityPlayer && ((EntityPlayer) attacker).capabilities.isCreativeMode) {
                return hurt;
            }
            if (attacker != this && attacker.isEntityAlive() && !Helper.isVampire(attacker)) {
                this.attackTarget = attacker;
            }
        }
        return hurt;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.getIsBatHanging()) {
            this.setIsBatHanging(false);
        }
        if (biteCooldown > 0) {
            biteCooldown--;
        }
        if (!this.worldObj.isRemote) {
            long expireTick = this.getEntityData()
                .getLong("NeorismBatExpire");
            if (expireTick > 0L && this.worldObj.getTotalWorldTime() >= expireTick) {
                Helper.spawnParticles(
                    this.worldObj,
                    "smoke",
                    this.posX,
                    this.posY + 0.3D,
                    this.posZ,
                    4,
                    0.2D,
                    0.2D,
                    0.2D,
                    0.01D);
                this.setDead();
                return;
            }
            if (isGettingSundamage()) {
                this.setFire(4);
                this.attackEntityFrom(ModDamageSource.SUN_DAMAGE, 1.5F);
            }
        }
    }

    @Override
    protected void updateAITasks() {
        // Override vanilla EntityBat.updateAITasks() completely so random bat wandering/hanging
        // never overwrites our combat swooping motion.
        if (this.worldObj.isRemote) return;
        // The replaced method also despawns the mob. Without this the bats stay forever and fill the monster cap.
        ++this.entityAge;
        this.despawnEntity();
        if (this.isDead) return;
        this.setIsBatHanging(false);

        // Initial radial swarm scatter when summoned by a Baron so bats spread out before picking individual targets.
        if (this.scatterTicks > 0) {
            this.scatterTicks--;
            this.motionX += (this.scatterVx - this.motionX) * 0.4D;
            this.motionY += (this.scatterVy - this.motionY) * 0.4D;
            this.motionZ += (this.scatterVz - this.motionZ) * 0.4D;
            float yaw = (float) (Math.atan2(this.motionZ, this.motionX) * 180.0D / Math.PI) - 90.0F;
            this.rotationYaw += MathHelper.wrapAngleTo180_float(yaw - this.rotationYaw);
            return;
        }

        // Drop creative players immediately if targeted
        if (attackTarget instanceof EntityPlayer && ((EntityPlayer) attackTarget).capabilities.isCreativeMode) {
            attackTarget = null;
        }

        // Gentle boid separation so multiple blood bats never clump into a single point
        applySwarmSeparation();

        // Post-strike flyby pass: fly past the target and bank away to give breathing room before turning back
        if (this.flybyTicks > 0) {
            this.flybyTicks--;
            this.motionX += (this.flybyVx - this.motionX) * 0.25D;
            this.motionY += (this.flybyVy - this.motionY) * 0.25D;
            this.motionZ += (this.flybyVz - this.motionZ) * 0.25D;
            float yaw = (float) (Math.atan2(this.motionZ, this.motionX) * 180.0D / Math.PI) - 90.0F;
            this.rotationYaw += MathHelper.wrapAngleTo180_float(yaw - this.rotationYaw);
            return;
        }

        if (targetSearchCooldown > 0) {
            targetSearchCooldown--;
        }
        if (attackTarget == null || !attackTarget.isEntityAlive()
            || attackTarget.isDead
            || this.getDistanceSqToEntity(attackTarget) > 400.0D) {
            attackTarget = null;
            if (targetSearchCooldown <= 0) {
                targetSearchCooldown = 12;
                findNewTarget();
            }
        } else if (targetSearchCooldown <= 0) {
            targetSearchCooldown = 20;
            findNewTarget();
        }

        if (attackTarget != null) {
            double dx = attackTarget.posX - this.posX;
            double dy = (attackTarget.posY + attackTarget.height * 0.65D) - this.posY;
            double dz = attackTarget.posZ - this.posZ;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

            if (dist > 0.2D) {
                double speed = 0.36D;
                this.motionX += (dx / dist * speed - this.motionX) * 0.32D;
                this.motionY += (dy / dist * speed - this.motionY) * 0.32D;
                this.motionZ += (dz / dist * speed - this.motionZ) * 0.32D;
                float yaw = (float) (Math.atan2(dz, dx) * 180.0D / Math.PI) - 90.0F;
                this.rotationYaw += MathHelper.wrapAngleTo180_float(yaw - this.rotationYaw);
            }

            if ((dist < 2.0D || this.boundingBox.expand(0.6D, 0.6D, 0.6D)
                .intersectsWith(attackTarget.boundingBox)) && biteCooldown <= 0) {
                biteCooldown = 36;
                boolean hit = attackTarget
                    .attackEntityFrom(DamageSource.causeMobDamage(this), 3.5F * NpcBalance.DAMAGE);
                if (hit) {
                    this.heal(2.0F);
                    ModSounds.playAtEntity(this, ModSounds.BITE, 0.8F, 1.2F);
                    ModLogger.combat(
                        "Blood Bat %s bit %s (healed +2.0 HP)",
                        this.getCommandSenderName(),
                        attackTarget.getCommandSenderName());
                }
                // Continue flying past the target on a deflected arc before turning around for the next swoop
                double baseAngle = Math.atan2(dz, dx) + (this.rand.nextDouble() - 0.5D) * 1.1D;
                this.flybyVx = Math.cos(baseAngle) * 0.42D;
                this.flybyVy = 0.16D + this.rand.nextDouble() * 0.14D;
                this.flybyVz = Math.sin(baseAngle) * 0.42D;
                this.flybyTicks = 28 + this.rand.nextInt(16);
            }
        } else {
            // Random fluttering flight when no enemies nearby
            if (this.spawnPosition != null
                && (!this.worldObj.isAirBlock(this.spawnPosition.posX, this.spawnPosition.posY, this.spawnPosition.posZ)
                    || this.spawnPosition.posY < 1)) {
                this.spawnPosition = null;
            }

            if (this.spawnPosition == null || this.rand.nextInt(30) == 0
                || this.spawnPosition.getDistanceSquared((int) this.posX, (int) this.posY, (int) this.posZ) < 4.0F) {
                this.spawnPosition = new ChunkCoordinates(
                    (int) this.posX + this.rand.nextInt(7) - this.rand.nextInt(7),
                    (int) this.posY + this.rand.nextInt(6) - 2,
                    (int) this.posZ + this.rand.nextInt(7) - this.rand.nextInt(7));
            }

            double dx = (double) this.spawnPosition.posX + 0.5D - this.posX;
            double dy = (double) this.spawnPosition.posY + 0.1D - this.posY;
            double dz = (double) this.spawnPosition.posZ + 0.5D - this.posZ;
            this.motionX += (Math.signum(dx) * 0.4D - this.motionX) * 0.12D;
            this.motionY += (Math.signum(dy) * 0.5D - this.motionY) * 0.12D;
            this.motionZ += (Math.signum(dz) * 0.4D - this.motionZ) * 0.12D;
            float yaw = (float) (Math.atan2(this.motionZ, this.motionX) * 180.0D / Math.PI) - 90.0F;
            this.rotationYaw += MathHelper.wrapAngleTo180_float(yaw - this.rotationYaw);
            this.moveForward = 0.5F;
        }
    }

    private void applySwarmSeparation() {
        for (Object obj : this.worldObj
            .getEntitiesWithinAABB(EntityBloodBat.class, this.boundingBox.expand(2.0D, 1.5D, 2.0D))) {
            EntityBloodBat other = (EntityBloodBat) obj;
            if (other == this || !other.isEntityAlive()) continue;
            double sx = this.posX - other.posX;
            double sy = this.posY - other.posY;
            double sz = this.posZ - other.posZ;
            double dSq = sx * sx + sy * sy + sz * sz;
            if (dSq > 0.0001D && dSq < 4.0D) {
                double d = Math.sqrt(dSq);
                double push = (2.0D - d) * 0.05D;
                this.motionX += (sx / d) * push;
                this.motionY += (sy / d) * push * 0.6D;
                this.motionZ += (sz / d) * push;
            }
        }
    }

    private void findNewTarget() {
        java.util.List<EntityLivingBase> candidates = new java.util.ArrayList<EntityLivingBase>();
        final java.util.Map<EntityLivingBase, Double> scores = new java.util.HashMap<EntityLivingBase, Double>();
        for (Object obj : this.worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, this.boundingBox.expand(20.0D, 10.0D, 20.0D))) {
            EntityLivingBase living = (EntityLivingBase) obj;
            if (living == this || !living.isEntityAlive() || Helper.isVampire(living)) continue;
            // Always ignore Creative-mode players BEFORE checking Helper.isHunter (which matches Hunter players too!)
            if (living instanceof EntityPlayer && ((EntityPlayer) living).capabilities.isCreativeMode) continue;
            if (living instanceof net.minecraft.entity.passive.EntityVillager
                && com.marrybye.neorism.common.tileentity.TileEntityTotem
                    .isVillagerProtectedInActiveRaid((net.minecraft.entity.passive.EntityVillager) living)) {
                continue;
            }

            double distSq = this.getDistanceSqToEntity(living);
            double priorityWeight = -1.0D;
            if (Helper.isHunter(living)
                || living instanceof com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary) {
                priorityWeight = 0.5D;
            } else if (living instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) living;
                if (!player.capabilities.isCreativeMode && !Helper.appearsAsVampire(player, this)) {
                    priorityWeight = 0.7D;
                }
            } else {
                ExtendedCreature ext = ExtendedCreature.get(living);
                if (ext != null && ext.canBeBitten(this)) {
                    priorityWeight = 2.0D;
                }
            }
            if (priorityWeight > 0.0D) {
                scores.put(living, Double.valueOf(distSq * priorityWeight));
                candidates.add(living);
            }
        }
        if (candidates.isEmpty()) return;
        java.util.Collections.sort(candidates, new java.util.Comparator<EntityLivingBase>() {

            @Override
            public int compare(EntityLivingBase a, EntityLivingBase b) {
                return Double.compare(scores.get(a), scores.get(b));
            }
        });
        // Pick among the top 3 nearest targets when acquiring a fresh target so swarm bats fan out across enemies.
        EntityLivingBase chosen = this.attackTarget == null
            ? candidates.get(this.rand.nextInt(Math.min(3, candidates.size())))
            : candidates.get(0);
        if (this.attackTarget == null || !this.attackTarget.isEntityAlive()
            || this.getDistanceSqToEntity(chosen) < this.getDistanceSqToEntity(this.attackTarget) * 0.6D) {
            this.attackTarget = chosen;
        }
    }

    @Override
    public boolean getCanSpawnHere() {
        int x = MathHelper.floor_double(this.posX);
        int z = MathHelper.floor_double(this.posZ);
        net.minecraft.world.biome.BiomeGenBase biome = this.worldObj.getBiomeGenForCoords(x, z);
        if (Helper.isVampireBiome(biome)) {
            return this.worldObj.checkNoEntityCollision(this.boundingBox)
                && this.worldObj.getCollidingBoundingBoxes(this, this.boundingBox)
                    .isEmpty();
        }
        return super.getCanSpawnHere();
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        if (this.rand.nextInt(2) == 0) {
            this.dropItem(ModItems.vampireFang, 1);
        }
    }

    @Override
    protected String getLivingSound() {
        return "mob.bat.idle";
    }

    @Override
    protected String getHurtSound() {
        return "mob.bat.hurt";
    }

    @Override
    protected String getDeathSound() {
        return "mob.bat.death";
    }
}
