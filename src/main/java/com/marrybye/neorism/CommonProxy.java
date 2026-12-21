package com.marrybye.neorism;

import com.marrybye.neorism.common.command.CommandFactions;
import com.marrybye.neorism.common.command.CommandLevelShortcut;
import com.marrybye.neorism.common.command.CommandLordShortcut;
import com.marrybye.neorism.common.command.CommandVampirism;
import com.marrybye.neorism.common.core.ModRegistries;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;

public class CommonProxy {

    /**
     * Handles packets that are only processed on the physical client. Overridden by ClientProxy.
     */
    public void handleClientPacket(IMessage message, MessageContext ctx) {}

    /**
     * Client-only GUI factory. Overridden by ClientProxy so common code never references GUI classes.
     */
    public Object getClientGuiElement(int ID, net.minecraft.entity.player.EntityPlayer player,
        net.minecraft.world.World world, int x, int y, int z) {
        return null;
    }

    /**
     * Client-only boss bar update. Overridden by ClientProxy; no-op on a dedicated server.
     */
    public void setBossStatus(net.minecraft.entity.boss.IBossDisplayData boss) {}

    public void preInit(FMLPreInitializationEvent event) {
        Config.synchronizeConfiguration(event.getSuggestedConfigurationFile());

        Neorism.LOG.info("Initializing {} version {}", Neorism.NAME, Tags.VERSION);
        Neorism.LOG.info("An unofficial backport of Vampirism to Minecraft 1.7.10");
        Neorism.LOG.info("Original authors: maxanier, TeamLapen | Backport authors: MarryBye + Gemini AI");

        ModRegistries.preInit(event);
    }

    public void init(FMLInitializationEvent event) {
        ModRegistries.init(event);
        cpw.mods.fml.common.network.NetworkRegistry.INSTANCE
            .registerGuiHandler(Neorism.instance, new com.marrybye.neorism.common.network.ModGuiHandler());
    }

    public void postInit(FMLPostInitializationEvent event) {
        ModRegistries.postInit(event);
    }

    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandFactions());
        event.registerServerCommand(new CommandVampirism());
        event.registerServerCommand(new CommandLevelShortcut());
        event.registerServerCommand(new CommandLordShortcut());
    }
}
