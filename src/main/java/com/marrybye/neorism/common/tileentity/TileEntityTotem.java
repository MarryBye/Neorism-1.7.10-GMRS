package com.marrybye.neorism.common.tileentity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.DamageSource;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.WorldServer;

import com.marrybye.neorism.Config;
import com.marrybye.neorism.api.entity.IHunterEntity;
import com.marrybye.neorism.api.entity.IVampireEntity;
import com.marrybye.neorism.common.core.ModBlocks;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.core.ModPotions;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.entity.ai.EntityAIHideDuringRaid;
import com.marrybye.neorism.common.entity.converted.EntityConvertedVillager;
import com.marrybye.neorism.common.entity.hunter.EntityAdvancedHunter;
import com.marrybye.neorism.common.entity.hunter.EntityHunter;
import com.marrybye.neorism.common.entity.hunter.EntityHunterBase;
import com.marrybye.neorism.common.entity.hunter.EntityHunterTrainer;
import com.marrybye.neorism.common.entity.hunter.EntityTaskmaster;
import com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary;
import com.marrybye.neorism.common.entity.vampire.EntityAdvancedVampire;
import com.marrybye.neorism.common.entity.vampire.EntityVampire;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBaron;
import com.marrybye.neorism.common.entity.vampire.EntityVampireBase;
import com.marrybye.neorism.common.entity.vampire.EntityVampireTaskmaster;
import com.marrybye.neorism.common.faction.village.FactionVillage;
import com.marrybye.neorism.common.faction.village.VillageUpgradeHelper;
import com.marrybye.neorism.common.network.PacketHandler;
import com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket;
import com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;

import de.teamlapen.faction.api.factions.IPlayableFaction;
import de.teamlapen.faction.api.factions.villages.ITotem;
import de.teamlapen.faction.api.factions.villages.IVillageFaction;
import de.teamlapen.faction.api.world.ICaptureAttributes;
import de.teamlapen.faction.api.world.entities.IVillageCaptureEntity;

/**
 * TileEntity for the Faction Totem multiblock crown.
 * Manages points-based tug-of-war village capture battles, escalating attacker/defender waves,
 * artificial vampire fog, villager conversion/curing, and VillageNames territory naming.
 */
public class TileEntityTotem extends TileEntity implements ITotem, ICaptureAttributes {

    public static final int FACTION_NEUTRAL = 0;
    public static final int FACTION_VAMPIRE = 1;
    public static final int FACTION_HUNTER = 2;

    private static final int MAX_OPENING_SQUADS = 4;
    private static final int RAID_TICKS_PER_SECOND = 20;
    private static final double RAID_PLAYER_ACTIVITY_RADIUS = 96.0D;
    private static final double RAID_SPAWN_DIST_MIN = 20.0D;
    private static final double RAID_SPAWN_DIST_MAX = 32.0D;
    private static final double RAID_CLEANUP_MARGIN = 32.0D;

    private static final Map<net.minecraft.world.World, Set<TileEntityTotem>> ACTIVE_BY_WORLD = Collections
        .synchronizedMap(new WeakHashMap<net.minecraft.world.World, Set<TileEntityTotem>>());

    public static Set<TileEntityTotem> getActiveTotems(net.minecraft.world.World world) {
        if (world == null) return Collections.emptySet();
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityTotem> set = ACTIVE_BY_WORLD.get(world);
            if (set == null) return Collections.emptySet();
            return Collections.unmodifiableSet(set);
        }
    }

    /**
     * Returns the closest currently active raid totem in the given world, or null if no raid is running nearby.
     */
    public static TileEntityTotem getNearestActiveRaidTotem(net.minecraft.world.World world, double x, double y,
        double z, double maxDistance) {
        if (world == null) return null;
        TileEntityTotem best = null;
        double maxDistSq = maxDistance * maxDistance;
        for (TileEntityTotem totem : getActiveTotems(world)) {
            if (totem == null || totem.worldObj != world || totem.isInvalid() || !totem.isRaidActive()) continue;
            double dx = totem.xCoord + 0.5D - x;
            double dy = totem.yCoord + 0.5D - y;
            double dz = totem.zCoord + 0.5D - z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= maxDistSq && (best == null || distSq < maxDistSq)) {
                best = totem;
                maxDistSq = distSq;
            }
        }
        return best;
    }

    public static void clearWorld(net.minecraft.world.World world) {
        if (world == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            ACTIVE_BY_WORLD.remove(world);
        }
    }

    private void addActive() {
        if (worldObj == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityTotem> set = ACTIVE_BY_WORLD.get(worldObj);
            if (set == null) {
                set = Collections.newSetFromMap(new ConcurrentHashMap<TileEntityTotem, Boolean>());
                ACTIVE_BY_WORLD.put(worldObj, set);
            }
            set.add(this);
        }
    }

    private void removeActive() {
        if (worldObj == null) return;
        synchronized (ACTIVE_BY_WORLD) {
            Set<TileEntityTotem> set = ACTIVE_BY_WORLD.get(worldObj);
            if (set != null) {
                set.remove(this);
                if (set.isEmpty()) {
                    ACTIVE_BY_WORLD.remove(worldObj);
                }
            }
        }
    }

    private int controllingFactionId = FACTION_NEUTRAL;
    private int attackingFactionId = FACTION_NEUTRAL;
    private int villageLevel = VillageUpgradeHelper.MIN_LEVEL;
    private int attackingLevel = VillageUpgradeHelper.MIN_LEVEL;
    private boolean isRaidActive = false;
    private float captureProgress = 0.0F; // 0.0 = full defender control, 1.0 = full attacker control
    private int raidTicksRemaining = 0;
    private int defenderWaveTimer = 0;
    private int attackerWaveTimer = 0;
    private long timeSinceLastRaid = 0;
    private boolean pendingInitialPopulate = false;

    // Last beam colors (kept for the final fade after the battle ends)
    private int beamDefenderFactionId = FACTION_NEUTRAL;
    private int beamAttackerFactionId = FACTION_NEUTRAL;

    // Client-side smoothing
    private float renderProgressPrevious = 0.0F;
    private float renderProgress = 0.0F;
    private float beamRenderScale = 0.0F;

    private FactionVillage village;
    private NBTTagCompound pendingVillageTag;

    public TileEntityTotem() {}

    private void ensureVillageInitialized() {
        if (this.worldObj == null) return;
        if (this.village == null) {
            this.village = new FactionVillage(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
            this.village.setControllingFaction(getFaction());
        }
        if (this.pendingVillageTag != null) {
            FactionVillage loaded = new FactionVillage(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
            loaded.readFromNBT(this.pendingVillageTag);
            this.village = loaded;
            this.pendingVillageTag = null;
        }
    }

    @Override
    public void validate() {
        super.validate();
        ensureVillageInitialized();
        addActive();
    }

    @Override
    public void invalidate() {
        super.invalidate();
        removeActive();
    }

    @Override
    public void onChunkUnload() {
        super.onChunkUnload();
        removeActive();
    }

    /**
     * Canonical VillageEventHandler.onVillageAreaChanged:
     * Vampire-controlled villages (or active Vampire raids) project artificial fog over the village area,
     * protecting vampires from sun damage during the day.
     */
    public static boolean isEntityProtectedByVampireVillage(net.minecraft.entity.Entity entity) {
        if (entity == null || entity.worldObj == null) return false;
        for (TileEntityTotem totem : getActiveTotems(entity.worldObj)) {
            if (totem != null && totem.worldObj == entity.worldObj && !totem.isInvalid()) {
                if (totem.controllingFactionId == FACTION_VAMPIRE
                    || (totem.isRaidActive && totem.attackingFactionId == FACTION_VAMPIRE)) {
                    AxisAlignedBB area = totem.getVillageArea();
                    if (totem.isRaidActive) {
                        area = area.expand(32.0D, 32.0D, 32.0D);
                    }
                    if (area.isVecInside(
                        net.minecraft.util.Vec3.createVectorHelper(entity.posX, entity.posY, entity.posZ))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Override
    public IVillageFaction getVillage() {
        ensureVillageInitialized();
        return this.village;
    }

    public String getVillageName() {
        getVillage();
        return this.village != null ? this.village.getVillageName() : "Village";
    }

    @Override
    public IPlayableFaction getFaction() {
        return getFactionById(this.controllingFactionId);
    }

    public static IPlayableFaction getFactionById(int id) {
        if (id == FACTION_VAMPIRE) return ModFactions.VAMPIRE;
        if (id == FACTION_HUNTER) return ModFactions.HUNTER;
        return ModFactions.NEUTRAL;
    }

    public static int getIdByFaction(IPlayableFaction faction) {
        if (faction == ModFactions.VAMPIRE) return FACTION_VAMPIRE;
        if (faction == ModFactions.HUNTER) return FACTION_HUNTER;
        return FACTION_NEUTRAL;
    }

    @Override
    public boolean isFactionDefended() {
        return this.controllingFactionId != FACTION_NEUTRAL;
    }

    @Override
    public void onRaidProgress(int percent) {
        this.captureProgress = MathHelper.clamp_float(percent / 100.0F, 0.0F, 1.0F);
        if (this.village != null) {
            this.village.setCaptureProgress(getRaidProgress());
        }
    }

    public int getControllingFactionId() {
        return controllingFactionId;
    }

    public void setControllingFactionId(int id) {
        this.controllingFactionId = id;
        if (this.village != null) {
            this.village.setControllingFaction(getFaction());
        }
        if (this.worldObj != null && !this.worldObj.isRemote) {
            this.worldObj.setBlockMetadataWithNotify(this.xCoord, this.yCoord, this.zCoord, id, 3);
            this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
        }
    }

    public boolean isRaidActive() {
        return isRaidActive;
    }

    /**
     * Capture progress in the range 0.0 (full defender control) to 1.0 (full attacker control).
     */
    public float getCaptureProgress() {
        return this.captureProgress;
    }

    /**
     * Integer percentage kept for chat messages and the faction API.
     */
    public int getRaidProgress() {
        return MathHelper.clamp_int(Math.round(this.captureProgress * 100.0F), 0, 100);
    }

    public int getAttackingFactionId() {
        return attackingFactionId;
    }

    public int getVillageLevel() {
        return VillageUpgradeHelper.clampLevel(this.villageLevel);
    }

    public void setVillageLevel(int level) {
        this.villageLevel = VillageUpgradeHelper.clampLevel(level);
        this.markDirty();
        if (this.worldObj != null && !this.worldObj.isRemote) {
            this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
        }
    }

    public int getAttackingLevel() {
        return VillageUpgradeHelper.clampLevel(this.attackingLevel);
    }

    public void sendTotemGuiPacket(EntityPlayerMP player) {
        if (player == null) return;
        PacketHandler.sendTo(
            new OpenTotemGuiPacket(
                this.xCoord,
                this.yCoord,
                this.zCoord,
                this.controllingFactionId,
                getVillageLevel(),
                getVillageName()),
            player);
    }

    public boolean tryUpgradeVillage(EntityPlayerMP player) {
        if (this.worldObj == null || this.worldObj.isRemote || player == null || !isComplete() || this.isRaidActive) {
            return false;
        }
        int playerFactionId = FACTION_NEUTRAL;
        if (Helper.isVampire(player)) playerFactionId = FACTION_VAMPIRE;
        else if (Helper.isHunter(player)) playerFactionId = FACTION_HUNTER;
        if (playerFactionId != this.controllingFactionId) {
            return false;
        }
        int cur = getVillageLevel();
        if (cur >= VillageUpgradeHelper.MAX_LEVEL) {
            return false;
        }
        if (!VillageUpgradeHelper.consumeUpgradeCost(player, this.controllingFactionId, cur)) {
            return false;
        }
        this.villageLevel = cur + 1;
        this.markDirty();
        this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
        this.worldObj
            .playSoundEffect(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D, "random.levelup", 1.0F, 1.0F);
        notifyNearby(
            new ChatComponentTranslation(
                "chat.neorism.totem_upgraded",
                getVillageName(),
                Integer.valueOf(this.villageLevel)),
            48.0D);
        rearmGarrison();
        fillGarrison();
        sendTotemGuiPacket(player);
        return true;
    }

    public int getRaidTicksRemaining() {
        return Math.max(0, this.raidTicksRemaining);
    }

    public int getRaidSecondsRemaining() {
        return (getRaidTicksRemaining() + RAID_TICKS_PER_SECOND - 1) / RAID_TICKS_PER_SECOND;
    }

    public int getBeamDefenderFactionId() {
        return this.beamDefenderFactionId;
    }

    public int getBeamAttackerFactionId() {
        return this.beamAttackerFactionId;
    }

    /**
     * Client-side smoothed capture progress used by the beam renderer.
     */
    public float getRenderCaptureProgress(float partialTick) {
        if (this.worldObj == null || !this.worldObj.isRemote) {
            return this.captureProgress;
        }
        return MathHelper.clamp_float(
            this.renderProgressPrevious + (this.renderProgress - this.renderProgressPrevious) * partialTick,
            0.0F,
            1.0F);
    }

    /**
     * Client-side smoothly scaled beacon beam visibility (0.0 to 1.0).
     */
    public float shouldRenderBeam() {
        if (!isComplete()) {
            return 0.0F;
        }
        return this.beamRenderScale;
    }

    /**
     * Canonical TotemBlockEntity.canPlayerRemoveBlock:
     * Prevents breaking enemy totems or totems currently being captured.
     */
    public boolean canPlayerRemoveBlock(EntityPlayer player) {
        if (player == null) return false;
        if (player.capabilities.isCreativeMode) return true;
        if (!player.isEntityAlive()) return false;

        int playerFactionId = FACTION_NEUTRAL;
        if (Helper.isVampire(player)) playerFactionId = FACTION_VAMPIRE;
        else if (Helper.isHunter(player)) playerFactionId = FACTION_HUNTER;

        if (playerFactionId == this.controllingFactionId) {
            if (!this.isRaidActive) {
                return true;
            } else {
                player.addChatMessage(
                    new ChatComponentTranslation(
                        "chat.neorism.totem_raid_in_progress",
                        new ChatComponentTranslation(getFactionById(this.attackingFactionId).getTranslationKey()),
                        getRaidProgress()));
                return false;
            }
        } else if (this.isRaidActive && playerFactionId == this.attackingFactionId) {
            return this.controllingFactionId == FACTION_NEUTRAL;
        } else {
            return !this.isRaidActive && this.controllingFactionId == FACTION_NEUTRAL;
        }
    }

    public boolean isComplete() {
        return this.worldObj != null
            && this.worldObj.getBlock(this.xCoord, this.yCoord, this.zCoord) == ModBlocks.totemTop
            && this.worldObj.getBlock(this.xCoord, this.yCoord - 1, this.zCoord) == ModBlocks.totem;
    }

    /**
     * Called by VillageTotemCreationHandler when a new village totem is generated.
     */
    public void initializeGeneratedVillage(Random rand) {
        this.pendingInitialPopulate = true;
    }

    public boolean onRightClick(EntityPlayer player) {
        if (this.worldObj.isRemote) {
            return true;
        }

        if (!isComplete()) {
            return false;
        }

        int meta = this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord);
        if (meta != this.controllingFactionId && (meta == FACTION_VAMPIRE || meta == FACTION_HUNTER)) {
            this.controllingFactionId = meta;
        }

        int playerFactionId = FACTION_NEUTRAL;
        if (Helper.isVampire(player)) playerFactionId = FACTION_VAMPIRE;
        else if (Helper.isHunter(player)) playerFactionId = FACTION_HUNTER;

        if (this.isRaidActive) {
            IPlayableFaction attacking = getFactionById(this.attackingFactionId);
            player.addChatMessage(
                new ChatComponentTranslation(
                    "chat.neorism.totem_raid_in_progress",
                    new ChatComponentTranslation(attacking.getTranslationKey()),
                    getRaidProgress()));
            highlightRaidEnemies(player, playerFactionId);
            return true;
        }

        if (playerFactionId != FACTION_NEUTRAL && playerFactionId != this.controllingFactionId) {
            this.startRaid(playerFactionId, player);
            return true;
        }

        if (playerFactionId == this.controllingFactionId && player instanceof EntityPlayerMP) {
            sendTotemGuiPacket((EntityPlayerMP) player);
            return true;
        }

        // Neutral player clicking a Vampire or Hunter village totem: no action.
        return true;
    }

    /**
     * Starts a points-based Tug-of-War capture battle: fixed countdown, captureProgress starting at 0.0,
     * escalating waves from both sides, and militia mobilization for Vampire raids on non-Vampire villages.
     */
    public void startRaid(int attackingFaction, EntityPlayer initiator) {
        startRaid(attackingFaction, initiator, 0);
    }

    public void startRaid(int attackingFaction, EntityPlayer initiator, int explicitAttackLevel) {
        if (attackingFaction == FACTION_NEUTRAL || this.isRaidActive) return;
        // Each village has its own raid state: multiple loaded villages with nearby players can raid concurrently.
        this.isRaidActive = true;
        this.attackingFactionId = attackingFaction;
        if (explicitAttackLevel > 0) {
            this.attackingLevel = VillageUpgradeHelper.clampLevel(explicitAttackLevel);
        } else if (initiator != null) {
            this.attackingLevel = VillageUpgradeHelper.getRaidLevelForPlayer(initiator);
        } else {
            // Anchor automatic random raids near the village's defense level (villageLevel +/- 1) so Lv.1 villages
            // are not wiped out by Lv.8 raids.
            this.attackingLevel = VillageUpgradeHelper
                .clampLevel(getVillageLevel() + this.worldObj.rand.nextInt(3) - 1);
        }
        this.captureProgress = 0.0F;
        this.raidTicksRemaining = getConfiguredRaidDurationTicks();
        this.defenderWaveTimer = 0;
        this.attackerWaveTimer = 0;
        this.timeSinceLastRaid = 0;
        this.beamDefenderFactionId = this.controllingFactionId;
        this.beamAttackerFactionId = attackingFaction;

        if (this.village != null) {
            this.village.triggerRaid(getFactionById(attackingFaction));
            this.village.setCaptureProgress(0);
        }

        IPlayableFaction attacking = getFactionById(attackingFaction);
        IPlayableFaction defending = getFaction();

        this.worldObj.playSoundEffect(
            this.xCoord + 0.5D,
            this.yCoord + 0.5D,
            this.zCoord + 0.5D,
            "random.anvil_land",
            1.5F,
            0.8F);

        // Mobilize every standing garrison fighter of the defending faction (and village golems).
        mobilizeDefendingGarrison();

        clearVillagerAttackTargets();
        // The attackers arrive as one war party that matches the garrison: a first squad of two would only feed the
        // defenders one by one. The defenders answer with a regular wave.
        int warParty = countAliveRaidSide(true);
        int squads = 0;
        do {
            spawnRaidWave(false);
        } while (++squads < MAX_OPENING_SQUADS && countAliveRaidSide(false) < warParty);
        spawnRaidWave(true);
        ensureVillagersHiding();

        syncRaidState();
        broadcastRaidAnnouncement(attacking, defending);

        ModLogger.combat(
            "Totem at [%d, %d, %d] (%s) raid initiated by %s (faction %s Lv.%d vs %s Lv.%d, duration %ds)",
            this.xCoord,
            this.yCoord,
            this.zCoord,
            getVillageName(),
            initiator != null ? initiator.getCommandSenderName() : "RandomEvent",
            attacking.getName(),
            this.attackingLevel,
            defending.getName(),
            getVillageLevel(),
            getConfiguredRaidDurationTicks() / RAID_TICKS_PER_SECOND);
    }

    private void broadcastRaidAnnouncement(IPlayableFaction attacking, IPlayableFaction defending) {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) return;
        ChatComponentTranslation message = new ChatComponentTranslation(
            "chat.neorism.village_raid_announcement",
            getVillageName(),
            this.xCoord,
            this.yCoord,
            this.zCoord,
            new ChatComponentTranslation(attacking.getTranslationKey()),
            Integer.valueOf(getAttackingLevel()),
            new ChatComponentTranslation(defending.getTranslationKey()),
            Integer.valueOf(getVillageLevel()));
        server.getConfigurationManager()
            .sendChatMsg(message);
    }

    private static int getConfiguredRaidDurationTicks() {
        return Math.max(1, Config.villageCaptureDurationSeconds) * RAID_TICKS_PER_SECOND;
    }

    @SuppressWarnings("unchecked")
    private void highlightRaidEnemies(EntityPlayer player, int playerFactionId) {
        if (this.worldObj == null || player == null) return;
        AxisAlignedBB area = getVillageArea().expand(RAID_CLEANUP_MARGIN, 32.0D, RAID_CLEANUP_MARGIN);
        if (playerFactionId == FACTION_NEUTRAL) {
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.raid_no_enemies"));
            return;
        }
        List<EntityLivingBase> list = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area);
        List<EntityLivingBase> enemies = new ArrayList<EntityLivingBase>();

        for (EntityLivingBase entity : list) {
            if (entity == null || !entity.isEntityAlive() || entity == player) continue;
            // Villagers (including converted villagers) and utility NPCs are non-combatants and invulnerable in raids.
            if (entity instanceof EntityVillager || entity instanceof EntityTaskmaster
                || entity instanceof EntityHunterTrainer
                || entity instanceof EntityVampireTaskmaster) {
                continue;
            }
            int side = getRaidSide(entity);
            boolean isEnemy = (playerFactionId == this.attackingFactionId) ? (side < 0) : (side > 0);
            if (isEnemy) {
                enemies.add(entity);
            }
        }

        if (enemies.isEmpty()) {
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.raid_no_enemies"));
            return;
        }

        player.addChatMessage(new ChatComponentTranslation("chat.neorism.raid_enemies_found", enemies.size()));

        this.worldObj
            .playSoundEffect(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D, "random.orb", 1.0F, 1.2F);

        if (player instanceof EntityPlayerMP) {
            int maxCount = Math.min(256, enemies.size());
            int[] ids = new int[maxCount];
            for (int i = 0; i < maxCount; i++) {
                ids[i] = enemies.get(i)
                    .getEntityId();
            }
            com.marrybye.neorism.common.network.PacketHandler.sendTo(
                new com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket(ids, 400, 0xFF5522),
                (EntityPlayerMP) player);
        }

        int count = 0;
        for (EntityLivingBase enemy : enemies) {
            double dx = enemy.posX - player.posX;
            double dy = enemy.posY - player.posY;
            double dz = enemy.posZ - player.posZ;
            int dist = (int) Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
            ChatComponentTranslation dirComponent = getDirectionComponent(dx, dz);

            if (count < 8) {
                String enemyName = enemy.getCommandSenderName();
                player.addChatMessage(
                    new ChatComponentTranslation(
                        "chat.neorism.raid_enemy_entry",
                        enemyName,
                        (int) enemy.posX,
                        (int) enemy.posY,
                        (int) enemy.posZ,
                        dist,
                        dirComponent));
            }
            count++;
        }
        if (enemies.size() > 8) {
            player.addChatMessage(new ChatComponentTranslation("chat.neorism.raid_more_enemies", enemies.size() - 8));
        }
    }

    private static ChatComponentTranslation getDirectionComponent(double dx, double dz) {
        // North is -Z, so atan2(dx, -dz) gives 0 degrees for north.
        double angle = Math.toDegrees(Math.atan2(dx, -dz));
        if (angle < 0) angle += 360.0D;
        String key;
        if (angle >= 337.5D || angle < 22.5D) key = "direction.neorism.north";
        else if (angle < 67.5D) key = "direction.neorism.north_east";
        else if (angle < 112.5D) key = "direction.neorism.east";
        else if (angle < 157.5D) key = "direction.neorism.south_east";
        else if (angle < 202.5D) key = "direction.neorism.south";
        else if (angle < 247.5D) key = "direction.neorism.south_west";
        else if (angle < 292.5D) key = "direction.neorism.west";
        else key = "direction.neorism.north_west";
        return new ChatComponentTranslation(key);
    }

    @Override
    public void updateEntity() {
        if (this.worldObj == null) {
            return;
        }
        ensureVillageInitialized();

        // Sync controllingFactionId with block metadata if placed/generated with metadata
        int meta = this.worldObj.getBlockMetadata(this.xCoord, this.yCoord, this.zCoord);
        if (this.controllingFactionId == FACTION_NEUTRAL && (meta == FACTION_VAMPIRE || meta == FACTION_HUNTER)
            && !this.isRaidActive) {
            this.controllingFactionId = meta;
        }

        // Client-side particle aura (canonical TotemBlockEntity.clientTick)
        if (this.worldObj.isRemote) {
            float target = MathHelper.clamp_float(this.captureProgress, 0.0F, 1.0F);
            this.renderProgressPrevious = this.renderProgress;
            if (Math.abs(target - this.renderProgress) < 0.002F) {
                this.renderProgress = target;
            } else {
                this.renderProgress += (target - this.renderProgress) * 0.18F;
            }
            boolean beamActive = this.isComplete() && this.isRaidActive && this.attackingFactionId != FACTION_NEUTRAL;
            if (beamActive) {
                this.beamRenderScale = Math.min(1.0F, this.beamRenderScale + 0.04F);
            } else {
                this.beamRenderScale = Math.max(0.0F, this.beamRenderScale - 0.03F);
            }

            if (this.worldObj.getTotalWorldTime() % 10 == 7 && this.controllingFactionId != FACTION_NEUTRAL) {
                String particle = this.controllingFactionId == FACTION_VAMPIRE ? "reddust" : "Crit";
                for (int i = 0; i < 3; i++) {
                    double px = this.xCoord + 0.5D + (this.worldObj.rand.nextDouble() - 0.5D) * 0.8D;
                    double py = this.yCoord + 0.3D + this.worldObj.rand.nextDouble() * 0.7D;
                    double pz = this.zCoord + 0.5D + (this.worldObj.rand.nextDouble() - 0.5D) * 0.8D;
                    if (this.controllingFactionId == FACTION_VAMPIRE) {
                        this.worldObj.spawnParticle("reddust", px, py, pz, 0.8D, 0.05D, 0.1D);
                    } else {
                        this.worldObj.spawnParticle("magicCrit", px, py, pz, 0.0D, 0.05D, 0.0D);
                    }
                }
            }
            return;
        }

        if (!isComplete()) {
            if (this.isRaidActive) {
                breakCapture();
            }
            return;
        }

        if (this.pendingInitialPopulate && this.worldObj.getTotalWorldTime() % 20 == 0) {
            this.pendingInitialPopulate = false;
            populateInitialFactionVillage();
        }

        long time = this.worldObj.getTotalWorldTime();

        if (!this.isRaidActive) {
            this.timeSinceLastRaid++;
            if (time % 20 == 7) {
                serverTickSecondNonCapture((int) (time / 20));
            }
            return;
        }

        serverTickRaid();
    }

    /**
     * Per-tick Tug-of-War battle driver. Spawns escalating waves from both sides, ticks the fixed
     * countdown, and finishes the battle when the timer expires.
     */
    private void serverTickRaid() {
        if (!this.isComplete()) {
            breakCapture();
            return;
        }

        // Raids only progress while a player is nearby. Unloaded chunks pause naturally because the
        // tile entity does not tick; this also freezes force-loaded villages with no players around.
        if (!hasNearbyPlayer(RAID_PLAYER_ACTIVITY_RADIUS)) {
            return;
        }

        if (this.raidTicksRemaining > 0) {
            this.raidTicksRemaining--;
        }
        this.defenderWaveTimer++;
        this.attackerWaveTimer++;

        if (this.raidTicksRemaining % 40 == 0) {
            refreshRaidMobilization();
        }

        if (this.attackerWaveTimer >= VillageUpgradeHelper.getWaveIntervalTicks(getAttackingLevel())) {
            this.attackerWaveTimer = 0;
            spawnRaidWave(false);
        }
        if (this.defenderWaveTimer >= VillageUpgradeHelper.getWaveIntervalTicks(getVillageLevel())) {
            this.defenderWaveTimer = 0;
            spawnRaidWave(true);
        }

        if (this.captureProgress >= 1.0F) {
            this.captureProgress = 1.0F;
            completeCapture(true);
            return;
        }

        if (this.raidTicksRemaining <= 0) {
            endRaidDefended();
            return;
        }

        if (this.raidTicksRemaining % RAID_TICKS_PER_SECOND == 0) {
            ensureVillagersHiding();
            syncRaidState();
        }
    }

    @SuppressWarnings("unchecked")
    private void ensureVillagersHiding() {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        List<EntityVillager> villagers = this.worldObj
            .getEntitiesWithinAABB(EntityVillager.class, getVillageArea().expand(16.0D, 32.0D, 16.0D));
        for (EntityVillager villager : villagers) {
            EntityAIHideDuringRaid.ensureGoal(villager);
        }
    }

    /**
     * Populates a newly generated Vampire, Hunter, or Neutral village with villagers and guards.
     */
    @SuppressWarnings("unchecked")
    private void populateInitialFactionVillage() {
        AxisAlignedBB area = getVillageArea();
        List<EntityVillager> villagers = this.worldObj.getEntitiesWithinAABB(EntityVillager.class, area);

        if (this.controllingFactionId == FACTION_VAMPIRE) {
            // Canonical Vampire village: convert existing villagers to EntityConvertedVillager
            for (EntityVillager v : new ArrayList<EntityVillager>(villagers)) {
                if (!(v instanceof EntityConvertedVillager) && !v.isDead) {
                    replaceWithConvertedVillager(v);
                }
            }
        } else if (this.controllingFactionId == FACTION_HUNTER) {
            // Canonical Hunter village: give villagers poisonous blood (garlic protection)
            for (EntityVillager v : villagers) {
                ExtendedCreature ext = ExtendedCreature.get(v);
                if (ext != null) {
                    ext.setPoisonousBlood(ExtendedCreature.POISONOUS_BLOOD_DOSE_DURATION);
                }
            }
        }

        fillGarrison();
        tickNonCaptureVillageSpawns();
    }

    /**
     * Canonical port of TotemBlockEntity.serverTickSecondNonCapture:
     * Every 16 seconds, maintains village population (ConvertedVillager in Vampire villages, garlic-protected Villager
     * in Hunter villages),
     * spawns Taskmaster, Hunter Trainer, and faction guards up to the garrison size of the village level, and
     * checks for random raids.
     */
    @SuppressWarnings("unchecked")
    private void serverTickSecondNonCapture(int timeInSeconds) {
        if (timeInSeconds % 16 == 0) {
            tickNonCaptureVillageSpawns();
        }

        // Automatic raids are evaluated per village and require a player nearby, so several loaded
        // villages can run raids concurrently while unloaded or empty villages cannot start one.
        long minIntervalTicks = Math.max(1L, Config.villageRandomRaidMinIntervalSeconds) * RAID_TICKS_PER_SECOND;
        int chancePerThousand = Math.max(1, Config.villageRandomRaidChancePerThousand);
        if (this.timeSinceLastRaid >= minIntervalTicks && this.worldObj.difficultySetting != EnumDifficulty.PEACEFUL
            && hasNearbyPlayer(RAID_PLAYER_ACTIVITY_RADIUS)
            && this.worldObj.rand.nextInt(1000) < chancePerThousand) {
            int raiderFaction = (this.controllingFactionId == FACTION_VAMPIRE) ? FACTION_HUNTER
                : (this.controllingFactionId == FACTION_HUNTER ? FACTION_VAMPIRE
                    : (this.worldObj.rand.nextBoolean() ? FACTION_VAMPIRE : FACTION_HUNTER));
            startRaid(raiderFaction, null);
        }
    }

    @SuppressWarnings("unchecked")
    private void tickNonCaptureVillageSpawns() {
        if (this.worldObj.getClosestPlayer(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D, 80.0D) == null) {
            return;
        }

        AxisAlignedBB area = getVillageArea();
        List<EntityVillager> villagers = this.worldObj.getEntitiesWithinAABB(EntityVillager.class, area);

        // Canonical VillageEventHandler.onSpawnVillager: maintain up to 8 villagers
        if (villagers.size() < 8) {
            if (this.controllingFactionId == FACTION_VAMPIRE) {
                EntityVillager newV = this.worldObj.rand.nextBoolean() ? new EntityConvertedVillager(this.worldObj)
                    : new EntityVillager(this.worldObj);
                spawnEntityInVillage(newV);
            } else if (this.controllingFactionId == FACTION_HUNTER) {
                EntityVillager newV = new EntityVillager(this.worldObj);
                if (spawnEntityInVillage(newV)) {
                    ExtendedCreature ext = ExtendedCreature.get(newV);
                    if (ext != null) {
                        ext.setPoisonousBlood(ExtendedCreature.POISONOUS_BLOOD_DOSE_DURATION);
                    }
                }
            } else {
                spawnEntityInVillage(new EntityVillager(this.worldObj));
            }
        }

        // Convert any infected villagers in Vampire villages or ensure at least half are converted
        if (this.controllingFactionId == FACTION_VAMPIRE) {
            int convertedCount = 0;
            for (EntityVillager v : villagers) {
                if (v instanceof EntityConvertedVillager) convertedCount++;
            }
            if (convertedCount == 0 && !villagers.isEmpty()) {
                replaceWithConvertedVillager(villagers.get(0));
            }
        }

        // Faction-specific Taskmaster and Trainer/Guard spawn
        if (this.controllingFactionId == FACTION_HUNTER) {
            List<EntityTaskmaster> taskmasters = this.worldObj.getEntitiesWithinAABB(EntityTaskmaster.class, area);
            if (taskmasters.isEmpty()) {
                EntityTaskmaster tm = new EntityTaskmaster(this.worldObj);
                tm.onSpawnWithEgg(null);
                tm.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 24);
                tm.func_110163_bv();
                spawnEntityInVillage(tm);
            }

            List<EntityHunterTrainer> trainers = this.worldObj.getEntitiesWithinAABB(EntityHunterTrainer.class, area);
            if (trainers.isEmpty()) {
                EntityHunterTrainer trainer = new EntityHunterTrainer(this.worldObj);
                trainer.onSpawnWithEgg(null);
                trainer.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 24);
                trainer.func_110163_bv();
                spawnEntityInVillage(trainer);
            }
        } else if (this.controllingFactionId == FACTION_VAMPIRE) {
            List<EntityVampireTaskmaster> taskmasters = this.worldObj
                .getEntitiesWithinAABB(EntityVampireTaskmaster.class, area);
            if (taskmasters.isEmpty()) {
                EntityVampireTaskmaster tm = new EntityVampireTaskmaster(this.worldObj);
                tm.onSpawnWithEgg(null);
                tm.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 24);
                tm.func_110163_bv();
                spawnEntityInVillage(tm);
            }
        }

        // Losses are replaced one guard at a time.
        if (getGarrison().size() < VillageUpgradeHelper.getGarrisonSize(getVillageLevel())) {
            spawnGarrisonGuard();
        }
    }

    /**
     * Living guards of the controlling faction posted at this totem. Taskmasters, trainers and wild faction mobs
     * passing by do not count.
     */
    @SuppressWarnings("unchecked")
    private List<EntityCreature> getGarrison() {
        Class<? extends EntityCreature> type = this.controllingFactionId == FACTION_VAMPIRE ? EntityVampireBase.class
            : (this.controllingFactionId == FACTION_HUNTER ? EntityHunterBase.class : EntityNeutralMercenary.class);
        List<EntityCreature> garrison = new ArrayList<EntityCreature>();
        List<EntityCreature> candidates = (List<EntityCreature>) (List<?>) this.worldObj
            .getEntitiesWithinAABB(type, getVillageArea().expand(RAID_CLEANUP_MARGIN, 32.0D, RAID_CLEANUP_MARGIN));
        for (EntityCreature candidate : candidates) {
            if (!candidate.isEntityAlive() || !candidate.hasHome()) continue;
            if (candidate instanceof EntityTaskmaster || candidate instanceof EntityHunterTrainer
                || candidate instanceof EntityVampireTaskmaster) continue;
            net.minecraft.util.ChunkCoordinates home = candidate.getHomePosition();
            if (home.posX == this.xCoord && home.posY == this.yCoord && home.posZ == this.zCoord) {
                garrison.add(candidate);
            }
        }
        return garrison;
    }

    private void spawnGarrisonGuard() {
        if (this.controllingFactionId == FACTION_NEUTRAL) {
            spawnNeutralMercenaryGuard();
        } else {
            spawnVillageGuard(this.controllingFactionId);
        }
    }

    private void fillGarrison() {
        for (int i = getGarrison().size(); i < VillageUpgradeHelper.getGarrisonSize(getVillageLevel()); i++) {
            spawnGarrisonGuard();
        }
    }

    /**
     * Replaces the current guards with recruits of the new village level, so an upgrade improves the whole
     * garrison instead of only the guards recruited later.
     */
    private void rearmGarrison() {
        for (EntityCreature guard : getGarrison()) {
            EntityCreature recruit = createGuard(this.controllingFactionId);
            if (recruit == null) continue;
            recruit.copyLocationAndAnglesFrom(guard);
            // A wider unit (Baron) may not fit where the old guard stood.
            if (!this.worldObj.getCollidingBoundingBoxes(recruit, recruit.boundingBox)
                .isEmpty()) continue;
            recruit.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 32);
            if (this.worldObj.spawnEntityInWorld(recruit)) {
                guard.setDead();
            }
        }
    }

    /**
     * Ends the raid role of an NPC. Fighters of the faction that holds the village stay as garrison; the beaten side
     * loses its post, so it roams and despawns like wild mobs instead of besieging the village forever.
     */
    public void releaseRaidRole(EntityCreature entity) {
        ((IVillageCaptureEntity) entity).stopVillageAttackDefense();
        if (getEntityFactionId(entity) == this.controllingFactionId) {
            entity.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 32);
        } else {
            entity.detachHome();
        }
    }

    /**
     * Dismisses the guards of the current faction right before the village changes hands.
     */
    private void dismissGarrison() {
        for (EntityCreature guard : getGarrison()) {
            guard.detachHome();
        }
    }

    /**
     * Releases guards above the garrison size, left over from raid waves, farthest first.
     */
    private void releaseExcessGarrison() {
        List<EntityCreature> garrison = getGarrison();
        Collections.sort(garrison, new java.util.Comparator<EntityCreature>() {

            @Override
            public int compare(EntityCreature a, EntityCreature b) {
                return Double.compare(distanceSqTo(a), distanceSqTo(b));
            }
        });
        for (int i = VillageUpgradeHelper.getGarrisonSize(getVillageLevel()); i < garrison.size(); i++) {
            EntityCreature excess = garrison.get(i);
            excess.detachHome();
            if (excess instanceof EntityNeutralMercenary) excess.setDead();
        }
    }

    private double distanceSqTo(EntityCreature entity) {
        return entity.getDistanceSq(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D);
    }

    /**
     * Returns +1 for an attacking-raid NPC/player, -1 for a defending-raid NPC/player, 0 for bystanders.
     */
    public int getRaidSide(EntityLivingBase entity) {
        if (entity == null || this.attackingFactionId == FACTION_NEUTRAL) return 0;

        if (entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) entity;
            int playerFactionId = getEntityFactionId(player);
            if (playerFactionId == this.attackingFactionId) return 1;
            if (this.controllingFactionId != FACTION_NEUTRAL) {
                return playerFactionId == this.controllingFactionId ? -1 : 0;
            }
            // Neutral village: the attacking faction is the only attacker, everyone else defends it.
            return -1;
        }

        if (entity instanceof IVillageCaptureEntity) {
            IVillageCaptureEntity captureEntity = (IVillageCaptureEntity) entity;
            ICaptureAttributes captureInfo = captureEntity.getCaptureInfo();
            if (captureInfo == this) {
                if (captureEntity.isAttackingVillage()) return 1;
                if (captureEntity.isDefendingVillage()) return -1;
                return 0;
            }
            if (captureInfo != null) return 0;
        }

        if (entity instanceof EntityVillager) return 0;
        if (entity instanceof EntityTaskmaster || entity instanceof EntityHunterTrainer
            || entity instanceof EntityVampireTaskmaster) return 0;

        if (entity instanceof EntityNeutralMercenary) {
            return this.controllingFactionId == FACTION_NEUTRAL ? -1 : 0;
        }

        if (entity instanceof EntityIronGolem) {
            // Village golems always defend their totem regardless of the controlling faction.
            return -1;
        }

        int factionId = getEntityFactionId(entity);
        if (factionId == FACTION_NEUTRAL) return 0;
        if (factionId == this.attackingFactionId) return 1;
        if (this.controllingFactionId != FACTION_NEUTRAL && factionId == this.controllingFactionId) return -1;
        if (this.controllingFactionId == FACTION_NEUTRAL && factionId == FACTION_HUNTER
            && this.attackingFactionId != FACTION_HUNTER) {
            return -1;
        }
        return 0;
    }

    /**
     * Scores a Tug-of-War kill. Only enemy-faction kills change the bar; environmental,
     * friendly-fire, and bystander deaths are ignored.
     */
    public void onEntityDeath(EntityLivingBase victim, DamageSource source) {
        if (this.worldObj == null || this.worldObj.isRemote || !this.isRaidActive || victim == null) return;
        if (!hasNearbyPlayer(RAID_PLAYER_ACTIVITY_RADIUS)) return;
        if (victim instanceof EntityPlayer) return;

        int victimSide = getRaidSide(victim);
        if (victimSide == 0) return;
        int killerSide = getKillerRaidSide(source, victim);
        if (killerSide == 0 || killerSide == victimSide) {
            ModLogger.combat(
                "Village raid kill ignored at [%d, %d, %d]: victim=%s side=%d killer=%s side=%d source=%s",
                this.xCoord,
                this.yCoord,
                this.zCoord,
                victim.getCommandSenderName(),
                victimSide,
                source != null && source.getEntity() != null ? source.getEntity()
                    .getCommandSenderName() : "environment",
                killerSide,
                source != null ? source.damageType : "null");
            return;
        }

        float baseStep = 1.0F / Math.max(1, Config.villageCaptureKillsToFill);
        float weight = 1.0F;
        if (victim instanceof EntityVampireBaron || victim instanceof EntityIronGolem) {
            weight = 3.0F;
        } else if (victim instanceof EntityAdvancedVampire || victim instanceof EntityAdvancedHunter
            || (victim instanceof EntityNeutralMercenary && ((EntityNeutralMercenary) victim).isVeteran())) {
                weight = 1.5F;
            }
        float step = baseStep * weight;
        if (victimSide < 0 && killerSide > 0) {
            this.captureProgress = MathHelper.clamp_float(this.captureProgress + step, 0.0F, 1.0F);
            ModLogger.combat(
                "Village raid progress +%.4f -> %.4f (%s killed defender %s)",
                step,
                this.captureProgress,
                source != null && source.getEntity() != null ? source.getEntity()
                    .getCommandSenderName() : "unknown",
                victim.getCommandSenderName());
            if (this.captureProgress >= 1.0F) {
                this.captureProgress = 1.0F;
                completeCapture(true);
                return;
            }
        } else if (victimSide > 0 && killerSide < 0) {
            this.captureProgress = MathHelper.clamp_float(this.captureProgress - step, 0.0F, 1.0F);
            ModLogger.combat(
                "Village raid progress -%.4f -> %.4f (%s killed attacker %s)",
                step,
                this.captureProgress,
                source != null && source.getEntity() != null ? source.getEntity()
                    .getCommandSenderName() : "unknown",
                victim.getCommandSenderName());
        }
        syncRaidState();
    }

    private int getKillerRaidSide(DamageSource source, EntityLivingBase victim) {
        Entity killer = null;
        if (source != null) {
            killer = source.getEntity();
            if (!(killer instanceof EntityLivingBase)) {
                Entity direct = source.getSourceOfDamage();
                if (direct instanceof EntityLivingBase) {
                    killer = direct;
                }
            }
        }
        if (!(killer instanceof EntityLivingBase) || killer == victim) {
            EntityLivingBase lastAttacker = victim.func_94060_bK();
            if (lastAttacker != null && lastAttacker != victim) {
                killer = lastAttacker;
            }
        }
        if (!(killer instanceof EntityLivingBase) || killer == victim) return 0;
        return getRaidSide((EntityLivingBase) killer);
    }

    private boolean hasNearbyPlayer(double radius) {
        if (this.worldObj == null) return false;
        return this.worldObj.getClosestPlayer(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D, radius)
            != null;
    }

    @SuppressWarnings("unchecked")
    private int countAliveRaidSide(boolean defender) {
        int wantedSide = defender ? -1 : 1;
        AxisAlignedBB area = getVillageArea().expand(RAID_CLEANUP_MARGIN, 32.0D, RAID_CLEANUP_MARGIN);
        List<EntityLivingBase> entities = this.worldObj.getEntitiesWithinAABB(EntityLivingBase.class, area);
        int count = 0;
        for (EntityLivingBase entity : entities) {
            if (entity == null || entity instanceof EntityPlayer || !entity.isEntityAlive()) continue;
            // Ignore mobs stuck deep underground so they never block surface wave spawns.
            if (entity.posY < this.yCoord - 12.0D || entity.posY > this.yCoord + 24.0D) continue;
            if (getRaidSide(entity) == wantedSide) count++;
        }
        return count;
    }

    private void spawnRaidWave(boolean defender) {
        int level = defender ? getVillageLevel() : getAttackingLevel();
        int cap = VillageUpgradeHelper.getMaxAlive(level, Config.villageCaptureMaxAlivePerSide);
        if (countAliveRaidSide(defender) >= cap) return;

        if (defender && this.controllingFactionId == FACTION_NEUTRAL) {
            spawnNeutralMercenaries(level, cap);
            return;
        }

        int factionId = defender ? this.controllingFactionId : this.attackingFactionId;
        if (factionId == FACTION_NEUTRAL) return;
        spawnFactionSquad(factionId, level, defender, cap);
    }

    private void spawnFactionSquad(int factionId, int level, boolean defender, int cap) {
        int squadSize = VillageUpgradeHelper.getSquadSize(level);
        float advancedChance = VillageUpgradeHelper.getAdvancedChance(level);
        float championChance = VillageUpgradeHelper.getChampionChance(level);
        for (int i = 0; i < squadSize; i++) {
            if (countAliveRaidSide(defender) >= cap) break;
            EntityCreature entity = createRaidNpc(factionId, advancedChance, championChance, level);
            if (entity == null) continue;
            if (!spawnEntityOutsideVillage(entity)) continue;
            entity.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            if (entity instanceof IVillageCaptureEntity) {
                IVillageCaptureEntity captureEntity = (IVillageCaptureEntity) entity;
                if (defender) captureEntity.defendVillage(this);
                else captureEntity.attackVillage(this);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void spawnNeutralMercenaries(int level, int cap) {
        int squadSize = VillageUpgradeHelper.getSquadSize(level);
        float veteranChance = VillageUpgradeHelper.getAdvancedChance(level);
        float golemChance = level >= 5 ? (level >= 7 ? 0.25F : 0.15F) : 0.0F;
        int maxGolems = level >= 7 ? 3 : 2;
        for (int i = 0; i < squadSize; i++) {
            if (countAliveRaidSide(true) >= cap) break;
            if (golemChance > 0.0F && this.worldObj.rand.nextFloat() < golemChance) {
                List<EntityIronGolem> golems = this.worldObj
                    .getEntitiesWithinAABB(EntityIronGolem.class, getVillageArea().expand(16.0D, 32.0D, 16.0D));
                if (golems.size() < maxGolems) {
                    EntityIronGolem golem = new EntityIronGolem(this.worldObj);
                    golem.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
                    if (spawnEntityOutsideVillage(golem)) {
                        continue;
                    }
                }
            }
            EntityNeutralMercenary mercenary = new EntityNeutralMercenary(this.worldObj);
            mercenary.onSpawnWithEgg(null);
            mercenary.setVeteran(level >= 7 || this.worldObj.rand.nextFloat() < veteranChance);
            VillageUpgradeHelper.applyUnitScaling(mercenary, FACTION_NEUTRAL, level);
            if (!spawnEntityOutsideVillage(mercenary)) continue;
            mercenary.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            mercenary.defendVillage(this);
        }
    }

    @SuppressWarnings("unchecked")
    private EntityCreature createRaidNpc(int factionId, float advancedChance, float championChance, int level) {
        if (factionId == FACTION_HUNTER) {
            boolean champion = championChance > 0.0F && this.worldObj.rand.nextFloat() < championChance;
            // Balanced combined-arms Hunter army: ~50% melee axe vanguards (EntityHunter) & ~50% ranged crossbowmen
            // (EntityAdvancedHunter) at higher levels, with both melee and ranged Champions at Lv.6-8.
            float rangedChance = Math.min(0.50F, 0.15F + (level - 1) * 0.06F);
            boolean ranged = champion ? this.worldObj.rand.nextBoolean()
                : (this.worldObj.rand.nextFloat() < rangedChance);
            EntityHunterBase hunter = ranged ? new EntityAdvancedHunter(this.worldObj)
                : new EntityHunter(this.worldObj);
            hunter.onSpawnWithEgg(null);
            VillageUpgradeHelper.applyUnitScaling(hunter, FACTION_HUNTER, level);
            if (champion) {
                net.minecraft.entity.ai.attributes.IAttributeInstance hp = hunter
                    .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.maxHealth);
                if (hp != null) {
                    hp.setBaseValue(hp.getBaseValue() * 1.25D);
                    hunter.setHealth(hunter.getMaxHealth());
                }
                if (!ranged) {
                    // Melee Hunter Champion hits harder and pushes into vampire lines
                    net.minecraft.entity.ai.attributes.IAttributeInstance atk = hunter
                        .getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.attackDamage);
                    if (atk != null) {
                        atk.setBaseValue(atk.getBaseValue() * 1.20D);
                    }
                }
            }
            return hunter;
        }
        if (factionId == FACTION_VAMPIRE) {
            if (championChance > 0.0F && this.worldObj.rand.nextFloat() < championChance) {
                List<EntityVampireBaron> barons = this.worldObj
                    .getEntitiesWithinAABB(EntityVampireBaron.class, getVillageArea().expand(16.0D, 32.0D, 16.0D));
                if (barons.size() < 1) {
                    EntityVampireBaron baron = new EntityVampireBaron(this.worldObj);
                    baron.onSpawnWithEgg(null);
                    VillageUpgradeHelper.applyUnitScaling(baron, FACTION_VAMPIRE, level);
                    return baron;
                }
            }
            boolean advanced = this.worldObj.rand.nextFloat() < advancedChance;
            if (advanced) {
                EntityAdvancedVampire vampire = new EntityAdvancedVampire(this.worldObj);
                vampire.onSpawnWithEgg(null);
                VillageUpgradeHelper.applyUnitScaling(vampire, FACTION_VAMPIRE, level);
                return vampire;
            }
            EntityVampire vampire = new EntityVampire(this.worldObj);
            vampire.onSpawnWithEgg(null);
            VillageUpgradeHelper.applyUnitScaling(vampire, FACTION_VAMPIRE, level);
            return vampire;
        }
        return null;
    }

    private boolean spawnEntityOutsideVillage(EntityCreature entity) {
        double centerX = this.xCoord + 0.5D;
        double centerZ = this.zCoord + 0.5D;

        for (int attempt = 0; attempt < 48; attempt++) {
            double angle = this.worldObj.rand.nextDouble() * Math.PI * 2.0D;
            double dist = RAID_SPAWN_DIST_MIN
                + this.worldObj.rand.nextDouble() * (RAID_SPAWN_DIST_MAX - RAID_SPAWN_DIST_MIN);
            int bx = MathHelper.floor_double(centerX + Math.cos(angle) * dist);
            int bz = MathHelper.floor_double(centerZ + Math.sin(angle) * dist);
            int[] surface = findSurfaceSpawn(bx, bz);
            if (surface == null) continue;
            entity.setLocationAndAngles(
                surface[0] + 0.5D,
                surface[1],
                surface[2] + 0.5D,
                this.worldObj.rand.nextFloat() * 360.0F,
                0.0F);
            entity.motionX = (this.worldObj.rand.nextDouble() - 0.5D) * 0.1D;
            entity.motionZ = (this.worldObj.rand.nextDouble() - 0.5D) * 0.1D;
            return this.worldObj.spawnEntityInWorld(entity);
        }
        // Fallback: if the outer ring is blocked by ravines/water/cliffs, spawn on the surface inside the village.
        return spawnEntityInVillage(entity);
    }

    /**
     * Finds a valid surface spawn position near the totem's elevation: a full opaque non-liquid ground
     * block with two air blocks above, open sky, and no deep cave/ravine/roof placement.
     */
    private int[] findSurfaceSpawn(int bx, int bz) {
        if (!this.worldObj.blockExists(bx, 0, bz)) return null;
        int by = this.worldObj.getTopSolidOrLiquidBlock(bx, bz);
        if (by <= 0 || by >= 254) return null;
        if (by < this.yCoord - 8 || by > this.yCoord + 12) return null;
        Block ground = this.worldObj.getBlock(bx, by - 1, bz);
        if (ground == null || !ground.isOpaqueCube()
            || ground.getMaterial() == Material.leaves
            || ground.getMaterial() == Material.wood
            || ground.getMaterial() == Material.cactus
            || ground.getMaterial()
                .isLiquid()
            || !ground.getMaterial()
                .isSolid()) {
            return null;
        }
        if (!this.worldObj.isAirBlock(bx, by, bz) || !this.worldObj.isAirBlock(bx, by + 1, bz)) return null;
        if (!this.worldObj.canBlockSeeTheSky(bx, by, bz)) return null;
        return new int[] { bx, by, bz };
    }

    @SuppressWarnings("unchecked")
    private void syncRaidState() {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        if (this.village != null && this.isRaidActive) {
            this.village.setCaptureProgress(getRaidProgress());
        }
        this.markDirty();
        this.worldObj.markBlockForUpdate(this.xCoord, this.yCoord, this.zCoord);
        if (this.worldObj instanceof WorldServer) {
            WorldServer server = (WorldServer) this.worldObj;
            SyncVillageRaidPacket packet = new SyncVillageRaidPacket(
                this.xCoord,
                this.yCoord,
                this.zCoord,
                server.provider.dimensionId,
                this.isRaidActive,
                getRaidTicksRemaining(),
                getConfiguredRaidDurationTicks(),
                this.captureProgress,
                this.attackingFactionId,
                this.controllingFactionId,
                getVillageName());
            for (Object object : server.playerEntities) {
                if (!(object instanceof EntityPlayerMP)) continue;
                EntityPlayerMP player = (EntityPlayerMP) object;
                if (player.dimension == server.provider.dimensionId
                    && player.getDistanceSq(this.xCoord + 0.5D, this.yCoord + 0.5D, this.zCoord + 0.5D)
                        <= 160.0D * 160.0D) {
                    PacketHandler.sendTo(packet, player);
                }
            }
        }
    }

    private boolean canAssignToThisRaid(IVillageCaptureEntity capture) {
        ICaptureAttributes existing = capture.getCaptureInfo();
        return existing == null || existing == this;
    }

    @SuppressWarnings("unchecked")
    private void mobilizeDefendingGarrison() {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        AxisAlignedBB area = getVillageArea().expand(16.0D, 32.0D, 16.0D);
        if (this.controllingFactionId == FACTION_NEUTRAL) {
            List<EntityNeutralMercenary> mercenaries = this.worldObj
                .getEntitiesWithinAABB(EntityNeutralMercenary.class, area);
            for (EntityNeutralMercenary mercenary : mercenaries) {
                if (mercenary == null || !mercenary.isEntityAlive() || !canAssignToThisRaid(mercenary)) continue;
                mercenary.defendVillage(this);
                mercenary.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        } else if (this.controllingFactionId == FACTION_HUNTER) {
            List<EntityHunterBase> hunters = this.worldObj.getEntitiesWithinAABB(EntityHunterBase.class, area);
            for (EntityHunterBase hunter : hunters) {
                if (hunter == null || !hunter.isEntityAlive() || !canAssignToThisRaid(hunter)) continue;
                if (hunter instanceof EntityTaskmaster || hunter instanceof EntityHunterTrainer) continue;
                hunter.defendVillage(this);
                hunter.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        } else if (this.controllingFactionId == FACTION_VAMPIRE) {
            List<EntityVampireBase> vampires = this.worldObj.getEntitiesWithinAABB(EntityVampireBase.class, area);
            for (EntityVampireBase vampire : vampires) {
                if (vampire == null || !vampire.isEntityAlive() || !canAssignToThisRaid(vampire)) continue;
                if (vampire instanceof EntityVampireTaskmaster) continue;
                vampire.defendVillage(this);
                vampire.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        }
        List<EntityIronGolem> golems = this.worldObj.getEntitiesWithinAABB(EntityIronGolem.class, area);
        for (EntityIronGolem golem : golems) {
            if (golem != null && golem.isEntityAlive()) {
                golem.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        }
    }

    /**
     * Periodically re-attaches raid roles and extended home radius to friendly/enemy fighters
     * inside the raid area, catching NPCs that lost their role after a chunk reload.
     */
    @SuppressWarnings("unchecked")
    private void refreshRaidMobilization() {
        if (this.worldObj == null || this.worldObj.isRemote || !this.isRaidActive) return;
        AxisAlignedBB area = getVillageArea().expand(RAID_CLEANUP_MARGIN, 32.0D, RAID_CLEANUP_MARGIN);

        // Defending faction garrison
        if (this.controllingFactionId == FACTION_NEUTRAL) {
            List<EntityNeutralMercenary> mercenaries = this.worldObj
                .getEntitiesWithinAABB(EntityNeutralMercenary.class, area);
            for (EntityNeutralMercenary mercenary : mercenaries) {
                if (mercenary == null || !mercenary.isEntityAlive() || !canAssignToThisRaid(mercenary)) continue;
                if (!mercenary.isAttackingVillage() && !mercenary.isDefendingVillage()) {
                    mercenary.defendVillage(this);
                }
                mercenary.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        } else if (this.controllingFactionId == FACTION_HUNTER) {
            List<EntityHunterBase> hunters = this.worldObj.getEntitiesWithinAABB(EntityHunterBase.class, area);
            for (EntityHunterBase hunter : hunters) {
                if (hunter == null || !hunter.isEntityAlive() || !canAssignToThisRaid(hunter)) continue;
                if (hunter instanceof EntityTaskmaster || hunter instanceof EntityHunterTrainer) continue;
                if (!hunter.isAttackingVillage() && !hunter.isDefendingVillage()) {
                    hunter.defendVillage(this);
                }
                hunter.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        } else if (this.controllingFactionId == FACTION_VAMPIRE) {
            List<EntityVampireBase> vampires = this.worldObj.getEntitiesWithinAABB(EntityVampireBase.class, area);
            for (EntityVampireBase vampire : vampires) {
                if (vampire == null || !vampire.isEntityAlive() || !canAssignToThisRaid(vampire)) continue;
                if (vampire instanceof EntityVampireTaskmaster) continue;
                if (!vampire.isAttackingVillage() && !vampire.isDefendingVillage()) {
                    vampire.defendVillage(this);
                }
                vampire.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        }

        // Attacking faction fighters inside the raid zone
        if (this.attackingFactionId == FACTION_HUNTER) {
            List<EntityHunterBase> hunters = this.worldObj.getEntitiesWithinAABB(EntityHunterBase.class, area);
            for (EntityHunterBase hunter : hunters) {
                if (hunter == null || !hunter.isEntityAlive() || !canAssignToThisRaid(hunter)) continue;
                if (hunter instanceof EntityTaskmaster || hunter instanceof EntityHunterTrainer) continue;
                if (!hunter.isAttackingVillage() && !hunter.isDefendingVillage()) {
                    hunter.attackVillage(this);
                }
                hunter.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        } else if (this.attackingFactionId == FACTION_VAMPIRE) {
            List<EntityVampireBase> vampires = this.worldObj.getEntitiesWithinAABB(EntityVampireBase.class, area);
            for (EntityVampireBase vampire : vampires) {
                if (vampire == null || !vampire.isEntityAlive() || !canAssignToThisRaid(vampire)) continue;
                if (vampire instanceof EntityVampireTaskmaster) continue;
                if (!vampire.isAttackingVillage() && !vampire.isDefendingVillage()) {
                    vampire.attackVillage(this);
                }
                vampire.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        }

        List<EntityIronGolem> golems = this.worldObj.getEntitiesWithinAABB(EntityIronGolem.class, area);
        for (EntityIronGolem golem : golems) {
            if (golem != null && golem.isEntityAlive()) {
                golem.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 64);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void cleanupRaidEntities() {
        if (this.worldObj == null) return;
        AxisAlignedBB area = getVillageArea().expand(RAID_CLEANUP_MARGIN, 32.0D, RAID_CLEANUP_MARGIN);
        List<IVillageCaptureEntity> captureEntities = new ArrayList<IVillageCaptureEntity>(
            this.worldObj.getEntitiesWithinAABB(IVillageCaptureEntity.class, area));
        for (IVillageCaptureEntity captureEntity : captureEntities) {
            if (captureEntity.getCaptureInfo() == this) {
                // Release raid role but keep survivors alive so players must finish them off.
                if (captureEntity instanceof EntityCreature) {
                    releaseRaidRole((EntityCreature) captureEntity);
                } else {
                    captureEntity.stopVillageAttackDefense();
                }
            }
        }
        List<EntityIronGolem> golems = this.worldObj.getEntitiesWithinAABB(EntityIronGolem.class, area);
        for (EntityIronGolem golem : golems) {
            if (golem != null && golem.isEntityAlive()) {
                golem.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 32);
            }
        }
    }

    private int getEntityFactionId(EntityLivingBase entity) {
        if (entity instanceof EntityPlayer) {
            EntityPlayer p = (EntityPlayer) entity;
            if (Helper.isVampire(p)) return FACTION_VAMPIRE;
            if (Helper.isHunter(p)) return FACTION_HUNTER;
            return FACTION_NEUTRAL;
        }
        if (entity instanceof IVampireEntity) return FACTION_VAMPIRE;
        if (entity instanceof IHunterEntity) return FACTION_HUNTER;
        if (entity instanceof EntityIronGolem && this.controllingFactionId != FACTION_VAMPIRE) {
            return this.controllingFactionId == FACTION_NEUTRAL ? FACTION_HUNTER : this.controllingFactionId;
        }
        return FACTION_NEUTRAL;
    }

    /**
     * Spawns a normal peacetime village guard. Capture roles are only assigned during an active raid.
     */
    private void spawnVillageGuard(int factionId) {
        EntityCreature entity = createGuard(factionId);
        if (entity != null) {
            entity.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 32);
            spawnEntityInVillage(entity);
        }
    }

    private EntityCreature createGuard(int factionId) {
        int lv = getVillageLevel();
        float advancedChance = VillageUpgradeHelper.getAdvancedChance(lv);
        if (factionId != FACTION_NEUTRAL) {
            return createRaidNpc(factionId, advancedChance, VillageUpgradeHelper.getChampionChance(lv), lv);
        }
        EntityNeutralMercenary mercenary = new EntityNeutralMercenary(this.worldObj);
        mercenary.onSpawnWithEgg(null);
        mercenary.setVeteran(lv >= 7 || this.worldObj.rand.nextFloat() < advancedChance);
        VillageUpgradeHelper.applyUnitScaling(mercenary, FACTION_NEUTRAL, lv);
        return mercenary;
    }

    private void spawnNeutralMercenaryGuard() {
        EntityCreature mercenary = createGuard(FACTION_NEUTRAL);
        mercenary.setHomeArea(this.xCoord, this.yCoord, this.zCoord, 32);
        spawnEntityInVillage(mercenary);
    }

    private boolean spawnEntityInVillage(EntityCreature entity) {
        for (int attempt = 0; attempt < 35; attempt++) {
            // Pick an angle and distance between 4 and 16 blocks away from totem to prevent stacking
            double angle = this.worldObj.rand.nextDouble() * Math.PI * 2.0D;
            double distance = 4.0D + this.worldObj.rand.nextDouble() * 12.0D;
            int bx = MathHelper.floor_double(this.xCoord + 0.5D + Math.cos(angle) * distance);
            int bz = MathHelper.floor_double(this.zCoord + 0.5D + Math.sin(angle) * distance);
            int[] surface = findSurfaceSpawn(bx, bz);
            if (surface == null) continue;
            entity.setLocationAndAngles(
                surface[0] + 0.5D,
                surface[1],
                surface[2] + 0.5D,
                this.worldObj.rand.nextFloat() * 360.0F,
                0.0F);
            entity.motionX = (this.worldObj.rand.nextDouble() - 0.5D) * 0.1D;
            entity.motionZ = (this.worldObj.rand.nextDouble() - 0.5D) * 0.1D;
            this.worldObj.spawnEntityInWorld(entity);
            return true;
        }
        return false;
    }

    private void endRaidDefended() {
        this.worldObj.playSoundEffect(
            this.xCoord + 0.5D,
            this.yCoord + 0.5D,
            this.zCoord + 0.5D,
            "random.successful_hit",
            1.5F,
            0.9F);
        notifyNearby(new ChatComponentTranslation("chat.neorism.totem_raid_defended"), 64.0D);
        ModLogger
            .combat("Totem [%d, %d, %d] (%s) raid repelled", this.xCoord, this.yCoord, this.zCoord, getVillageName());
        finishRaid(false);
    }

    private void finishRaid(boolean captured) {
        this.isRaidActive = false;
        this.attackingFactionId = FACTION_NEUTRAL;
        this.captureProgress = captured ? 1.0F : 0.0F;
        this.raidTicksRemaining = 0;
        this.defenderWaveTimer = 0;
        this.attackerWaveTimer = 0;
        this.timeSinceLastRaid = 0;
        if (this.village != null) {
            this.village.endRaid(captured);
        }
        cleanupRaidEntities();
        releaseExcessGarrison();
        if (isComplete()) {
            tickNonCaptureVillageSpawns();
        }
        syncRaidState();
    }

    public void breakCapture() {
        if (this.worldObj == null) return;
        finishRaid(false);
    }

    /**
     * Finds the nearest loaded, valid TileEntityTotem in the given world within maxRadius
     * (or whose village area contains the given coordinates).
     */
    public static TileEntityTotem getTotemNear(net.minecraft.world.World world, double x, double y, double z,
        double maxRadius) {
        if (world == null) return null;
        TileEntityTotem best = null;
        double bestDistSq = maxRadius * maxRadius;
        net.minecraft.util.Vec3 posVec = net.minecraft.util.Vec3.createVectorHelper(x, y, z);
        for (TileEntityTotem totem : getActiveTotems(world)) {
            if (totem == null || totem.worldObj != world || totem.isInvalid()) continue;
            double dx = (totem.xCoord + 0.5D) - x;
            double dy = (totem.yCoord + 0.5D) - y;
            double dz = (totem.zCoord + 0.5D) - z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq <= bestDistSq || totem.getVillageArea()
                .isVecInside(posVec)) {
                if (best == null || distSq < bestDistSq) {
                    best = totem;
                    bestDistSq = distSq;
                }
            }
        }
        return best;
    }

    /**
     * Finds the nearest active-raid totem whose village area (plus margin) contains the given position.
     */
    public static TileEntityTotem getRaidTotemNear(net.minecraft.world.World world, double x, double y, double z,
        double margin) {
        if (world == null) return null;
        TileEntityTotem best = null;
        double bestDistSq = Double.MAX_VALUE;
        Vec3 posVec = Vec3.createVectorHelper(x, y, z);
        for (TileEntityTotem totem : getActiveTotems(world)) {
            if (totem == null || totem.worldObj != world || totem.isInvalid() || !totem.isRaidActive()) continue;
            double dx = (totem.xCoord + 0.5D) - x;
            double dy = (totem.yCoord + 0.5D) - y;
            double dz = (totem.zCoord + 0.5D) - z;
            double distSq = dx * dx + dy * dy + dz * dz;
            if (distSq > 128.0D * 128.0D) continue;
            if (!totem.getVillageArea()
                .expand(margin, margin, margin)
                .isVecInside(posVec)) continue;
            if (best == null || distSq < bestDistSq) {
                best = totem;
                bestDistSq = distSq;
            }
        }
        return best;
    }

    /**
     * Villagers inside a village with an active raid are protected and ignored by all faction forces.
     */
    public static boolean isVillagerProtectedInActiveRaid(EntityVillager villager) {
        if (villager == null || villager.worldObj == null || villager.worldObj.isRemote) return false;
        return getRaidTotemNear(villager.worldObj, villager.posX, villager.posY, villager.posZ, 32.0D) != null;
    }

    @SuppressWarnings("unchecked")
    private void clearVillagerAttackTargets() {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        List<EntityLivingBase> entities = this.worldObj
            .getEntitiesWithinAABB(EntityLivingBase.class, getVillageArea().expand(32.0D, 32.0D, 32.0D));
        for (EntityLivingBase entity : entities) {
            if (!(entity instanceof net.minecraft.entity.EntityLiving)) continue;
            if (!(entity instanceof IVampireEntity || entity instanceof IHunterEntity
                || entity instanceof EntityNeutralMercenary)) continue;
            net.minecraft.entity.EntityLiving living = (net.minecraft.entity.EntityLiving) entity;
            if (living.getAttackTarget() instanceof EntityVillager) {
                living.setAttackTarget(null);
                living.setRevengeTarget(null);
            }
        }
    }

    /**
     * Immediately forces this village totem to belong to the specified faction ID.
     * Canonical port of TotemBlockEntity.setForcedFaction -> completeCapture(false).
     */
    @SuppressWarnings("unchecked")
    public void forceFaction(int factionId) {
        if (this.worldObj == null || this.worldObj.isRemote) return;
        if (factionId == FACTION_NEUTRAL) {
            AxisAlignedBB area = getVillageArea();
            List<EntityVillager> villagers = this.worldObj.getEntitiesWithinAABB(EntityVillager.class, area);
            for (EntityVillager v : new ArrayList<EntityVillager>(villagers)) {
                if (v.isDead) continue;
                if (v.isPotionActive(ModPotions.sanguinare)) {
                    v.removePotionEffect(ModPotions.sanguinare.id);
                }
                if (v instanceof EntityConvertedVillager) {
                    EntityVillager cured = new EntityVillager(this.worldObj, v.getProfession());
                    cured.copyLocationAndAnglesFrom(v);
                    v.setDead();
                    this.worldObj.spawnEntityInWorld(cured);
                    v = cured;
                }
                ExtendedCreature ext = ExtendedCreature.get(v);
                if (ext != null) {
                    ext.setPoisonousBlood(0);
                }
            }
            List<EntityHunterTrainer> trainers = this.worldObj.getEntitiesWithinAABB(EntityHunterTrainer.class, area);
            for (EntityHunterTrainer t : trainers) t.setDead();
            List<EntityTaskmaster> taskmasters = this.worldObj.getEntitiesWithinAABB(EntityTaskmaster.class, area);
            for (EntityTaskmaster tm : taskmasters) tm.setDead();
            List<EntityVampireTaskmaster> vTaskmasters = this.worldObj
                .getEntitiesWithinAABB(EntityVampireTaskmaster.class, area);
            for (EntityVampireTaskmaster vtm : vTaskmasters) vtm.setDead();

            dismissGarrison();
            this.setControllingFactionId(FACTION_NEUTRAL);
            this.breakCapture();
            populateInitialFactionVillage();
            ModLogger.combat(
                "Totem [%d, %d, %d] (%s) forced to Neutral",
                this.xCoord,
                this.yCoord,
                this.zCoord,
                getVillageName());
            return;
        }
        this.beamDefenderFactionId = this.controllingFactionId;
        this.beamAttackerFactionId = factionId;
        this.attackingFactionId = factionId;
        completeCapture(false);
        populateInitialFactionVillage();
    }

    /**
     * Canonical TotemBlockEntity.completeCapture & VillageEventHandler.onUpdateCreaturesOnCapture:
     * Flips controlling faction, converts/cures villagers, spawns trainer/taskmaster, and announces victory.
     */
    @SuppressWarnings("unchecked")
    private void completeCapture(boolean notifyPlayer) {
        int newFactionId = this.attackingFactionId;
        IPlayableFaction attacking = getFactionById(newFactionId);

        AxisAlignedBB area = getVillageArea();
        List<EntityVillager> villagers = this.worldObj.getEntitiesWithinAABB(EntityVillager.class, area);

        if (newFactionId == FACTION_VAMPIRE) {
            // Vampire capture: every villager becomes a converted villager with vampire trades.
            for (EntityVillager v : new ArrayList<EntityVillager>(villagers)) {
                if (v instanceof EntityConvertedVillager || v.isDead) continue;
                ExtendedCreature ext = ExtendedCreature.get(v);
                if (ext != null) {
                    ext.setPoisonousBlood(0);
                }
                replaceWithConvertedVillager(v);
            }
            List<EntityHunterTrainer> trainers = this.worldObj.getEntitiesWithinAABB(EntityHunterTrainer.class, area);
            for (EntityHunterTrainer t : trainers) {
                t.setDead();
            }
            List<EntityTaskmaster> taskmasters = this.worldObj.getEntitiesWithinAABB(EntityTaskmaster.class, area);
            for (EntityTaskmaster tm : taskmasters) {
                tm.setDead();
            }
        } else if (newFactionId == FACTION_HUNTER) {
            // Hunter capture: cure converted villagers, apply garlic blood protection; trainer/taskmaster spawn below.
            for (EntityVillager v : new ArrayList<EntityVillager>(villagers)) {
                if (v.isDead) continue;
                if (v.isPotionActive(ModPotions.sanguinare)) {
                    v.removePotionEffect(ModPotions.sanguinare.id);
                }
                if (v instanceof EntityConvertedVillager) {
                    EntityVillager cured = new EntityVillager(this.worldObj, v.getProfession());
                    cured.copyLocationAndAnglesFrom(v);
                    v.setDead();
                    this.worldObj.spawnEntityInWorld(cured);
                    v = cured;
                }
                ExtendedCreature ext = ExtendedCreature.get(v);
                if (ext != null) {
                    ext.setPoisonousBlood(ExtendedCreature.POISONOUS_BLOOD_DOSE_DURATION);
                }
            }
            List<EntityVampireTaskmaster> vTaskmasters = this.worldObj
                .getEntitiesWithinAABB(EntityVampireTaskmaster.class, area);
            for (EntityVampireTaskmaster vtm : vTaskmasters) {
                vtm.setDead();
            }
        }

        List<EntityNeutralMercenary> mercenaries = this.worldObj
            .getEntitiesWithinAABB(EntityNeutralMercenary.class, area.expand(16.0D, 32.0D, 16.0D));
        for (EntityNeutralMercenary mercenary : mercenaries) {
            mercenary.setDead();
        }

        if (notifyPlayer) {
            // Hostile capture damages village fortifications by 2 levels (min 1) so attackers cannot inherit Lv.8 free.
            this.villageLevel = VillageUpgradeHelper.clampLevel(getVillageLevel() - 2);
        }
        if (newFactionId != this.controllingFactionId) dismissGarrison();
        this.setControllingFactionId(newFactionId);
        finishRaid(true);

        if (notifyPlayer) {
            this.worldObj.playSoundEffect(
                this.xCoord + 0.5D,
                this.yCoord + 0.5D,
                this.zCoord + 0.5D,
                "ambient.weather.thunder",
                2.0F,
                1.0F);
            notifyNearby(
                new ChatComponentTranslation(
                    "chat.neorism.totem_raid_captured",
                    new ChatComponentTranslation(attacking.getTranslationKey())),
                64.0D);
        }

        ModLogger.combat(
            "Totem [%d, %d, %d] (%s) captured by %s",
            this.xCoord,
            this.yCoord,
            this.zCoord,
            getVillageName(),
            attacking.getName());
    }

    private void replaceWithConvertedVillager(EntityVillager villager) {
        EntityConvertedVillager converted = new EntityConvertedVillager(this.worldObj);
        converted.setProfession(villager.getProfession());
        converted.copyLocationAndAnglesFrom(villager);
        villager.setDead();
        this.worldObj.spawnEntityInWorld(converted);
    }

    @SuppressWarnings("unchecked")
    private void notifyNearby(ChatComponentTranslation message, double radius) {
        List<EntityPlayer> players = this.worldObj.getEntitiesWithinAABB(
            EntityPlayer.class,
            AxisAlignedBB.getBoundingBox(
                this.xCoord - radius,
                this.yCoord - 32,
                this.zCoord - radius,
                this.xCoord + radius,
                this.yCoord + 32,
                this.zCoord + radius));
        for (EntityPlayer p : players) {
            p.addChatMessage(message);
        }
    }

    @Override
    public IPlayableFaction getAttackingFaction() {
        return getFactionById(this.attackingFactionId);
    }

    @Override
    public IPlayableFaction getDefendingFaction() {
        return getFaction();
    }

    @Override
    public int getX() {
        return this.xCoord;
    }

    @Override
    public int getY() {
        return this.yCoord;
    }

    @Override
    public int getZ() {
        return this.zCoord;
    }

    @Override
    public AxisAlignedBB getVillageArea() {
        double r = 56.0D;
        int cx = this.xCoord;
        int cz = this.zCoord;
        if (this.worldObj != null && this.worldObj.villageCollectionObj != null) {
            net.minecraft.village.Village v = this.worldObj.villageCollectionObj
                .findNearestVillage(this.xCoord, this.yCoord, this.zCoord, 64);
            if (v != null && v.getCenter() != null) {
                r = Math.max(56.0D, v.getVillageRadius() + 16.0D);
                cx = v.getCenter().posX;
                cz = v.getCenter().posZ;
            }
        }
        return AxisAlignedBB.getBoundingBox(cx - r, this.yCoord - 32.0D, cz - r, cx + r, this.yCoord + 48.0D, cz + r);
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public AxisAlignedBB getRenderBoundingBox() {
        return INFINITE_EXTENT_AABB;
    }

    @Override
    @cpw.mods.fml.relauncher.SideOnly(cpw.mods.fml.relauncher.Side.CLIENT)
    public double getMaxRenderDistanceSquared() {
        return 65536.0D;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.controllingFactionId = tag.getInteger("ControllingFaction");
        this.attackingFactionId = tag.getInteger("AttackingFaction");
        this.villageLevel = tag.hasKey("VillageLevel") ? VillageUpgradeHelper.clampLevel(tag.getInteger("VillageLevel"))
            : VillageUpgradeHelper.MIN_LEVEL;
        this.attackingLevel = tag.hasKey("AttackingLevel")
            ? VillageUpgradeHelper.clampLevel(tag.getInteger("AttackingLevel"))
            : VillageUpgradeHelper.MIN_LEVEL;
        this.isRaidActive = tag.getBoolean("IsRaidActive");
        this.captureProgress = tag.hasKey("CaptureProgress")
            ? MathHelper.clamp_float(tag.getFloat("CaptureProgress"), 0.0F, 1.0F)
            : 0.0F;
        this.raidTicksRemaining = tag.getInteger("RaidTicksRemaining");
        this.defenderWaveTimer = tag.getInteger("DefenderWaveTimer");
        this.attackerWaveTimer = tag.getInteger("AttackerWaveTimer");
        this.beamDefenderFactionId = tag.hasKey("BeamDefenderFaction") ? tag.getInteger("BeamDefenderFaction")
            : this.controllingFactionId;
        this.beamAttackerFactionId = tag.hasKey("BeamAttackerFaction") ? tag.getInteger("BeamAttackerFaction")
            : this.attackingFactionId;
        this.timeSinceLastRaid = tag.getLong("TimeSinceLastRaid");
        this.pendingInitialPopulate = tag.getBoolean("PendingInitialPopulate");
        if (this.isRaidActive && (this.attackingFactionId == FACTION_NEUTRAL || this.raidTicksRemaining <= 0)) {
            this.isRaidActive = false;
            this.attackingFactionId = FACTION_NEUTRAL;
        }
        if (tag.hasKey("Village")) {
            NBTTagCompound villageTag = tag.getCompoundTag("Village");
            if (this.worldObj != null) {
                this.village = new FactionVillage(this.worldObj, this.xCoord, this.yCoord, this.zCoord);
                this.village.readFromNBT(villageTag);
                this.pendingVillageTag = null;
            } else {
                this.village = null;
                this.pendingVillageTag = villageTag;
            }
        } else {
            this.village = null;
            this.pendingVillageTag = null;
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setInteger("ControllingFaction", this.controllingFactionId);
        tag.setInteger("AttackingFaction", this.attackingFactionId);
        tag.setInteger("VillageLevel", getVillageLevel());
        tag.setInteger("AttackingLevel", getAttackingLevel());
        tag.setBoolean("IsRaidActive", this.isRaidActive);
        tag.setFloat("CaptureProgress", this.captureProgress);
        tag.setInteger("RaidTicksRemaining", this.raidTicksRemaining);
        tag.setInteger("DefenderWaveTimer", this.defenderWaveTimer);
        tag.setInteger("AttackerWaveTimer", this.attackerWaveTimer);
        tag.setInteger("BeamDefenderFaction", this.beamDefenderFactionId);
        tag.setInteger("BeamAttackerFaction", this.beamAttackerFactionId);
        tag.setLong("TimeSinceLastRaid", this.timeSinceLastRaid);
        tag.setBoolean("PendingInitialPopulate", this.pendingInitialPopulate);
        if (this.village != null) {
            NBTTagCompound villageTag = new NBTTagCompound();
            this.village.writeToNBT(villageTag);
            tag.setTag("Village", villageTag);
        } else if (this.pendingVillageTag != null) {
            tag.setTag("Village", this.pendingVillageTag);
        }
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        this.writeToNBT(tag);
        return new S35PacketUpdateTileEntity(this.xCoord, this.yCoord, this.zCoord, 1, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity pkt) {
        this.readFromNBT(pkt.func_148857_g());
        if (this.worldObj != null) {
            this.worldObj.func_147479_m(this.xCoord, this.yCoord, this.zCoord);
        }
    }
}
