package com.marrybye.neorism;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import com.marrybye.neorism.common.action.ActionHandler;
import com.marrybye.neorism.common.core.ModFactions;
import com.marrybye.neorism.common.entity.ExtendedCreature;
import com.marrybye.neorism.common.faction.FactionPlayerHandler;
import com.marrybye.neorism.common.network.packets.AppearancePacket;
import com.marrybye.neorism.common.network.packets.SyncActionsPacket;
import com.marrybye.neorism.common.network.packets.SyncBloodPacket;
import com.marrybye.neorism.common.network.packets.SyncCreatureBloodPacket;
import com.marrybye.neorism.common.network.packets.SyncFactionPacket;
import com.marrybye.neorism.common.network.packets.SyncSkillsPacket;
import com.marrybye.neorism.common.skills.SkillHandler;
import com.marrybye.neorism.common.util.ModLogger;
import com.marrybye.neorism.common.vampire.VampirePlayer;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class ClientProxy extends CommonProxy {

    public static class TotemGuiTickHandler {

        @cpw.mods.fml.common.eventhandler.SubscribeEvent
        public void onClientTick(cpw.mods.fml.common.gameevent.TickEvent.ClientTickEvent event) {
            if (event.phase == cpw.mods.fml.common.gameevent.TickEvent.Phase.START) {
                com.marrybye.neorism.client.gui.TotemUpgradeScreen.drainPendingOnClientThread();
            }
        }
    }

    @Override
    public Object getClientGuiElement(int ID, net.minecraft.entity.player.EntityPlayer player,
        net.minecraft.world.World world, int x, int y, int z) {
        if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_ALTAR_INFUSION) {
            net.minecraft.tileentity.TileEntity te = world.getTileEntity(x, y, z);
            if (te instanceof com.marrybye.neorism.common.tileentity.TileEntityAltarInfusion) {
                return new com.marrybye.neorism.client.gui.GuiAltarInfusion(
                    player.inventory,
                    (com.marrybye.neorism.common.tileentity.TileEntityAltarInfusion) te);
            }
        } else if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_HUNTER_TABLE) {
            return new com.marrybye.neorism.client.gui.GuiHunterTable(player.inventory, world, x, y, z);
        } else if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_WEAPON_TABLE) {
            return new net.minecraft.client.gui.inventory.GuiCrafting(player.inventory, world, x, y, z);
        } else if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_ALCHEMICAL_CAULDRON) {
            net.minecraft.tileentity.TileEntity te = world.getTileEntity(x, y, z);
            if (te instanceof com.marrybye.neorism.common.tileentity.TileEntityAlchemicalCauldron) {
                return new com.marrybye.neorism.client.gui.GuiAlchemicalCauldron(
                    player.inventory,
                    (com.marrybye.neorism.common.tileentity.TileEntityAlchemicalCauldron) te);
            }
        } else if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_FACTION_MENU) {
            return new com.marrybye.neorism.client.gui.FactionMenuScreen(player);
        } else if (ID == com.marrybye.neorism.common.network.ModGuiHandler.GUI_MINION) {
            net.minecraft.entity.Entity entity = world.getEntityByID(x);
            if (entity instanceof com.marrybye.neorism.common.entity.minion.EntityMinionBase) {
                return new com.marrybye.neorism.client.gui.GuiMinion(
                    player.inventory,
                    (com.marrybye.neorism.common.entity.minion.EntityMinionBase) entity);
            }
        }
        return null;
    }

    @Override
    public void setBossStatus(net.minecraft.entity.boss.IBossDisplayData boss) {
        net.minecraft.entity.boss.BossStatus.setBossStatus(boss, true);
    }

    @Override
    public void handleClientPacket(IMessage message, MessageContext ctx) {
        if (message instanceof SyncFactionPacket) {
            handleSyncFaction((SyncFactionPacket) message);
        } else if (message instanceof com.marrybye.neorism.common.network.packets.FeedingPacket) {
            com.marrybye.neorism.common.network.packets.FeedingPacket feeding = (com.marrybye.neorism.common.network.packets.FeedingPacket) message;
            net.minecraft.client.multiplayer.WorldClient world = Minecraft.getMinecraft().theWorld;
            com.marrybye.neorism.client.audio.FeedingSound
                .set(world == null ? null : world.getEntityByID(feeding.entityId), feeding.entityId, feeding.feeding);
        } else if (message instanceof com.marrybye.neorism.common.network.packets.SyncDownedPacket) {
            handleSyncDowned((com.marrybye.neorism.common.network.packets.SyncDownedPacket) message);
        } else if (message instanceof SyncBloodPacket) {
            handleSyncBlood((SyncBloodPacket) message);
        } else if (message instanceof SyncCreatureBloodPacket) {
            handleSyncCreatureBlood((SyncCreatureBloodPacket) message);
        } else if (message instanceof SyncActionsPacket) {
            handleSyncActions((SyncActionsPacket) message);
        } else if (message instanceof SyncSkillsPacket) {
            handleSyncSkills((SyncSkillsPacket) message);
        } else if (message instanceof AppearancePacket) {
            handleAppearance((AppearancePacket) message);
        } else if (message instanceof com.marrybye.neorism.common.network.packets.SyncMinionListPacket) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.currentScreen instanceof com.marrybye.neorism.client.gui.MinionManagementScreen) {
                ((com.marrybye.neorism.client.gui.MinionManagementScreen) mc.currentScreen)
                    .setData((com.marrybye.neorism.common.network.packets.SyncMinionListPacket) message);
            }
        } else if (message instanceof com.marrybye.neorism.common.network.packets.SyncRefinementsPacket) {
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.thePlayer != null) {
                FactionPlayerHandler fph = FactionPlayerHandler.get(mc.thePlayer);
                if (fph != null) {
                    fph.setClientRefinements(
                        ((com.marrybye.neorism.common.network.packets.SyncRefinementsPacket) message).getStacks());
                }
            }
        } else if (message instanceof com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket) {
            com.marrybye.neorism.client.gui.overlay.VillageRaidBossBarOverlay
                .handlePacket((com.marrybye.neorism.common.network.packets.SyncVillageRaidPacket) message);
        } else if (message instanceof com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket) {
            com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket pkt = (com.marrybye.neorism.common.network.packets.HighlightRaidEntitiesPacket) message;
            com.marrybye.neorism.client.events.BloodVisionHandler
                .setRaidHighlights(pkt.getEntityIds(), pkt.getDurationTicks(), pkt.getColorRgb());
        } else if (message instanceof com.marrybye.neorism.common.network.packets.SyncVelmorraCollapsePacket) {
            com.marrybye.neorism.client.events.VampireAtmosphereHandler.setCollapseProgress(
                ((com.marrybye.neorism.common.network.packets.SyncVelmorraCollapsePacket) message).getProgress());
        } else if (message instanceof com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket) {
            com.marrybye.neorism.client.gui.TotemUpgradeScreen
                .enqueuePacket((com.marrybye.neorism.common.network.packets.OpenTotemGuiPacket) message);
        }
    }

    private void handleSyncFaction(SyncFactionPacket message) {
        EntityPlayer clientPlayer = Minecraft.getMinecraft().thePlayer;
        if (clientPlayer != null && clientPlayer.worldObj != null) {
            Entity target = clientPlayer.worldObj.getEntityByID(message.getEntityId());
            if (target instanceof EntityPlayer) {
                EntityPlayer targetPlayer = (EntityPlayer) target;
                FactionPlayerHandler handler = FactionPlayerHandler.get(targetPlayer);
                if (handler != null) {
                    handler.setClientData(
                        ModFactions.getFaction(message.getFactionId()),
                        message.getLevel(),
                        message.getLordLevel(),
                        message.isDisguised(),
                        message.getTitleGender());
                    targetPlayer.refreshDisplayName();
                    ModLogger.leveling(
                        "Client synced faction data for %s: faction=%s, level=%d, lordLevel=%d, disguised=%b, gender=%d",
                        targetPlayer.getCommandSenderName(),
                        message.getFactionId(),
                        message.getLevel(),
                        message.getLordLevel(),
                        message.isDisguised(),
                        message.getTitleGender());
                }
            }
        }
    }

    private void handleSyncDowned(com.marrybye.neorism.common.network.packets.SyncDownedPacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        Entity entity = mc.theWorld == null ? null : mc.theWorld.getEntityByID(message.entityId);
        if (!(entity instanceof EntityPlayer)) return;
        VampirePlayer vampire = VampirePlayer.get((EntityPlayer) entity);
        if (vampire == null) return;
        vampire.setDownedTimer(message.timer);
        if (entity != mc.thePlayer) return;
        boolean isShown = mc.currentScreen instanceof com.marrybye.neorism.client.gui.GuiDowned;
        if (message.timer >= 0 && !isShown)
            mc.displayGuiScreen(new com.marrybye.neorism.client.gui.GuiDowned(message.cause));
        else if (message.timer < 0 && isShown) mc.displayGuiScreen(null);
    }

    private void handleSyncBlood(SyncBloodPacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) {
            Entity entity = mc.theWorld.getEntityByID(message.getEntityId());
            if (entity instanceof EntityPlayer) {
                VampirePlayer vp = VampirePlayer.get((EntityPlayer) entity);
                if (vp != null && vp.getBloodStats() != null) {
                    vp.getBloodStats()
                        .setClientData(message.getBloodLevel(), message.getMaxBlood(), message.getBloodSaturation());
                }
            }
        }
    }

    private void handleSyncCreatureBlood(SyncCreatureBloodPacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) {
            Entity entity = mc.theWorld.getEntityByID(message.getEntityId());
            if (entity instanceof net.minecraft.entity.EntityLivingBase) {
                ExtendedCreature creature = ExtendedCreature.get(entity);
                if (creature != null) {
                    creature.setClientData(message.getBlood(), message.getMaxBlood(), message.isPoisonous());
                }
            }
        }
    }

    private void handleSyncActions(SyncActionsPacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) {
            Entity entity = mc.theWorld.getEntityByID(message.getEntityId());
            if (entity instanceof EntityPlayer) {
                ActionHandler ah = ActionHandler.get((EntityPlayer) entity);
                if (ah != null) {
                    ah.setClientData(message.getCooldowns(), message.getActiveActions());
                }
            } else if (mc.thePlayer != null
                && (message.getEntityId() == 0 || message.getEntityId() == mc.thePlayer.getEntityId())) {
                    ActionHandler ah = ActionHandler.get(mc.thePlayer);
                    if (ah != null) {
                        ah.setClientData(message.getCooldowns(), message.getActiveActions());
                    }
                }
        }
    }

    private void handleSyncSkills(SyncSkillsPacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null) {
            SkillHandler sh = SkillHandler.get(mc.thePlayer);
            if (sh != null) {
                sh.setClientData(
                    message.getSkillPoints(),
                    message.getPrimaryAction(),
                    message.getSecondaryAction(),
                    message.getUnlockedSkills());
            }
        }
    }

    private void handleAppearance(AppearancePacket message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer != null && mc.thePlayer.worldObj != null) {
            Entity entity = (message.getEntityId() == -1 || message.getEntityId() == mc.thePlayer.getEntityId())
                ? mc.thePlayer
                : mc.thePlayer.worldObj.getEntityByID(message.getEntityId());
            if (entity instanceof EntityPlayer) {
                FactionPlayerHandler fph = FactionPlayerHandler.get((EntityPlayer) entity);
                if (fph != null) {
                    fph.setFangType(message.getFangType());
                    fph.setEyeType(message.getEyeType());
                    fph.setGlowingEyes(message.isGlowingEyes());
                    fph.setWings(message.isWings());
                    fph.setWingsType(message.getWingsType());
                }
            }
        }
    }

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        com.marrybye.neorism.client.input.KeyBindings.init();
        com.marrybye.neorism.client.input.KeyBindings keyHandler = new com.marrybye.neorism.client.input.KeyBindings();
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(keyHandler);
    }

    @Override
    public void init(FMLInitializationEvent event) {
        super.init(event);
        net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getMinecraft();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.BloodBarOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.SunOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.RageOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.BatOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.ActionCooldownOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.FeedingOverlay(mc));
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.gui.overlay.VillageRaidBossBarOverlay(mc));
        com.marrybye.neorism.client.events.BloodVisionHandler bloodVisionHandler = new com.marrybye.neorism.client.events.BloodVisionHandler();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(bloodVisionHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(bloodVisionHandler);
        com.marrybye.neorism.client.events.VampireAtmosphereHandler atmosphereHandler = new com.marrybye.neorism.client.events.VampireAtmosphereHandler();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(atmosphereHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(atmosphereHandler);
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(new TotemGuiTickHandler());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.render.VampireAppearanceRenderHandler());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(new com.marrybye.neorism.client.events.TooltipEventHandler());

        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.EntityHolyWaterBottle.class,
            new com.marrybye.neorism.client.render.entity.RenderHolyWaterBottle());

        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.projectile.EntityDarkBloodProjectile.class,
            new com.marrybye.neorism.client.render.entity.RenderDarkBloodProjectile());

        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.projectile.EntityQuarrel.class,
            new com.marrybye.neorism.client.render.entity.RenderQuarrel());

        // Mobs & Bosses
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityVampire.class,
            new com.marrybye.neorism.client.render.entity.RenderVampire());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityAdvancedVampire.class,
            new com.marrybye.neorism.client.render.entity.RenderAdvancedVampire());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityVampireBaron.class,
            new com.marrybye.neorism.client.render.entity.RenderVampireBaron());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityVampireBaroness.class,
            new com.marrybye.neorism.client.render.entity.RenderVampireBaron());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityBloodBat.class,
            new com.marrybye.neorism.client.render.entity.RenderBloodBat());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityDracula.class,
            new com.marrybye.neorism.client.render.entity.RenderDracula());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityVampireMother.class,
            new com.marrybye.neorism.client.render.entity.RenderVampireMother());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.vampire.EntityVampireTaskmaster.class,
            new com.marrybye.neorism.client.render.entity.RenderVampire());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.EntitySit.class,
            new com.marrybye.neorism.client.render.entity.RenderSit());

        // Hunters
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.hunter.EntityHunter.class,
            new com.marrybye.neorism.client.render.entity.RenderHunter());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.hunter.EntityAdvancedHunter.class,
            new com.marrybye.neorism.client.render.entity.RenderAdvancedHunter());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.hunter.EntityHunterTrainer.class,
            new com.marrybye.neorism.client.render.entity.RenderHunter());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.hunter.EntityTaskmaster.class,
            new com.marrybye.neorism.client.render.entity.RenderHunter());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.minion.EntityVampireMinion.class,
            new com.marrybye.neorism.client.render.entity.RenderVampireMinion());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.minion.EntityHunterMinion.class,
            new com.marrybye.neorism.client.render.entity.RenderHunterMinion());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.neutral.EntityNeutralMercenary.class,
            new com.marrybye.neorism.client.render.entity.RenderNeutralMercenary());

        // Converted Mobs
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.converted.EntityConvertedCow.class,
            new com.marrybye.neorism.client.render.entity.RenderConvertedCow());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.converted.EntityConvertedSheep.class,
            new com.marrybye.neorism.client.render.entity.RenderConvertedSheep());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.converted.EntityConvertedHorse.class,
            new com.marrybye.neorism.client.render.entity.RenderConvertedHorse());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.marrybye.neorism.common.entity.converted.EntityConvertedVillager.class,
            new com.marrybye.neorism.client.render.entity.RenderConvertedVillager());

        cpw.mods.fml.client.registry.RenderingRegistry
            .registerBlockHandler(com.marrybye.neorism.client.render.JsonBlockModelRenderer.INSTANCE);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS
            .register(com.marrybye.neorism.client.render.JsonBlockModelRenderer.INSTANCE);
        try {
            net.minecraft.client.resources.IResourceManager rm = mc.getResourceManager();
            if (rm instanceof net.minecraft.client.resources.IReloadableResourceManager) {
                ((net.minecraft.client.resources.IReloadableResourceManager) rm)
                    .registerReloadListener(com.marrybye.neorism.client.render.JsonBlockModelRenderer.INSTANCE);
            }
        } catch (Throwable ignored) {}

        java.util.List<net.minecraft.block.Block> modeledList = new java.util.ArrayList<net.minecraft.block.Block>();
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.tent);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.hangingRoots);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.bloodPedestal);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.altarInfusion);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.altarInspiration);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.altarPillar);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.altarTip);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.bloodContainer);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.fogDiffuser);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.garlicDiffuser);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.garlicDiffuserLong);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.garlicDiffuserStrong);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.totem);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.totemTop);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.hunterTable);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.hunterWeaponTable);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.alchemicalCauldron);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.candlestick);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.candelabra);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.chandelier);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.vampireSoulLantern);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.cross);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.tombstoneShort);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.tombstoneMedium);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.tombstoneCross);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.graveCage);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.vampireRack);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.throne);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.batCage);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.ancientTrophy);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.velmorraAltar);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.vaporStill);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.alchemyTable);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.injectionChair);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.altarCleansing);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.sunscreenBeacon);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.chalice);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.bloodGrinder);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.bloodSieve);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.infuser);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.vampireBeacon);
        modeledList.add(com.marrybye.neorism.common.core.ModBlocks.coffin);
        if (com.marrybye.neorism.common.core.ModBlocks.coffins != null) {
            for (net.minecraft.block.Block c : com.marrybye.neorism.common.core.ModBlocks.coffins) {
                if (c != null) modeledList.add(c);
            }
        }
        for (net.minecraft.block.Block block : modeledList) {
            if (block != null) {
                net.minecraft.item.Item item = net.minecraft.item.Item.getItemFromBlock(block);
                if (item != null) {
                    net.minecraftforge.client.MinecraftForgeClient
                        .registerItemRenderer(item, com.marrybye.neorism.client.render.JsonBlockModelRenderer.INSTANCE);
                }
            }
        }

        registerItemRenderers();

        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityAltarInfusion.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityAltarInfusionRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityAltarInspiration.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityAltarInspirationRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityBloodPedestal.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityBloodPedestalRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityBloodContainer.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityBloodContainerRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityCoffin.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityCoffinRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityTotem.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityTotemRenderer());
        cpw.mods.fml.client.registry.ClientRegistry.bindTileEntitySpecialRenderer(
            com.marrybye.neorism.common.tileentity.TileEntityVelmorraPortal.class,
            new com.marrybye.neorism.client.render.tileentity.TileEntityVelmorraPortalRenderer());
    }

    private void registerItemRenderers() {
        // Umbrella (Sun protection) - 3D JSON model
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.umbrella,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                stack -> "/assets/neorism/models/item/umbrella.json",
                new com.marrybye.neorism.client.render.item.UmbrellaTextures()));

        // Pitchfork - 3D JSON model
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.pitchfork,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                "/assets/neorism/models/item/pitchfork.json",
                new net.minecraft.util.ResourceLocation("neorism", "textures/item/pitchfork.png")));

        // Crucifixes (Wooden, Iron, Golden) - 3D JSON models
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.crucifix,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                new com.marrybye.neorism.client.render.item.JsonModelItemRenderer.IModelResolver() {

                    @Override
                    public String resolveModel(net.minecraft.item.ItemStack stack) {
                        int dmg = stack != null ? stack.getItemDamage() : 0;
                        switch (dmg) {
                            case 1:
                                return "/assets/neorism/models/item/crucifix_enhanced.json";
                            case 2:
                                return "/assets/neorism/models/item/crucifix_ultimate.json";
                            default:
                                return "/assets/neorism/models/item/crucifix_normal.json";
                        }
                    }
                },
                null));

        // Hunter Axes (Normal, Enhanced, Ultimate) - 3D JSON models
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.hunterAxe,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                new com.marrybye.neorism.client.render.item.JsonModelItemRenderer.IModelResolver() {

                    @Override
                    public String resolveModel(net.minecraft.item.ItemStack stack) {
                        int dmg = stack != null ? stack.getItemDamage() : 0;
                        switch (dmg) {
                            case 1:
                                return "/assets/neorism/models/item/hunter_axe_enhanced.json";
                            case 2:
                                return "/assets/neorism/models/item/hunter_axe_ultimate.json";
                            default:
                                return "/assets/neorism/models/item/hunter_axe_normal.json";
                        }
                    }
                },
                null));

        // Heart Striker (Normal, Enhanced, Ultimate) - 3D JSON models
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.heartStriker,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                new com.marrybye.neorism.client.render.item.JsonModelItemRenderer.IModelResolver() {

                    @Override
                    public String resolveModel(net.minecraft.item.ItemStack stack) {
                        int dmg = stack != null ? stack.getItemDamage() : 0;
                        switch (dmg) {
                            case 1:
                                return "/assets/neorism/models/item/diamond_heart_striker.json";
                            case 2:
                                return "/assets/neorism/models/item/netherite_heart_striker.json";
                            default:
                                return "/assets/neorism/models/item/iron_heart_striker.json";
                        }
                    }
                },
                null));

        // Heart Seeker (Normal, Enhanced, Ultimate) - 3D JSON models
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.heartSeeker,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                new com.marrybye.neorism.client.render.item.JsonModelItemRenderer.IModelResolver() {

                    @Override
                    public String resolveModel(net.minecraft.item.ItemStack stack) {
                        int dmg = stack != null ? stack.getItemDamage() : 0;
                        switch (dmg) {
                            case 1:
                                return "/assets/neorism/models/item/diamond_heart_seeker.json";
                            case 2:
                                return "/assets/neorism/models/item/netherite_heart_seeker.json";
                            default:
                                return "/assets/neorism/models/item/iron_heart_seeker.json";
                        }
                    }
                },
                null));

        // Crossbows (6 variants) - 3D JSON models
        net.minecraftforge.client.MinecraftForgeClient.registerItemRenderer(
            com.marrybye.neorism.common.core.ModItems.crossbow,
            new com.marrybye.neorism.client.render.item.JsonModelItemRenderer(
                new com.marrybye.neorism.client.render.item.JsonModelItemRenderer.IModelResolver() {

                    @Override
                    public String resolveModel(net.minecraft.item.ItemStack stack) {
                        int dmg = stack != null ? stack.getItemDamage() : 0;
                        switch (dmg) {
                            case 1:
                                return "/assets/neorism/models/item/basic_double_crossbow.json";
                            case 2:
                                return "/assets/neorism/models/item/enhanced_crossbow.json";
                            case 3:
                                return "/assets/neorism/models/item/enhanced_double_crossbow.json";
                            case 4:
                                return "/assets/neorism/models/item/basic_tech_crossbow.json";
                            case 5:
                                return "/assets/neorism/models/item/enhanced_tech_crossbow.json";
                            default:
                                return "/assets/neorism/models/item/basic_crossbow.json";
                        }
                    }
                },
                null));
    }

    @Override
    public void postInit(FMLPostInitializationEvent event) {
        super.postInit(event);
    }
}
