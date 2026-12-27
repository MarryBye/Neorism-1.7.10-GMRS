package com.marrybye.neorism.common.vampire;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;
import net.minecraftforge.common.IExtendedEntityProperties;

import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.api.faction.IFaction;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.core.ModSounds;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.SyncBloodPacket;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

/**
 * Extended entity property managing vampire blood stats, bite feeding mechanics, and level progression.
 */
public class VampirePlayer implements IExtendedEntityProperties, IVampireEntity {

    private static final int NEONATAL_TICKS = 120 * 20;
    private static final int NEONATAL_MIN_LEVEL = 4;

    public static final String PROPERTY_ID = "neorism:vampire_player";
    public static final int FEED_TIMER = 20;
    public static final int SAFE_SUN_TICKS = 100;
    /** From these levels on the sun does something, as in the original. Below 4 it hurts nobody. */
    private static final int SUN_WEAKNESS_LEVEL = 2;
    private static final int SUN_NAUSEA_LEVEL = 3;
    public static final int SUN_DAMAGE_LEVEL = 4;

    /** BalanceConfig.vpDbnoDuration of the original, and what the skill "Swift Resurrection" leaves of it. */
    private static final int DOWNED_TICKS = 60 * 20;
    private static final float DOWNED_REDUCTION = 0.5F;
    /** ModDamageTypeTags.VAMPIRE_IMMORTAL: from these a vampire only goes down. */
    private static final java.util.Set<String> IMMORTAL_FROM = new java.util.HashSet<String>(
        java.util.Arrays.asList(
            "player",
            "mob",
            "drown",
            "onFire",
            "fall",
            "magic",
            "indirectMagic",
            "wither",
            "anvil",
            "fallingBlock",
            "arrow",
            "fireball",
            "thrown",
            "explosion",
            "explosion.player",
            "neorism.vampire_on_fire"));

    private final EntityPlayer player;
    /** Counts down while the vampire is down. At 0 they can resurrect, below they are up. */
    private int downedTimer = -1;
    private net.minecraft.util.IChatComponent downedBy;
    /** Whoever leaves while they are down dies when they come back. */
    private boolean wasDowned = false;
    private int neonatalTicks = 0;
    private final BloodStats bloodStats;
    private int feed_victim = -1;
    private int feedBiteTickCounter = 0;
    private int ticksInSun = 0;
    private int sundamageCheckTicks = 0;
    private boolean cachedGettingSundamage = false;
    private int garlicCheckTicks = 0;
    private com.marrybye.neorism.common.world.garlic.EnumStrength cachedGarlicStrength = com.marrybye.neorism.common.world.garlic.EnumStrength.NONE;

    public VampirePlayer(EntityPlayer player) {
        this.player = player;
        this.bloodStats = new BloodStats(player);
    }

    public static VampirePlayer get(EntityPlayer player) {
        if (player == null) return null;
        return (VampirePlayer) player.getExtendedProperties(PROPERTY_ID);
    }

    public static void register(EntityPlayer player) {
        if (player != null && player.getExtendedProperties(PROPERTY_ID) == null) {
            player.registerExtendedProperties(PROPERTY_ID, new VampirePlayer(player));
        }
    }

    @Override
    public void init(Entity entity, World world) {}

    @Override
    public void saveNBTData(NBTTagCompound compound) {
        NBTTagCompound tag = new NBTTagCompound();
        bloodStats.writeToNBT(tag);
        tag.setInteger("feedVictim", feed_victim);
        tag.setInteger("ticksInSun", ticksInSun);
        tag.setInteger("neonatalTicks", neonatalTicks);
        tag.setBoolean("downed", isDowned());
        compound.setTag("NeorismVampirePlayer", tag);
    }

    @Override
    public void loadNBTData(NBTTagCompound compound) {
        if (compound.hasKey("NeorismVampirePlayer")) {
            NBTTagCompound tag = compound.getCompoundTag("NeorismVampirePlayer");
            bloodStats.readFromNBT(tag);
            this.ticksInSun = tag.getInteger("ticksInSun");
            this.neonatalTicks = tag.getInteger("neonatalTicks");
            this.wasDowned = tag.getBoolean("downed");
            this.feed_victim = -1;
        }
    }

    public void copyFrom(VampirePlayer old) {
        if (old != null) {
            this.bloodStats.copyFrom(old.bloodStats);
            this.ticksInSun = old.ticksInSun;
        }
    }

    public BloodStats getBloodStats() {
        return bloodStats;
    }

    public EntityPlayer getPlayer() {
        return player;
    }

    @Override
    public IFaction getFaction() {
        return ModFactions.VAMPIRE;
    }

    @Override
    public EntityLivingBase asEntity() {
        return player;
    }

    @Override
    public boolean isGettingSundamage() {
        if (player.worldObj == null || !Helper.isVampire(player)) return false;
        return SundamageRegistry.instance()
            .isGettingSundamage(player);
    }

    @Override
    public boolean isIgnoringSundamage() {
        return player.isPotionActive(ModPotions.sunscreen);
    }

    @Override
    public boolean wantsBlood() {
        return bloodStats.needsBlood();
    }

    public void drinkBlood(int amount, float saturationMod) {
        bloodStats.addBlood(amount, saturationMod);
        syncBlood();
    }

    /** Drinks from a creature; what does not fit goes into bottles. */
    private void feed(int amount, float saturationMod) {
        int left = bloodStats.addBlood(amount, saturationMod);
        syncBlood();
        if (left > 0) com.marrybye.neorism.common.util.BloodFiller.fillInventory(player, left);
    }

    public void onLevelChanged(int newLevel) {
        refreshMaxBlood();
        syncBlood();
        LevelAttributeModifier.applyVampireModifiers(player, newLevel, VampireLeveling.MAX_LEVEL);
        ModLogger.leveling(
            "Applied vampire level %d attribute modifiers to %s (maxBlood: %d)",
            newLevel,
            player.getCommandSenderName(),
            bloodStats.getMaxBlood());
    }

    public static int getBaseMaxBlood(int level) {
        if (level > 13) return 40;
        if (level > 9) return 34;
        if (level > 6) return 30;
        if (level > 3) return 26;
        return 20;
    }

    public void refreshMaxBlood() {
        int maxBlood = getBaseMaxBlood(Helper.getLevel(player))
            + (int) Math.round(com.marrybye.neorism.common.items.RefinementRegistry.getValue(player, "blood"));
        bloodStats.setMaxBlood(maxBlood);
        syncBlood();
    }

    public boolean startFeeding(EntityLivingBase target) {
        if (!Helper.isVampire(player) || target == null || !target.isEntityAlive()) {
            return false;
        }
        if (target == player || Helper.isVampire(target)
            || (target instanceof EntityPlayer && ((EntityPlayer) target).capabilities.isCreativeMode)) {
            return false;
        }
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(player);
        if (ah != null && ah.isBatFormActive()) {
            return false;
        }
        if (player.getDistanceToEntity(target) > 3.5D) {
            return false;
        }
        if (this.feed_victim == target.getEntityId()) {
            return true;
        }

        ExtendedCreature creature = ExtendedCreature.get(target);
        if (creature == null || !creature.canBeBitten(this)) {
            return false;
        }

        this.feed_victim = target.getEntityId();
        this.feedBiteTickCounter = 0;

        // Apply pinning slowness effect to both entities
        target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 25, 6, false));
        player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 25, 3, false));

        ModSounds.playAtEntity(player, ModSounds.VAMPIRE_BITE, 0.8F, 1.0F);
        sendFeeding(true);
        ModLogger.combat(
            "Player %s started continuous feeding on entity %s (id: %d)",
            player.getCommandSenderName(),
            target.getCommandSenderName(),
            target.getEntityId());

        return true;
    }

    public void updateFeeding() {
        if (feed_victim == -1) return;

        Entity targetEntity = player.worldObj.getEntityByID(feed_victim);
        if (!(targetEntity instanceof EntityLivingBase) || !targetEntity.isEntityAlive()) {
            endFeeding();
            return;
        }

        EntityLivingBase target = (EntityLivingBase) targetEntity;
        if (player.getDistanceToEntity(target) > 3.5D) {
            endFeeding();
            return;
        }

        // Reapply slowness hold
        target.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 25, 6, false));
        player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, 25, 3, false));

        ExtendedCreature creature = ExtendedCreature.get(target);
        if (creature != null && creature.canBeBitten(this)) {
            int drained = creature.onBite(this);
            if (drained > 0) {
                feed(drained, creature.getBloodSaturation());
                if (com.marrybye.neorism.common.skills.SkillHandler.hasSkill(player, "advanced_biter")
                    && creature.getBlood() == 1) endFeeding();
                if (com.marrybye.neorism.common.achievement.ModAchievements.firstBlood != null) {
                    player.triggerAchievement(com.marrybye.neorism.common.achievement.ModAchievements.firstBlood);
                }
            } else {
                endFeeding();
            }
        } else {
            endFeeding();
        }
    }

    public void endFeeding() {
        if (feed_victim != -1) {
            ModLogger.combat("Player %s ended feeding", player.getCommandSenderName());
            feed_victim = -1;
            feedBiteTickCounter = 0;
            sendFeeding(false);
        }
    }

    private void sendFeeding(boolean feeding) {
        if (!player.worldObj.isRemote) PacketHandler.sendToAllTrackingAndSelf(
            new com.marrybye.neorism.common.network.packets.FeedingPacket(player.getEntityId(), feeding),
            player);
    }

    public boolean isDowned() {
        return downedTimer >= 0;
    }

    public int getDownedTimer() {
        return downedTimer;
    }

    /** From the server. */
    public void setDownedTimer(int timer) {
        downedTimer = timer;
    }

    /** Helper.canKillVampires of the original: hunters and stakes always do, and so does whatever is not listed. */
    private static boolean canKillVampires(net.minecraft.util.DamageSource source) {
        if (!IMMORTAL_FROM.contains(source.getDamageType())) return true;
        Entity direct = source.getSourceOfDamage();
        return direct instanceof com.marrybye.neorism.common.entity.hunter.EntityHunterBase
            || direct instanceof EntityLivingBase && ((EntityLivingBase) direct).getHeldItem() != null
                && ((EntityLivingBase) direct).getHeldItem()
                    .getItem() instanceof com.marrybye.neorism.common.items.ItemStake;
    }

    /** @return whether the vampire goes down instead of dying */
    public boolean onDeadlyHit(net.minecraft.util.DamageSource source) {
        if (Helper.getLevel(player) < NEONATAL_MIN_LEVEL || !Helper.isVampire(player)
            || neonatalTicks > 0
            || isDowned()
            || canKillVampires(source)) return false;
        endFeeding();
        downedTimer = com.marrybye.neorism.common.skills.SkillHandler.hasSkill(player, "dbno_duration")
            ? (int) (DOWNED_TICKS * DOWNED_REDUCTION)
            : DOWNED_TICKS;
        downedBy = source.func_151519_b(player);
        player.setHealth(0.5F);
        player.mountEntity(null);
        java.util.List<?> mobs = player.worldObj.getEntitiesWithinAABB(
            net.minecraft.entity.EntityLiving.class,
            player.boundingBox.expand(32.0D, 32.0D, 32.0D));
        for (Object entry : mobs) forgetPlayer((net.minecraft.entity.EntityLiving) entry);
        syncDowned();
        return true;
    }

    private void forgetPlayer(net.minecraft.entity.EntityLiving mob) {
        if (mob.getAttackTarget() == player) mob.setAttackTarget(null);
        if (mob instanceof net.minecraft.entity.EntityCreature
            && ((net.minecraft.entity.EntityCreature) mob).getEntityToAttack() == player)
            ((net.minecraft.entity.EntityCreature) mob).setTarget(null);
    }

    /** @return whether the damage does nothing because the vampire is down already */
    public boolean ignoresDamage(net.minecraft.util.DamageSource source) {
        if (!isDowned() || canKillVampires(source)) return false;
        if (source.getEntity() instanceof net.minecraft.entity.EntityLiving)
            forgetPlayer((net.minecraft.entity.EntityLiving) source.getEntity());
        return true;
    }

    public void tryResurrect() {
        if (downedTimer != 0) {
            syncDowned();
            return;
        }
        downedTimer = -1;
        downedBy = null;
        int blood = bloodStats.getBloodLevel();
        player.setHealth(Math.max(0.5F, blood - 1));
        bloodStats.removeBlood(blood - 1, true);
        applyNeonatalWeakness();
        syncDowned();
        syncBlood();
    }

    public void giveUp() {
        if (!isDowned()) return;
        // Before the damage, in case something cancels the death.
        net.minecraft.util.IChatComponent cause = downedBy;
        onDeath();
        player.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.causeGivingUp(cause), 10000.0F);
    }

    public void onDeath() {
        endFeeding();
        downedBy = null;
        if (!isDowned()) return;
        downedTimer = -1;
        syncDowned();
    }

    private void syncDowned() {
        if (!player.worldObj.isRemote) PacketHandler.sendToAllTrackingAndSelf(
            new com.marrybye.neorism.common.network.packets.SyncDownedPacket(
                player.getEntityId(),
                downedTimer,
                downedBy),
            player);
    }

    /** @return whether nothing else of the vampire is updated */
    private boolean updateDowned() {
        if (wasDowned) {
            wasDowned = false;
            if (!player.worldObj.isRemote)
                player.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.causeGivingUp(null), 10000.0F);
            return true;
        }
        if (neonatalTicks > 0) neonatalTicks--;
        if (!isDowned()) return false;
        if (downedTimer > 0 && --downedTimer == 0) syncDowned();
        player.setAir(300);
        player.motionX = 0.0D;
        player.motionY = Math.min(0.0D, player.motionY);
        player.motionZ = 0.0D;
        if (!player.worldObj.isRemote) player.clearActivePotions();
        return true;
    }

    public void onUpdate() {
        if (!Helper.isVampire(player) || updateDowned()) return;

        bloodStats.onUpdate();
        // The dead do not breathe.
        player.setAir(300);
        if (!player.worldObj.isRemote && player.ticksExisted % 16 == 4) handleWater();
        if (--sundamageCheckTicks <= 0) {
            cachedGettingSundamage = SundamageRegistry.instance()
                .isGettingSundamage(player);
            sundamageCheckTicks = 5;
        }
        handleSunDamage();
        if (!player.worldObj.isRemote) {
            if (--garlicCheckTicks <= 0) {
                cachedGarlicStrength = com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
                    .getGarlicStrength(
                        player.worldObj,
                        net.minecraft.util.MathHelper.floor_double(player.posX),
                        net.minecraft.util.MathHelper.floor_double(player.posY),
                        net.minecraft.util.MathHelper.floor_double(player.posZ));
                garlicCheckTicks = 5;
            }
            handleGarlic();
        }

        if (!player.worldObj.isRemote) {
            if (player.ticksExisted % 20 == 0) {
                int desiredMax = getBaseMaxBlood(Helper.getLevel(player))
                    + (int) Math.round(com.marrybye.neorism.common.items.RefinementRegistry.getValue(player, "blood"));
                if (desiredMax != bloodStats.getMaxBlood()) {
                    refreshMaxBlood();
                }
            }
            if (feed_victim != -1) {
                if (++feedBiteTickCounter >= FEED_TIMER) {
                    updateFeeding();
                    feedBiteTickCounter = 0;
                }
            }

            if (bloodStats.isChanged()) {
                syncBlood();
                bloodStats.setChanged(false);
            }
        } else {
            // Client side low-blood heartbeat sound (below 20% blood)
            if (bloodStats.getBloodLevel() > 0 && bloodStats.getBloodLevel() <= bloodStats.getMaxBlood() * 0.2F) {
                if (player.ticksExisted % 40 == 0) {
                    ModSounds.playAtEntity(player, ModSounds.HEARTBEAT, 0.8F, 1.0F);
                }
            }
        }
    }

    /**
     * Water does not drown vampires, but it weakens them, until they learn to resist it. As in the original for running
     * water; deviation: it does so under any water, and digs slowly there.
     */
    private void handleWater() {
        if (player.capabilities.isCreativeMode
            || com.marrybye.neorism.common.skills.SkillHandler.hasSkill(player, "water_resistance")) return;
        boolean submerged = player.isInsideOfMaterial(net.minecraft.block.material.Material.water);
        if (!submerged && !(player.isInWater() && isInRunningWater())) return;
        int strength = getWaterWeakness(Helper.getLevel(player));
        player.addPotionEffect(new PotionEffect(Potion.weakness.id, 80, strength));
        if (submerged) player.addPotionEffect(new PotionEffect(Potion.digSlowdown.id, 80, strength));
    }

    static int getWaterWeakness(int level) {
        return level * 3 / VampireLeveling.MAX_LEVEL;
    }

    private boolean isInRunningWater() {
        int x = net.minecraft.util.MathHelper.floor_double(player.posX);
        int y = net.minecraft.util.MathHelper.floor_double(player.boundingBox.minY);
        int z = net.minecraft.util.MathHelper.floor_double(player.posZ);
        for (int part = 0; part < 2; part++) {
            if (player.worldObj.getBlock(x, y + part, z)
                .getMaterial() == net.minecraft.block.material.Material.water
                && player.worldObj.getBlockMetadata(x, y + part, z) != 0) return true;
        }
        return false;
    }

    private void handleSunDamage() {
        boolean inSun = cachedGettingSundamage;
        boolean lessSun = com.marrybye.neorism.common.skills.SkillHandler.hasSkill(player, "less_sundamage");
        if (inSun) {
            if (ticksInSun < SAFE_SUN_TICKS && (!lessSun || player.ticksExisted % 2 == 0)) {
                ticksInSun++;
            }
            if (player.isPotionActive(ModPotions.sunscreen)) {
                if (ticksInSun > 50) {
                    ticksInSun = 50;
                }
            }
            if (!player.worldObj.isRemote) {
                int level = Helper.getLevel(player);
                if (ticksInSun > 50 && !player.isPotionActive(ModPotions.sunscreen)) {
                    if (level >= SUN_NAUSEA_LEVEL && player.ticksExisted % 300 == 1) {
                        player.addPotionEffect(new PotionEffect(Potion.confusion.id, 180));
                    }
                    if (level >= SUN_WEAKNESS_LEVEL && player.ticksExisted % 150 == 3) {
                        player.addPotionEffect(new PotionEffect(Potion.weakness.id, 152, 0));
                    }
                }
                if (level >= SUN_DAMAGE_LEVEL && ticksInSun >= SAFE_SUN_TICKS) {
                    if (player.ticksExisted % 40 == 5) {
                        float baseDmg = 3.0F + (level * 0.5F);
                        if (lessSun) baseDmg *= 0.65F;
                        player.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.SUN_DAMAGE, baseDmg);
                        player.setFire(3);
                        ModSounds.playAtEntity(player, ModSounds.SCREECH, 0.6F, 1.2F);
                        ModLogger.combat(
                            "Player %s took %.1f sun damage (level: %d, ticksInSun: %d)",
                            player.getCommandSenderName(),
                            baseDmg,
                            level,
                            ticksInSun);
                    }
                }
            }
        } else {
            if (ticksInSun > 0) {
                ticksInSun--;
            }
        }
    }

    private void handleGarlic() {
        if (player.worldObj.isRemote) return;
        com.marrybye.neorism.common.world.garlic.EnumStrength strength = cachedGarlicStrength;
        if (strength != com.marrybye.neorism.common.world.garlic.EnumStrength.NONE) {
            endFeeding();
            int amp = Math.max(0, strength.getStrength() - 1);
            player.addPotionEffect(new PotionEffect(ModPotions.garlic.id, 60, amp));
            if (strength == com.marrybye.neorism.common.world.garlic.EnumStrength.STRONG
                && player.ticksExisted % 40 == 0) {
                player.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.GARLIC, 2.0F);
                ModSounds.playAtEntity(player, ModSounds.SCREECH, 0.5F, 1.1F);
                ModLogger
                    .combat("Player %s taking garlic damage from strong garlic zone", player.getCommandSenderName());
            }
        }
        if (com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
            .isHoldingGarlic(player) && player.ticksExisted % 20 == 0) {
            player.attackEntityFrom(com.marrybye.neorism.common.core.ModDamageSource.GARLIC, 1.0F);
            ModSounds.playAtEntity(player, ModSounds.VAMPIRE_BITE, 0.5F, 1.5F);
            ModLogger.combat("Player %s burned by holding garlic item", player.getCommandSenderName());
        }
    }

    /**
     * Neonatal weakness of a vampire who has just resurrected. Slowness I is the canonical -15% speed, Weakness stands
     * for the lower damage.
     */
    public void applyNeonatalWeakness() {
        if (com.marrybye.neorism.common.util.Helper.getLevel(player) < NEONATAL_MIN_LEVEL) return;
        int duration = com.marrybye.neorism.common.skills.SkillHandler.hasSkill(player, "neonatal_decrease")
            ? NEONATAL_TICKS / 2
            : NEONATAL_TICKS;
        neonatalTicks = duration;
        player.addPotionEffect(new PotionEffect(Potion.moveSlowdown.id, duration, 0));
        player.addPotionEffect(new PotionEffect(Potion.weakness.id, duration, 0));
    }

    public void onSanguinareFinished() {
        if (player.worldObj.isRemote) return;
        com.marrybye.neorism.common.faction.FactionPlayerHandler fHandler = com.marrybye.neorism.common.faction.FactionPlayerHandler
            .get(player);
        if (fHandler != null && fHandler.canJoin(ModFactions.VAMPIRE)) {
            fHandler.setFaction(ModFactions.VAMPIRE, 1);
            player.removePotionEffect(ModPotions.sanguinare.id);
            player.addPotionEffect(new PotionEffect(Potion.weakness.id, NEONATAL_TICKS / 2, 0));
            ModSounds.playAtEntity(player, ModSounds.SCREECH, 1.0F, 1.0F);
            player.addChatMessage(new net.minecraft.util.ChatComponentTranslation("chat.neorism.became_vampire"));
            player.triggerAchievement(com.marrybye.neorism.common.achievement.ModAchievements.becomeVampire);
            ModLogger.leveling(
                "Player %s transformed into Vampire Level 1 through Sanguinare Vampiris",
                player.getCommandSenderName());
        }
    }

    public int getTicksInSun() {
        return ticksInSun;
    }

    public void setTicksInSun(int ticksInSun) {
        this.ticksInSun = ticksInSun;
    }

    public void syncBlood() {
        if (!player.worldObj.isRemote && player instanceof EntityPlayerMP) {
            SyncBloodPacket packet = new SyncBloodPacket(
                player.getEntityId(),
                bloodStats.getBloodLevel(),
                bloodStats.getMaxBlood(),
                bloodStats.getBloodSaturation(),
                bloodStats.getBloodExhaustion());
            PacketHandler.sendTo(packet, (EntityPlayerMP) player);
            bloodStats.setChanged(false);
        }
    }
}
