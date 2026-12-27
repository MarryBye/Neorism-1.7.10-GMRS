package com.marrybye.neorism.common.entity.vampire;

import java.util.Random;

import net.minecraft.command.IEntitySelector;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.marrybye.neorism.common.core.ModItems;
import com.marrybye.neorism.common.entity.NpcBalance;
import com.marrybye.neorism.common.entity.ai.EntityAIHurtByTargetFaction;
import com.marrybye.neorism.common.entity.ai.EntityAINpcMeleeAttack;
import com.marrybye.neorism.common.entity.projectile.EntityDarkBloodProjectile;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Vampire Baron miniboss found in ancient crypts and dark spruce groves.
 * Casts dark blood projectiles, scales across levels 0-4, and drops corresponding pure blood tiers.
 */
public class EntityVampireBaron extends EntityVampireBase {

    public static final int MAX_LEVEL = 4;
    private static final int WATCHER_LEVEL = 20;
    private static final int WATCHER_LADY = 21;
    private static final int WATCHER_ENRAGED = 22;

    public static final int ABILITY_NONE = 0;
    public static final int ABILITY_BAT_SWARM = 1;
    public static final int ABILITY_BLOOD_SIPHON = 2;
    public static final int ABILITY_SHADOW_DASH = 3;
    public static final int ABILITY_VAMPIRE_RAGE = 4;

    private int specialAbility = ABILITY_NONE;
    private int abilityCooldown = 80;
    private int castCooldown = 40;
    private String baronBaseName = null;

    private static final String[] DEFAULT_MALE_FIRST_NAMES = { "Vlad", "Viktor", "Cassian", "Lucien", "Alister",
        "Vincent", "Damian", "Morbius", "Balthazar", "Gabriel", "Radu", "Roderick", "Valerius", "Malakar",
        "Cornelius" };

    private static final String[] DEFAULT_FEMALE_FIRST_NAMES = { "Carmilla", "Elizabetha", "Lenora", "Seraphina",
        "Morvenna", "Isolde", "Rosalind", "Lilith", "Vanessa", "Vivienne", "Aurelia", "Selena", "Dorothea", "Eleonora",
        "Morgana" };

    private static final String[] DEFAULT_PARTICLES = { "von", "de", "van", "zu", "de la", "du" };

    private static final String[] DEFAULT_SURNAMES = { "Dracula", "Tepes", "Bathory", "Karnstein", "Corvinus",
        "Ravenloft", "Karstein", "Sanguis", "Nightshade", "Blackwood", "Shadowend", "Mortis", "Vane", "Malmort",
        "Bloodworth" };

    private static String[] localizedList(String key, String[] fallback) {
        String raw = StatCollector.translateToLocal(key);
        if (raw == null || raw.isEmpty() || key.equals(raw)) return fallback;
        String[] parts = raw.split("\\|");
        return parts.length > 0 ? parts : fallback;
    }

    public EntityVampireBaron(World world) {
        super(world);
        this.setSize(0.7F, 2.1F);
        this.experienceValue = 35;
        this.setAlwaysRenderNameTag(true);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataWatcher.addObject(WATCHER_LEVEL, Integer.valueOf(0));
        this.dataWatcher.addObject(WATCHER_LADY, Byte.valueOf((byte) 0));
        this.dataWatcher.addObject(WATCHER_ENRAGED, Byte.valueOf((byte) 0));
    }

    public void generateBaronName() {
        boolean lady = isLady();
        String[] firstNames = lady
            ? localizedList("entity.neorism.vampire_baron.female_names", DEFAULT_FEMALE_FIRST_NAMES)
            : localizedList("entity.neorism.vampire_baron.male_names", DEFAULT_MALE_FIRST_NAMES);
        String[] particles = localizedList("entity.neorism.vampire_baron.particles", DEFAULT_PARTICLES);
        String[] surnames = localizedList("entity.neorism.vampire_baron.surnames", DEFAULT_SURNAMES);
        String firstName = firstNames[this.rand.nextInt(firstNames.length)];
        String surname = surnames[this.rand.nextInt(surnames.length)];

        StringBuilder sb = new StringBuilder();
        String titleKey = lady ? "entity.neorism.vampire_baron.title.female"
            : "entity.neorism.vampire_baron.title.male";
        String title = StatCollector.translateToLocal(titleKey);
        if (title == null || title.isEmpty() || titleKey.equals(title)) {
            title = lady ? "Baroness" : "Baron";
        }
        sb.append(title)
            .append(" ");
        sb.append(firstName)
            .append(" ");
        if (this.rand.nextFloat() < 0.45F) {
            String particle = particles[this.rand.nextInt(particles.length)];
            sb.append(particle)
                .append(" ");
        }
        sb.append(surname);
        this.baronBaseName = sb.toString();
        updateCustomNameTag();
    }

    public void updateCustomNameTag() {
        if (this.baronBaseName == null) {
            generateBaronName();
            return;
        }
        int displayLevel = getEntityLevel() + 1; // 1 to 5
        String suffixKey = "entity.neorism.vampire_baron.level_suffix";
        String displayName = StatCollector.translateToLocalFormatted(suffixKey, this.baronBaseName, displayLevel);
        if (displayName == null || displayName.isEmpty() || displayName.startsWith(suffixKey)) {
            displayName = this.baronBaseName + " (Lvl. " + displayLevel + ")";
        }
        this.setCustomNameTag(displayName);
        this.setAlwaysRenderNameTag(true);
    }

    @Override
    protected void setupAI() {
        this.getNavigator()
            .setEnterDoors(true);
        this.getNavigator()
            .setBreakDoors(true);
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOpenDoorAndGate(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIOvercomeObstacle(this));
        this.tasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAISunFlee(this, 1.25D));
        this.tasks.addTask(2, new EntityAINpcMeleeAttack(this, 1.15D));
        this.tasks.addTask(3, new com.marrybye.neorism.common.entity.ai.EntityAIMoveToTotem(this));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(5, new EntityAIWander(this, 0.7D));
        this.tasks.addTask(6, new EntityAIWatchClosest(this, EntityPlayer.class, 10.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));

        this.targetTasks.addTask(1, new com.marrybye.neorism.common.entity.ai.EntityAIVillageCapture(this));
        this.targetTasks
            .addTask(2, new EntityAIHurtByTargetFaction(this, com.marrybye.neorism.common.core.ModFactions.VAMPIRE));
        this.targetTasks.addTask(
            3,
            new com.marrybye.neorism.common.entity.ai.EntityAIAttackFaction(
                this,
                com.marrybye.neorism.common.core.ModFactions.VAMPIRE,
                false));
        this.targetTasks.addTask(
            4,
            new EntityAINearestAttackableTarget(this, EntityPlayer.class, 0, true, false, new IEntitySelector() {

                @Override
                public boolean isEntityApplicable(Entity entity) {
                    if (entity instanceof EntityPlayer) {
                        EntityPlayer player = (EntityPlayer) entity;
                        if (player.capabilities.isCreativeMode) return false;
                        int pLevel = Helper.getLevel(player);
                        return (pLevel - 8) / 2.0F - getEntityLevel() <= 0;
                    }
                    return false;
                }
            }));
        this.targetTasks.addTask(
            5,
            new EntityAINearestAttackableTarget(this, EntityVampireBaron.class, 0, true, false, new IEntitySelector() {

                @Override
                public boolean isEntityApplicable(Entity entity) {
                    // Do not fight allied Barons during a village raid.
                    return !EntityVampireBaron.this.isAttackingVillage()
                        && !EntityVampireBaron.this.isDefendingVillage();
                }
            }));
    }

    public int getEntityLevel() {
        return MathHelper.clamp_int(this.dataWatcher.getWatchableObjectInt(WATCHER_LEVEL), 0, MAX_LEVEL);
    }

    public void setEntityLevel(int level) {
        int clamped = MathHelper.clamp_int(level, 0, MAX_LEVEL);
        this.dataWatcher.updateObject(WATCHER_LEVEL, Integer.valueOf(clamped));
        this.experienceValue = 20 + 5 * clamped;
        this.updateAttributesForLevel(true);
        this.updateCustomNameTag();
    }

    public boolean isLady() {
        return this.dataWatcher.getWatchableObjectByte(WATCHER_LADY) != 0;
    }

    public void setLady(boolean lady) {
        this.dataWatcher.updateObject(WATCHER_LADY, Byte.valueOf((byte) (lady ? 1 : 0)));
        if (this.baronBaseName != null) {
            this.generateBaronName();
        }
    }

    public boolean isEnraged() {
        return this.dataWatcher.getWatchableObjectByte(WATCHER_ENRAGED) != 0;
    }

    public void setEnraged(boolean enraged) {
        this.dataWatcher.updateObject(WATCHER_ENRAGED, Byte.valueOf((byte) (enraged ? 1 : 0)));
    }

    @Override
    public void setAttackTarget(EntityLivingBase target) {
        super.setAttackTarget(target);
        this.setEnraged(target != null);
    }

    @Override
    protected float getHitDamage() {
        return (float) this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .getAttributeValue();
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(150.0D);
        this.getEntityAttribute(SharedMonsterAttributes.movementSpeed)
            .setBaseValue(0.30D);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(8.0D);
        this.getEntityAttribute(SharedMonsterAttributes.knockbackResistance)
            .setBaseValue(0.5D);
    }

    public void updateAttributesForLevel(boolean fullHeal) {
        int lvl = getEntityLevel();
        double hp = 120.0D + lvl * 25.0D;
        double dmg = 7.0D + lvl * 2.0D;
        this.getEntityAttribute(SharedMonsterAttributes.maxHealth)
            .setBaseValue(hp);
        this.getEntityAttribute(SharedMonsterAttributes.attackDamage)
            .setBaseValue(dmg);
        if (fullHeal || this.getHealth() <= 0.0F) {
            this.setHealth((float) hp);
        } else if (this.getHealth() > this.getMaxHealth()) {
            this.setHealth(this.getMaxHealth());
        }
    }

    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean flag = super.attackEntityAsMob(target);
        if (flag && target instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) target;
            float tm = 1.0F;
            int mr = 1;
            if (living instanceof EntityPlayer) {
                float pld = (this.getEntityLevel() + 1) - Helper.getLevel((EntityPlayer) living) / 3.0F;
                tm = Math.max(1.0F, pld + 1.0F);
                mr = pld < 1.5F ? 1 : (pld < 3.0F ? 2 : 3);
            }
            if (living instanceof EntityVampireBaron) {
                living.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 40, 2));
            }
            living.addPotionEffect(new PotionEffect(Potion.weakness.id, (int) (200 * tm), this.rand.nextInt(mr)));
            living.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, (int) (100 * tm), this.rand.nextInt(mr)));
        }
        return flag;
    }

    public void initSpecialAbility() {
        if (this.specialAbility == ABILITY_NONE) {
            this.specialAbility = 1 + this.rand.nextInt(4);
        }
    }

    public int getSpecialAbility() {
        return this.specialAbility;
    }

    public void setSpecialAbility(int ability) {
        this.specialAbility = ability;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();

        if (!this.worldObj.isRemote && this.isEntityAlive()) {
            if (this.baronBaseName == null) {
                generateBaronName();
            }
            if (this.specialAbility == ABILITY_NONE) {
                initSpecialAbility();
            }

            EntityLivingBase target = this.getAttackTarget();

            if (target != null && target.isEntityAlive()) {
                double distSq = this.getDistanceSqToEntity(target);

                // Special Combat Ability execution
                if (--abilityCooldown <= 0) {
                    useSpecialAbility(target, distSq);
                }

                // Ranged Dark Blood Projectile attack (canonical BaronAIAttackRanged)
                if (--castCooldown <= 0 && distSq > 16.0D && distSq < 400.0D && this.canEntityBeSeen(target)) {
                    castDarkBlood(target);
                    if (this.rand.nextInt(9) == 0) {
                        this.addPotionEffect(new PotionEffect(Potion.invisibility.id, 60, 0));
                    }
                    castCooldown = NpcBalance.getShotPause(50 + this.rand.nextInt(20));
                }
            }
        }
    }

    private void useSpecialAbility(EntityLivingBase target, double distSq) {
        switch (this.specialAbility) {
            case ABILITY_BAT_SWARM: {
                if (distSq < 256.0D && this.canEntityBeSeen(target)) {
                    this.worldObj.playSoundAtEntity(this, "mob.bat.takeoff", 1.2F, 0.8F);
                    this.worldObj.playSoundAtEntity(target, "mob.wither.shoot", 0.7F, 1.4F);
                    target.addPotionEffect(new PotionEffect(Potion.blindness.id, 80, 0));
                    target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 80, 1));
                    for (int i = 0; i < 4; i++) {
                        EntityBloodBat bat = new EntityBloodBat(this.worldObj);
                        double angle = (Math.PI * 0.5D) * i + (this.rand.nextDouble() - 0.5D) * 0.6D;
                        double spawnX = this.posX + Math.cos(angle) * 1.2D;
                        double spawnY = this.posY + 1.4D + this.rand.nextDouble() * 0.6D;
                        double spawnZ = this.posZ + Math.sin(angle) * 1.2D;
                        bat.setPosition(spawnX, spawnY, spawnZ);
                        bat.startSwarmScatter(
                            Math.cos(angle) * 0.42D,
                            0.18D + this.rand.nextDouble() * 0.14D,
                            Math.sin(angle) * 0.42D,
                            18 + this.rand.nextInt(10));
                        bat.getEntityData()
                            .setLong("NeorismBatExpire", this.worldObj.getTotalWorldTime() + 400L);
                        this.worldObj.spawnEntityInWorld(bat);
                    }
                    this.swingItem();
                    abilityCooldown = 340 + this.rand.nextInt(100);
                    ModLogger.combat(
                        "Vampire Baron %s unleashed Bat Swarm on %s",
                        this.getCommandSenderName(),
                        target.getCommandSenderName());
                }
                break;
            }
            case ABILITY_BLOOD_SIPHON: {
                if (this.getHealth() < this.getMaxHealth() * 0.75F && distSq < 144.0D) {
                    this.worldObj.playSoundAtEntity(this, "random.drink", 1.0F, 0.8F);
                    this.worldObj.playSoundAtEntity(this, "mob.endermen.scream", 0.7F, 0.6F);
                    target.attackEntityFrom(net.minecraft.util.DamageSource.magic, 4.0F);
                    this.heal(18.0F);
                    this.addPotionEffect(new PotionEffect(Potion.regeneration.id, 60, 1));
                    if (this.worldObj instanceof net.minecraft.world.WorldServer) {
                        net.minecraft.world.WorldServer ws = (net.minecraft.world.WorldServer) this.worldObj;
                        ws.func_147487_a("heart", this.posX, this.posY + 1.8D, this.posZ, 8, 0.4D, 0.4D, 0.4D, 0.0D);
                        ws.func_147487_a(
                            "reddust",
                            target.posX,
                            target.posY + 1.0D,
                            target.posZ,
                            12,
                            0.3D,
                            0.5D,
                            0.3D,
                            0.0D);
                    }
                    abilityCooldown = 220 + this.rand.nextInt(80);
                    ModLogger.combat(
                        "Vampire Baron %s channeled Blood Siphon on %s",
                        this.getCommandSenderName(),
                        target.getCommandSenderName());
                }
                break;
            }
            case ABILITY_SHADOW_DASH: {
                if (distSq > 36.0D && this.canEntityBeSeen(target)) {
                    double yawRad = Math.toRadians(target.rotationYaw);
                    double nx = target.posX - Math.sin(yawRad) * 2.2D;
                    double nz = target.posZ + Math.cos(yawRad) * 2.2D;
                    double ny = target.posY;
                    if (!isTeleportSpaceClear(nx, ny, nz)) {
                        break;
                    }

                    this.worldObj.playSoundAtEntity(this, "mob.endermen.portal", 1.0F, 0.8F);
                    if (this.worldObj instanceof net.minecraft.world.WorldServer) {
                        net.minecraft.world.WorldServer ws = (net.minecraft.world.WorldServer) this.worldObj;
                        ws.func_147487_a(
                            "largesmoke",
                            this.posX,
                            this.posY + 1.0D,
                            this.posZ,
                            15,
                            0.3D,
                            0.5D,
                            0.3D,
                            0.05D);
                        ws.func_147487_a("portal", nx, ny + 1.0D, nz, 20, 0.4D, 0.6D, 0.4D, 0.1D);
                    }
                    this.setPositionAndUpdate(nx, ny, nz);
                    target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 40, 1));
                    this.swingItem();
                    abilityCooldown = 160 + this.rand.nextInt(60);
                    ModLogger.combat(
                        "Vampire Baron %s executed Shadow Dash behind %s",
                        this.getCommandSenderName(),
                        target.getCommandSenderName());
                }
                break;
            }
            case ABILITY_VAMPIRE_RAGE: {
                if (this.getHealth() < this.getMaxHealth() * 0.5F) {
                    this.worldObj.playSoundAtEntity(this, "mob.wolf.growl", 1.5F, 0.6F);
                    this.addPotionEffect(new PotionEffect(Potion.damageBoost.id, 140, 1));
                    this.addPotionEffect(new PotionEffect(Potion.moveSpeed.id, 140, 1));
                    this.addPotionEffect(new PotionEffect(Potion.resistance.id, 140, 0));
                    if (this.worldObj instanceof net.minecraft.world.WorldServer) {
                        net.minecraft.world.WorldServer ws = (net.minecraft.world.WorldServer) this.worldObj;
                        ws.func_147487_a("flame", this.posX, this.posY + 1.5D, this.posZ, 12, 0.3D, 0.4D, 0.3D, 0.02D);
                        ws.func_147487_a(
                            "angryVillager",
                            this.posX,
                            this.posY + 2.0D,
                            this.posZ,
                            5,
                            0.3D,
                            0.3D,
                            0.3D,
                            0.0D);
                    }
                    abilityCooldown = 260 + this.rand.nextInt(100);
                    ModLogger.combat("Vampire Baron %s entered Vampire Rage", this.getCommandSenderName());
                }
                break;
            }
            default:
                break;
        }
    }

    private boolean isTeleportSpaceClear(double x, double y, double z) {
        int bx = MathHelper.floor_double(x);
        int by = MathHelper.floor_double(y + 0.1D);
        int bz = MathHelper.floor_double(z);
        if (by < 1 || by >= worldObj.getHeight() - 1) return false;
        net.minecraft.block.Block feet = worldObj.getBlock(bx, by, bz);
        net.minecraft.block.Block head = worldObj.getBlock(bx, by + 1, bz);
        if (feet != null && feet.getMaterial()
            .isSolid()) return false;
        if (head != null && head.getMaterial()
            .isSolid()) return false;
        return worldObj
            .checkNoEntityCollision(AxisAlignedBB.getBoundingBox(x - 0.3D, y, z - 0.3D, x + 0.3D, y + 1.8D, z + 0.3D));
    }

    private void castDarkBlood(EntityLivingBase target) {
        float damage = 6.0F + getEntityLevel() * 1.5F;
        // A raid champion fights weakened troops, see VillageUpgradeHelper.applyUnitScaling.
        if (this.isAttackingVillage() || this.isDefendingVillage())
            damage *= NpcBalance.DAMAGE * NpcBalance.VILLAGE_DAMAGE;
        EntityDarkBloodProjectile projectile = new EntityDarkBloodProjectile(this.worldObj, this, damage);
        double dx = target.posX - this.posX;
        double dy = target.posY + (double) target.getEyeHeight() - 1.1D - projectile.posY;
        double dz = target.posZ - this.posZ;
        projectile.setThrowableHeading(dx, dy, dz, 1.4F, 2.0F);

        this.worldObj.playSoundAtEntity(this, "mob.ghast.fireball", 1.0F, 0.8F);
        this.worldObj.spawnEntityInWorld(projectile);
        this.swingItem();

        ModLogger.combat(
            "Vampire Baron %s (level %d) cast Dark Blood Projectile at %s",
            this.getCommandSenderName(),
            getEntityLevel(),
            target.getCommandSenderName());
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        // Pure blood matching baron level (meta 0..4)
        int lvl = getEntityLevel();
        if (recentlyHit) {
            this.entityDropItem(new ItemStack(ModItems.pureBlood, 1, lvl), 0.0F);
        }

        // Fangs
        this.dropItem(ModItems.vampireFang, 2 + this.rand.nextInt(3 + looting));

        if (this.rand.nextInt(5) == 0) {
            this.dropItem(ModItems.bloodInfusedDiamond, 1);
        }

        if (this.rand.nextInt(3) == 0) {
            this.entityDropItem(new ItemStack(ModItems.vampireBook, 1, Math.min(5, 3 + lvl)), 0.0F);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setInteger("level", getEntityLevel());
        nbt.setBoolean("lady", isLady());
        nbt.setInteger("specialAbility", this.specialAbility);
        if (baronBaseName != null) {
            nbt.setString("baronBaseName", baronBaseName);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        // Apply level attributes before super reads Health, so the saved health is clamped against the real max.
        if (nbt.hasKey("lady")) {
            this.dataWatcher.updateObject(WATCHER_LADY, Byte.valueOf((byte) (nbt.getBoolean("lady") ? 1 : 0)));
        }
        if (nbt.hasKey("level")) {
            int clamped = MathHelper.clamp_int(nbt.getInteger("level"), 0, MAX_LEVEL);
            this.dataWatcher.updateObject(WATCHER_LEVEL, Integer.valueOf(clamped));
            this.experienceValue = 20 + 5 * clamped;
            this.updateAttributesForLevel(false);
        }
        if (nbt.hasKey("specialAbility")) {
            this.specialAbility = nbt.getInteger("specialAbility");
        }
        super.readEntityFromNBT(nbt);
        if (nbt.hasKey("level")) {
            this.updateCustomNameTag();
        }
        if (nbt.hasKey("baronBaseName")) {
            String savedName = nbt.getString("baronBaseName");
            if (savedName != null && savedName.matches(".*[\\u0400-\\u04FF].*")) {
                // Legacy saves stored the old hardcoded Russian name pool; regenerate in the active locale.
                this.baronBaseName = null;
                generateBaronName();
            } else {
                this.baronBaseName = savedName;
                updateCustomNameTag();
            }
        }
    }

    public static int getRandomBaronLevel(World world, double x, double y, double z, Random rand) {
        EntityPlayer nearest = world.getClosestPlayer(x, y, z, 128.0D);
        int playerLevel = (nearest != null) ? Helper.getLevel(nearest) : 0;
        float r = rand.nextFloat();
        if (playerLevel >= 12) {
            if (r < 0.15F) return 0;
            if (r < 0.35F) return 1;
            if (r < 0.60F) return 2;
            if (r < 0.85F) return 3;
            return 4;
        } else if (playerLevel >= 8) {
            if (r < 0.25F) return 0;
            if (r < 0.55F) return 1;
            if (r < 0.80F) return 2;
            if (r < 0.94F) return 3;
            return 4;
        } else {
            // Default weighted progression: Tier 1 is common, Tier 5 is rare
            if (r < 0.38F) return 0; // Tier 1: 38%
            if (r < 0.65F) return 1; // Tier 2: 27%
            if (r < 0.83F) return 2; // Tier 3: 18%
            if (r < 0.94F) return 3; // Tier 4: 11%
            return 4; // Tier 5: 6%
        }
    }

    @Override
    public boolean getCanSpawnHere() {
        int x = MathHelper.floor_double(this.posX);
        int y = MathHelper.floor_double(this.boundingBox.minY);
        int z = MathHelper.floor_double(this.posZ);
        if (y < 60) {
            return false;
        }
        if (!Helper.isVampireBiome(this.worldObj.getBiomeGenForCoords(x, z))) {
            return false;
        }
        net.minecraft.block.Block ground = this.worldObj.getBlock(x, y - 1, z);
        if (ground != com.marrybye.neorism.common.core.ModBlocks.cursedGrass
            && ground != com.marrybye.neorism.common.core.ModBlocks.cursedEarth) {
            return false;
        }
        return super.getCanSpawnHere();
    }

    @Override
    public net.minecraft.entity.IEntityLivingData onSpawnWithEgg(net.minecraft.entity.IEntityLivingData data) {
        data = super.onSpawnWithEgg(data);
        this.setLady(this.rand.nextBoolean());
        this.setEntityLevel(getRandomBaronLevel(this.worldObj, this.posX, this.posY, this.posZ, this.rand));
        this.generateBaronName();
        this.initSpecialAbility();
        return data;
    }
}
