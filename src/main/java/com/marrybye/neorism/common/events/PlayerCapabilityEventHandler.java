package com.marrybye.neorism.common.events;

import java.util.UUID;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;

import com.marrybye.neorism.common.blocks.BlockCoffin;
import com.marrybye.neorism.common.core.ModAttributes;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.faction.FactionRestriction;
import com.marrybye.neorism.common.hunter.HunterLeveling;
import com.marrybye.neorism.common.hunter.HunterPlayer;
import com.marrybye.neorism.common.tileentity.TileEntityAltarInfusion;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.vampire.LevelAttributeModifier;
import com.marrybye.neorism.common.vampire.VampireLeveling;
import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Event handler managing IExtendedEntityProperties lifecycle, cloning across deaths, updates, and syncing.
 */
public class PlayerCapabilityEventHandler {

    private static final UUID INFECTION_WEAKNESS = UUID.fromString("f057c3e8-f7aa-42b7-a3e9-74d75f284e36");

    @SubscribeEvent
    public void onEntityConstructing(EntityEvent.EntityConstructing event) {
        if (event.entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.entity;
            FactionPlayerHandler.register(player);
            VampirePlayer.register(player);
            HunterPlayer.register(player);
            com.marrybye.neorism.common.action.ActionHandler.register(player);
            com.marrybye.neorism.common.skills.SkillHandler.register(player);

            // Register all custom attributes on players (registerAttribute is a no-op if already present).
            if (player.getAttributeMap() != null) {
                registerAttributeIfMissing(player, ModAttributes.SUNDAMAGE);
                registerAttributeIfMissing(player, ModAttributes.BLOOD_EXHAUSTION);
                registerAttributeIfMissing(player, ModAttributes.NEONATAL_DURATION);
                registerAttributeIfMissing(player, ModAttributes.DBNO_DURATION);
                registerAttributeIfMissing(player, ModAttributes.BITE_DAMAGE);
                registerAttributeIfMissing(player, ModAttributes.BITE_SPEED);
            }
        }
        if (event.entity instanceof EntityLivingBase) {
            ExtendedCreature.register((EntityLivingBase) event.entity);
        }
    }

    private static void registerAttributeIfMissing(EntityPlayer player,
        net.minecraft.entity.ai.attributes.IAttribute attribute) {
        if (player.getAttributeMap()
            .getAttributeInstance(attribute) == null) {
            player.getAttributeMap()
                .registerAttribute(attribute);
        }
    }

    @SubscribeEvent
    public void onPlayerClone(net.minecraftforge.event.entity.player.PlayerEvent.Clone event) {
        FactionPlayerHandler oldHandler = FactionPlayerHandler.get(event.original);
        FactionPlayerHandler newHandler = FactionPlayerHandler.get(event.entityPlayer);
        if (oldHandler != null && newHandler != null) {
            newHandler.copyFrom(oldHandler);
            ModLogger.debug(
                "Cloned faction properties across respawn/dimension for player %s",
                event.entityPlayer.getCommandSenderName());
        }

        com.marrybye.neorism.common.action.ActionHandler oldAh = com.marrybye.neorism.common.action.ActionHandler
            .get(event.original);
        com.marrybye.neorism.common.action.ActionHandler newAh = com.marrybye.neorism.common.action.ActionHandler
            .get(event.entityPlayer);

        VampirePlayer oldVp = VampirePlayer.get(event.original);
        VampirePlayer newVp = VampirePlayer.get(event.entityPlayer);
        if (oldVp != null && newVp != null) {
            newVp.copyFrom(oldVp);
        }

        HunterPlayer oldHp = HunterPlayer.get(event.original);
        HunterPlayer newHp = HunterPlayer.get(event.entityPlayer);
        if (oldHp != null && newHp != null) {
            newHp.copyFrom(oldHp);
        }

        if (oldAh != null && newAh != null) {
            if (event.wasDeath) {
                oldAh.deactivateAll();
            }
            newAh.copyFrom(oldAh);
        }

        com.marrybye.neorism.common.skills.SkillHandler oldSh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.original);
        com.marrybye.neorism.common.skills.SkillHandler newSh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.entityPlayer);
        if (oldSh != null && newSh != null) {
            newSh.copyFrom(oldSh);
        }

        if (event.wasDeath) {
            if (!event.entityPlayer.worldObj.isRemote && Helper.isVampire(event.entityPlayer)
                && com.marrybye.neorism.common.achievement.ModAchievements.resurrect != null) {
                event.entityPlayer
                    .triggerAchievement(com.marrybye.neorism.common.achievement.ModAchievements.resurrect);
            }
            if (newVp != null) {
                newVp.setTicksInSun(0);
                int restore = Math.min(
                    10,
                    newVp.getBloodStats()
                        .getMaxBlood());
                if (newVp.getBloodStats()
                    .getBloodLevel() < restore) {
                    newVp.getBloodStats()
                        .setBloodLevel(restore);
                }
            }
        }

        // Attribute modifiers are not persisted in NBT; reapply them after every clone (death or dimension travel).
        int level = Helper.getLevel(event.entityPlayer);
        if (Helper.isVampire(event.entityPlayer)) {
            LevelAttributeModifier.applyVampireModifiers(event.entityPlayer, level, VampireLeveling.MAX_LEVEL);
        } else {
            LevelAttributeModifier.removeVampireModifiers(event.entityPlayer);
        }
        if (Helper.isHunter(event.entityPlayer)) {
            HunterPlayer.applyHunterModifiers(event.entityPlayer, level, HunterLeveling.MAX_LEVEL);
        } else {
            HunterPlayer.removeHunterModifiers(event.entityPlayer);
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player == null) return;
        removeAltarInfusionSlowdown(event.player);
        removeInfectionWeakness(event.player);

        FactionPlayerHandler handler = FactionPlayerHandler.get(event.player);
        if (handler != null) {
            handler.sync();
            ModLogger.debug(
                "Player %s logged in with faction=%s, level=%d",
                event.player.getCommandSenderName(),
                handler.getFaction()
                    .getId(),
                handler.getCurrentLevel());
        }
        VampirePlayer vp = VampirePlayer.get(event.player);
        if (vp != null) {
            vp.syncBlood();
        }
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        if (ah != null) {
            ah.sync();
        }
        com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.player);
        if (sh != null) {
            sh.sync();
        }
    }

    /** The infection no longer lowers damage, but players infected before have the modifier in their save. */
    private static void removeInfectionWeakness(EntityPlayer player) {
        IAttributeInstance damage = player.getEntityAttribute(SharedMonsterAttributes.attackDamage);
        AttributeModifier weakness = damage == null ? null : damage.getModifier(INFECTION_WEAKNESS);
        if (weakness != null) damage.removeModifier(weakness);
    }

    private static void removeAltarInfusionSlowdown(EntityPlayer player) {
        if (player == null) return;
        IAttributeInstance speedAttr = player.getEntityAttribute(SharedMonsterAttributes.movementSpeed);
        if (speedAttr != null) {
            AttributeModifier mod = speedAttr.getModifier(TileEntityAltarInfusion.ID_MOVEMENT_SLOWDOWN);
            if (mod != null) {
                speedAttr.removeModifier(mod);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player == null) return;
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        if (ah != null) {
            ah.deactivateAll();
        }
        removeAltarInfusionSlowdown(event.player);
    }

    @SubscribeEvent
    public void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.player == null) return;
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        if (ah != null) {
            ah.deactivateAll();
        }
        removeAltarInfusionSlowdown(event.player);
        syncPlayerState(event.player);
        if (!event.player.worldObj.isRemote) {
            com.marrybye.neorism.common.world.dimensions.velmorra.VelmorraTravel.markRealm(event.player);
        }
    }

    private static void syncPlayerState(EntityPlayer player) {
        if (player == null || player.worldObj == null || player.worldObj.isRemote) return;
        FactionPlayerHandler handler = FactionPlayerHandler.get(player);
        if (handler != null) {
            handler.sync();
        }
        VampirePlayer vp = VampirePlayer.get(player);
        if (vp != null) {
            vp.syncBlood();
        }
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(player);
        if (ah != null) {
            ah.sync();
        }
        com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
            .get(player);
        if (sh != null) {
            sh.sync();
        }
    }

    /** Before the handlers that react to a death, which does not happen. */
    @SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.HIGH)
    public void onDeadlyHit(LivingDeathEvent event) {
        if (!(event.entityLiving instanceof EntityPlayer) || event.entityLiving.worldObj.isRemote) return;
        VampirePlayer vp = VampirePlayer.get((EntityPlayer) event.entityLiving);
        if (vp == null) return;
        if (vp.onDeadlyHit(event.source)) event.setCanceled(true);
        else vp.onDeath();
    }

    private static boolean isDowned(net.minecraft.entity.Entity entity) {
        VampirePlayer vp = entity instanceof EntityPlayer ? VampirePlayer.get((EntityPlayer) entity) : null;
        return vp != null && vp.isDowned();
    }

    /** The air is full in every tick already, but other mods may let players drown in their own way. */
    @SubscribeEvent
    public void onDrowning(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.source == net.minecraft.util.DamageSource.drown && event.entityLiving instanceof EntityPlayer
            && Helper.isVampire(event.entityLiving)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.HIGHEST)
    public void onDownedAttacked(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        if (event.entityLiving.worldObj.isRemote) return;
        if (isDowned(event.source.getEntity())) event.setCanceled(true);
        else if (isDowned(event.entityLiving) && VampirePlayer.get((EntityPlayer) event.entityLiving)
            .ignoresDamage(event.source)) event.setCanceled(true);
    }

    @SubscribeEvent(priority = cpw.mods.fml.common.eventhandler.EventPriority.HIGHEST)
    public void onDownedInteract(PlayerInteractEvent event) {
        if (isDowned(event.entityPlayer)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onDownedPickup(net.minecraftforge.event.entity.player.EntityItemPickupEvent event) {
        if (isDowned(event.entityPlayer)) event.setCanceled(true);
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.entityLiving instanceof EntityPlayer && !event.entityLiving.worldObj.isRemote) {
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get((EntityPlayer) event.entityLiving);
            if (ah != null) {
                ah.deactivateAll();
            }
        }
    }

    @SubscribeEvent
    public void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (event.entityPlayer != null && !event.entityPlayer.worldObj.isRemote
            && event.target instanceof EntityPlayer
            && event.entityPlayer instanceof net.minecraft.entity.player.EntityPlayerMP) {
            EntityPlayer target = (EntityPlayer) event.target;
            net.minecraft.entity.player.EntityPlayerMP viewer = (net.minecraft.entity.player.EntityPlayerMP) event.entityPlayer;
            FactionPlayerHandler fph = FactionPlayerHandler.get(target);
            if (fph != null) {
                com.marrybye.neorism.common.network.PacketHandler.sendTo(
                    new com.marrybye.neorism.common.network.packets.AppearancePacket(
                        target.getEntityId(),
                        fph.getFangType(),
                        fph.getEyeType(),
                        fph.hasGlowingEyes(),
                        fph.hasWings(),
                        fph.getWingsType()),
                    viewer);
                com.marrybye.neorism.common.network.PacketHandler.sendTo(
                    new com.marrybye.neorism.common.network.packets.SyncFactionPacket(
                        target.getEntityId(),
                        fph.getCurrentFaction() != null ? fph.getCurrentFaction()
                            .getId() : "neutral",
                        fph.getCurrentLevel(),
                        fph.getLordLevel(),
                        fph.isDisguised(),
                        (byte) (fph.titleGender() != null ? fph.titleGender()
                            .ordinal() : 0)),
                    viewer);
            }
            com.marrybye.neorism.common.action.ActionHandler targetAh = com.marrybye.neorism.common.action.ActionHandler
                .get(target);
            if (targetAh != null) {
                com.marrybye.neorism.common.network.PacketHandler.sendTo(
                    new com.marrybye.neorism.common.network.packets.SyncActionsPacket(
                        target.getEntityId(),
                        targetAh.getCooldowns(),
                        targetAh.getActiveActions()),
                    viewer);
            }
        }
        if (event.entityPlayer instanceof net.minecraft.entity.player.EntityPlayerMP
            && event.entityPlayer.worldObj != null
            && !event.entityPlayer.worldObj.isRemote
            && event.target instanceof EntityLivingBase) {
            ExtendedCreature creature = ExtendedCreature.get(event.target);
            if (creature != null) {
                int maxBlood = creature.getMaxBlood();
                if (maxBlood > 0) {
                    com.marrybye.neorism.common.network.PacketHandler.sendTo(
                        new com.marrybye.neorism.common.network.packets.SyncCreatureBloodPacket(
                            event.target.getEntityId(),
                            creature.getBlood(),
                            maxBlood,
                            creature.hasPoisonousBlood()),
                        (net.minecraft.entity.player.EntityPlayerMP) event.entityPlayer);
                }
            }
        }
    }

    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(event.player);
        if (handler != null) {
            handler.sync();
        }
        VampirePlayer vp = VampirePlayer.get(event.player);
        if (vp != null) {
            vp.syncBlood();
        }
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        if (ah != null) {
            ah.sync();
        }
        com.marrybye.neorism.common.skills.SkillHandler sh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.player);
        if (sh != null) {
            sh.sync();
        }
    }

    @SubscribeEvent
    public void onPlayerNameFormat(net.minecraftforge.event.entity.player.PlayerEvent.NameFormat event) {
        if (event.entityPlayer != null) {
            FactionPlayerHandler handler = FactionPlayerHandler.get(event.entityPlayer);
            if (handler != null && handler.getLordLevel() > 0 && !handler.isDisguised()) {
                net.minecraft.util.IChatComponent title = handler.getLordTitle();
                if (title != null) {
                    event.displayname = title.getUnformattedText() + " " + event.username;
                }
            }
        }
    }

    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (event.entityLiving instanceof net.minecraft.entity.passive.EntityBat
            && !event.entityLiving.worldObj.isRemote) {
            net.minecraft.nbt.NBTTagCompound batData = event.entityLiving.getEntityData();
            if (batData.hasKey("NeorismBatExpire")
                && event.entityLiving.worldObj.getTotalWorldTime() >= batData.getLong("NeorismBatExpire")) {
                event.entityLiving.setDead();
                return;
            }
        }
        if (event.entityLiving instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.entityLiving;
            VampirePlayer vp = VampirePlayer.get(player);
            if (vp != null) {
                vp.onUpdate();
            }
            HunterPlayer hp = HunterPlayer.get(player);
            if (hp != null) {
                hp.onUpdate();
            }
            // Human (non-vampire) players use ExtendedCreature for blood tracking.
            if (vp == null || !Helper.isVampire(player)) {
                ExtendedCreature humanCreature = ExtendedCreature.get(player);
                if (humanCreature != null) {
                    humanCreature.updateLiving();
                }
            }
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get(player);
            if (ah != null) {
                ah.onUpdate();
            }
            if (player.ticksExisted % 10 == 0) {
                Helper.updateArmorSpeedModifiers(player);
            }
            if (!player.worldObj.isRemote && player.ticksExisted % 20 == 0) {
                FactionPlayerHandler handler = FactionPlayerHandler.get(player);
                if (handler != null && handler.getLordLevel() > 0) {
                    com.marrybye.neorism.common.entity.minion.PlayerMinionController controller = handler
                        .getMinionController();
                    if (controller != null) {
                        controller.tick(player);
                    }
                }
            }
        } else {
            ExtendedCreature creature = ExtendedCreature.get(event.entityLiving);
            if (creature != null) {
                creature.updateLiving();
            }
        }

        if (event.entityLiving.isPotionActive(com.marrybye.neorism.common.core.ModPotions.sanguinare)) {
            net.minecraft.potion.PotionEffect effect = event.entityLiving
                .getActivePotionEffect(com.marrybye.neorism.common.core.ModPotions.sanguinare);
            if (effect != null && effect.getCurativeItems() != null
                && !effect.getCurativeItems()
                    .isEmpty()) {
                effect.getCurativeItems()
                    .clear();
            }
        }
        if (!event.entityLiving.worldObj.isRemote
            && event.entityLiving.isPotionActive(com.marrybye.neorism.common.core.ModPotions.sanguinare)) {
            net.minecraft.potion.PotionEffect effect = event.entityLiving
                .getActivePotionEffect(com.marrybye.neorism.common.core.ModPotions.sanguinare);
            if (effect != null && effect.getDuration() <= 2) {
                if (event.entityLiving instanceof EntityPlayer) {
                    VampirePlayer vp = VampirePlayer.get((EntityPlayer) event.entityLiving);
                    if (vp != null) {
                        vp.onSanguinareFinished();
                    }
                } else {
                    ExtendedCreature ext = ExtendedCreature.get(event.entityLiving);
                    if (ext != null) {
                        ext.makeVampire();
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public void onWorldUnload(net.minecraftforge.event.world.WorldEvent.Unload event) {
        if (event.world == null) return;
        com.marrybye.neorism.common.tileentity.TileEntityFogDiffuser.clearWorld(event.world);
        com.marrybye.neorism.common.tileentity.TileEntityTotem.clearWorld(event.world);
        if (!event.world.isRemote) {
            int dimId = event.world.provider != null ? event.world.provider.dimensionId : 0;
            com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
                .clearDimension(dimId);
        }
    }

    @SubscribeEvent
    public void onLivingSetAttackTarget(net.minecraftforge.event.entity.living.LivingSetAttackTargetEvent event) {
        if (event.target == null || event.entityLiving == null) return;
        if (event.target instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.target;
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get(player);
            if (ah != null && ah.isActive(com.marrybye.neorism.common.action.ActionRegistry.getAction("dark_stalker"))
                && event.entityLiving.getDistanceToEntity(player) > 8.0D) {
                if (event.entityLiving instanceof net.minecraft.entity.EntityLiving) {
                    ((net.minecraft.entity.EntityLiving) event.entityLiving).setAttackTarget(null);
                }
            }
            FactionPlayerHandler fph = FactionPlayerHandler.get(player);
            if (fph != null && fph.isDisguised()
                && Helper.isHunter(event.entityLiving)
                && event.entityLiving.getDistanceToEntity(player) > 6.0D) {
                if (event.entityLiving instanceof net.minecraft.entity.EntityLiving) {
                    ((net.minecraft.entity.EntityLiving) event.entityLiving).setAttackTarget(null);
                }
            }
        }
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (event.entityPlayer != null) {
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get(event.entityPlayer);
            if (ah != null && ah.isBatFormActive()) {
                event.setCanceled(true);
                return;
            }
            if (event.entityPlayer.getHeldItem() != null) {
                if (!FactionRestriction.canUse(event.entityPlayer, event.entityPlayer.getHeldItem(), true)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    /** Bats cannot use items, but they can place blocks, also those whose item is not the block itself. */
    static boolean placesBlock(net.minecraft.item.Item item) {
        return item instanceof net.minecraft.item.ItemBlock || item instanceof net.minecraft.item.ItemDoor
            || item instanceof net.minecraft.item.ItemReed
            || item instanceof net.minecraft.item.ItemRedstone
            || item instanceof net.minecraft.item.ItemSign
            || item instanceof net.minecraft.item.ItemBed
            || item instanceof net.minecraft.item.ItemSkull
            || item instanceof com.marrybye.neorism.common.items.ItemModDoor;
    }

    /**
     * The item in the hand does nothing, but the clicked block still opens. The game asks again with RIGHT_CLICK_AIR
     * before it uses the item itself.
     */
    static void forbidItem(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK)
            event.useItem = cpw.mods.fml.common.eventhandler.Event.Result.DENY;
        else event.setCanceled(true);
    }

    @SubscribeEvent
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
            || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            if (event.entityPlayer != null && event.entityPlayer.getHeldItem() != null) {
                EntityPlayer player = event.entityPlayer;
                com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                    .get(player);
                net.minecraft.item.ItemStack held = player.getHeldItem();
                if (ah != null && ah.isBatFormActive() && !placesBlock(held.getItem())) {
                    event.setCanceled(true);
                    return;
                }
                if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
                    if (held.getItem() instanceof net.minecraft.item.ItemAxe) {
                        net.minecraft.block.Block clicked = player.worldObj.getBlock(event.x, event.y, event.z);
                        net.minecraft.block.Block stripped = null;
                        if (clicked == com.marrybye.neorism.common.core.ModBlocks.darkSpruceLog) {
                            stripped = com.marrybye.neorism.common.core.ModBlocks.strippedDarkSpruceLog;
                        } else if (clicked == com.marrybye.neorism.common.core.ModBlocks.cursedSpruceLog) {
                            stripped = com.marrybye.neorism.common.core.ModBlocks.strippedCursedSpruceLog;
                        }
                        if (stripped != null) {
                            if (!player.worldObj.isRemote) {
                                player.worldObj.setBlock(event.x, event.y, event.z, stripped, 0, 3);
                                if (!player.capabilities.isCreativeMode) {
                                    held.damageItem(1, player);
                                }
                                player.worldObj.playSoundEffect(
                                    event.x + 0.5D,
                                    event.y + 0.5D,
                                    event.z + 0.5D,
                                    "dig.wood",
                                    0.8F,
                                    1.0F);
                            }
                            event.setCanceled(true);
                            return;
                        }
                    }
                }
                if (Helper.isVampire(player) && held.getItem() instanceof net.minecraft.item.ItemFood
                    && !held.getItem()
                        .getClass()
                        .getName()
                        .startsWith("com.marrybye.neorism")) {
                    forbidItem(event);
                    if (event.isCanceled() && !player.worldObj.isRemote) {
                        player.addChatMessage(new ChatComponentTranslation("chat.neorism.vampire_cannot_eat"));
                    }
                    return;
                }
                if (held.getItem() instanceof com.marrybye.neorism.common.items.ItemHolyWater
                    && !Helper.isVampire(player)) {
                    return;
                }
                if (!FactionRestriction.canUse(player, held, true)) {
                    event.setCanceled(true);
                }
            }
        }
    }

    @SubscribeEvent
    public void onPlayerSleepInBed(PlayerSleepInBedEvent event) {
        if (Helper.isVampire(event.entityPlayer)) {
            net.minecraft.block.Block block = event.entityPlayer.worldObj.getBlock(event.x, event.y, event.z);
            if (!(block instanceof BlockCoffin)) {
                event.result = EntityPlayer.EnumStatus.OTHER_PROBLEM;
                if (!event.entityPlayer.worldObj.isRemote) {
                    event.entityPlayer
                        .addChatMessage(new ChatComponentTranslation("chat.neorism.vampire_needs_coffin"));
                }
            }
        }
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        com.marrybye.neorism.common.world.dimensions.velmorra.VelmorraRealm realm = com.marrybye.neorism.common.world.dimensions.velmorra.VelmorraRealm
            .get();
        if (realm != null) {
            realm.tick();
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.world.isRemote) {
            if (event.world.provider.dimensionId == com.marrybye.neorism.Config.dimensionVelmorraId) {
                com.marrybye.neorism.common.world.dimensions.velmorra.DraculaFightManager mgr = com.marrybye.neorism.common.world.dimensions.velmorra.DraculaFightManager
                    .get(event.world);
                if (mgr != null) {
                    mgr.tick();
                }
            }
        }
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.player == null || event.phase != TickEvent.Phase.END) return;
        // Skills and the bat form change the maximum; the game does not lower the current health with it.
        if (event.player.getHealth() > event.player.getMaxHealth()) {
            event.player.setHealth(event.player.getMaxHealth());
        }
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        boolean active = ah != null && ah.isBatFormActive();
        if (active) {
            applyBatDimensions(event.player);
            ah.setBatDimensionsApplied(true);
        } else if (ah != null && ah.isBatDimensionsApplied()) {
            resetBatDimensions(event.player);
            ah.setBatDimensionsApplied(false);
        }
    }

    public static void applyBatDimensions(EntityPlayer player) {
        if (player == null) return;
        Helper.setEntitySize(player, 0.6F, 0.8F);
        player.height = 0.8F;
        player.yOffset = player.worldObj != null && player.worldObj.isRemote ? 0.45F : 0.0F;
        player.eyeHeight = 0.51F;
        if (player.boundingBox != null) {
            float f = 0.6F / 2.0F;
            player.boundingBox.setBounds(
                player.posX - (double) f,
                player.boundingBox.minY,
                player.posZ - (double) f,
                player.posX + (double) f,
                player.boundingBox.minY + 0.8D,
                player.posZ + (double) f);
        }
    }

    public static void resetBatDimensions(EntityPlayer player) {
        if (player == null) return;
        Helper.setEntitySize(player, 0.6F, 1.8F);
        player.height = 1.8F;
        player.yOffset = player.worldObj != null && player.worldObj.isRemote ? 1.62F : 0.0F;
        player.eyeHeight = player.getDefaultEyeHeight();
        if (player.boundingBox != null) {
            float f = 0.6F / 2.0F;
            player.boundingBox.setBounds(
                player.posX - (double) f,
                player.boundingBox.minY,
                player.posZ - (double) f,
                player.posX + (double) f,
                player.boundingBox.minY + 1.8D,
                player.posZ + (double) f);
        }
    }
}
