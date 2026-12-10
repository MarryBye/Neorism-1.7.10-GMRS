package com.marrybye.neorism.common.events;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.event.entity.EntityEvent;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;

import com.marrybye.neorism.common.blocks.BlockCoffin;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.faction.FactionRestriction;
import com.marrybye.neorism.common.util.Helper;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Event handler managing IExtendedEntityProperties lifecycle, cloning across deaths, updates, and syncing.
 */
public class PlayerCapabilityEventHandler {

    @SubscribeEvent
    public void onEntityConstructing(EntityEvent.EntityConstructing event) {
        if (event.entity instanceof EntityPlayer) {
            FactionPlayerHandler.register((EntityPlayer) event.entity);
            VampirePlayer.register((EntityPlayer) event.entity);
            com.marrybye.neorism.common.hunter.HunterPlayer.register((EntityPlayer) event.entity);
            com.marrybye.neorism.common.action.ActionHandler.register((EntityPlayer) event.entity);
            com.marrybye.neorism.common.skills.SkillHandler.register((EntityPlayer) event.entity);
        } else if (event.entity instanceof EntityLivingBase) {
            ExtendedCreature.register((EntityLivingBase) event.entity);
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

        VampirePlayer oldVp = VampirePlayer.get(event.original);
        VampirePlayer newVp = VampirePlayer.get(event.entityPlayer);
        if (oldVp != null && newVp != null) {
            newVp.copyFrom(oldVp);
        }

        com.marrybye.neorism.common.hunter.HunterPlayer oldHp = com.marrybye.neorism.common.hunter.HunterPlayer
            .get(event.original);
        com.marrybye.neorism.common.hunter.HunterPlayer newHp = com.marrybye.neorism.common.hunter.HunterPlayer
            .get(event.entityPlayer);
        if (oldHp != null && newHp != null) {
            newHp.copyFrom(oldHp);
        }

        com.marrybye.neorism.common.action.ActionHandler oldAh = com.marrybye.neorism.common.action.ActionHandler
            .get(event.original);
        com.marrybye.neorism.common.action.ActionHandler newAh = com.marrybye.neorism.common.action.ActionHandler
            .get(event.entityPlayer);
        if (oldAh != null && newAh != null) {
            newAh.copyFrom(oldAh);
        }

        com.marrybye.neorism.common.skills.SkillHandler oldSh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.original);
        com.marrybye.neorism.common.skills.SkillHandler newSh = com.marrybye.neorism.common.skills.SkillHandler
            .get(event.entityPlayer);
        if (oldSh != null && newSh != null) {
            newSh.copyFrom(oldSh);
        }
    }

    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (!event.world.isRemote && event.entity instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.entity;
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
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        FactionPlayerHandler handler = FactionPlayerHandler.get(event.player);
        if (handler != null) {
            handler.sync();
            if (event.player instanceof net.minecraft.entity.player.EntityPlayerMP) {
                com.marrybye.neorism.common.network.PacketHandler.sendTo(
                    new com.marrybye.neorism.common.network.packets.AppearancePacket(
                        event.player.getEntityId(),
                        handler.getFangType(),
                        handler.getEyeType(),
                        handler.hasGlowingEyes(),
                        handler.hasWings(),
                        handler.getWingsType()),
                    (net.minecraft.entity.player.EntityPlayerMP) event.player);
            }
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

    @SubscribeEvent
    public void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking event) {
        if (event.entityPlayer != null && !event.entityPlayer.worldObj.isRemote
            && event.target instanceof EntityPlayer
            && event.entityPlayer instanceof net.minecraft.entity.player.EntityPlayerMP) {
            EntityPlayer target = (EntityPlayer) event.target;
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
                    (net.minecraft.entity.player.EntityPlayerMP) event.entityPlayer);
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
                    (net.minecraft.entity.player.EntityPlayerMP) event.entityPlayer);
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
                    event.displayname = title.getFormattedText() + " " + event.username;
                }
            }
        }
    }

    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (event.entityLiving instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) event.entityLiving;
            VampirePlayer vp = VampirePlayer.get(player);
            if (vp != null) {
                vp.onUpdate();
            }
            com.marrybye.neorism.common.hunter.HunterPlayer hp = com.marrybye.neorism.common.hunter.HunterPlayer
                .get(player);
            if (hp != null) {
                hp.onUpdate();
            }
            com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
                .get(player);
            if (ah != null) {
                ah.onUpdate();
                if (ah.isActive(com.marrybye.neorism.common.action.ActionRegistry.getAction("bat_form"))) {
                    applyBatDimensions(player);
                }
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
        if (!event.world.isRemote && event.world.provider.dimensionId == 0) {
            com.marrybye.neorism.common.world.garlic.GarlicHandler.instance()
                .clearCache();
            com.marrybye.neorism.common.world.gen.WorldGenVelmorraPortal.clearCache();
            com.marrybye.neorism.common.world.gen.ModWorldGen.clearCache();
        }
    }

    @SubscribeEvent
    public void onAttackEntity(AttackEntityEvent event) {
        if (event.entityPlayer != null && event.entityPlayer.getHeldItem() != null) {
            if (!FactionRestriction.canUse(event.entityPlayer, event.entityPlayer.getHeldItem(), true)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.action == PlayerInteractEvent.Action.RIGHT_CLICK_AIR
            || event.action == PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK) {
            if (event.entityPlayer != null && event.entityPlayer.getHeldItem() != null) {
                if (!FactionRestriction.canUse(event.entityPlayer, event.entityPlayer.getHeldItem(), true)) {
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
        if (event.player == null) return;
        com.marrybye.neorism.common.action.ActionHandler ah = com.marrybye.neorism.common.action.ActionHandler
            .get(event.player);
        if (ah != null && ah.isActive(com.marrybye.neorism.common.action.ActionRegistry.getAction("bat_form"))) {
            applyBatDimensions(event.player);
        }
    }

    public static void applyBatDimensions(EntityPlayer player) {
        if (player == null) return;
        Helper.setEntitySize(player, 0.6F, 0.8F);
        player.height = 0.8F;
        player.yOffset = 0.45F;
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
}
